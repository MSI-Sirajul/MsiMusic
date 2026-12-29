package com.msi.music.util.m3u

import android.content.Context
import android.provider.MediaStore
import com.msi.music.R
import com.msi.music.data.local.MediaStoreWriter
import com.msi.music.data.local.room.PlaylistWithSongs
import com.msi.music.data.local.room.SongEntity
import com.msi.music.data.mapper.toSongs
import com.msi.music.data.model.Song
import com.msi.music.extensions.files.belongsTo
import com.msi.music.extensions.hasQ
import com.msi.music.extensions.showToast
import com.msi.music.extensions.utilities.sanitize
import com.msi.music.util.FileUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import java.io.BufferedWriter
import java.io.File
import java.io.IOException

object M3UWriter : KoinComponent {

    suspend fun export(context: Context, playlist: PlaylistWithSongs) {
        val success = withContext(Dispatchers.IO) {
            runCatching { write(context, playlist) }
        }
        val message = if (success.getOrDefault(false)) {
            context.getString(R.string.saved_playlist_x, playlist.playlistEntity.playlistName)
        } else {
            context.getString(R.string.failed_to_save_playlist)
        }
        context.showToast(message)
    }

    suspend fun export(context: Context, playlists: List<PlaylistWithSongs>) {
        var exported = 0
        var failed = 0

        withContext(Dispatchers.IO) {
            for (playlist in playlists) {
                val saved = runCatching { write(context, playlist) }
                if (saved.getOrDefault(false)) exported++ else failed++
            }
        }

        val message = if (failed == 0) {
            context.getString(R.string.saved_x_playlists, exported)
        } else {
            context.getString(R.string.saved_x_playlists_failed_to_save_x, exported, failed)
        }
        context.showToast(message)
    }

    @Suppress("DEPRECATION")
    @Throws(IOException::class)
    fun write(context: Context?, playlist: PlaylistWithSongs): Boolean {
        if (context != null) {
            val exportedPlaylistName =
                String.format("%s.%s", playlist.playlistEntity.playlistName, M3UConstants.EXTENSION)
            val playlistsUri = when {
                hasQ() -> MediaStore.Audio.Playlists.getContentUri(MediaStore.VOLUME_EXTERNAL)
                else -> MediaStore.Audio.Playlists.EXTERNAL_CONTENT_URI
            }
            val scopedStorageResult = get<MediaStoreWriter>().toMediaStore(
                playlistsUri,
                MediaStoreWriter.Request.forPlaylist(exportedPlaylistName)
            ) { stream ->
                stream.bufferedWriter().use {
                    writeImpl(it, playlist.songs)
                }
            }
            if (scopedStorageResult.resultCode == MediaStoreWriter.Result.Code.NO_SCOPED_STORAGE) {
                val directory = FileUtil.playlistsDirectory()
                if (directory != null) {
                    return writeToDirectory(directory, playlist).isFile
                }
                return false
            }
            return scopedStorageResult.resultCode == MediaStoreWriter.Result.Code.SUCCESS
        }
        return false
    }

    @Throws(IOException::class)
    fun writeToDirectory(dir: File, playlist: PlaylistWithSongs): File {
        val fileName = playlist.playlistEntity.playlistName.sanitize()
            .ifBlank { "playlist-${System.currentTimeMillis()}" }
        val exportFile = File(dir, "$fileName.${M3UConstants.EXTENSION}")
        if (exportFile.belongsTo(dir) && exportFile.createNewFile()) {
            exportFile.bufferedWriter().use {
                if (!writeImpl(it, playlist.songs)) {
                    exportFile.delete()
                }
            }
        }
        return exportFile
    }

    @Throws(IOException::class)
    private fun writeImpl(bw: BufferedWriter, songs: List<SongEntity>): Boolean {
        val songs: List<Song> = songs.sortedBy {
            it.songPrimaryKey
        }.toSongs()
        if (songs.isNotEmpty()) {
            bw.write(M3UConstants.HEADER)
            for (song in songs) {
                bw.newLine()
                bw.write("${M3UConstants.ENTRY}${song.duration}${M3UConstants.DURATION_SEPARATOR}${song.artistName} - ${song.title}")
                bw.newLine()
                bw.write(song.data)
            }
            return true
        }
        return false
    }
}