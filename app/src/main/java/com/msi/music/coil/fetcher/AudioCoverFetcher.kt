package com.msi.music.coil.fetcher

import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.Log
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import com.kyant.taglib.TagLib
import com.msi.music.coil.DEFAULT_ALBUM_IMAGE
import com.msi.music.coil.DEFAULT_SONG_IMAGE
import com.msi.music.coil.model.AudioCover
import com.msi.music.coil.util.AudioCoverUtils
import com.msi.music.core.storage.StorageAccessManager
import com.msi.music.data.model.network.NetworkFeature
import com.msi.music.data.repository.Repository
import com.msi.music.extensions.media.asAlbumCoverUri
import com.msi.music.extensions.media.isArtistNameUnknown
import com.msi.music.ui.component.views.getPlaceholderDrawable
import com.msi.music.util.ImageSize
import com.msi.music.util.PREFERRED_IMAGE_SIZE
import com.msi.music.util.Preferences.requireString
import kotlinx.coroutines.CancellationException
import java.io.InputStream
import okio.buffer
import okio.source

class AudioCoverFetcher(
    private val loader: ImageLoader,
    private val options: Options,
    private val repository: Repository,
    private val storageAccessManager: StorageAccessManager,
    private val cover: AudioCover,
    private val imageSize: String
) : Fetcher {

    private val contentResolver get() = options.context.contentResolver

    override suspend fun fetch(): FetchResult? {
        val stream = try {
            if (cover.isIgnoreMediaStore || cover.albumId <= 0) {
                AudioCoverUtils.fallback(storageAccessManager, cover.path, cover.isUseFolderArt)
                    ?: contentResolver.openFileDescriptor(cover.uri, "r")?.use { fd ->
                        TagLib.getFrontCover(fd.dup().detachFd())?.data?.inputStream()
                    }
            } else {
                openMediaStoreCover()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("AudioCoverFetcher", "Unable to decode cover image for ${cover.path}", e)
            null
        }

        if (stream == null &&
            !cover.artistName.isArtistNameUnknown() &&
            NetworkFeature.Images.Albums.isEnabled) {
            val imageUrl = if (cover.isAlbum) {
                repository.deezerAlbum(cover.artistName, cover.albumName)?.getBestImage(cover.albumName, imageSize)
                    ?: repository.deezerTrack(cover.artistName, cover.title)?.getBestImage(imageSize)
            } else {
                repository.deezerTrack(cover.artistName, cover.title)?.getBestImage(imageSize)
            }
            if (imageUrl != null) {
                val data = loader.components.map(imageUrl, options)
                val output = loader.components.newFetcher(data, options, loader)
                val (fetcher) = checkNotNull(output) { "no supported fetcher for $imageUrl" }
                fetcher.fetch()?.let { return it }
            }
        }

        if (stream == null) return placeholderResult()
        return SourceFetchResult(
            source = ImageSource(
                source = stream.source().buffer(),
                fileSystem = options.fileSystem,
                metadata = null
            ),
            mimeType = null,
            dataSource = DataSource.DISK
        )
    }

    private fun openMediaStoreCover(): InputStream? {
        val input = contentResolver.openInputStream(cover.albumId.asAlbumCoverUri()) ?: return null
        val buffered = input.buffered()
        buffered.mark(8)
        val firstByte = buffered.read()
        if (firstByte == -1) {
            buffered.close()
            return null
        }
        buffered.reset()
        return buffered
    }

    private fun placeholderResult(): FetchResult {
        val size = PLACEHOLDER_SIZE
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val foregroundRes = if (cover.isAlbum) DEFAULT_ALBUM_IMAGE else DEFAULT_SONG_IMAGE
        options.context.getPlaceholderDrawable(foregroundRes).apply {
            setBounds(0, 0, size, size)
            draw(Canvas(bitmap))
        }
        return ImageFetchResult(
            image = bitmap.asImage(),
            isSampled = false,
            dataSource = DataSource.MEMORY
        )
    }

    class Factory(
        private val preferences: SharedPreferences,
        private val repository: Repository,
        private val storageAccessManager: StorageAccessManager
    ) : Fetcher.Factory<AudioCover> {
        override fun create(
            data: AudioCover,
            options: Options,
            imageLoader: ImageLoader
        ): Fetcher {
            return AudioCoverFetcher(
                loader = imageLoader,
                options = options,
                repository = repository,
                storageAccessManager = storageAccessManager,
                cover = data,
                imageSize = preferences.requireString(PREFERRED_IMAGE_SIZE, ImageSize.MEDIUM)
            )
        }
    }

    companion object {
        private const val PLACEHOLDER_SIZE = 128
    }
}