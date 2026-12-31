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

package com.msi.music.ui.screen.library.smartplaylists

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msi.music.R
import com.msi.music.core.MediaEventBus
import com.msi.music.core.model.MediaEvent
import com.msi.music.data.local.room.PlaylistEntity
import com.msi.music.data.mapper.toSong
import com.msi.music.data.mapper.toSongsEntity
import com.msi.music.data.model.Song
import com.msi.music.data.repository.Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class SmartMixId {
    HeavyRotation,
    RecentlyAdded,
    HiddenGems,
    ForgottenFavorites,
    FavoritesRadio,
    HiResLossless,
    ExtendedCuts
}

@Immutable
data class SmartMix(
    val id: SmartMixId,
    @param:StringRes val titleRes: Int,
    @param:StringRes val descriptionRes: Int,
    @param:DrawableRes val iconRes: Int,
    val songs: List<Song>
) {
    val totalDurationMs: Long
        get() = songs.sumOf { it.duration.coerceAtLeast(0L) }
}

sealed interface SmartPlaylistsUiState {
    data object Loading : SmartPlaylistsUiState
    data object Empty : SmartPlaylistsUiState
    @Immutable
    data class Success(val mixes: List<SmartMix>) : SmartPlaylistsUiState
}

class SmartPlaylistsViewModel(
    private val repository: Repository,
    private val mediaEventBus: MediaEventBus
) : ViewModel() {

    private val _uiState = MutableStateFlow<SmartPlaylistsUiState>(SmartPlaylistsUiState.Loading)
    val uiState: StateFlow<SmartPlaylistsUiState> = _uiState.asStateFlow()

    private val _savedPlaylistEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val savedPlaylistEvents: SharedFlow<String> = _savedPlaylistEvents.asSharedFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private var refreshJob: Job? = null
    private var lastRefreshTimeMs: Long = 0L

    @Volatile
    private var isDirty: Boolean = true

    init {
        refresh(force = true)
        viewModelScope.launch {
            mediaEventBus.eventFlow.collect { event ->
                if (event == MediaEvent.MediaContentChanged || event == MediaEvent.FavoriteContentChanged) {
                    isDirty = true
                    refresh(force = true)
                }
            }
        }
    }

    fun refresh(force: Boolean = true) {
        val now = System.currentTimeMillis()
        if (!force && !isDirty && (refreshJob?.isActive == true || now - lastRefreshTimeMs < RESUME_REFRESH_COOLDOWN_MS)) {
            return
        }
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch(Dispatchers.IO) {
            if (_uiState.value !is SmartPlaylistsUiState.Loading) _isRefreshing.value = true
            try {
            val (allSongs, playedEntities, historyEntities, favoriteSongs, recentSongsRaw) = coroutineScope {
                val songsDeferred = async { repository.allSongs() }
                val playedDeferred = async { repository.allPlayedEntities() }
                val historyDeferred = async { repository.historyEntities(0L) }
                val favoritesDeferred = async { repository.favoriteSongs() }
                val recentDeferred = async { repository.recentSongs() }
                SmartMixInputs(
                    allSongs = songsDeferred.await(),
                    playedEntities = playedDeferred.await(),
                    historyEntities = historyDeferred.await(),
                    favoriteSongs = favoritesDeferred.await(),
                    recentSongs = recentDeferred.await()
                )
            }
            if (allSongs.isEmpty()) {
                lastRefreshTimeMs = System.currentTimeMillis()
                isDirty = false
                _uiState.value = SmartPlaylistsUiState.Empty
                return@launch
            }

            val songsById = allSongs.associateBy { it.id }
            val recentSongs = recentSongsRaw.ifEmpty {
                allSongs.sortedByDescending { it.dateAdded }.take(50)
            }

            val allPlayedIds = buildSet(playedEntities.size + historyEntities.size) {
                playedEntities.forEach { add(it.id) }
                historyEntities.forEach { add(it.id) }
            }

            val heavyRotationSongs = playedEntities
                .sortedWith(compareByDescending<com.msi.music.data.local.room.PlayCountEntity> { it.playCount }
                    .thenByDescending { it.timePlayed })
                .mapNotNull { entity -> songsById[entity.id] ?: entity.toSong().takeIf { it.id != -1L } }
                .take(50)

            val hiddenGemsSongs = allSongs
                .filterNot { it.id in allPlayedIds }
                .sortedByDescending { it.dateAdded }
                .take(50)

            val twoWeeksAgo = System.currentTimeMillis() - 14L * 24 * 60 * 60 * 1000L
            val forgottenFavoritesSongs = playedEntities
                .filter { it.playCount >= 2 && it.timePlayed in 1L until twoWeeksAgo }
                .sortedByDescending { it.playCount }
                .mapNotNull { songsById[it.id] }
                .ifEmpty {
                    repository.notRecentlyPlayedSongs()
                        .filter { it.id in allPlayedIds }
                        .take(50)
                }
                .take(50)

            val favoritesRadioSongs = if (favoriteSongs.isNotEmpty()) {
                val favIds = favoriteSongs.mapTo(HashSet(favoriteSongs.size)) { it.id }
                val favArtists = favoriteSongs.mapTo(HashSet()) { it.artistName.lowercase() }
                val favGenres = favoriteSongs.mapNotNull { it.genreName?.lowercase() }.toHashSet()
                val related = allSongs.filter { song ->
                    song.id !in favIds && (
                        song.artistName.lowercase() in favArtists ||
                            song.genreName?.lowercase() in favGenres
                        )
                }.shuffled().take(30)
                (favoriteSongs + related).distinctBy { it.id }.take(60)
            } else {
                emptyList()
            }

            val hiResSongs = allSongs
                .filter { song ->
                    val ext = song.data.substringAfterLast('.', "").lowercase()
                    ext in LOSSLESS_EXTENSIONS || song.size >= HI_RES_SIZE_THRESHOLD_BYTES
                }
                .sortedByDescending { it.size }
                .take(60)

            val extendedCutsSongs = allSongs
                .filter { it.duration >= EXTENDED_TRACK_DURATION_MS }
                .sortedByDescending { it.duration }
                .take(50)

            val mixes = listOf(
                SmartMix(
                    id = SmartMixId.HeavyRotation,
                    titleRes = R.string.smart_mix_heavy_rotation,
                    descriptionRes = R.string.smart_mix_heavy_rotation_desc,
                    iconRes = R.drawable.ic_trending_up_24dp,
                    songs = heavyRotationSongs
                ),
                SmartMix(
                    id = SmartMixId.RecentlyAdded,
                    titleRes = R.string.smart_mix_recently_added,
                    descriptionRes = R.string.smart_mix_recently_added_desc,
                    iconRes = R.drawable.ic_library_add_24dp,
                    songs = recentSongs.take(50)
                ),
                SmartMix(
                    id = SmartMixId.HiddenGems,
                    titleRes = R.string.smart_mix_hidden_gems,
                    descriptionRes = R.string.smart_mix_hidden_gems_desc,
                    iconRes = R.drawable.ic_instant_mix_24dp,
                    songs = hiddenGemsSongs
                ),
                SmartMix(
                    id = SmartMixId.ForgottenFavorites,
                    titleRes = R.string.smart_mix_forgotten_favorites,
                    descriptionRes = R.string.smart_mix_forgotten_favorites_desc,
                    iconRes = R.drawable.ic_history_24dp,
                    songs = forgottenFavoritesSongs
                ),
                SmartMix(
                    id = SmartMixId.FavoritesRadio,
                    titleRes = R.string.smart_mix_favorites_radio,
                    descriptionRes = R.string.smart_mix_favorites_radio_desc,
                    iconRes = R.drawable.ic_favorite_24dp,
                    songs = favoritesRadioSongs
                ),
                SmartMix(
                    id = SmartMixId.HiResLossless,
                    titleRes = R.string.smart_mix_lossless,
                    descriptionRes = R.string.smart_mix_lossless_desc,
                    iconRes = R.drawable.ic_graphic_eq_24dp,
                    songs = hiResSongs
                ),
                SmartMix(
                    id = SmartMixId.ExtendedCuts,
                    titleRes = R.string.smart_mix_long_sessions,
                    descriptionRes = R.string.smart_mix_long_sessions_desc,
                    iconRes = R.drawable.ic_music_note_24dp,
                    songs = extendedCutsSongs
                )
            ).filter { it.songs.isNotEmpty() }

            lastRefreshTimeMs = System.currentTimeMillis()
            isDirty = false
            _uiState.value = if (mixes.isEmpty()) {
                SmartPlaylistsUiState.Empty
            } else {
                SmartPlaylistsUiState.Success(mixes)
            }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun saveMixAsPlaylist(baseTitle: String, songs: List<Song>) {
        if (songs.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            var candidateName = baseTitle
            var suffix = 2
            while (repository.checkPlaylistExists(candidateName).isNotEmpty() && suffix <= 100) {
                candidateName = "$baseTitle $suffix"
                suffix++
            }
            if (repository.checkPlaylistExists(candidateName).isEmpty()) {
                val playlistId = repository.createPlaylist(PlaylistEntity(playlistName = candidateName))
                if (playlistId != -1L) {
                    repository.insertSongsInPlaylist(songs.toSongsEntity(playlistId))
                    mediaEventBus.postEvent(MediaEvent.PlaylistContentChanged)
                    _savedPlaylistEvents.tryEmit(candidateName)
                }
            }
        }
    }

    private data class SmartMixInputs(
        val allSongs: List<Song>,
        val playedEntities: List<com.msi.music.data.local.room.PlayCountEntity>,
        val historyEntities: List<com.msi.music.data.local.room.HistoryEntity>,
        val favoriteSongs: List<Song>,
        val recentSongs: List<Song>
    )

    companion object {
        private const val RESUME_REFRESH_COOLDOWN_MS = 3_000L
        private val LOSSLESS_EXTENSIONS = setOf(
            "flac", "wav", "alac", "aiff", "aif", "dsf", "dff", "ape", "wv"
        )
        private const val HI_RES_SIZE_THRESHOLD_BYTES = 18L * 1024L * 1024L
        private const val EXTENDED_TRACK_DURATION_MS = 5L * 60L * 1000L
    }
}
