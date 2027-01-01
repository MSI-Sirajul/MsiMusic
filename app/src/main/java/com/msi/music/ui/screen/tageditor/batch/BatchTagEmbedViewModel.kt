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

package com.msi.music.ui.screen.tageditor.batch

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.msi.music.data.local.BatchTagEmbedder
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class BatchTagEmbedViewModel(
    val scope: BatchEmbedScope,
    private val batchTagEmbedder: BatchTagEmbedder
) : ViewModel() {

    private val _options = MutableStateFlow(BatchEmbedOptions())
    val options = _options.asStateFlow()

    private val _uiState = MutableStateFlow<BatchEmbedUiState>(BatchEmbedUiState.Scanning)
    val uiState = _uiState.asStateFlow()

    private val _writePermissionRequest = MutableSharedFlow<List<Uri>>(extraBufferCapacity = 1)
    val writePermissionRequest = _writePermissionRequest.asSharedFlow()

    private var inspectedTracks: List<BatchTrackItem> = emptyList()
    private var pendingUpdates: List<PreparedTagUpdate> = emptyList()
    private var activeJob: Job? = null

    init {
        scanScope()
    }

    fun scanScope() {
        activeJob?.cancel()
        pendingUpdates = emptyList()
        activeJob = viewModelScope.launch {
            _uiState.value = BatchEmbedUiState.Scanning
            val songs = batchTagEmbedder.loadSongs(scope)
            if (songs.isEmpty()) {
                inspectedTracks = emptyList()
                _uiState.value = BatchEmbedUiState.Empty
                return@launch
            }
            inspectedTracks = batchTagEmbedder.inspectTracks(songs)
            publishReadyState()
        }
    }

    fun setEmbedSyncedLyrics(enabled: Boolean) {
        _options.value = _options.value.copy(embedSyncedLyrics = enabled)
        if (_uiState.value is BatchEmbedUiState.Ready) {
            publishReadyState()
        }
    }

    fun setEmbedCoverArt(enabled: Boolean) {
        _options.value = _options.value.copy(embedCoverArt = enabled)
        if (_uiState.value is BatchEmbedUiState.Ready) {
            publishReadyState()
        }
    }

    fun setSkipExisting(enabled: Boolean) {
        _options.value = _options.value.copy(skipExisting = enabled)
        if (_uiState.value is BatchEmbedUiState.Ready) {
            publishReadyState()
        }
    }

    fun startBatchEmbed() {
        val currentOptions = _options.value
        if (!currentOptions.embedSyncedLyrics && !currentOptions.embedCoverArt) return
        if (inspectedTracks.isEmpty()) return

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            val resetTracks = inspectedTracks.map { it.copy(status = TrackOutcomeStatus.Pending) }
            val eligibleTotal = resetTracks.count { it.needsWork(currentOptions) }
            _uiState.value = BatchEmbedUiState.Fetching(
                completed = 0,
                total = eligibleTotal,
                tracks = resetTracks
            )

            val updates = batchTagEmbedder.prepareUpdates(
                tracks = resetTracks,
                options = currentOptions
            ) { completed, total ->
                _uiState.value = BatchEmbedUiState.Fetching(
                    completed = completed,
                    total = total,
                    tracks = resetTracks
                )
            }

            if (updates.isEmpty()) {
                val (summary, finalizedTracks) = batchTagEmbedder.applyUpdates(
                    updates = emptyList(),
                    tracks = resetTracks,
                    options = currentOptions
                ) { _, _ -> }
                inspectedTracks = finalizedTracks
                _uiState.value = BatchEmbedUiState.Completed(
                    summary = summary,
                    tracks = finalizedTracks
                )
                return@launch
            }

            pendingUpdates = updates
            val targetUris = updates.mapNotNull { it.song.uri.takeIf { uri -> uri != Uri.EMPTY } }.distinct()
            if (targetUris.isNotEmpty()) {
                _uiState.value = BatchEmbedUiState.WaitingPermission(
                    totalToWrite = updates.size,
                    tracks = resetTracks
                )
                _writePermissionRequest.tryEmit(targetUris)
            } else {
                executePendingWrites()
            }
        }
    }

    fun onWritePermissionGranted() {
        executePendingWrites()
    }

    fun onWritePermissionDenied() {
        pendingUpdates = emptyList()
        val cancelledTracks = inspectedTracks.map { it.copy(status = TrackOutcomeStatus.Pending) }
        _uiState.value = BatchEmbedUiState.Completed(
            summary = BatchEmbedSummary(skippedCount = cancelledTracks.size),
            tracks = cancelledTracks,
            permissionCancelled = true
        )
    }

    private fun executePendingWrites() {
        val updates = pendingUpdates
        if (updates.isEmpty()) {
            onWritePermissionDenied()
            return
        }
        val currentOptions = _options.value
        val baseTracks = inspectedTracks.map { it.copy(status = TrackOutcomeStatus.Pending) }
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _uiState.value = BatchEmbedUiState.Writing(
                completed = 0,
                total = updates.size,
                tracks = baseTracks
            )
            val (summary, finalizedTracks) = batchTagEmbedder.applyUpdates(
                updates = updates,
                tracks = baseTracks,
                options = currentOptions
            ) { completed, total ->
                _uiState.value = BatchEmbedUiState.Writing(
                    completed = completed,
                    total = total,
                    tracks = baseTracks
                )
            }
            pendingUpdates = emptyList()
            inspectedTracks = finalizedTracks
            _uiState.value = BatchEmbedUiState.Completed(
                summary = summary,
                tracks = finalizedTracks
            )
        }
    }

    private fun publishReadyState() {
        val currentOptions = _options.value
        val eligibleCount = inspectedTracks.count { it.needsWork(currentOptions) }
        val alreadyCompleteCount = inspectedTracks.size - eligibleCount
        _uiState.value = BatchEmbedUiState.Ready(
            tracks = inspectedTracks,
            eligibleCount = eligibleCount,
            alreadyCompleteCount = alreadyCompleteCount
        )
    }
}
