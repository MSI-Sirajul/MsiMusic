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

import android.content.Context
import android.os.Parcelable
import com.msi.music.R
import com.msi.music.data.model.Song
import kotlinx.parcelize.Parcelize

sealed interface BatchEmbedScope : Parcelable {

    @Parcelize
    data object Library : BatchEmbedScope

    @Parcelize
    data class Album(val albumId: Long, val title: String) : BatchEmbedScope

    @Parcelize
    data class Playlist(val playlistId: Long, val title: String) : BatchEmbedScope

    @Parcelize
    data class Folder(val path: String, val title: String) : BatchEmbedScope

    fun displayTitle(context: Context): String = when (this) {
        is Library -> context.getString(R.string.batch_embed_scope_library)
        is Album -> context.getString(R.string.batch_embed_scope_album, title)
        is Playlist -> context.getString(R.string.batch_embed_scope_playlist, title)
        is Folder -> context.getString(R.string.batch_embed_scope_folder, title)
    }

    companion object {
        const val TYPE_LIBRARY = "library"
        const val TYPE_ALBUM = "album"
        const val TYPE_PLAYLIST = "playlist"
        const val TYPE_FOLDER = "folder"

        fun fromArgs(
            scopeType: String,
            scopeId: Long,
            scopePath: String?,
            scopeTitle: String?
        ): BatchEmbedScope {
            return when (scopeType) {
                TYPE_ALBUM -> if (scopeId > 0L) {
                    Album(albumId = scopeId, title = scopeTitle.orEmpty())
                } else {
                    Library
                }

                TYPE_PLAYLIST -> if (scopeId > 0L) {
                    Playlist(playlistId = scopeId, title = scopeTitle.orEmpty())
                } else {
                    Library
                }

                TYPE_FOLDER -> if (!scopePath.isNullOrBlank()) {
                    Folder(
                        path = scopePath,
                        title = scopeTitle?.takeIf { it.isNotBlank() } ?: scopePath
                    )
                } else {
                    Library
                }

                else -> Library
            }
        }
    }
}

data class BatchEmbedOptions(
    val embedSyncedLyrics: Boolean = true,
    val embedCoverArt: Boolean = true,
    val skipExisting: Boolean = true
)

enum class TrackOutcomeStatus {
    Pending,
    Updated,
    SkippedExisting,
    SkippedNoMatch,
    Failed
}

data class BatchTrackItem(
    val song: Song,
    val hasEmbeddedLyrics: Boolean,
    val hasEmbeddedCover: Boolean,
    val status: TrackOutcomeStatus = TrackOutcomeStatus.Pending,
    val embeddedLyricsNow: Boolean = false,
    val embeddedCoverNow: Boolean = false
) {
    fun needsLyrics(options: BatchEmbedOptions): Boolean =
        options.embedSyncedLyrics && (!hasEmbeddedLyrics || !options.skipExisting)

    fun needsCover(options: BatchEmbedOptions): Boolean =
        options.embedCoverArt && (!hasEmbeddedCover || !options.skipExisting)

    fun needsWork(options: BatchEmbedOptions): Boolean =
        needsLyrics(options) || needsCover(options)
}

class PreparedTagUpdate(
    val song: Song,
    val lyricsToWrite: String? = null,
    val coverBytesToWrite: ByteArray? = null
) {
    val hasChanges: Boolean
        get() = lyricsToWrite != null || coverBytesToWrite != null
}

data class BatchEmbedSummary(
    val lyricsEmbeddedCount: Int = 0,
    val coversEmbeddedCount: Int = 0,
    val skippedCount: Int = 0,
    val failedCount: Int = 0
)

sealed interface BatchEmbedUiState {
    data object Scanning : BatchEmbedUiState
    data object Empty : BatchEmbedUiState
    data class Ready(
        val tracks: List<BatchTrackItem>,
        val eligibleCount: Int,
        val alreadyCompleteCount: Int
    ) : BatchEmbedUiState

    data class Fetching(
        val completed: Int,
        val total: Int,
        val tracks: List<BatchTrackItem>
    ) : BatchEmbedUiState

    data class WaitingPermission(
        val totalToWrite: Int,
        val tracks: List<BatchTrackItem>
    ) : BatchEmbedUiState

    data class Writing(
        val completed: Int,
        val total: Int,
        val tracks: List<BatchTrackItem>
    ) : BatchEmbedUiState

    data class Completed(
        val summary: BatchEmbedSummary,
        val tracks: List<BatchTrackItem>,
        val permissionCancelled: Boolean = false
    ) : BatchEmbedUiState
}
