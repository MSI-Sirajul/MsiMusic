package com.msi.music.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import com.msi.music.BuildConfig
import com.msi.music.R
import com.msi.music.data.model.Song
import com.msi.music.data.model.network.LoginParams
import com.msi.music.data.model.network.LoginState
import com.msi.music.data.model.network.ScrobblingResult
import com.msi.music.data.model.network.ScrobblingService
import com.msi.music.data.remote.deezer.DeezerService
import com.msi.music.data.remote.deezer.model.DeezerAlbum
import com.msi.music.data.remote.deezer.model.DeezerArtist
import com.msi.music.data.remote.deezer.model.DeezerTrack
import com.msi.music.data.remote.listenbrainz.ListenBrainzService
import com.msi.music.data.remote.listenbrainz.model.ListenBrainzListen
import com.msi.music.data.remote.listenbrainz.model.ListenBrainzSubmission
import com.msi.music.data.remote.listenbrainz.model.ListenBrainzTrackAdditionalInfo
import com.msi.music.data.remote.listenbrainz.model.ListenBrainzTrackMetadata
import com.msi.music.data.remote.musicbrainz.MusicBrainzService
import com.msi.music.data.remote.musicbrainz.model.MusicBrainzRecording
import com.msi.music.data.remote.musicbrainz.model.MusicBrainzSearchResponse
import com.msi.music.extensions.media.displayArtistName
import com.msi.music.util.CryptoUtil
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.io.encoding.Base64

interface NetworkRepository {
    fun getLoginState(service: ScrobblingService): Flow<LoginState>
    suspend fun loginToService(service: ScrobblingService, params: LoginParams)
    suspend fun logoutFromService(service: ScrobblingService)
    suspend fun scrobble(service: ScrobblingService, song: Song, timestamp: Long): ScrobblingResult
    suspend fun updateNowPlaying(service: ScrobblingService, song: Song): ScrobblingResult
    suspend fun deezerTrack(artist: String, title: String): DeezerTrack?
    suspend fun deezerArtist(name: String, limit: Int, index: Int): DeezerArtist?
    suspend fun deezerAlbum(artist: String, name: String): DeezerAlbum?
    suspend fun musicBrainzRecording(title: String, artist: String): MusicBrainzSearchResponse?
    suspend fun musicBrainzRecordingDetails(id: String): MusicBrainzRecording?
}

class NetworkRepositoryImpl(
    private val context: Context,
    private val preferences: SharedPreferences,
    private val listenBrainzService: ListenBrainzService,
    private val deezerService: DeezerService,
    private val musicBrainzService: MusicBrainzService
) : NetworkRepository {

    private val listenBrainzLoginStateFlow = MutableStateFlow<LoginState>(LoginState.Empty)
    private val listenBrainzLoginState get() = listenBrainzLoginStateFlow.value

    private val appName = context.getString(R.string.app_name)

    init {
        val listenBrainzSessionInfo = getListenBrainzSessionInfo()
        if (listenBrainzSessionInfo != null) {
            listenBrainzLoginStateFlow.value = LoginState.LoggedIn(
                username = listenBrainzSessionInfo.user,
                url = listenBrainzSessionInfo.url
            )
        }
    }

    override fun getLoginState(service: ScrobblingService): Flow<LoginState> {
        return when (service) {
            ScrobblingService.ListenBrainz -> listenBrainzLoginStateFlow
        }
    }

    override suspend fun loginToService(service: ScrobblingService, params: LoginParams) {
        when (service) {
            ScrobblingService.ListenBrainz -> loginToListenBrainz(
                params["token"].orEmpty()
            )
        }
    }

    override suspend fun logoutFromService(service: ScrobblingService) {
        when (service) {
            ScrobblingService.ListenBrainz -> logoutFromListenBrainz()
        }
    }

    override suspend fun scrobble(
        service: ScrobblingService,
        song: Song,
        timestamp: Long
    ): ScrobblingResult {
        return when (service) {
            ScrobblingService.ListenBrainz -> scrobbleToListenBrainz(song, timestamp)
        }
    }

    override suspend fun updateNowPlaying(
        service: ScrobblingService,
        song: Song
    ): ScrobblingResult {
        return when (service) {
            ScrobblingService.ListenBrainz -> updateNowPlayingOnListenBrainz(song)
        }
    }

    override suspend fun deezerTrack(artist: String, title: String): DeezerTrack? {
        return try {
            deezerService.track(artist, title)
        } catch (e: Exception) {
            Log.e(TAG, "Deezer: track info couldn't be retrieved!", e)
            null
        }
    }

    override suspend fun deezerArtist(name: String, limit: Int, index: Int): DeezerArtist? {
        return try {
            deezerService.artist(name, limit, index)
        } catch (e: Exception) {
            Log.e(TAG, "Deezer: artist info couldn't be retrieved!", e)
            null
        }
    }

    override suspend fun deezerAlbum(artist: String, name: String): DeezerAlbum? {
        return try {
            deezerService.album(artist, name)
        } catch (e: Exception) {
            Log.e(TAG, "Deezer: album info couldn't be retrieved!", e)
            null
        }
    }

    override suspend fun musicBrainzRecording(title: String, artist: String): MusicBrainzSearchResponse? {
        return try {
            musicBrainzService.searchRecording(title, artist)
        } catch (e: Exception) {
            Log.e(TAG, "MusicBrainz: recording info couldn't be retrieved!", e)
            null
        }
    }

    override suspend fun musicBrainzRecordingDetails(id: String): MusicBrainzRecording? {
        return try {
            musicBrainzService.getRecordingDetails(id)
        } catch (e: Exception) {
            Log.e(TAG, "MusicBrainz: recording details couldn't be retrieved!", e)
            null
        }
    }

    private suspend fun loginToListenBrainz(token: String) {
        if (listenBrainzLoginState is LoginState.LoggingIn) return
        listenBrainzLoginStateFlow.value = LoginState.LoggingIn
        try {
            val response = listenBrainzService.validateToken(token)
            if (response.valid && response.userName != null) {
                if (setListenBrainzToken(token, response.userName)) {
                    listenBrainzLoginStateFlow.value = LoginState.LoggedIn(
                        username = response.userName,
                        url = "https://listenbrainz.org/user/${response.userName}/"
                    )
                } else {
                    listenBrainzLoginStateFlow.value = LoginState.Failure(
                        context.getString(R.string.error_listenbrainz_generic)
                    )
                }
            } else {
                listenBrainzLoginStateFlow.value = LoginState.Failure(
                    context.getString(R.string.error_listenbrainz_invalid_token)
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "ListenBrainz: login error", e)
            listenBrainzLoginStateFlow.value = LoginState.Failure(
                context.getString(R.string.error_listenbrainz_invalid_token)
            )
        }
    }

    private fun logoutFromListenBrainz() {
        try {
            preferences.edit(commit = true) {
                remove(LISTEN_BRAINZ_SESSION_INFO)
            }
            listenBrainzLoginStateFlow.value = LoginState.Empty
        } catch (e: Exception) {
            Log.e(TAG, "ListenBrainz: logout error", e)
        }
    }

    private suspend fun scrobbleToListenBrainz(song: Song, timestamp: Long): ScrobblingResult {
        val sessionInfo = getListenBrainzSessionInfo()
            ?: return ScrobblingResult.Failure()
        try {
            val additionalInfo = if (!BuildConfig.DEBUG) {
                ListenBrainzTrackAdditionalInfo(
                    player = appName,
                    playerVersion = BuildConfig.VERSION_NAME
                )
            } else null

            val submission = ListenBrainzSubmission(
                listenType = "single",
                payload = listOf(
                    ListenBrainzListen(
                        listenedAt = timestamp,
                        trackMetadata = ListenBrainzTrackMetadata(
                            artistName = song.displayArtistName(),
                            trackName = song.title,
                            releaseName = song.albumName,
                            additionalInfo = additionalInfo
                        )
                    )
                )
            )
            val response = listenBrainzService.submitListen(sessionInfo.token, submission)
            return if (response.status == "ok") {
                ScrobblingResult.Success(song.id)
            } else {
                ScrobblingResult.Failure(response.error)
            }
        } catch (e: Exception) {
            Log.e(TAG, "ListenBrainz: scrobble call failed!", e)
            return ScrobblingResult.Failure(context.getString(R.string.error_listenbrainz_generic))
        }
    }

    private suspend fun updateNowPlayingOnListenBrainz(song: Song): ScrobblingResult {
        val sessionInfo = getListenBrainzSessionInfo()
            ?: return ScrobblingResult.Failure()
        try {
            val additionalInfo = if (!BuildConfig.DEBUG) {
                ListenBrainzTrackAdditionalInfo(
                    player = appName,
                    playerVersion = BuildConfig.VERSION_NAME
                )
            } else null

            val submission = ListenBrainzSubmission(
                listenType = "playing_now",
                payload = listOf(
                    ListenBrainzListen(
                        trackMetadata = ListenBrainzTrackMetadata(
                            artistName = song.displayArtistName(),
                            trackName = song.title,
                            releaseName = song.albumName,
                            additionalInfo = additionalInfo
                        )
                    )
                )
            )
            val response = listenBrainzService.submitListen(sessionInfo.token, submission)
            return if (response.status == "ok") {
                ScrobblingResult.Success(song.id)
            } else {
                ScrobblingResult.Failure(response.error)
            }
        } catch (e: Exception) {
            Log.e(TAG, "ListenBrainz: updateNowPlaying call failed!", e)
            return ScrobblingResult.Failure(context.getString(R.string.error_listenbrainz_generic))
        }
    }

    private fun setListenBrainzToken(token: String, userName: String): Boolean {
        return try {
            val encryptedToken = CryptoUtil.encrypt(token)
            val sessionInfo = Json.encodeToString(ListenBrainzSessionInfo(userName, encryptedToken))
            val encodedValue = Base64.encode(sessionInfo.toByteArray())
            preferences.edit(commit = true) {
                putString(LISTEN_BRAINZ_SESSION_INFO, encodedValue)
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Couldn't save ListenBrainz token.", e)
            false
        }
    }

    private fun getListenBrainzSessionInfo(): ListenBrainzSessionInfo? {
        val encodedValue = preferences.getString(LISTEN_BRAINZ_SESSION_INFO, null)
        if (!encodedValue.isNullOrBlank()) {
            try {
                val decodedValue = Base64.decode(encodedValue)
                val sessionInfo = Json.decodeFromString<ListenBrainzSessionInfo>(String(decodedValue))
                return sessionInfo.copy(token = CryptoUtil.decrypt(sessionInfo.token))
            } catch (e: Exception) {
                Log.e(TAG, "Couldn't decrypt ListenBrainz session info. Removing...", e)
            }
        }
        return null
    }

    @Serializable
    private data class ListenBrainzSessionInfo(
        @SerialName("user_name")
        val user: String,
        val token: String
    ) {
        val url = "https://listenbrainz.org/user/$user/"
    }

    companion object {
        private const val TAG = "NetworkRepository"

        private const val LISTEN_BRAINZ_SESSION_INFO = "listenbrainz_session"
    }
}