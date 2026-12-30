package com.msi.music.data.remote.lyrics.api.lrclib

import com.msi.music.data.model.Song
import com.msi.music.data.model.lyrics.RawLyrics
import com.msi.music.data.remote.RateLimiter
import com.msi.music.data.remote.lyrics.api.LyricsApi
import com.msi.music.data.remote.lyrics.api.LyricsProvider
import com.msi.music.data.remote.lyrics.model.LRCLibResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.userAgent
import org.apache.commons.text.similarity.JaroWinklerSimilarity
import kotlin.math.abs

class LrcLibApi(private val client: HttpClient) : LyricsApi {

    override val provider = LyricsProvider.LRCLib

    private val rateLimiter = RateLimiter("LrcLibApi")

    override suspend fun downloadLyrics(song: Song, title: String, artist: String): RawLyrics.Remote? {
        if (rateLimiter.isRateLimited) return null

        val exactMatch = getExactLyrics(song, title, artist)
        if (exactMatch != null && exactMatch.hasLyricsContent()) {
            return exactMatch.toRawLyrics()
        }
        if (rateLimiter.isRateLimited) return null

        val candidates = searchByTrackAndArtist(song, title, artist)
            .ifEmpty {
                if (rateLimiter.isRateLimited) return null
                searchByQuery(title, artist)
            }
        if (candidates.isEmpty()) return null

        val songDurationInSeconds = (song.duration / 1000).toDouble()
        val matchingLyrics = candidates
            .filter { it.hasLyricsContent() }
            .ifEmpty { candidates }
            .maxByOrNull { candidate ->
                val titleScore = JW_SIMILARITY.apply(title, candidate.title)
                val artistScore = JW_SIMILARITY.apply(artist, candidate.artist)
                val durationScore = candidate.durationInSeconds
                    ?.let { resultDurationInSeconds ->
                        val durationDiff = abs(resultDurationInSeconds - songDurationInSeconds)
                        when {
                            durationDiff <= 2.0 -> 1.0
                            durationDiff <= 5.0 -> 0.6
                            durationDiff <= 10.0 -> 0.2
                            else -> -1.0
                        }
                    } ?: 0.0
                val syncBonus = if (!candidate.syncedLyrics.isNullOrBlank()) 0.3 else 0.0

                artistScore + titleScore + durationScore + syncBonus
            } ?: return null

        return matchingLyrics.toRawLyrics()
    }

    private suspend fun getExactLyrics(song: Song, title: String, artist: String): LRCLibResponse? {
        val response = client.get("$LRCLIB_BASE_URL/api/get") {
            configureLrcLibRequest()
            parameter("track_name", title)
            parameter("artist_name", artist)
            if (song.albumName.isNotBlank()) {
                parameter("album_name", song.albumName)
            }
            val durationSeconds = (song.duration / 1000L).toInt()
            if (durationSeconds > 0) {
                parameter("duration", durationSeconds)
            }
        }
        if (rateLimiter.handleResponse(response)) return null
        if (response.status != HttpStatusCode.OK) return null
        return response.body<LRCLibResponse>()
    }

    private suspend fun searchByTrackAndArtist(
        song: Song,
        title: String,
        artist: String
    ): List<LRCLibResponse> {
        val response = client.get("$LRCLIB_BASE_URL/api/search") {
            configureLrcLibRequest()
            parameter("track_name", title)
            parameter("artist_name", artist)
            if (song.albumName.isNotBlank()) {
                parameter("album_name", song.albumName)
            }
        }
        if (rateLimiter.handleResponse(response)) return emptyList()
        if (response.status != HttpStatusCode.OK) return emptyList()
        return response.body<List<LRCLibResponse>>()
    }

    private suspend fun searchByQuery(
        title: String,
        artist: String
    ): List<LRCLibResponse> {
        val query = "$artist $title".trim()
        if (query.isEmpty()) return emptyList()

        val response = client.get("$LRCLIB_BASE_URL/api/search") {
            configureLrcLibRequest()
            parameter("q", query)
        }
        if (rateLimiter.handleResponse(response)) return emptyList()
        if (response.status != HttpStatusCode.OK) return emptyList()
        return response.body<List<LRCLibResponse>>()
    }

    private fun HttpRequestBuilder.configureLrcLibRequest() {
        userAgent(LRCLIB_USER_AGENT)
        header(HttpHeaders.Accept, "application/json")
        header(LRCLIB_APP_ID_HEADER, LRCLIB_APP_ID)
        timeout {
            connectTimeoutMillis = 5000
            socketTimeoutMillis = 10000
            requestTimeoutMillis = 15000
        }
    }

    private fun LRCLibResponse.hasLyricsContent(): Boolean =
        instrumental || !syncedLyrics.isNullOrBlank() || !plainLyrics.isNullOrBlank()

    private fun LRCLibResponse.toRawLyrics(): RawLyrics.Remote =
        RawLyrics.Remote(
            plain = RawLyrics.Remote.Content(provider.displayName, plainLyrics),
            synced = RawLyrics.Remote.Content(provider.displayName, syncedLyrics),
            instrumental = instrumental
        )

    companion object {
        private const val LRCLIB_BASE_URL = "https://lrclib.net"
        private const val LRCLIB_USER_AGENT = "MSI-Music/1.0 (Android)"
        private const val LRCLIB_APP_ID_HEADER = "Lrclib-App-Id"
        private const val LRCLIB_APP_ID = "lHAejfBNi4lbNn2T9Umi5C5NBIkUbs0W0btLvsFcLno"
        private val JW_SIMILARITY = JaroWinklerSimilarity()
    }
}