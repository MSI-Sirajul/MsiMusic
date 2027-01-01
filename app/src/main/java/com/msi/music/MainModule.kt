/*
 * Copyright (c) 2024 MSi Martínez Alvarado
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

package com.msi.music

import androidx.preference.PreferenceManager
import androidx.room.Room
import com.msi.music.coil.CustomArtistImageManager
import com.msi.music.coil.CustomPlaylistImageManager
import com.msi.music.core.MSiDatabase
import com.msi.music.core.MediaEventBus
import com.msi.music.core.audio.AudioOutputObserver
import com.msi.music.core.storage.StorageAccessManager
import com.msi.music.data.local.BatchTagEmbedder
import com.msi.music.data.local.EditTarget
import com.msi.music.data.local.MediaStoreWriter
import com.msi.music.data.local.backup.BackupManager
import com.msi.music.data.model.Genre
import com.msi.music.data.remote.deezer.DeezerService
import com.msi.music.data.remote.github.GitHubService
import com.msi.music.data.remote.jsonHttpClient
import com.msi.music.data.remote.listenbrainz.ListenBrainzService
import com.msi.music.data.remote.lyrics.LyricsDownloadService
import com.msi.music.data.remote.musicbrainz.MusicBrainzService
import com.msi.music.data.remote.provideOkHttp
import com.msi.music.data.repository.AlbumRepository
import com.msi.music.data.repository.ArtistRepository
import com.msi.music.data.repository.AutoEqRepository
import com.msi.music.data.repository.GenreRepository
import com.msi.music.data.repository.LyricsRepository
import com.msi.music.data.repository.NetworkRepository
import com.msi.music.data.repository.NetworkRepositoryImpl
import com.msi.music.data.repository.PlaylistRepository
import com.msi.music.data.repository.RealAlbumRepository
import com.msi.music.data.repository.RealArtistRepository
import com.msi.music.data.repository.RealAutoEqRepository
import com.msi.music.data.repository.RealGenreRepository
import com.msi.music.data.repository.RealLyricsRepository
import com.msi.music.data.repository.RealPlaylistRepository
import com.msi.music.data.repository.RealRepository
import com.msi.music.data.repository.RealSearchRepository
import com.msi.music.data.repository.RealSmartRepository
import com.msi.music.data.repository.RealSongRepository
import com.msi.music.data.repository.RealSpecialRepository
import com.msi.music.data.repository.Repository
import com.msi.music.data.repository.SearchRepository
import com.msi.music.data.repository.SmartRepository
import com.msi.music.data.repository.SongRepository
import com.msi.music.data.repository.SpecialRepository
import com.msi.music.playback.QueueStateHolder
import com.msi.music.playback.SleepTimer
import com.msi.music.playback.equalizer.EqualizerManager
import com.msi.music.playback.processor.BalanceAudioProcessor
import com.msi.music.playback.processor.ReplayGainAudioProcessor
import com.msi.music.ui.screen.backup.BackupViewModel
import com.msi.music.ui.screen.equalizer.EqualizerViewModel
import com.msi.music.ui.screen.info.InfoViewModel
import com.msi.music.ui.screen.insights.ListeningInsightsViewModel
import com.msi.music.ui.screen.library.LibraryViewModel
import com.msi.music.ui.screen.library.albums.AlbumDetailViewModel
import com.msi.music.ui.screen.library.artists.ArtistDetailViewModel
import com.msi.music.ui.screen.library.duplicates.DuplicateDetectorViewModel
import com.msi.music.ui.screen.library.folders.FolderDetailViewModel
import com.msi.music.ui.screen.library.genres.GenreDetailViewModel
import com.msi.music.ui.screen.library.home.HomeViewModel
import com.msi.music.ui.screen.library.playlists.PlaylistDetailViewModel
import com.msi.music.ui.screen.library.search.SearchViewModel
import com.msi.music.ui.screen.library.smartplaylists.SmartPlaylistsViewModel
import com.msi.music.ui.screen.library.years.YearDetailViewModel
import com.msi.music.ui.screen.lyrics.LyricsViewModel
import com.msi.music.ui.screen.onboard.OnboardViewModel
import com.msi.music.ui.screen.player.PlayerViewModel
import com.msi.music.ui.screen.sleeptimer.SleepTimerViewModel
import com.msi.music.ui.screen.tageditor.TagEditorViewModel
import com.msi.music.ui.screen.tageditor.batch.BatchEmbedScope
import com.msi.music.ui.screen.tageditor.batch.BatchTagEmbedViewModel
import com.msi.music.ui.screen.update.UpdateViewModel
import io.ktor.client.HttpClient
import org.koin.android.ext.koin.androidApplication
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

val networkModule = module {
    single { jsonHttpClient(okHttpClient = get()) }
    single { provideOkHttp(context = get()) }
    single { GitHubService(context = androidContext(), clientProvider = { get<HttpClient>() }) }
    single { DeezerService(clientProvider = { get<HttpClient>() }) }
    single { ListenBrainzService(clientProvider = { get<HttpClient>() }) }
    single { MusicBrainzService(clientProvider = { get<HttpClient>() }) }
    single { LyricsDownloadService(clientProvider = { get<HttpClient>() }) }
    single { QueueStateHolder() }
}

private val mainModule = module {
    single {
        androidContext().contentResolver
    }
    single {
        PreferenceManager.getDefaultSharedPreferences(androidContext())
    }
    single {
        SleepTimer()
    }
    single {
        BalanceAudioProcessor()
    }
    single {
        ReplayGainAudioProcessor()
    }
    single {
        EqualizerManager(
            context = androidContext(),
            balanceProcessor = get(),
            replayGainProcessor = get(),
            eqRepository = get(),
            audioOutputObserver = get()
        )
    }
    single {
        MediaStoreWriter(contentResolver = get())
    }
    single {
        StorageAccessManager(
            context = androidContext(),
            preferences = get()
        )
    }
    single {
        CustomArtistImageManager(context = androidContext())
    }
    single {
        CustomPlaylistImageManager(context = androidContext())
    }
    single {
        AudioOutputObserver(context = androidContext())
    }
    single {
        MediaEventBus()
    }
    factory {
        BackupManager(
            context = androidContext(),
            repository = get(),
            playCountDao = get(),
            lyricsDao = get(),
            inclExclDao = get(),
            customArtistImageManager = get()
        )
    }
}

private val roomModule = module {
    single {
        Room.databaseBuilder(androidContext(), MSiDatabase::class.java, "music_database.db")
            .addMigrations(
                MSiDatabase.MIGRATION_1_2,
                MSiDatabase.MIGRATION_2_3,
                MSiDatabase.MIGRATION_3_4,
                MSiDatabase.MIGRATION_4_5,
                MSiDatabase.MIGRATION_5_6,
                MSiDatabase.MIGRATION_6_7,
                MSiDatabase.MIGRATION_7_8
            )
            .build()
    }

    factory {
        get<MSiDatabase>().playlistDao()
    }

    factory {
        get<MSiDatabase>().playCountDao()
    }

    factory {
        get<MSiDatabase>().historyDao()
    }

    factory {
        get<MSiDatabase>().queueDao()
    }

    factory {
        get<MSiDatabase>().inclExclDao()
    }

    factory {
        get<MSiDatabase>().lyricsDao()
    }

    factory {
        get<MSiDatabase>().autoEqDao()
    }
}

private val dataModule = module {
    single {
        RealRepository(
            context = androidContext(),
            songRepository = get(),
            albumRepository = get(),
            artistRepository = get(),
            genreRepository = get(),
            smartRepository = get(),
            specialRepository = get(),
            playlistRepository = get(),
            searchRepository = get(),
            networkRepository = get()
        )
    } bind Repository::class

    single {
        RealSongRepository(
            context = get(),
            inclExclDao = get(),
            preferences = get(),
            mediaEventBus = get()
        )
    } bind SongRepository::class

    single {
        RealAlbumRepository(songRepository = get())
    } bind AlbumRepository::class

    single {
        RealArtistRepository(songRepository = get(), albumRepository = get())
    } bind ArtistRepository::class

    single {
        RealPlaylistRepository(
            context = androidContext(),
            songRepository = get(),
            playlistDao = get()
        )
    } bind PlaylistRepository::class

    single {
        RealGenreRepository(contentResolver = get(), songRepository = get())
    } bind GenreRepository::class

    single {
        RealSearchRepository(
            albumRepository = get(),
            songRepository = get(),
            artistRepository = get(),
            playlistRepository = get(),
            genreRepository = get(),
            specialRepository = get()
        )
    } bind SearchRepository::class

    single {
        RealSmartRepository(
            context = androidContext(),
            songRepository = get(),
            albumRepository = get(),
            artistRepository = get(),
            historyDao = get(),
            playCountDao = get()
        )
    } bind SmartRepository::class

    single {
        RealSpecialRepository(songRepository = get())
    } bind SpecialRepository::class

    single {
        RealLyricsRepository(
            context = androidContext(),
            preferences = get(),
            lyricsDownloadService = get(),
            lyricsDao = get()
        )
    } bind LyricsRepository::class

    single {
        NetworkRepositoryImpl(
            context = androidContext(),
            preferences = get(),
            listenBrainzService = get(),
            deezerService = get(),
            musicBrainzService = get()
        )
    } bind NetworkRepository::class

    single {
        RealAutoEqRepository(gitHubService = get(), autoEqDao = get())
    } bind AutoEqRepository::class

    single {
        BatchTagEmbedder(
            context = androidContext(),
            contentResolver = get(),
            repository = get(),
            storageAccessManager = get(),
            lyricsDownloadService = get(),
            lyricsRepository = get(),
            mediaEventBus = get(),
            httpClientProvider = { get<HttpClient>() }
        )
    }
}

private val viewModule = module {
    viewModel {
        LibraryViewModel(
            repository = get(),
            inclExclDao = get(),
            customPlaylistImageManager = get(),
            mediaEventBus = get()
        )
    }

    viewModel {
        HomeViewModel(repository = get(), eventBus = get())
    }

    viewModel {
        PlayerViewModel(preferences = get(), queueStateHolder = get(), repository = get())
    }

    viewModel {
        EqualizerViewModel(
            equalizerManager = get(),
            audioOutputObserver = get(),
            mediaStoreWriter = get()
        )
    }

    viewModel {
        SleepTimerViewModel(
            application = androidApplication(),
            sleepTimer = get()
        )
    }

    viewModel { (albumId: Long) ->
        AlbumDetailViewModel(
            application = androidApplication(),
            repository = get(),
            albumId = albumId
        )
    }

    viewModel { (artistId: Long, artistName: String?) ->
        ArtistDetailViewModel(
            application = androidApplication(),
            repository = get(),
            artistId = artistId,
            artistName = artistName
        )
    }

    viewModel { (playlistId: Long) ->
        PlaylistDetailViewModel(playlistRepository = get(), playlistId = playlistId)
    }

    viewModel { (genre: Genre) ->
        GenreDetailViewModel(repository = get(), genre = genre)
    }

    viewModel { (year: Int) ->
        YearDetailViewModel(repository = get(), year = year)
    }

    viewModel { (path: String) ->
        FolderDetailViewModel(repository = get(), folderPath = path)
    }

    viewModel {
        SearchViewModel(repository = get())
    }

    viewModel { (target: EditTarget) ->
        TagEditorViewModel(
            repository = get(),
            mediaEventBus = get(),
            customArtistImageManager = get(),
            target = target
        )
    }

    viewModel {
        LyricsViewModel(application = androidApplication(), preferences = get(), repository = get())
    }

    viewModel {
        InfoViewModel(repository = get())
    }

    viewModel {
        UpdateViewModel(updateService = get())
    }

    viewModel {
        BackupViewModel(backupManager = get(), storageAccessManager = get())
    }

    viewModel {
        OnboardViewModel(backupManager = get(), storageAccessManager = get())
    }

    viewModel {
        ListeningInsightsViewModel(repository = get(), mediaEventBus = get())
    }

    viewModel {
        SmartPlaylistsViewModel(repository = get(), mediaEventBus = get())
    }

    viewModel {
        DuplicateDetectorViewModel(repository = get(), mediaEventBus = get())
    }

    viewModel { (scope: BatchEmbedScope) ->
        BatchTagEmbedViewModel(scope = scope, batchTagEmbedder = get())
    }
}

val appModules = listOf(networkModule, mainModule, roomModule, dataModule, viewModule)