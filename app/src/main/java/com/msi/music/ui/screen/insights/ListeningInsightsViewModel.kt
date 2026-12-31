/*
 * Copyright (c) 2026 MSi Martínez Alvarado
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.msi.music.ui.screen.insights

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msi.music.R
import com.msi.music.core.MediaEventBus
import com.msi.music.core.model.MediaEvent
import com.msi.music.data.mapper.toSong
import com.msi.music.data.model.Album
import com.msi.music.data.model.Artist
import com.msi.music.data.model.Song
import com.msi.music.data.repository.Repository
import com.msi.music.extensions.media.displayArtistName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

enum class InsightsTimeframe(
    @param:StringRes val labelRes: Int,
    val windowMs: Long?
) {
    AllTime(R.string.insights_timeframe_all, null),
    Last30Days(R.string.insights_timeframe_month, 30L * 24 * 60 * 60 * 1000L),
    Last7Days(R.string.insights_timeframe_week, 7L * 24 * 60 * 60 * 1000L)
}

@Immutable
data class ArtistInsight(
    val rawName: String,
    val displayName: String,
    val artist: Artist?,
    val representativeSong: Song,
    val playCount: Int,
    val trackCount: Int,
    val totalDurationMs: Long,
    val shareFraction: Float
)

@Immutable
data class AlbumInsight(
    val albumId: Long,
    val name: String,
    val artistName: String,
    val album: Album?,
    val representativeSong: Song,
    val playCount: Int,
    val shareFraction: Float
)

@Immutable
data class TrackInsight(
    val song: Song,
    val playCount: Int,
    val skipCount: Int,
    val shareFraction: Float
)

sealed interface ListeningInsightsUiState {
    data object Loading : ListeningInsightsUiState
    @Immutable
    data class Empty(
        val timeframe: InsightsTimeframe,
        val allLibrarySongs: List<Song>
    ) : ListeningInsightsUiState

    @Immutable
    data class Success(
        val timeframe: InsightsTimeframe,
        val totalPlays: Int,
        val estimatedListeningTimeMs: Long,
        val uniqueTracksPlayed: Int,
        val totalLibraryTracks: Int,
        val uniqueArtistsPlayed: Int,
        val libraryCoverageFraction: Float,
        val topGenre: String?,
        val topArtists: List<ArtistInsight>,
        val topAlbums: List<AlbumInsight>,
        val topTracks: List<TrackInsight>,
        val unplayedSongs: List<Song>
    ) : ListeningInsightsUiState
}

private data class RawPlayRecord(
    val song: Song,
    val playCount: Int,
    val skipCount: Int,
    val timePlayed: Long
)

private data class InsightsSnapshot(
    val allSongs: List<Song>,
    val playedEntities: List<com.msi.music.data.local.room.PlayCountEntity>,
    val historyEntities: List<com.msi.music.data.local.room.HistoryEntity>
)

class ListeningInsightsViewModel(
    private val repository: Repository,
    mediaEventBus: MediaEventBus
) : ViewModel() {

    private val _selectedTimeframe = MutableStateFlow(InsightsTimeframe.AllTime)
    val selectedTimeframe: StateFlow<InsightsTimeframe> = _selectedTimeframe

    private val snapshot = MutableStateFlow<InsightsSnapshot?>(null)

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private var refreshJob: Job? = null
    private var lastRefreshTimeMs: Long = 0L

    @Volatile
    private var isDirty: Boolean = true

    val uiState: StateFlow<ListeningInsightsUiState> = combine(
        snapshot,
        _selectedTimeframe
    ) { currentSnapshot, timeframe ->
        if (currentSnapshot == null) {
            ListeningInsightsUiState.Loading
        } else {
            buildUiState(currentSnapshot, timeframe)
        }
    }
        .flowOn(Dispatchers.IO)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ListeningInsightsUiState.Loading
        )

    init {
        refresh(force = true)
        viewModelScope.launch {
            mediaEventBus.eventFlow.collect { event ->
                if (event == MediaEvent.MediaContentChanged) {
                    isDirty = true
                    refresh(force = true)
                }
            }
        }
    }

    fun selectTimeframe(timeframe: InsightsTimeframe) {
        _selectedTimeframe.value = timeframe
    }

    fun refresh(force: Boolean = true) {
        val now = System.currentTimeMillis()
        if (!force && !isDirty && (refreshJob?.isActive == true || now - lastRefreshTimeMs < RESUME_REFRESH_COOLDOWN_MS)) {
            return
        }
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch(Dispatchers.IO) {
            if (snapshot.value != null) _isRefreshing.value = true
            try {
                val loadedSnapshot = coroutineScope {
                    val allSongsDeferred = async { repository.allSongs() }
                    val playedDeferred = async { repository.allPlayedEntities() }
                    val historyDeferred = async { repository.historyEntities(0L) }
                    InsightsSnapshot(
                        allSongs = allSongsDeferred.await(),
                        playedEntities = playedDeferred.await(),
                        historyEntities = historyDeferred.await()
                    )
                }
                lastRefreshTimeMs = System.currentTimeMillis()
                isDirty = false
                snapshot.value = loadedSnapshot
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    private fun buildUiState(
        data: InsightsSnapshot,
        timeframe: InsightsTimeframe
    ): ListeningInsightsUiState {
        val now = System.currentTimeMillis()
        val cutoff = timeframe.windowMs?.let { now - it } ?: 0L
        val songsById = data.allSongs.associateBy { it.id }

        val playedInWindow = data.playedEntities.filter {
            cutoff == 0L || it.timePlayed >= cutoff
        }
        val seenIds = HashSet<Long>(playedInWindow.size)

        val records = buildList {
            for (entity in playedInWindow) {
                val song = songsById[entity.id] ?: if (entity.id != -1L && File(entity.data).exists()) {
                    entity.toSong()
                } else {
                    null
                }
                if (song != null) {
                    seenIds.add(song.id)
                    add(
                        RawPlayRecord(
                            song = song,
                            playCount = entity.playCount.coerceAtLeast(1),
                            skipCount = entity.skipCount.coerceAtLeast(0),
                            timePlayed = entity.timePlayed
                        )
                    )
                }
            }

            if (cutoff > 0L) {
                for (history in data.historyEntities) {
                    if (history.timePlayed >= cutoff && history.id !in seenIds) {
                        val song = songsById[history.id] ?: if (history.id != -1L && File(history.data).exists()) {
                            history.toSong()
                        } else {
                            null
                        }
                        if (song != null) {
                            seenIds.add(song.id)
                            add(
                                RawPlayRecord(
                                    song = song,
                                    playCount = 1,
                                    skipCount = 0,
                                    timePlayed = history.timePlayed
                                )
                            )
                        }
                    }
                }
            }
        }

        if (records.isEmpty()) {
            return ListeningInsightsUiState.Empty(
                timeframe = timeframe,
                allLibrarySongs = data.allSongs
            )
        }

        val allTimePlayedIds = buildSet {
            data.playedEntities.forEach { add(it.id) }
            data.historyEntities.forEach { add(it.id) }
        }
        val unplayedSongs = data.allSongs.filterNot { it.id in allTimePlayedIds }

        val totalPlays = records.sumOf { it.playCount }
        val estimatedListeningTimeMs = records.sumOf {
            it.playCount.toLong() * it.song.duration.coerceAtLeast(0L)
        }
        val uniqueTracksPlayed = records.count { it.song.id in songsById }.let { matched ->
            if (matched > 0) matched else records.size
        }
        val totalLibraryTracks = data.allSongs.size
        val libraryCoverageFraction = if (totalLibraryTracks > 0) {
            (uniqueTracksPlayed.toFloat() / totalLibraryTracks.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

        val topGenre = records
            .filter { !it.song.genreName.isNullOrBlank() }
            .groupBy { it.song.genreName!!.trim() }
            .maxByOrNull { (_, group) -> group.sumOf { it.playCount } }
            ?.key

        val artistGroups = records.groupBy { record ->
            val raw = record.song.albumArtistName?.takeIf { it.isNotBlank() }
                ?: record.song.artistName
            raw.trim().ifEmpty { Artist.UNKNOWN }
        }
        val uniqueArtistsPlayed = artistGroups.size

        val sortedArtistsRaw = artistGroups.entries
            .map { (rawName, group) ->
                val plays = group.sumOf { it.playCount }
                val durationMs = group.sumOf { it.playCount.toLong() * it.song.duration.coerceAtLeast(0L) }
                val topRecord = group.maxBy { it.playCount }
                val repSong = topRecord.song
                val repAlbumArtist = repSong.albumArtistName
                val isAlbumArtist = !repAlbumArtist.isNullOrBlank() &&
                    repAlbumArtist.trim().equals(rawName, ignoreCase = true)
                val derivedArtist = Artist(
                    id = repSong.artistId,
                    albums = listOf(
                        Album(
                            id = repSong.albumId,
                            artistName = repSong.artistName,
                            albumArtistName = repAlbumArtist,
                            year = repSong.year,
                            firstSongIndex = 0,
                            songs = listOf(repSong)
                        )
                    ),
                    filterSingles = false,
                    isAlbumArtist = isAlbumArtist
                )
                Triple(
                    rawName,
                    derivedArtist to repSong,
                    Triple(plays, group.size, durationMs)
                )
            }
            .sortedWith(
                compareByDescending<Triple<String, Pair<Artist, Song>, Triple<Int, Int, Long>>> {
                    it.third.first
                }.thenByDescending { it.third.third }
            )
            .take(10)

        val maxArtistPlays = (sortedArtistsRaw.firstOrNull()?.third?.first ?: 1).coerceAtLeast(1)
        val topArtists = sortedArtistsRaw.map { (rawName, artistAndSong, stats) ->
            val (plays, trackCount, durationMs) = stats
            val derivedArtist = artistAndSong.first
            ArtistInsight(
                rawName = rawName,
                displayName = derivedArtist.name.takeIf { it != "-" }?.displayArtistName()
                    ?: rawName.displayArtistName(),
                artist = derivedArtist,
                representativeSong = artistAndSong.second,
                playCount = plays,
                trackCount = trackCount,
                totalDurationMs = durationMs,
                shareFraction = (plays.toFloat() / maxArtistPlays.toFloat()).coerceIn(0.08f, 1f)
            )
        }

        val sortedAlbumsRaw = records
            .filter { it.song.albumId > 0L }
            .groupBy { it.song.albumId }
            .entries
            .map { (albumId, group) ->
                val plays = group.sumOf { it.playCount }
                val topRecord = group.maxBy { it.playCount }
                val repSong = topRecord.song
                val albumSongs = group.map { it.song }
                val derivedAlbum = Album(
                    id = albumId,
                    artistName = repSong.artistName,
                    albumArtistName = repSong.albumArtistName,
                    year = repSong.year,
                    firstSongIndex = 0,
                    songs = albumSongs
                )
                Triple(albumId, derivedAlbum to repSong, plays)
            }
            .sortedByDescending { it.third }
            .take(8)

        val maxAlbumPlays = (sortedAlbumsRaw.firstOrNull()?.third ?: 1).coerceAtLeast(1)
        val topAlbums = sortedAlbumsRaw.map { (albumId, albumAndSong, plays) ->
            val matchedAlbum = albumAndSong.first
            val repSong = albumAndSong.second
            AlbumInsight(
                albumId = albumId,
                name = matchedAlbum.name.ifBlank { repSong.albumName },
                artistName = matchedAlbum.artistName.ifBlank { repSong.displayArtistName() },
                album = matchedAlbum,
                representativeSong = repSong,
                playCount = plays,
                shareFraction = (plays.toFloat() / maxAlbumPlays.toFloat()).coerceIn(0.08f, 1f)
            )
        }

        val sortedTracksRaw = records
            .sortedWith(
                compareByDescending<RawPlayRecord> { it.playCount }
                    .thenByDescending { it.timePlayed }
            )
            .take(15)

        val maxTrackPlays = (sortedTracksRaw.firstOrNull()?.playCount ?: 1).coerceAtLeast(1)
        val topTracks = sortedTracksRaw.map { record ->
            TrackInsight(
                song = record.song,
                playCount = record.playCount,
                skipCount = record.skipCount,
                shareFraction = (record.playCount.toFloat() / maxTrackPlays.toFloat()).coerceIn(0.08f, 1f)
            )
        }

        return ListeningInsightsUiState.Success(
            timeframe = timeframe,
            totalPlays = totalPlays,
            estimatedListeningTimeMs = estimatedListeningTimeMs,
            uniqueTracksPlayed = uniqueTracksPlayed,
            totalLibraryTracks = totalLibraryTracks,
            uniqueArtistsPlayed = uniqueArtistsPlayed,
            libraryCoverageFraction = libraryCoverageFraction,
            topGenre = topGenre,
            topArtists = topArtists,
            topAlbums = topAlbums,
            topTracks = topTracks,
            unplayedSongs = unplayedSongs
        )
    }

    companion object {
        private const val RESUME_REFRESH_COOLDOWN_MS = 3_000L
    }
}
