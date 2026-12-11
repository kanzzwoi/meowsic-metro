package com.metrolist.music.utils

import android.content.Context
import android.net.ConnectivityManager
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.SongItem
import com.metrolist.innertube.models.Thumbnail
import com.metrolist.innertube.models.Thumbnails
import com.metrolist.innertube.models.response.PlayerResponse
import com.metrolist.innertubex.InnerTubeLogLevel
import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.cipher.PlayerConfigRepository
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.AudioQuality as InnerTubeXAudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.ExtractedStream
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.PoTokenResult
import com.metrolist.innertubex.extraction.StreamResolveException
import com.metrolist.innertubex.extraction.TokenProvider
import com.metrolist.innertubex.extraction.TokenProviderCapabilities
import com.metrolist.innertubex.extraction.YtConfigParser
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.extraction.generateClientPlaybackNonce
import com.metrolist.innertubex.extraction.strategy.PoTokenProviderKind
import com.metrolist.music.constants.AudioQuality
import com.metrolist.music.playback.PlaybackLog
import com.metrolist.music.utils.potoken.PoTokenGenerator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import kotlin.time.Clock

/** The sole stream extraction entry point for the Android app. */
object InnerTubeXPlayer {
    private const val TAG = "InnerTubeXPlayer"
    private const val STREAM_CLIENT_FAILURE_TTL_MS = 5 * 60 * 1000L
    private const val DEFAULT_STREAM_TTL_SECONDS = 5 * 60
    private const val SEARCH_FALLBACK_DURATION_TOLERANCE_SECONDS = 10

    // Title words/phrases that mark a candidate as a different version of a
    // song rather than the same recording. Checked against the raw title
    // (before normalizeForMatch strips parenthesised parts like "(Live)").
    private val VARIANT_WORDS =
        setOf(
            "cover",
            "remix",
            "live",
            "sped",
            "speed",
            "slowed",
            "unplugged",
            "acoustic",
            "instrumental",
            "karaoke",
            "reverb",
            "nightcore",
            "lullaby",
            "tiktok",
            "8d",
        )
    private val VARIANT_PHRASES =
        listOf(
            "sped up",
            "speed up",
            "slowed down",
            "slowed + reverb",
            "slowed and reverb",
            "8d audio",
        )

    // Last-resort title/artist search: old id -> replacement SongItem that
    // played. Memory-only; the old library/playlist entry is never rewritten.
    private val searchFallbackReplacements = java.util.concurrent.ConcurrentHashMap<String, SongItem>()
    private val searchFallbackMisses = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var applicationContext: Context? = null

    @Volatile
    private var currentBundle: ExtractionBundle? = null

    private val bundleMutex = Mutex()
    private val streamClientFailures = java.util.concurrent.ConcurrentHashMap<String, FailedStreamClients>()

    @Synchronized
    fun initialize(context: Context) {
        if (applicationContext == null) applicationContext = context.applicationContext
    }

    suspend fun prewarm() = bundle().extractor.prewarm()

    suspend fun playerResponseForPlayback(
        videoId: String,
        playlistId: String? = null,
        audioQuality: AudioQuality,
        connectivityManager: ConnectivityManager,
        contentHints: ContentHints = ContentHints(),
        allowBoundedRange: Boolean = true,
    ): Result<PlaybackData> =
        try {
            val hints =
                contentHints.copy(
                    isUploaded =
                        contentHints.isUploaded == true ||
                            playlistId == "MLPT" ||
                            playlistId?.contains("MLPT") == true,
                ).withStreamCapabilities(
                    allowHls = false,
                    allowSabr = false,
                    allowBoundedRange = allowBoundedRange,
                )
            val excludedClients = failedStreamClients(videoId)
            val stream =
                requireNotNull(
                    bundle().extractor.extract(
                        videoId = videoId,
                        hints = hints,
                        excludedClients = excludedClients,
                        audioQuality = audioQuality.toInnerTubeX(connectivityManager),
                        clientPlaybackNonce = generateClientPlaybackNonce(),
                    ),
                ) { "InnerTubeX returned no playable stream" }
            check(stream.sabrBootstrap == null) { "SABR is not supported by this playback engine" }
            Result.success(stream.toPlaybackData())
        } catch (error: CancellationException) {
            throw error
        } catch (error: StreamResolveException) {
            val cause = error.cause
            Result.failure(
                if (error.reason == StreamResolveException.Reason.NETWORK && cause != null) {
                    cause
                } else {
                    error
                },
            )
        } catch (error: Exception) {
            Result.failure(error)
        }

    /**
     * Result of a playback extraction that may have used the search fallback:
     * [playbackData] is the stream to play, [replacement] is the SongItem it
     * actually comes from when the original id was UNAVAILABLE or its direct
     * stream failed to load, or null when the original id played directly.
     */
    data class PlaybackWithFallback(
        val playbackData: PlaybackData,
        val replacement: SongItem?,
    )

    /**
     * Playback-only last resort for tracks whose direct extraction fails as
     * UNAVAILABLE (e.g. an old track id that YouTube no longer serves, like
     * Bertaut Xh93FL06JwQ), or whose direct stream fails to LOAD
     * ([forceSearchFallback], e.g. Dunia Yang Nanti m91LMFkmpuI: the
     * extraction returns a URL but the player cannot play it, error 2000).
     * Searches "$title $artist" and plays a different entry only if it passes
     * every safeguard: same title, ALL original artists including featured
     * ones, duration within ±10 seconds, and no cover/remix/live/sped-up-style
     * variant wording in the title. If nothing passes, the direct result is
     * returned unchanged (the original error, or the direct stream). The caller
     * is expected to swap the playing queue item to the returned SongItem, so
     * what is shown (title/artists/thumbnail/duration) is the song actually
     * heard; the old library/playlist entry is left as-is and falls back
     * again next time. Never retried recursively, and never used for
     * downloads (DownloadUtil calls playerResponseForPlayback directly).
     */
    suspend fun playerResponseForPlaybackWithSearchFallback(
        videoId: String,
        title: String?,
        artistNames: List<String>,
        originalDurationSeconds: Int?,
        audioQuality: AudioQuality,
        connectivityManager: ConnectivityManager,
        contentHints: ContentHints = ContentHints(),
        allowBoundedRange: Boolean = true,
        // True when the direct stream for this id already failed to LOAD
        // (stream-client error on the retry path): the extraction itself
        // succeeded but the URL it returned is dead, so the search runs
        // even though the direct call did not fail as UNAVAILABLE. Set by
        // MusicService.handleStreamClientError. When a candidate is found
        // it is played exactly like the UNAVAILABLE case; when none passes,
        // the direct stream is returned unchanged.
        forceSearchFallback: Boolean = false,
    ): Result<PlaybackWithFallback> {
        val first =
            playerResponseForPlayback(
                videoId,
                null,
                audioQuality,
                connectivityManager,
                contentHints,
                allowBoundedRange,
            )
        if (first.isSuccess && !forceSearchFallback) return first.map { PlaybackWithFallback(it, null) }
        val error = first.exceptionOrNull()
        val unavailable =
            error is StreamResolveException && error.reason == StreamResolveException.Reason.UNAVAILABLE ||
                error is IllegalArgumentException
        if (first.isFailure && !unavailable) return first.map { PlaybackWithFallback(it, null) }
        val cleanTitle = title?.trim().orEmpty()
        if (cleanTitle.isBlank()) return first.map { PlaybackWithFallback(it, null) }
        // Which failure brought us here: a resolve-time UNAVAILABLE, or a
        // load-time dead URL with a direct stream in hand.
        val trigger = if (unavailable) "UNAVAILABLE" else "load-failed"
        searchFallbackReplacements[videoId]?.let { cached ->
            PlaybackLog.log(
                "search-fallback",
                "$trigger $videoId ($cleanTitle) retrying cached replacement ${cached.id} (${cached.title})",
            )
            val cachedResult = playerResponseForPlayback(
                cached.id,
                null,
                audioQuality,
                connectivityManager,
                contentHints,
                allowBoundedRange,
            )
            if (cachedResult.isSuccess) return cachedResult.map { PlaybackWithFallback(it, cached) }
            searchFallbackReplacements.remove(videoId, cached)
            return first.map { PlaybackWithFallback(it, null) }
        }
        if (videoId in searchFallbackMisses) return first.map { PlaybackWithFallback(it, null) }
        val replacement =
            try {
                findReplacement(videoId, cleanTitle, artistNames, originalDurationSeconds)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
            } ?: run {
                searchFallbackMisses.add(videoId)
                PlaybackLog.log("search-fallback", "$trigger $videoId ($cleanTitle): no candidate passed safeguards")
                return first.map { PlaybackWithFallback(it, null) }
            }
        searchFallbackReplacements[videoId] = replacement
        PlaybackLog.log("search-fallback", "$trigger $videoId ($cleanTitle) -> ${replacement.id} (${replacement.title})")
        Timber.tag(TAG).i("Search fallback for $videoId: ${replacement.id}")
        val replacementResult =
            playerResponseForPlayback(
                replacement.id,
                null,
                audioQuality,
                connectivityManager,
                contentHints,
                allowBoundedRange,
            )
        if (replacementResult.isSuccess) return replacementResult.map { PlaybackWithFallback(it, replacement) }
        // The replacement's own extraction failed. When the direct stream
        // exists (load-failed trigger), keep it: the player fails exactly
        // as it does today, no worse. When there is no direct stream
        // (UNAVAILABLE trigger), the replacement's failure is the error.
        if (first.isSuccess) {
            searchFallbackReplacements.remove(videoId, replacement)
            PlaybackLog.log(
                "search-fallback",
                "load-failed $videoId ($cleanTitle): replacement ${replacement.id} failed to extract, keeping direct stream",
            )
            return first.map { PlaybackWithFallback(it, null) }
        }
        return replacementResult.map { PlaybackWithFallback(it, replacement) }
    }

    /**
     * The replacement SongItem previously found for [videoId], if any. Lets the
     * resolver swap the queue item to the replacement even when the stream is
     * served from a cache and no fresh extraction runs.
     */
    fun fallbackReplacementFor(videoId: String): SongItem? = searchFallbackReplacements[videoId]

    private suspend fun findReplacement(
        videoId: String,
        title: String,
        artistNames: List<String>,
        originalDurationSeconds: Int?,
    ): SongItem? {
        val query = (listOf(title) + artistNames).joinToString(" ").trim()
        val result = YouTube.search(query, YouTube.SearchFilter.FILTER_SONG).getOrNull() ?: return null
        val wantTitle = normalizeForMatch(title)
        val wantArtists = artistNames.map(::normalizeForMatch).filter { it.isNotBlank() }
        val originalDuration = originalDurationSeconds?.takeIf { it > 0 }
        for (item in result.items) {
            val song = item as? SongItem ?: continue
            if (song.id == videoId) continue
            val gotTitle = normalizeForMatch(song.title)
            if (gotTitle != wantTitle && !gotTitle.contains(wantTitle) && !wantTitle.contains(gotTitle)) continue
            if (isVariantTitle(song.title)) continue
            if (wantArtists.isNotEmpty()) {
                val gotArtists = song.artists.map { normalizeForMatch(it.name) }
                val allArtistsMatch =
                    wantArtists.all { want ->
                        gotArtists.any { got -> got == want || got.contains(want) || want.contains(got) }
                    }
                if (!allArtistsMatch) continue
            }
            if (originalDuration != null) {
                // Both durations are seconds: SongEntity.duration and
                // SongItem.duration (PageHelper.extractDuration + parseTime).
                // A candidate whose duration is unknown cannot be verified,
                // so it is rejected rather than played on trust.
                val candidateDuration = song.duration ?: continue
                if (kotlin.math.abs(candidateDuration - originalDuration) > SEARCH_FALLBACK_DURATION_TOLERANCE_SECONDS) continue
            }
            return song
        }
        return null
    }

    /** True when the raw title marks the track as a different version (a live, remix, cover, sped-up, ... take). */
    private fun isVariantTitle(rawTitle: String): Boolean {
        val lower = rawTitle.lowercase()
        if (VARIANT_PHRASES.any { lower.contains(it) }) return true
        val tokens =
            lower
                .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
                .trim()
                .split(Regex("\\s+"))
                .filter { it.isNotBlank() }
        return tokens.any { it in VARIANT_WORDS }
    }

    private fun normalizeForMatch(text: String): String =
        text
            .lowercase()
            .replace(Regex("\\([^)]*\\)|\\[[^]]*\\]"), " ")
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")

    internal fun markStreamClientFailed(
        videoId: String,
        clientName: String,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        streamClientFailures.compute(videoId) { _, failures ->
            FailedStreamClients(failures?.clientNames.orEmpty() + clientName, nowMs)
        }
    }

    fun clearStreamClientFailures() {
        streamClientFailures.clear()
    }

    suspend fun refreshAfterStreamRejection(): Boolean = bundle().cipherService.refreshAfterStreamRejection()

    internal fun failedStreamClients(
        videoId: String,
        nowMs: Long = System.currentTimeMillis(),
    ): Set<String> {
        val failures = streamClientFailures[videoId] ?: return emptySet()
        if ((nowMs - failures.failedAtMs) !in 0 until STREAM_CLIENT_FAILURE_TTL_MS) {
            streamClientFailures.remove(videoId, failures)
            return emptySet()
        }
        return failures.clientNames
    }

    private suspend fun bundle(): ExtractionBundle {
        val transport = YouTube.extractionTransport()
        currentBundle?.takeIf { it.transportGeneration == transport.generation }?.let { return it }
        return bundleMutex.withLock {
            val latestTransport = YouTube.extractionTransport()
            currentBundle?.takeIf { it.transportGeneration == latestTransport.generation }?.let { return@withLock it }
            try {
                currentBundle?.cipherService?.dispose()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                logger.log(
                    com.metrolist.innertubex.InnerTubeLogEvent(
                        level = InnerTubeLogLevel.WARN,
                        tag = TAG,
                        message = "old cipher disposal failed",
                        details = mapOf("exceptionType" to (error::class.simpleName ?: "unknown")),
                    ),
                )
            }

            val remoteStore = RemotePlayerConfigStore(latestTransport.httpClient, configRepository, logger)
            val cipherService = YouTubeCipherService(latestTransport.httpClient, remoteStore, logger)
            val extractor =
                InnerTubeExtractor(
                    configParser =
                        YtConfigParserImpl(
                            latestTransport.httpClient,
                            latestTransport.innerTube,
                            remoteStore,
                            logger,
                        ).withEmbeddedConfigFallback(),
                    cipherService = cipherService,
                    innerTube = latestTransport.innerTube,
                    tokenProvider = tokenProvider,
                    logger = logger,
                )
            ExtractionBundle(latestTransport.generation, cipherService, extractor).also { currentBundle = it }
        }
    }

    private val configRepository: PlayerConfigRepository by lazy {
        AndroidPlayerConfigRepository(requireNotNull(applicationContext) { "InnerTubeXPlayer is not initialized" })
    }

    private val poTokenGenerator: PoTokenGenerator by lazy {
        PoTokenGenerator(requireNotNull(applicationContext) { "InnerTubeXPlayer is not initialized" })
    }

    private val tokenProvider =
        object : TokenProvider {
            override val capabilities =
                TokenProviderCapabilities(
                    providers = setOf(PoTokenProviderKind.WEB_BOTGUARD),
                    usesWebView = true,
                )

            override suspend fun getPoToken(
                videoId: String,
                visitorData: String,
                cookie: String?,
            ): PoTokenResult? =
                poTokenGenerator.getWebClientPoToken(videoId, visitorData)?.let { token ->
                    PoTokenResult(
                        playerRequestToken = token.playerRequestPoToken,
                        streamingDataToken = token.streamingDataPoToken,
                        visitorData = visitorData,
                    )
                }

            override suspend fun close() {
                poTokenGenerator.close()
            }
        }

    private val logger =
        InnerTubeLogger { event ->
            val details = event.details.entries.joinToString(prefix = " [", postfix = "]") { "${it.key}=${it.value}" }
            val message = event.message + details.takeUnless { event.details.isEmpty() }.orEmpty()
            when (event.level) {
                InnerTubeLogLevel.DEBUG -> Timber.tag(event.tag).d(message)
                InnerTubeLogLevel.INFO -> Timber.tag(event.tag).i(message)
                InnerTubeLogLevel.WARN -> Timber.tag(event.tag).w(message)
                InnerTubeLogLevel.ERROR -> Timber.tag(event.tag).e(message)
            }
        }

    class PlaybackData(
        val audioConfig: PlayerResponse.PlayerConfig.AudioConfig?,
        val videoDetails: PlayerResponse.VideoDetails?,
        val playbackTracking: PlayerResponse.PlaybackTracking?,
        val format: PlayerResponse.StreamingData.Format,
        val streamUrl: String,
        val streamExpiresInSeconds: Int,
        val streamClient: String,
        val streamHeaders: Map<String, String>,
        val requireBoundedRange: Boolean,
        val rangeChunkSizeBytes: Long,
        val useRangeChunks: Boolean,
    )

    private data class ExtractionBundle(
        val transportGeneration: Long,
        val cipherService: YouTubeCipherService,
        val extractor: InnerTubeExtractor,
    )

    private data class FailedStreamClients(
        val clientNames: Set<String>,
        val failedAtMs: Long,
    )

    private class AndroidPlayerConfigRepository(context: Context) : PlayerConfigRepository {
        private val preferences = context.getSharedPreferences("innertubex_player_config", Context.MODE_PRIVATE)

        override val enabled: Boolean = true
        override val sourceUrl: String = PLAYER_CONFIG_URL
        override val defaultSourceUrl: String = PLAYER_CONFIG_URL
        override var cachedJson: String
            get() = preferences.getString("json", "").orEmpty()
            set(value) = preferences.edit().putString("json", value).apply()
        override var cachedAtMs: Long
            get() = preferences.getLong("cached_at_ms", 0L)
            set(value) = preferences.edit().putLong("cached_at_ms", value).apply()
        override var cachedSourceUrl: String
            get() = preferences.getString("source_url", "").orEmpty()
            set(value) = preferences.edit().putString("source_url", value).apply()
        override var cachedEtag: String
            get() = preferences.getString("etag", "").orEmpty()
            set(value) = preferences.edit().putString("etag", value).apply()

        private companion object {
            const val PLAYER_CONFIG_URL =
                "https://raw.githubusercontent.com/ZemerTeam/zemer-cipher/master/library/src/main/assets/player_configs.json"
        }
    }

    internal fun YtConfigParser.withEmbeddedConfigFallback(): YtConfigParser =
        object : YtConfigParser by this {
            override suspend fun fetchConfig(
                videoId: String,
                useLoginCookies: Boolean,
            ) =
                try {
                    this@withEmbeddedConfigFallback.fetchConfig(videoId, useLoginCookies)
                } catch (_: IllegalStateException) {
                    this@withEmbeddedConfigFallback.fetchEmbeddedConfig(videoId, useLoginCookies = false)
                }
        }

    private fun AudioQuality.toInnerTubeX(connectivityManager: ConnectivityManager): InnerTubeXAudioQuality =
        when (this) {
            AudioQuality.HIGH -> InnerTubeXAudioQuality.HIGH
            AudioQuality.LOW -> InnerTubeXAudioQuality.LOW
            AudioQuality.AUTO ->
                if (connectivityManager.isActiveNetworkMetered) {
                    InnerTubeXAudioQuality.LOW
                } else {
                    InnerTubeXAudioQuality.AUTO
                }
        }

    private fun ExtractedStream.toPlaybackData(): PlaybackData {
        val metadata = mediaMetadata
        val tracking = playbackTracking
        val fullMimeType =
            if (codecs.isNullOrBlank()) {
                mimeType.orEmpty()
            } else {
                "${mimeType.orEmpty()}; codecs=\"$codecs\""
            }
        return PlaybackData(
            audioConfig =
                if (loudnessDb != null || perceptualLoudnessDb != null) {
                    PlayerResponse.PlayerConfig.AudioConfig(loudnessDb, perceptualLoudnessDb)
                } else {
                    null
                },
            videoDetails =
                metadata?.let {
                    PlayerResponse.VideoDetails(
                        videoId = videoId,
                        title = it.title,
                        author = it.author,
                        channelId = it.channelId.orEmpty(),
                        lengthSeconds = it.durationSeconds?.toString().orEmpty(),
                        musicVideoType = it.musicVideoType,
                        viewCount = it.viewCount,
                        thumbnail =
                            Thumbnails(
                                it.thumbnails.map { thumbnail ->
                                    Thumbnail(thumbnail.url, thumbnail.width, thumbnail.height)
                                },
                            ),
                    )
                },
            playbackTracking =
                tracking?.let {
                    PlayerResponse.PlaybackTracking(
                        videostatsPlaybackUrl =
                            it.playbackUrl?.let(PlayerResponse.PlaybackTracking::VideostatsPlaybackUrl),
                        videostatsWatchtimeUrl =
                            it.watchtimeUrl?.let(PlayerResponse.PlaybackTracking::VideostatsWatchtimeUrl),
                        atrUrl = null,
                    )
                },
            format =
                PlayerResponse.StreamingData.Format(
                    itag = itag,
                    url = audioUrl,
                    mimeType = fullMimeType,
                    bitrate = bitrate ?: 0,
                    width = null,
                    height = null,
                    contentLength = contentLengthBytes,
                    quality = "",
                    fps = null,
                    qualityLabel = null,
                    averageBitrate = bitrate,
                    audioQuality = null,
                    approxDurationMs = metadata?.durationSeconds?.times(1000)?.toString(),
                    audioSampleRate = sampleRate,
                    audioChannels = null,
                    loudnessDb = loudnessDb,
                    lastModified = null,
                    signatureCipher = null,
                    cipher = null,
                    audioTrack = null,
                ),
            streamUrl = audioUrl,
            streamExpiresInSeconds =
                expiresAt
                    ?.let { ((it.toEpochMilliseconds() - Clock.System.now().toEpochMilliseconds()) / 1000L).toInt() }
                    ?.coerceAtLeast(1)
                    ?: DEFAULT_STREAM_TTL_SECONDS,
            streamClient = clientName,
            streamHeaders = headers,
            requireBoundedRange = this.requireBoundedRange,
            rangeChunkSizeBytes = this.rangeChunkSizeBytes,
            useRangeChunks = this.useRangeChunks,
        )
    }
}
