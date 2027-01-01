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

package com.msi.music.data.local

import android.content.ContentResolver
import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.os.ParcelFileDescriptor
import android.util.Log
import coil3.SingletonImageLoader
import com.kyant.taglib.Picture
import com.kyant.taglib.TagLib
import com.msi.music.coil.util.AudioCoverUtils
import com.msi.music.core.MediaEventBus
import com.msi.music.core.model.MediaEvent
import com.msi.music.core.storage.StorageAccessManager
import com.msi.music.core.storage.StoragePurpose
import com.msi.music.data.mapper.toSongs
import com.msi.music.data.model.Song
import com.msi.music.data.model.network.NetworkFeature
import com.msi.music.data.remote.lyrics.LyricsDownloadService
import com.msi.music.data.repository.LyricsRepository
import com.msi.music.data.repository.Repository
import com.msi.music.extensions.media.albumArtistName
import com.msi.music.extensions.media.displayArtistName
import com.msi.music.extensions.media.isArtistNameUnknown
import com.msi.music.ui.screen.tageditor.batch.BatchEmbedOptions
import com.msi.music.ui.screen.tageditor.batch.BatchEmbedScope
import com.msi.music.ui.screen.tageditor.batch.BatchEmbedSummary
import com.msi.music.ui.screen.tageditor.batch.BatchTrackItem
import com.msi.music.ui.screen.tageditor.batch.PreparedTagUpdate
import com.msi.music.ui.screen.tageditor.batch.TrackOutcomeStatus
import com.msi.music.util.ImageSize
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.readRawBytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

class BatchTagEmbedder(
    private val context: Context,
    private val contentResolver: ContentResolver,
    private val repository: Repository,
    private val storageAccessManager: StorageAccessManager,
    private val lyricsDownloadService: LyricsDownloadService,
    private val lyricsRepository: LyricsRepository,
    private val mediaEventBus: MediaEventBus,
    private val httpClientProvider: () -> HttpClient
) {

    suspend fun loadSongs(scope: BatchEmbedScope): List<Song> = withContext(Dispatchers.IO) {
        val rawSongs = when (scope) {
            is BatchEmbedScope.Library -> repository.allSongs()
            is BatchEmbedScope.Album -> repository.albumById(scope.albumId).songs
            is BatchEmbedScope.Playlist -> repository.playlistWithSongs(scope.playlistId).songs.toSongs()
            is BatchEmbedScope.Folder -> repository.songsByFolder(scope.path, includeSubfolders = false)
        }
        rawSongs
            .filter { it != Song.emptySong && it.data.isNotBlank() && File(it.data).exists() }
            .distinctBy { it.id }
    }

    suspend fun inspectTracks(songs: List<Song>): List<BatchTrackItem> = withContext(Dispatchers.IO) {
        songs.map { song ->
            var hasLyrics = false
            var hasCover = false
            try {
                openDescriptor(song, "r")?.use { fd ->
                    val properties = TagLib.getMetadata(fd.dup().detachFd(), readPictures = false)?.propertyMap
                    val lyrics = properties?.get(MetadataReader.LYRICS)?.firstOrNull { it.isNotBlank() }
                        ?: properties?.get("UNSYNCEDLYRICS")?.firstOrNull { it.isNotBlank() }
                    hasLyrics = !lyrics.isNullOrBlank()
                    hasCover = TagLib.getFrontCover(fd.dup().detachFd())?.data?.isNotEmpty() == true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.w(TAG, "Failed inspecting tags for ${song.data}", t)
            }
            BatchTrackItem(
                song = song,
                hasEmbeddedLyrics = hasLyrics,
                hasEmbeddedCover = hasCover
            )
        }
    }

    suspend fun prepareUpdates(
        tracks: List<BatchTrackItem>,
        options: BatchEmbedOptions,
        onProgress: (completed: Int, total: Int) -> Unit
    ): List<PreparedTagUpdate> = withContext(Dispatchers.IO) {
        val eligibleTracks = tracks.filter { it.needsWork(options) }
        val total = eligibleTracks.size
        if (total == 0) return@withContext emptyList()

        val albumCoverCache = mutableMapOf<Pair<Long, String>, ByteArray?>()
        val updates = ArrayList<PreparedTagUpdate>(eligibleTracks.size)

        eligibleTracks.forEachIndexed { index, item ->
            val song = item.song
            var lyricsToWrite: String? = null
            var coverToWrite: ByteArray? = null

            if (item.needsLyrics(options)) {
                lyricsToWrite = fetchSyncedLrc(song)
            }

            if (item.needsCover(options)) {
                coverToWrite = resolveCoverArtBytes(song, albumCoverCache)
            }

            if (lyricsToWrite != null || coverToWrite != null) {
                updates.add(
                    PreparedTagUpdate(
                        song = song,
                        lyricsToWrite = lyricsToWrite,
                        coverBytesToWrite = coverToWrite
                    )
                )
            }
            onProgress(index + 1, total)
        }

        updates
    }

    suspend fun applyUpdates(
        updates: List<PreparedTagUpdate>,
        tracks: List<BatchTrackItem>,
        options: BatchEmbedOptions,
        onProgress: (completed: Int, total: Int) -> Unit
    ): Pair<BatchEmbedSummary, List<BatchTrackItem>> = withContext(Dispatchers.IO) {
        val updatesById = updates.associateBy { it.song.id }
        val totalToWrite = updates.size
        var writeProgress = 0

        var lyricsEmbedded = 0
        var coversEmbedded = 0
        var failedCount = 0
        val updatedPaths = mutableListOf<String>()
        val updatedSongIds = mutableListOf<Long>()
        var anyCoverWritten = false

        val resultTracks = tracks.map { item ->
            val update = updatesById[item.song.id]
            if (update == null) {
                val status = if (item.needsWork(options)) {
                    TrackOutcomeStatus.SkippedNoMatch
                } else {
                    TrackOutcomeStatus.SkippedExisting
                }
                return@map item.copy(status = status)
            }

            val outcome = writeSingleTrack(update)
            writeProgress++
            onProgress(writeProgress, totalToWrite)

            if (outcome.lyricsWritten || outcome.coverWritten) {
                if (outcome.lyricsWritten) {
                    lyricsEmbedded++
                    lyricsRepository.invalidateEmbeddedLyrics(item.song.id)
                }
                if (outcome.coverWritten) {
                    coversEmbedded++
                    anyCoverWritten = true
                }
                updatedPaths.add(item.song.data)
                updatedSongIds.add(item.song.id)
                item.copy(
                    hasEmbeddedLyrics = item.hasEmbeddedLyrics || outcome.lyricsWritten,
                    hasEmbeddedCover = item.hasEmbeddedCover || outcome.coverWritten,
                    status = TrackOutcomeStatus.Updated,
                    embeddedLyricsNow = outcome.lyricsWritten,
                    embeddedCoverNow = outcome.coverWritten
                )
            } else {
                failedCount++
                item.copy(status = TrackOutcomeStatus.Failed)
            }
        }

        if (anyCoverWritten) {
            runCatching {
                val imageLoader = SingletonImageLoader.get(context)
                imageLoader.memoryCache?.clear()
                imageLoader.diskCache?.clear()
            }.onFailure {
                Log.w(TAG, "Unable to clear Coil cache after batch cover embed", it)
            }
        }

        if (updatedPaths.isNotEmpty()) {
            scanUpdatedFiles(updatedPaths.toTypedArray())
            repository.updatePlaylistsContainingIds(updatedSongIds)
            mediaEventBus.postEvent(MediaEvent.MediaContentChanged)
        }

        val skippedCount = resultTracks.count {
            it.status == TrackOutcomeStatus.SkippedExisting || it.status == TrackOutcomeStatus.SkippedNoMatch
        }

        BatchEmbedSummary(
            lyricsEmbeddedCount = lyricsEmbedded,
            coversEmbeddedCount = coversEmbedded,
            skippedCount = skippedCount,
            failedCount = failedCount
        ) to resultTracks
    }

    private suspend fun fetchSyncedLrc(song: Song): String? {
        return runCatching {
            val remote = lyricsDownloadService.remoteLyrics(song)
            remote.synced?.lyrics?.takeIf { it.isNotBlank() }
        }.onFailure {
            if (it is CancellationException) throw it
            Log.w(TAG, "Failed fetching synced LRC for ${song.title}", it)
        }.getOrNull()
    }

    private suspend fun resolveCoverArtBytes(
        song: Song,
        albumCoverCache: MutableMap<Pair<Long, String>, ByteArray?>
    ): ByteArray? {
        // 1. Local folder cover art fallback (cover.jpg, folder.jpg, album.jpg...)
        val localCover = runCatching {
            AudioCoverUtils.fallback(storageAccessManager, song.data, useFolderImage = true)
                ?.use { it.readBytes() }
                ?.takeIf(::isValidImageBytes)
        }.getOrNull()
        if (localCover != null) {
            return localCover
        }

        if (!NetworkFeature.isOnline()) {
            return null
        }

        val cacheKey = if (song.albumId > 0L) song.albumId to song.albumName else null
        if (cacheKey != null && albumCoverCache.containsKey(cacheKey)) {
            return albumCoverCache[cacheKey]
        }

        val albumArtist = song.albumArtistName().takeUnless { it.isArtistNameUnknown() }
            ?: song.artistName.takeUnless { it.isArtistNameUnknown() }

        var imageUrl: String? = null
        if (albumArtist != null && song.albumName.isNotBlank()) {
            imageUrl = runCatching {
                repository.deezerAlbum(albumArtist, song.albumName)
                    ?.getBestImage(song.albumName, ImageSize.LARGE)
            }.onFailure {
                if (it is CancellationException) throw it
            }.getOrNull()
        }

        if (imageUrl == null && !song.displayArtistName().isArtistNameUnknown()) {
            imageUrl = runCatching {
                repository.deezerTrack(song.displayArtistName(), song.title)
                    ?.getBestImage(ImageSize.LARGE)
            }.onFailure {
                if (it is CancellationException) throw it
            }.getOrNull()
        }

        val downloaded = if (!imageUrl.isNullOrBlank()) {
            runCatching {
                httpClientProvider().get(imageUrl).readRawBytes()
                    .takeIf(::isValidImageBytes)
            }.onFailure {
                if (it is CancellationException) throw it
                Log.w(TAG, "Failed downloading cover art from $imageUrl", it)
            }.getOrNull()
        } else {
            null
        }

        if (cacheKey != null) {
            albumCoverCache[cacheKey] = downloaded
        }
        return downloaded
    }

    private fun writeSingleTrack(update: PreparedTagUpdate): SingleWriteOutcome {
        val song = update.song
        return try {
            val descriptor = openDescriptor(song, "rw") ?: return SingleWriteOutcome()
            descriptor.use { fd ->
                var lyricsWritten = false
                var coverWritten = false

                val lyricsText = update.lyricsToWrite
                if (!lyricsText.isNullOrBlank()) {
                    val existingMap = TagLib.getMetadata(fd.dup().detachFd(), false)
                        ?.propertyMap ?: hashMapOf()
                    existingMap[MetadataReader.LYRICS] = arrayOf(lyricsText.trim())
                    val filteredMap = existingMap
                        .filterKeys { !REPLAYGAIN_TAG_REGEX.containsMatchIn(it) }
                        .filterValues { it.isNotEmpty() }
                        .mapValuesTo(hashMapOf()) { it.value }
                    lyricsWritten = TagLib.savePropertyMap(fd.dup().detachFd(), filteredMap)
                }

                val coverBytes = update.coverBytesToWrite
                if (coverBytes != null && coverBytes.isNotEmpty()) {
                    val picture = Picture(
                        data = coverBytes,
                        description = "Embedded Front Cover - MSi Music",
                        pictureType = "Front Cover",
                        mimeType = detectMimeType(coverBytes)
                    )
                    coverWritten = TagLib.savePictures(fd.dup().detachFd(), arrayOf(picture))
                }

                SingleWriteOutcome(
                    lyricsWritten = lyricsWritten,
                    coverWritten = coverWritten
                )
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Error writing batch tags for ${song.data}", t)
            SingleWriteOutcome()
        }
    }

    private fun openDescriptor(song: Song, mode: String): ParcelFileDescriptor? {
        return runCatching {
            contentResolver.openFileDescriptor(song.uri, mode)
        }.getOrNull() ?: storageAccessManager.openFileDescriptor(
            path = song.data,
            purpose = StoragePurpose.TAGS,
            mode = mode
        )
    }

    private fun isValidImageBytes(bytes: ByteArray?): Boolean {
        if (bytes == null || bytes.isEmpty()) return false
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        return bounds.outWidth > 0 && bounds.outHeight > 0
    }

    private fun detectMimeType(bytes: ByteArray): String {
        val isPng = bytes.size >= 4 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte()
        return if (isPng) "image/png" else "image/jpeg"
    }

    private suspend fun scanUpdatedFiles(paths: Array<String>) {
        if (paths.isEmpty()) return
        suspendCancellableCoroutine { continuation ->
            var completed = 0
            val total = paths.size
            MediaScannerConnection.scanFile(context, paths, null) { _, _ ->
                completed++
                if (completed >= total && continuation.isActive) {
                    continuation.resume(Unit)
                }
            }
        }
    }

    private data class SingleWriteOutcome(
        val lyricsWritten: Boolean = false,
        val coverWritten: Boolean = false
    )

    companion object {
        private const val TAG = "BatchTagEmbedder"
        private val REPLAYGAIN_TAG_REGEX = Regex("(?i)REPLAYGAIN_(TRACK|ALBUM)_[A-Z0-7_]+")
    }
}
