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

package com.msi.music.ui.screen.library.duplicates

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msi.music.R
import com.msi.music.core.MediaEventBus
import com.msi.music.core.model.MediaEvent
import com.msi.music.data.model.Song
import com.msi.music.data.repository.Repository
import com.msi.music.extensions.media.displayArtistName
import com.msi.music.extensions.media.isArtistNameUnknown
import com.msi.music.extensions.utilities.normalize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class DuplicateMatchType {
    Exact,
    Near
}

enum class DuplicateFilter(@param:StringRes val labelRes: Int) {
    All(R.string.duplicate_filter_all),
    Exact(R.string.duplicate_filter_exact),
    Near(R.string.duplicate_filter_near)
}

@Immutable
data class DuplicateCandidate(
    val song: Song,
    val formatLabel: String,
    val qualityScore: Int,
    val isBestQuality: Boolean
)

@Immutable
data class DuplicateGroup(
    val id: String,
    val displayTitle: String,
    val displaySubtitle: String,
    val matchType: DuplicateMatchType,
    val candidates: List<DuplicateCandidate>,
    val redundantSizeBytes: Long
)

sealed interface DuplicateDetectorUiState {
    data object Scanning : DuplicateDetectorUiState
    data object Empty : DuplicateDetectorUiState
    @Immutable
    data class Success(
        val groups: List<DuplicateGroup>,
        val filter: DuplicateFilter,
        val totalGroupsCount: Int,
        val totalExtraCopies: Int,
        val totalRecoverableBytes: Long
    ) : DuplicateDetectorUiState
}

class DuplicateDetectorViewModel(
    private val repository: Repository,
    mediaEventBus: MediaEventBus
) : ViewModel() {

    private val allGroups = MutableStateFlow<List<DuplicateGroup>?>(null)

    private val _selectedFilter = MutableStateFlow(DuplicateFilter.All)
    val selectedFilter: StateFlow<DuplicateFilter> = _selectedFilter.asStateFlow()

    private val _selectedSongIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedSongIds: StateFlow<Set<Long>> = _selectedSongIds.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private var scanJob: Job? = null

    @Volatile
    private var needsRescan: Boolean = true

    val uiState: StateFlow<DuplicateDetectorUiState> = combine(
        allGroups,
        _selectedFilter
    ) { groups, filter ->
        if (groups == null) {
            DuplicateDetectorUiState.Scanning
        } else {
            val filtered = when (filter) {
                DuplicateFilter.All -> groups
                DuplicateFilter.Exact -> groups.filter { it.matchType == DuplicateMatchType.Exact }
                DuplicateFilter.Near -> groups.filter { it.matchType == DuplicateMatchType.Near }
            }
            if (groups.isEmpty()) {
                DuplicateDetectorUiState.Empty
            } else {
                DuplicateDetectorUiState.Success(
                    groups = filtered,
                    filter = filter,
                    totalGroupsCount = filtered.size,
                    totalExtraCopies = filtered.sumOf { (it.candidates.size - 1).coerceAtLeast(0) },
                    totalRecoverableBytes = filtered.sumOf { it.redundantSizeBytes }
                )
            }
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DuplicateDetectorUiState.Scanning
        )

    init {
        scanLibrary(force = true)
        viewModelScope.launch {
            mediaEventBus.eventFlow.collect { event ->
                if (event == MediaEvent.MediaContentChanged) {
                    needsRescan = true
                    scanLibrary(force = true)
                }
            }
        }
    }

    fun setFilter(filter: DuplicateFilter) {
        _selectedFilter.value = filter
    }

    fun toggleSelection(songId: Long) {
        _selectedSongIds.update { current ->
            if (songId in current) current - songId else current + songId
        }
    }

    fun smartSelectRedundant() {
        val currentState = uiState.value as? DuplicateDetectorUiState.Success ?: return
        val redundantIds = currentState.groups
            .flatMap { it.candidates }
            .filterNot { it.isBestQuality }
            .mapTo(HashSet()) { it.song.id }
        _selectedSongIds.value = redundantIds
    }

    fun clearSelection() {
        _selectedSongIds.value = emptySet()
    }

    fun getSelectedSongs(): List<Song> {
        val selectedIds = _selectedSongIds.value
        if (selectedIds.isEmpty()) return emptyList()
        val groups = allGroups.value.orEmpty()
        return groups.asSequence()
            .flatMap { it.candidates.asSequence() }
            .map { it.song }
            .filter { it.id in selectedIds }
            .distinctBy { it.id }
            .toList()
    }

    fun scanLibrary(force: Boolean = true) {
        if (!force && (!needsRescan || scanJob?.isActive == true)) {
            return
        }
        scanJob?.cancel()
        scanJob = viewModelScope.launch(Dispatchers.IO) {
            if (allGroups.value != null) _isRefreshing.value = true
            try {
                val allSongs = repository.allSongs()
                val detectedGroups = detectDuplicates(allSongs)
                val validIds = detectedGroups
                    .asSequence()
                    .flatMap { it.candidates.asSequence() }
                    .mapTo(HashSet()) { it.song.id }
                _selectedSongIds.update { current -> current.intersect(validIds) }
                needsRescan = false
                allGroups.value = detectedGroups
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    private fun detectDuplicates(songs: List<Song>): List<DuplicateGroup> {
        if (songs.size < 2) return emptyList()

        val resultGroups = mutableListOf<DuplicateGroup>()
        val assignedIds = HashSet<Long>()

        val exactBuckets = songs
            .filter { !it.isArtistNameUnknown() }
            .groupBy { song ->
                val normTitle = song.title.normalize().lowercase()
                val normArtist = song.artistName.normalize().lowercase()
                if (normTitle.isBlank() || normArtist.isBlank()) null else normTitle to normArtist
            }
            .filterKeys { it != null }

        exactBuckets.forEach { (key, bucket) ->
            if (key == null || bucket.size < 2) return@forEach
            val clusters = clusterByDuration(bucket, EXACT_DURATION_TOLERANCE_MS)
            clusters.forEachIndexed { clusterIdx, cluster ->
                if (cluster.size >= 2) {
                    cluster.forEach { assignedIds.add(it.id) }
                    resultGroups.add(
                        buildGroup(
                            id = "exact_${key.first}_${key.second}_$clusterIdx",
                            matchType = DuplicateMatchType.Exact,
                            songs = cluster
                        )
                    )
                }
            }
        }

        val nearBuckets = songs
            .filterNot { it.id in assignedIds }
            .groupBy { song ->
                song.title.normalize()
                    .lowercase()
                    .replace(PAREN_SUFFIX_REGEX, "")
                    .trim()
                    .ifBlank { null }
            }
            .filterKeys { it != null }

        nearBuckets.forEach { (titleKey, bucket) ->
            if (titleKey == null || bucket.size < 2) return@forEach
            val clusters = clusterByDuration(bucket, NEAR_DURATION_TOLERANCE_MS)
            clusters.forEachIndexed { clusterIdx, cluster ->
                if (cluster.size >= 2) {
                    cluster.forEach { assignedIds.add(it.id) }
                    resultGroups.add(
                        buildGroup(
                            id = "near_${titleKey}_$clusterIdx",
                            matchType = DuplicateMatchType.Near,
                            songs = cluster
                        )
                    )
                }
            }
        }

        return resultGroups.sortedWith(
            compareBy<DuplicateGroup> { it.matchType }
                .thenByDescending { it.redundantSizeBytes }
        )
    }

    private fun clusterByDuration(songs: List<Song>, toleranceMs: Long): List<List<Song>> {
        val sorted = songs.sortedBy { it.duration }
        val clusters = mutableListOf<MutableList<Song>>()
        for (song in sorted) {
            val targetCluster = clusters.firstOrNull { cluster ->
                abs(cluster.first().duration - song.duration) <= toleranceMs
            }
            if (targetCluster != null) {
                targetCluster.add(song)
            } else {
                clusters.add(mutableListOf(song))
            }
        }
        return clusters
    }

    private fun buildGroup(
        id: String,
        matchType: DuplicateMatchType,
        songs: List<Song>
    ): DuplicateGroup {
        val ranked = songs
            .map { song ->
                val ext = song.data.substringAfterLast('.', "").uppercase().ifBlank { "AUDIO" }
                Triple(song, ext, computeQualityScore(song))
            }
            .sortedWith(
                compareByDescending<Triple<Song, String, Int>> { it.third }
                    .thenByDescending { it.first.size }
                    .thenBy { it.first.id }
            )

        val candidates = ranked.mapIndexed { index, (song, ext, score) ->
            DuplicateCandidate(
                song = song,
                formatLabel = ext,
                qualityScore = score,
                isBestQuality = index == 0
            )
        }
        val redundantSize = candidates.drop(1).sumOf { it.song.size.coerceAtLeast(0L) }
        val bestSong = candidates.first().song

        return DuplicateGroup(
            id = id,
            displayTitle = bestSong.title,
            displaySubtitle = bestSong.displayArtistName(),
            matchType = matchType,
            candidates = candidates,
            redundantSizeBytes = redundantSize
        )
    }

    private fun computeQualityScore(song: Song): Int {
        val ext = song.data.substringAfterLast('.', "").lowercase()
        val formatScore = when (ext) {
            "flac", "wav", "alac", "aiff", "aif", "dsf", "dff", "ape", "wv" -> 10_000
            "m4a", "aac", "ogg", "opus" -> 3_000
            "mp3" -> 2_000
            else -> 1_000
        }
        val approxKbps = if (song.duration > 0L && song.size > 0L) {
            ((song.size * 8L) / song.duration).toInt().coerceIn(0, 9_000)
        } else {
            0
        }
        var metadataScore = 0
        if (song.albumName.isNotBlank()) metadataScore += 200
        if (!song.isArtistNameUnknown()) metadataScore += 100
        if (song.year > 0) metadataScore += 50
        return formatScore + approxKbps + metadataScore
    }

    companion object {
        private const val EXACT_DURATION_TOLERANCE_MS = 2_000L
        private const val NEAR_DURATION_TOLERANCE_MS = 1_500L
        private val PAREN_SUFFIX_REGEX = Regex("\\s*[(\\[].*[)\\]]\\s*$")
    }
}
