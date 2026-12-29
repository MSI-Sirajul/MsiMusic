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

package com.msi.music.data.local.backup

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.MediaStore.Audio.AudioColumns
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import androidx.collection.LruCache
import androidx.core.content.edit
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.os.LocaleListCompat
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences as DataStorePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.documentfile.provider.DocumentFile
import androidx.preference.PreferenceManager
import com.msi.music.coil.CustomArtistImageManager
import com.msi.music.core.appwidgets.config.WidgetConfigStore
import com.msi.music.core.model.lyrics.LyricsViewSettings
import com.msi.music.data.local.room.InclExclDao
import com.msi.music.data.local.room.InclExclEntity
import com.msi.music.data.local.room.LyricsDao
import com.msi.music.data.local.room.LyricsEntity
import com.msi.music.data.local.room.PlayCountDao
import com.msi.music.data.local.room.PlaylistEntity
import com.msi.music.data.mapper.toPlayCount
import com.msi.music.data.mapper.toSongEntity
import com.msi.music.data.model.Song
import com.msi.music.data.repository.RealSongRepository
import com.msi.music.data.repository.Repository
import com.msi.music.extensions.files.belongsTo
import com.msi.music.extensions.files.getFileProviderUri
import com.msi.music.extensions.files.getFormattedFileName
import com.msi.music.extensions.utilities.sanitize
import com.msi.music.playback.PersistentStorage
import com.msi.music.playback.equalizer.EqualizerManager
import com.msi.music.playback.equalizer.eqDataStore
import com.msi.music.ui.screen.sleeptimer.sleepTimerDataStore
import com.msi.music.util.AUTO_LANGUAGE
import com.msi.music.util.FileTypeVerifier
import com.msi.music.util.FileUtil
import com.msi.music.util.LANGUAGE_NAME
import com.msi.music.util.Preferences
import com.msi.music.util.m3u.M3UWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.koin.core.component.get
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class BackupManager(
    private val context: Context,
    private val repository: Repository,
    private val playCountDao: PlayCountDao,
    private val lyricsDao: LyricsDao,
    private val inclExclDao: InclExclDao,
    private val customArtistImageManager: CustomArtistImageManager
) : BackupComponent() {

    companion object {
        private const val TAG = "BackupManager"
        private const val APPEND_EXTENSION = ".$BACKUP_EXTENSION"

        // Storage access grants are device-local; older backups do not contain these keys.
        private const val STORAGE_GRANT_PREFIX = "saf_trees_"

        private const val DATASTORE_EQUALIZER = "equalizer"
        private const val DATASTORE_SLEEP_TIMER = "sleep_timer"

        private val EXCLUDED_SHARED_PREFS_PREFIXES = listOf(
            "androidx.",
            "com.google.",
            "com.android.",
            "WebView",
            "org.chromium.",
            "caoc",
            "firebase",
            "Crashlytics"
        )

        private val HARDWARE_SUPPORTED_EQ_KEYS = setOf(
            EqualizerManager.Keys.EQ_SUPPORTED.name,
            EqualizerManager.Keys.VIRTUALIZER_SUPPORTED.name,
            EqualizerManager.Keys.BASS_BOOST_SUPPORTED.name,
            EqualizerManager.Keys.LOUDNESS_SUPPORTED.name
        )
    }

    private val backupFiles = object : LruCache<Uri, File>(10) {
        override fun entryRemoved(evicted: Boolean, key: Uri, oldValue: File, newValue: File?) {
            super.entryRemoved(evicted, key, oldValue, newValue)
            oldValue.takeIf { it.exists() }?.delete()
        }
    }

    private val json = Json {
        ignoreUnknownKeys = true
    }

    suspend fun createBackup(
        backupDirectory: Uri,
        enteredName: String,
        contents: List<BackupContent>
    ) = withContext(IO) {
        if (backupDirectory == Uri.EMPTY || contents.isEmpty())
            return@withContext false

        val directory = DocumentFile.fromTreeUri(context, backupDirectory)
            ?: return@withContext false

        val fileName = enteredName.trim { it.isWhitespace() || it == '.' }
            .sanitize().ifEmpty { getFormattedFileName("Backup", BACKUP_EXTENSION) }
            .let { if (it.endsWith(APPEND_EXTENSION)) it else "$it$APPEND_EXTENSION" }

        val file = try {
            directory.createFile(BACKUP_MIME_TYPE, fileName)
        } catch (e: Exception) {
            Log.e(TAG, "Error creating backup file", e)
            null
        } ?: return@withContext false

        val tempDir = File(context.cacheDir, "/backup_${System.currentTimeMillis()}/")
        if (tempDir.mkdirs()) {
            try {
                val backedUpContents = mutableListOf<BackupContent>()
                val zipItems = mutableListOf<ZipItem>()

                // Preferences, DataStores, library folder filters, and custom lyrics fonts
                if (contents.contains(BackupContent.Settings)) {
                    zipItems.addAll(createSettingsFontsContent())
                    zipItems.add(
                        createSettingsContent(
                            preferences = discoverSettingsPreferences(),
                            settingsName = MAIN_SETTINGS_NAME
                        )
                    )
                    zipItems.addNotNull(createDataStoreContent())
                    zipItems.add(createLibraryFoldersContent())
                    backedUpContents.add(BackupContent.Settings)
                }

                // Lyrics
                if (contents.contains(BackupContent.Lyrics)) {
                    if (zipItems.addNotNull(createLyricsContent())) {
                        backedUpContents.add(BackupContent.Lyrics)
                    }
                }

                // Custom Artist Images
                if (contents.contains(BackupContent.ArtistImages)) {
                    if (zipItems.addAll(createCustomArtistImagesContent())) {
                        backedUpContents.add(BackupContent.ArtistImages)
                    }
                }

                // Playlists
                if (contents.contains(BackupContent.Playlists)) {
                    if (zipItems.addAll(createPlaylistsContent(tempDir))) {
                        backedUpContents.add(BackupContent.Playlists)
                    }
                }

                // Play info
                if (contents.contains(BackupContent.PlayInfo)) {
                    if (zipItems.addNotNull(createPlayInfoContent())) {
                        backedUpContents.add(BackupContent.PlayInfo)
                    }
                }

                // Metadata (only the contents actually written to the backup)
                val metadata = createMetadata(backedUpContents.sortedBy { it.ordinal })
                    ?: throw IllegalStateException("Cannot create necessary metadata")
                zipItems.add(0, metadata)

                // Create backup zip file
                if (zipItems.isNotEmpty()) {
                    return@withContext context.contentResolver.openOutputStream(file.uri)
                        ?.use { createZipFile(zipItems, it) } ?: false
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error creating backup", e)
            } finally {
                tempDir.deleteRecursively()
            }
        }
        return@withContext false
    }

    suspend fun restoreBackup(source: Uri, contents: List<BackupContent>) = withContext(IO) {
        context.contentResolver.openBackupZipFile(
            backupUri = source,
            onZipFile = { zipFile ->
                val metadataEntry = zipFile.getEntry(METADATA_NAME)
                if (metadataEntry == null) {
                    restoreLegacyBackup(contents, zipFile, FIRST_BACKUP_VERSION, LEGACY_DB_VERSION)
                } else {
                    val metadata = zipFile.getInputStream(metadataEntry).use { metadataInput ->
                        json.decodeFromString<BackupMetadata>(
                            metadataInput.reader().use { reader -> reader.readText() }
                        )
                    }
                    when {
                        metadata.backupVersion in SECOND_BACKUP_VERSION..CURRENT_BACKUP_VERSION -> {
                            restoreBackupWithMetadata(metadata, contents, zipFile)
                        }
                        metadata.backupVersion == FIRST_BACKUP_VERSION -> {
                            restoreLegacyBackup(contents, zipFile, metadata.backupVersion, metadata.databaseVersion)
                        }
                        else -> throw IllegalStateException("Unsupported backup version: ${metadata.backupVersion}")
                    }
                }
            },
            onError = {
                Log.e(TAG, "Error restoring backup", it)
                false
            }
        )
    }

    suspend fun getBackupsInDirectory(directoryUri: Uri): List<BackupFile> = withContext(IO) {
        val documentId = DocumentsContract.getTreeDocumentId(directoryUri)
        val childUri = DocumentsContract.buildChildDocumentsUriUsingTree(directoryUri, documentId)
        context.contentResolver.query(
            childUri,
            arrayOf(
                Document.COLUMN_DOCUMENT_ID,
                Document.COLUMN_DISPLAY_NAME,
                Document.COLUMN_LAST_MODIFIED,
                Document.COLUMN_SIZE
            ),
            "${Document.COLUMN_MIME_TYPE} != ?",
            arrayOf(Document.MIME_TYPE_DIR),
            null
        )?.use { cursor ->
            buildList {
                if (cursor.moveToFirst()) do {
                    val name = cursor.getString(cursor.getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME))
                    val extension = name.substringAfterLast('.', "").lowercase()
                    if (extension == BACKUP_EXTENSION) {
                        val docId = cursor.getString(cursor.getColumnIndexOrThrow(Document.COLUMN_DOCUMENT_ID))
                        val lastModified = cursor.getLong(cursor.getColumnIndexOrThrow(Document.COLUMN_LAST_MODIFIED))
                        val size = cursor.getLong(cursor.getColumnIndexOrThrow(Document.COLUMN_SIZE))
                        val uri = DocumentsContract.buildDocumentUriUsingTree(directoryUri, docId)
                        add(
                            BackupFile(
                                name = name.substringBeforeLast('.'),
                                uri = uri,
                                size = size,
                                lastModified = lastModified
                            )
                        )
                    }
                } while (cursor.moveToNext())

                sortByDescending { it.lastModified }
            }
        } ?: emptyList()
    }

    suspend fun getBackupFileInfo(backupUri: Uri): BackupFileWithMetadata? {
        return context.contentResolver.openBackupZipFile(
            backupUri = backupUri,
            onZipFile = { zipFile ->
                val metadataEntry = zipFile.getEntry(METADATA_NAME)
                if (metadataEntry == null) {
                    BackupFileWithMetadata(backupUri, BackupMetadata(FIRST_BACKUP_VERSION, LEGACY_DB_VERSION))
                } else {
                    val metadata = zipFile.getInputStream(metadataEntry).use { metadataInput ->
                        json.decodeFromString<BackupMetadata>(
                            metadataInput.reader().use { reader -> reader.readText() }
                        )
                    }
                    BackupFileWithMetadata(backupUri, metadata)
                }
            },
            onError = {
                Log.e(TAG, "Error getting backup file info", it)
                null
            }
        )
    }

    suspend fun createShareUriForBackup(backupUri: Uri): Uri? = withContext(IO) {
        try {
            val documentFile = DocumentFile.fromSingleUri(context, backupUri)
                ?: return@withContext null

            val fileName = documentFile.name?.sanitize() ?: "backup.$BACKUP_EXTENSION"
            val shareDir = File(context.externalCacheDir, "backups")
            if (!shareDir.exists()) shareDir.mkdirs()

            val destFile = File(shareDir, fileName)
            if (destFile.belongsTo(shareDir)) {
                context.contentResolver.openInputStream(backupUri)?.use { input ->
                    destFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                destFile.getFileProviderUri(context)
            } else null
        } catch (e: Exception) {
            Log.e(TAG, "Error creating share Uri for backup", e)
            null
        }
    }

    suspend fun deleteBackup(backupUri: Uri): Boolean = withContext(IO) {
        try {
            DocumentsContract.deleteDocument(context.contentResolver, backupUri)
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting backup", e)
            false
        }
    }

    private suspend fun createZipFile(
        items: List<ZipItem>,
        output: OutputStream
    ) = withContext(IO) {
        try {
            ZipOutputStream(output.buffered()).use { out ->
                for ((zipPath, filePath, fileContent) in items) {
                    if (filePath != null) {
                        val itemFile = File(filePath)
                        if (itemFile.isFile) {
                            val entry = ZipEntry(zipPath)
                            out.putNextEntry(entry)
                            itemFile.inputStream().buffered().use { origin ->
                                origin.copyTo(out)
                            }
                            out.closeEntry()
                        }
                    } else if (!fileContent.isNullOrEmpty()) {
                        val entry = ZipEntry(zipPath)
                        out.putNextEntry(entry)
                        out.write(fileContent.toByteArray(Charsets.UTF_8))
                        out.closeEntry()
                    }
                }
            }
            return@withContext true
        } catch (e: Exception) {
            Log.e(TAG, "Error creating backup", e)
            return@withContext false
        }
    }

    private fun createMetadata(contents: List<BackupContent>): ZipItem? {
        val packageInfo = getPackageInfo()
        if (packageInfo != null) {
            val metadata = BackupMetadata(
                backupVersion = CURRENT_BACKUP_VERSION,
                databaseVersion = CURRENT_DB_VERSION,
                appName = packageInfo.packageName,
                appVersionName = packageInfo.versionName,
                appVersionCode = PackageInfoCompat.getLongVersionCode(packageInfo),
                contents = contents
            )
            return ZipItem(
                zipPath = METADATA_NAME,
                fileContent = json.encodeToString(metadata)
            )
        }
        return null
    }

    private fun discoverSettingsPreferences(): Set<String> {
        val preferenceNames = linkedSetOf(
            "${context.packageName}_preferences",
            PersistentStorage.PREFERENCE_NAME,
            WidgetConfigStore.PREFERENCES_NAME
        )
        val sharedPrefsDir = resolveSharedPrefsDir()
        sharedPrefsDir?.listFiles { file ->
            file.isFile && file.extension.equals("xml", ignoreCase = true)
        }?.forEach { file ->
            val name = file.nameWithoutExtension
            if (!isExcludedSharedPrefsFile(name)) {
                preferenceNames.add(name)
            }
        }
        return preferenceNames
    }

    private fun resolveSharedPrefsDir(): File? {
        val appDataDir = File(context.applicationInfo.dataDir)
        val primary = File(appDataDir, "shared_prefs")
        if (primary.isDirectory) return primary
        return context.filesDir.parentFile?.let { File(it, "shared_prefs") }?.takeIf { it.isDirectory }
    }

    private fun isExcludedSharedPrefsFile(name: String): Boolean {
        if (name.isBlank()) return true
        if (name == CustomArtistImageManager.PREFERENCE_NAME ||
            name == CustomArtistImageManager.SIGNATURES_PREFERENCE_NAME
        ) {
            return true
        }
        return EXCLUDED_SHARED_PREFS_PREFIXES.any { prefix -> name.startsWith(prefix) }
    }

    private fun createSettingsContent(preferences: Set<String>, settingsName: String): ZipItem {
        val prefs = mutableMapOf<String, List<PreferenceContent>>()
        for (preferenceName in preferences) {
            val sharedPrefs = context.getSharedPreferences(preferenceName, Context.MODE_PRIVATE)
            val contents = sharedPrefs.all.mapNotNull { (key, rawValue) ->
                if (key.isEmpty() || key.startsWith(STORAGE_GRANT_PREFIX)) {
                    return@mapNotNull null
                }
                when (rawValue) {
                    is String -> PreferenceContent(
                        key = key,
                        value = rawValue,
                        type = PreferenceContent.Type.String
                    )
                    is Int -> PreferenceContent(
                        key = key,
                        value = rawValue.toString(),
                        type = PreferenceContent.Type.Integer
                    )
                    is Long -> PreferenceContent(
                        key = key,
                        value = rawValue.toString(),
                        type = PreferenceContent.Type.Long
                    )
                    is Float -> PreferenceContent(
                        key = key,
                        value = rawValue.toString(),
                        type = PreferenceContent.Type.Float
                    )
                    is Double -> PreferenceContent(
                        key = key,
                        value = rawValue.toString(),
                        type = PreferenceContent.Type.Double
                    )
                    is Boolean -> PreferenceContent(
                        key = key,
                        value = rawValue.toString(),
                        type = PreferenceContent.Type.Boolean
                    )
                    is Set<*> -> PreferenceContent(
                        key = key,
                        value = "",
                        type = PreferenceContent.Type.Set,
                        setItems = rawValue.filterIsInstance<String>()
                    )
                    else -> null
                }
            }
            if (contents.isNotEmpty()) {
                prefs[preferenceName] = contents
            }
        }
        val backup = PreferenceBackup(prefs)
        val backupJson = json.encodeToString(backup)
        return ZipItem(
            zipPath = SETTINGS_PATH.child(settingsName),
            fileContent = backupJson,
        )
    }

    private suspend fun createDataStoreContent(): ZipItem? {
        val prefs = mutableMapOf<String, List<PreferenceContent>>()

        val eqContents = serializeDataStorePreferences(
            preferences = context.eqDataStore.data.first(),
            skipKeys = HARDWARE_SUPPORTED_EQ_KEYS
        )
        if (eqContents.isNotEmpty()) {
            prefs[DATASTORE_EQUALIZER] = eqContents
        }

        val sleepTimerContents = serializeDataStorePreferences(
            preferences = context.sleepTimerDataStore.data.first()
        )
        if (sleepTimerContents.isNotEmpty()) {
            prefs[DATASTORE_SLEEP_TIMER] = sleepTimerContents
        }

        if (prefs.isEmpty()) return null
        return ZipItem(
            zipPath = SETTINGS_PATH.child(DATASTORE_SETTINGS_NAME),
            fileContent = json.encodeToString(PreferenceBackup(prefs))
        )
    }

    private fun serializeDataStorePreferences(
        preferences: DataStorePreferences,
        skipKeys: Set<String> = emptySet()
    ): List<PreferenceContent> {
        return preferences.asMap().mapNotNull { (key, value) ->
            val keyName = key.name
            if (keyName.isEmpty() || keyName in skipKeys) {
                return@mapNotNull null
            }
            when (value) {
                is String -> PreferenceContent(
                    key = keyName,
                    value = value,
                    type = PreferenceContent.Type.String
                )
                is Int -> PreferenceContent(
                    key = keyName,
                    value = value.toString(),
                    type = PreferenceContent.Type.Integer
                )
                is Long -> PreferenceContent(
                    key = keyName,
                    value = value.toString(),
                    type = PreferenceContent.Type.Long
                )
                is Float -> PreferenceContent(
                    key = keyName,
                    value = value.toString(),
                    type = PreferenceContent.Type.Float
                )
                is Double -> PreferenceContent(
                    key = keyName,
                    value = value.toString(),
                    type = PreferenceContent.Type.Double
                )
                is Boolean -> PreferenceContent(
                    key = keyName,
                    value = value.toString(),
                    type = PreferenceContent.Type.Boolean
                )
                is Set<*> -> PreferenceContent(
                    key = keyName,
                    value = "",
                    type = PreferenceContent.Type.Set,
                    setItems = value.filterIsInstance<String>()
                )
                else -> null
            }
        }
    }

    private suspend fun createLibraryFoldersContent(): ZipItem {
        val whitelist = inclExclDao.getPaths(InclExclDao.WHITELIST)
        val blacklist = inclExclDao.getPaths(InclExclDao.BLACKLIST)
        val folderBackup = LibraryFolderBackup(
            folders = (whitelist + blacklist).map { entity ->
                LibraryFolderContent(path = entity.path, type = entity.type)
            }
        )
        return ZipItem(
            zipPath = SETTINGS_PATH.child(LIBRARY_FOLDERS_SETTINGS_NAME),
            fileContent = json.encodeToString(folderBackup)
        )
    }

    private fun createSettingsFontsContent(): List<ZipItem> {
        val fontFilesByName = linkedMapOf<String, File>()
        val fontsDir = FileUtil.fontsDirectory()
        fontsDir?.listFiles { file ->
            file.isFile && isValidFontPath(file.absolutePath)
        }?.forEach { file ->
            fontFilesByName[file.name] = file
        }

        val selectedFontPath = PreferenceManager.getDefaultSharedPreferences(context)
            .getString(LyricsViewSettings.Key.SELECTED_CUSTOM_FONT, null)
        if (!selectedFontPath.isNullOrBlank() && isValidFontPath(selectedFontPath)) {
            val selectedFile = File(selectedFontPath)
            fontFilesByName.putIfAbsent(selectedFile.name, selectedFile)
        }

        return fontFilesByName.values.map { fontFile ->
            ZipItem(
                zipPath = SETTINGS_FONTS_PATH.child(fontFile.name),
                filePath = fontFile.absolutePath
            )
        }
    }

    private suspend fun createLyricsContent(): ZipItem? {
        val allLyrics = lyricsDao.getAllLyrics()
        if (allLyrics.isNotEmpty()) {
            return ZipItem(
                zipPath = LYRICS_PATH.child("lyrics.json"),
                fileContent = json.encodeToString(allLyrics)
            )
        }
        return null
    }

    private fun createCustomArtistImagesContent(): List<ZipItem> {
        val zipItems = mutableListOf<ZipItem>()
        val customImageFiles = customArtistImageManager.getImageFiles()
        if (customImageFiles.isNotEmpty()) {
            zipItems.add(
                createSettingsContent(
                    preferences = setOf(
                        CustomArtistImageManager.PREFERENCE_NAME,
                        CustomArtistImageManager.SIGNATURES_PREFERENCE_NAME
                    ),
                    settingsName = ARTIST_IMAGES_SETTINGS_NAME
                )
            )
            zipItems.addAll(
                customImageFiles.map {
                    ZipItem(
                        zipPath = CUSTOM_ARTISTS_PATH.child(it.name),
                        filePath = it.absolutePath
                    )
                }
            )
        }
        return zipItems
    }

    private suspend fun createPlaylistsContent(tempDir: File): List<ZipItem> {
        val zipItems = mutableListOf<ZipItem>()
        // Cache Playlist files in App storage
        val playlistFolder = File(tempDir, PLAYLISTS_PATH)
        if (playlistFolder.mkdirs()) {
            for (playlist in repository.playlistsWithSongs()) {
                runCatching {
                    M3UWriter.writeToDirectory(playlistFolder, playlist)
                }.onSuccess { playlistFile ->
                    if (playlistFile.exists()) {
                        zipItems.add(
                            ZipItem(
                                zipPath = PLAYLISTS_PATH.child(playlistFile.name),
                                filePath = playlistFile.absolutePath
                            )
                        )
                    }
                }
            }
        }
        return zipItems
    }

    private suspend fun createPlayInfoContent(): ZipItem? {
        val songs = repository.playCountSongs()
        val playInfos = repository.findSongsInPlayCount(songs)
        if (playInfos.isNotEmpty()) {
            val playInfoBackup = PlayInfoBackup(
                playInfos.map {
                    PlayInfoContent(
                        id = it.id,
                        path = it.data,
                        plays = it.playCount,
                        skips = it.skipCount,
                        lastPlayed = it.timePlayed
                    )
                }
            )
            return ZipItem(
                zipPath = PLAY_INFO_PATH.child(DEFAULT_PLAY_INFO_NAME),
                fileContent = json.encodeToString(playInfoBackup)
            )
        }
        return null
    }

    private suspend fun restoreBackupWithMetadata(
        metadata: BackupMetadata,
        contents: List<BackupContent>,
        zipFile: ZipFile
    ): Boolean {
        return try {
            var errors = 0
            val entries = zipFile.entries().toList()

            // Restore custom font files before SharedPreferences so SELECTED_CUSTOM_FONT resolves on disk.
            if (contents.contains(BackupContent.Settings)) {
                for (entry in entries) {
                    if (entry.isSettingsFontEntry()) {
                        if (!restoreSettingsFont(zipFile, entry)) errors++
                    }
                }
            }

            for (entry in entries) {
                when {
                    entry.isSettingsFontEntry() -> Unit

                    entry.isSettingsEntry(MAIN_SETTINGS_NAME) -> {
                        if (contents.contains(BackupContent.Settings)) {
                            if (!restoreSettings(zipFile, entry, metadata, getPackageInfo())) errors++
                        } else Log.d(TAG, "Skipping settings entry")
                    }

                    entry.isSettingsEntry(DATASTORE_SETTINGS_NAME) -> {
                        if (contents.contains(BackupContent.Settings)) {
                            if (!restoreDataStoreSettings(zipFile, entry)) errors++
                        } else Log.d(TAG, "Skipping datastore settings entry")
                    }

                    entry.isSettingsEntry(LIBRARY_FOLDERS_SETTINGS_NAME) -> {
                        if (contents.contains(BackupContent.Settings)) {
                            if (!restoreLibraryFolders(zipFile, entry)) errors++
                        } else Log.d(TAG, "Skipping library folders entry")
                    }

                    entry.isSettingsEntry(ARTIST_IMAGES_SETTINGS_NAME) -> {
                        if (contents.contains(BackupContent.ArtistImages)) {
                            if (!restoreSettings(zipFile, entry, metadata)) errors++
                        } else Log.d(TAG, "Skipping artist images entry")
                    }

                    entry.isPlayInfoEntry(DEFAULT_PLAY_INFO_NAME) -> {
                        if (contents.contains(BackupContent.PlayInfo)) {
                            if (!restorePlayInfo(zipFile, entry, metadata.databaseVersion)) errors++
                        } else Log.d(TAG, "Skipping play info entry")
                    }

                    entry.isLyricsEntry() -> {
                        if (contents.contains(BackupContent.Lyrics)) {
                            if (!restoreLyrics(zipFile, entry, metadata.databaseVersion)) errors++
                        } else Log.d(TAG, "Skipping lyrics entry")
                    }

                    entry.isPlaylistEntry() -> {
                        if (contents.contains(BackupContent.Playlists)) {
                            if (!restorePlaylist(zipFile, entry, metadata.databaseVersion)) errors++
                        } else Log.d(TAG, "Skipping playlist entry")
                    }

                    entry.isCustomArtistImageEntry() -> {
                        if (contents.contains(BackupContent.ArtistImages)) {
                            if (!restoreCustomArtistImages(zipFile, entry)) errors++
                        } else Log.d(TAG, "Skipping custom artist image entry")
                    }
                }
            }
            errors == 0
        } catch (e: Exception) {
            Log.e(TAG, "Error restoring backup with metadata", e)
            false
        }
    }

    private fun restoreSettingsFont(zipFile: ZipFile, zipEntry: ZipEntry): Boolean {
        try {
            val fontsDir = FileUtil.fontsDirectory() ?: return false
            val fileName = zipEntry.getFileName().sanitize()
            val lowerName = fileName.lowercase()
            if (fileName.isEmpty() || (!lowerName.endsWith(".ttf") && !lowerName.endsWith(".otf"))) {
                return false
            }

            val destFile = File(fontsDir, fileName)
            if (!destFile.belongsTo(fontsDir)) return false

            val tempFontFile = File(context.cacheDir, "restore_font_${System.nanoTime()}_$fileName")
            return try {
                zipFile.getInputStream(zipEntry).buffered().use { input ->
                    tempFontFile.outputStream().buffered().use { output ->
                        input.copyTo(output)
                    }
                }
                val isFont = with(FileTypeVerifier) {
                    tempFontFile.inputStream().use { it.isFontFile() }
                }
                if (!isFont) return false

                tempFontFile.inputStream().buffered().use { input ->
                    destFile.outputStream().buffered().use { output ->
                        input.copyTo(output)
                    }
                }
                destFile.length() > 0
            } finally {
                if (tempFontFile.exists()) tempFontFile.delete()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error restoring custom font", e)
            return false
        }
    }

    @SuppressLint("ApplySharedPref")
    private suspend fun restoreSettings(
        zipFile: ZipFile,
        entry: ZipEntry,
        metadata: BackupMetadata,
        packageInfo: PackageInfo? = null
    ) = withContext(IO) {
        try {
            val preferenceBackup = zipFile.getInputStream(entry).use { stream ->
                json.decodeFromString<PreferenceBackup>(stream.bufferedReader().use { it.readText() })
            }
            if (preferenceBackup.prefs.isEmpty()) return@withContext false

            val appPackageName = packageInfo?.packageName
            val defaultPrefsName = "${appPackageName ?: context.packageName}_preferences"
            var restoredLanguageTag: String? = null
            var defaultPrefsRestored = false

            for ((rawPreferenceName, contents) in preferenceBackup.prefs) {
                val targetPreferenceName =
                    if (appPackageName != null && metadata.appName != null &&
                        appPackageName != metadata.appName &&
                        rawPreferenceName == "${metadata.appName}_preferences"
                    ) {
                        defaultPrefsName
                    } else {
                        rawPreferenceName
                    }

                if (isExcludedSharedPrefsFile(targetPreferenceName) &&
                    targetPreferenceName != CustomArtistImageManager.PREFERENCE_NAME &&
                    targetPreferenceName != CustomArtistImageManager.SIGNATURES_PREFERENCE_NAME
                ) {
                    continue
                }

                val sharedPrefs = context.getSharedPreferences(targetPreferenceName, Context.MODE_PRIVATE)
                val modifiedKeys = mutableSetOf<String>()
                val currentKeys = sharedPrefs.all.keys.toSet()

                sharedPrefs.edit(commit = true) {
                    for (content in contents) {
                        val prefKey = content.key
                        val prefValue = content.value
                        val prefType = content.type

                        if (prefKey.isEmpty() || prefKey.startsWith(STORAGE_GRANT_PREFIX)) continue

                        if (prefKey == LyricsViewSettings.Key.SELECTED_CUSTOM_FONT) {
                            val resolvedFontPath = resolveRestoredFontPath(prefValue) ?: continue
                            putString(prefKey, resolvedFontPath)
                            modifiedKeys.add(prefKey)
                            continue
                        }

                        if (targetPreferenceName == defaultPrefsName &&
                            prefKey == LANGUAGE_NAME &&
                            prefType == PreferenceContent.Type.String
                        ) {
                            restoredLanguageTag = prefValue
                        }

                        when (prefType) {
                            PreferenceContent.Type.String -> putString(prefKey, prefValue)
                            PreferenceContent.Type.Integer -> putInt(prefKey, prefValue.toInt())
                            PreferenceContent.Type.Long -> putLong(prefKey, prefValue.toLong())
                            PreferenceContent.Type.Float -> putFloat(prefKey, prefValue.toFloat())
                            PreferenceContent.Type.Double -> putFloat(prefKey, prefValue.toFloat())
                            PreferenceContent.Type.Boolean -> putBoolean(prefKey, prefValue.toBoolean())
                            PreferenceContent.Type.Set -> {
                                val values = content.setItems?.toSet()
                                    ?: if (prefValue.isEmpty()) emptySet() else prefValue.split(",").toSet()
                                putStringSet(prefKey, values)
                            }
                        }
                        modifiedKeys.add(prefKey)
                    }
                    if (currentKeys.isNotEmpty() && modifiedKeys.isNotEmpty()) {
                        for (currentKey in currentKeys) {
                            if (!modifiedKeys.contains(currentKey) &&
                                !currentKey.startsWith(STORAGE_GRANT_PREFIX)
                            ) {
                                remove(currentKey)
                            }
                        }
                    }
                }

                if (targetPreferenceName == defaultPrefsName) {
                    defaultPrefsRestored = true
                }
            }

            if (defaultPrefsRestored) {
                withContext(Dispatchers.Main) {
                    restoredLanguageTag?.let { tag ->
                        val localeTag = tag.takeIf { it != AUTO_LANGUAGE }
                        AppCompatDelegate.setApplicationLocales(
                            LocaleListCompat.forLanguageTags(localeTag)
                        )
                    }
                    AppCompatDelegate.setDefaultNightMode(Preferences.getDayNightMode())
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error restoring settings", e)
            false
        }
    }

    private suspend fun restoreDataStoreSettings(
        zipFile: ZipFile,
        entry: ZipEntry
    ): Boolean = withContext(IO) {
        try {
            val backup = zipFile.getInputStream(entry).use { stream ->
                json.decodeFromString<PreferenceBackup>(stream.bufferedReader().use { it.readText() })
            }
            if (backup.prefs.isEmpty()) return@withContext true

            backup.prefs[DATASTORE_EQUALIZER]?.let { eqContents ->
                context.eqDataStore.edit { mutablePrefs ->
                    val preservedHardwareFlags = mutableMapOf<String, Boolean>()
                    mutablePrefs.asMap().forEach { (key, value) ->
                        if (key.name in HARDWARE_SUPPORTED_EQ_KEYS && value is Boolean) {
                            preservedHardwareFlags[key.name] = value
                        }
                    }
                    mutablePrefs.clear()
                    preservedHardwareFlags.forEach { (name, supported) ->
                        mutablePrefs[booleanPreferencesKey(name)] = supported
                    }
                    applyDataStorePreferences(
                        mutablePrefs = mutablePrefs,
                        contents = eqContents,
                        skipKeys = HARDWARE_SUPPORTED_EQ_KEYS
                    )
                }
            }

            backup.prefs[DATASTORE_SLEEP_TIMER]?.let { sleepTimerContents ->
                context.sleepTimerDataStore.edit { mutablePrefs ->
                    mutablePrefs.clear()
                    applyDataStorePreferences(
                        mutablePrefs = mutablePrefs,
                        contents = sleepTimerContents
                    )
                }
            }

            true
        } catch (e: Exception) {
            Log.e(TAG, "Error restoring datastore settings", e)
            false
        }
    }

    private fun applyDataStorePreferences(
        mutablePrefs: MutablePreferences,
        contents: List<PreferenceContent>,
        skipKeys: Set<String> = emptySet()
    ) {
        for (content in contents) {
            val keyName = content.key
            if (keyName.isEmpty() || keyName in skipKeys) continue

            when (content.type) {
                PreferenceContent.Type.String -> {
                    mutablePrefs[stringPreferencesKey(keyName)] = content.value
                }
                PreferenceContent.Type.Integer -> {
                    content.value.toIntOrNull()?.let {
                        mutablePrefs[intPreferencesKey(keyName)] = it
                    }
                }
                PreferenceContent.Type.Long -> {
                    content.value.toLongOrNull()?.let {
                        mutablePrefs[longPreferencesKey(keyName)] = it
                    }
                }
                PreferenceContent.Type.Float -> {
                    content.value.toFloatOrNull()?.let {
                        mutablePrefs[floatPreferencesKey(keyName)] = it
                    }
                }
                PreferenceContent.Type.Double -> {
                    content.value.toDoubleOrNull()?.let {
                        mutablePrefs[doublePreferencesKey(keyName)] = it
                    }
                }
                PreferenceContent.Type.Boolean -> {
                    mutablePrefs[booleanPreferencesKey(keyName)] = content.value.toBoolean()
                }
                PreferenceContent.Type.Set -> {
                    val values = content.setItems?.toSet()
                        ?: if (content.value.isEmpty()) emptySet() else content.value.split(",").toSet()
                    mutablePrefs[stringSetPreferencesKey(keyName)] = values
                }
            }
        }
    }

    private suspend fun restoreLibraryFolders(
        zipFile: ZipFile,
        entry: ZipEntry
    ): Boolean = withContext(IO) {
        try {
            val folderBackup = zipFile.getInputStream(entry).use { stream ->
                json.decodeFromString<LibraryFolderBackup>(stream.bufferedReader().use { it.readText() })
            }
            inclExclDao.clearPaths(InclExclDao.WHITELIST)
            inclExclDao.clearPaths(InclExclDao.BLACKLIST)

            val entities = folderBackup.folders
                .filter { it.path.isNotBlank() && (it.type == InclExclDao.WHITELIST || it.type == InclExclDao.BLACKLIST) }
                .map { InclExclEntity(path = it.path, type = it.type) }

            if (entities.isNotEmpty()) {
                inclExclDao.insertPaths(entities)
            }
            repository.invalidateSongCache()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error restoring library folders", e)
            false
        }
    }

    private suspend fun restoreLyrics(
        zipFile: ZipFile,
        entry: ZipEntry,
        databaseVersion: Int
    ) = withContext(IO) {
        try {
            checkDatabaseVersion(databaseVersion, minDatabaseVersion = LYRICS_MIN_DB_VERSION)

            val serializedLyrics = zipFile.getInputStream(entry).use { zis ->
                zis.bufferedReader().use { it.readText() }
            }
            val lyrics = json.decodeFromString<List<LyricsEntity>>(serializedLyrics)
            if (lyrics.isNotEmpty()) {
                lyricsDao.insertLyrics(lyrics)
                true
            } else {
                throw IllegalArgumentException("Lyrics list is empty")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error restoring lyrics", e)
            false
        }
    }

    private suspend fun restorePlaylist(
        zipFile: ZipFile,
        zipEntry: ZipEntry,
        databaseVersion: Int
    ): Boolean {
        try {
            checkDatabaseVersion(databaseVersion, minDatabaseVersion = LEGACY_DB_VERSION)

            val playlistName = zipEntry.getFileName().substringBeforeLast(".")
            val songs = mutableListOf<Song>()

            withContext(IO) {
                zipFile.getInputStream(zipEntry)
            }.bufferedReader().use {
                it.lineSequence().forEach { line ->
                    if (line.startsWith(File.separator)) {
                        if (File(line).exists()) {
                            songs.add(repository.songByFilePath(line, ignoreBlacklist = true))
                        }
                    }
                }
            }

            val playlistEntity = repository.checkPlaylistExists(playlistName).singleOrNull()
            if (playlistEntity != null) {
                val songEntities = songs.map {
                    it.toSongEntity(playlistEntity.playListId)
                }
                repository.insertSongsInPlaylist(songEntities)
            } else {
                val playListId = repository.createPlaylist(PlaylistEntity(playlistName = playlistName))
                val songEntities = songs.map {
                    it.toSongEntity(playListId)
                }
                repository.insertSongsInPlaylist(songEntities)
            }
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Error restoring playlist", e)
            return false
        }
    }

    private suspend fun restorePlayInfo(
        zipFile: ZipFile,
        entry: ZipEntry,
        databaseVersion: Int
    ) = withContext(IO) {
        try {
            checkDatabaseVersion(databaseVersion, minDatabaseVersion = LEGACY_DB_VERSION)

            val playInfoBackup = zipFile.getInputStream(entry).use { stream ->
                json.decodeFromString<PlayInfoBackup>(stream.bufferedReader().use { it.readText() })
            }
            if (playInfoBackup.playInfo.isNotEmpty()) {
                val repository = get<RealSongRepository>()

                val backupMap = playInfoBackup.playInfo.associateBy { it.path }
                val paths = backupMap.keys.toList()

                paths.chunked(900).forEach { chunk ->
                    val selection = "${AudioColumns.DATA} IN (${chunk.joinToString(",") { "?" }})"
                    val selectionArgs = chunk.toTypedArray()

                    val songs = repository.songs(repository.makeSongCursor(selection, selectionArgs))
                    val entities = songs.mapNotNull { song ->
                        backupMap[song.data]?.let { backup ->
                            song.toPlayCount(
                                timePlayed = backup.lastPlayed,
                                playCount = backup.plays,
                                skipCount = backup.skips
                            )
                        }
                    }
                    if (entities.isNotEmpty()) {
                        playCountDao.upsertSongsInPlayCount(entities)
                    }
                }
                true
            } else false
        } catch (e: Exception) {
            Log.e(TAG, "Error restoring play info", e)
            false
        }
    }

    private fun restoreCustomArtistImages(zipFile: ZipFile, zipEntry: ZipEntry): Boolean {
        try {
            val customArtistImagesDir = FileUtil.customArtistImagesDirectory()
                ?: return false

            val sanitizedName = zipEntry.getFileName().sanitize()
            if (sanitizedName.isEmpty()) return false
            val file = File(customArtistImagesDir, sanitizedName)
            if (!file.belongsTo(customArtistImagesDir)) return false

            zipFile.getInputStream(zipEntry).buffered().use { input ->
                input.mark(3) //limit to 3 bytes to check for JPEG
                val isJpegImage = with(FileTypeVerifier) { input.isJpegImage() }
                if (isJpegImage) {
                    input.reset()
                    val bytesCopied = file.outputStream().buffered().use { bos ->
                        input.copyTo(bos)
                    }
                    // basic check since some ZIP stream headers may have 0 size
                    return bytesCopied == zipEntry.size || zipEntry.size == -1L
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error restoring custom artist images", e)
        }
        return false
    }

    private suspend fun restoreLegacyBackup(
        contents: List<BackupContent>,
        zipFile: ZipFile,
        backupVersion: Int,
        databaseVersion: Int
    ): Boolean {
        return if (backupVersion == FIRST_BACKUP_VERSION) {
            LegacyBackupHelper.restoreLegacyBackupV1(
                context = context,
                zipFile = zipFile,
                contents = contents,
                onRestorePlaylist = { entry -> restorePlaylist(zipFile, entry, databaseVersion) },
                onRestoreLyrics = { entry -> restoreLyrics(zipFile, entry, databaseVersion) },
                onRestoreCustomArtistImages = { entry -> restoreCustomArtistImages(zipFile, entry) }
            )
        } else throw IllegalStateException("Unsupported legacy backup version")
    }

    private fun getBackupFileFromCacheDir(backupUri: Uri): File {
        val backupId = if (DocumentsContract.isDocumentUri(context, backupUri)) {
            DocumentsContract.getDocumentId(backupUri)
                .sanitize().ifEmpty { backupUri.hashCode().toString() }
        } else {
            backupUri.hashCode().toString()
        }
        return File(context.cacheDir, "backup_$backupId.zip")
    }

    private suspend fun <T> ContentResolver.openBackupZipFile(
        backupUri: Uri,
        onZipFile: suspend (ZipFile) -> T,
        onError: (Exception) -> T
    ): T = withContext(IO) {
        try {
            val cachedFile = backupFiles[backupUri]
            if (cachedFile != null && cachedFile.isFile) {
                ZipFile(cachedFile).use { zipFile ->
                    onZipFile(zipFile)
                }
            } else {
                val tempFile = getBackupFileFromCacheDir(backupUri)
                openInputStream(backupUri)?.use { inputStream ->
                    tempFile.outputStream().use { os -> inputStream.copyTo(os) }
                } ?: throw Exception("Error opening backup file")

                backupFiles.put(backupUri, tempFile)

                ZipFile(tempFile).use { zipFile ->
                    onZipFile(zipFile)
                }
            }
        } catch (e: Exception) {
            onError(e)
        }
    }

    private fun checkDatabaseVersion(
        databaseVersion: Int,
        minDatabaseVersion: Int = CURRENT_DB_VERSION
    ) {
        if (databaseVersion !in minDatabaseVersion..CURRENT_DB_VERSION) {
            throw IllegalStateException("Database version mismatch: required=$minDatabaseVersion, actual=$databaseVersion")
        }
    }

    private fun resolveRestoredFontPath(rawPath: String): String? {
        if (isValidFontPath(rawPath)) return rawPath
        val fontsDir = FileUtil.fontsDirectory() ?: return null
        val fileName = File(rawPath).name.sanitize()
        if (fileName.isEmpty()) return null
        val candidate = File(fontsDir, fileName)
        return candidate.absolutePath.takeIf { isValidFontPath(it) }
    }

    private fun isValidFontPath(path: String): Boolean {
        val lower = path.lowercase()
        if (lower.endsWith(".ttf") || lower.endsWith(".otf")) {
            val fontsDir = FileUtil.fontsDirectory() ?: return false
            val fontFile = File(path)
            if (fontFile.isFile && fontFile.belongsTo(fontsDir)) {
                return with(FileTypeVerifier) { fontFile.inputStream().use { it.isFontFile() } }
            }
        }
        return false
    }

    private fun getPackageInfo(): PackageInfo? {
        return try {
            context.packageManager.getPackageInfo(context.packageName, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }

    private fun MutableList<ZipItem>.addNotNull(zipItem: ZipItem?): Boolean {
        return zipItem != null && this.add(zipItem)
    }

    private fun String.child(child: String) = "$this/$child"
}