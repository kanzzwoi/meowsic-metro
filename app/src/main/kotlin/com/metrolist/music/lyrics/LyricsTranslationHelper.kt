/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.lyrics

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.metrolist.music.db.MusicDatabase
import com.metrolist.music.db.entities.LyricsEntity
import com.metrolist.music.db.entities.SongEntity
import com.metrolist.music.api.DeepLService
import com.metrolist.music.api.DeeplFreeService
import com.metrolist.music.api.GoogleFreeService
import com.metrolist.music.api.KnzApiService
import com.metrolist.music.api.OpenRouterService
import com.metrolist.music.api.OpenRouterStreamingService
import com.metrolist.music.constants.LevelTotalExpKey
import com.metrolist.music.constants.PlainTranslatedSongIdsKey
import com.metrolist.music.extensions.isInternetConnected
import com.metrolist.music.level.levelForTotalExp
import com.metrolist.music.utils.dataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import timber.log.Timber
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * A helper class that provides AI-powered translation for lyrics.
 */
object LyricsTranslationHelper {
    private val _status = MutableStateFlow<TranslationStatus>(TranslationStatus.Idle)
    val status: StateFlow<TranslationStatus> = _status.asStateFlow()

    private val _hasActiveTranslations = MutableStateFlow(false)
    val hasActiveTranslations: StateFlow<Boolean> = _hasActiveTranslations.asStateFlow()

    /**
     * Mesin mana yang menghasilkan terjemahan yang sedang tampil: PLAIN
     * (Google Translate, tanpa key) atau AI (provider yang dipilih di
     * pengaturan). null = tidak ada terjemahan aktif. Dua toggle di menu
     * lirik membaca state ini supaya tidak pernah nyala keduanya.
     */
    enum class TranslationSource {
        PLAIN,
        AI,
    }

    private val _activeTranslationSource = MutableStateFlow<TranslationSource?>(null)
    val activeTranslationSource: StateFlow<TranslationSource?> = _activeTranslationSource.asStateFlow()

    private val _manualTrigger = MutableSharedFlow<TranslationSource>(extraBufferCapacity = 1)
    val manualTrigger: SharedFlow<TranslationSource> = _manualTrigger.asSharedFlow()

    private val _clearTranslationsTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val clearTranslationsTrigger: SharedFlow<Unit> = _clearTranslationsTrigger.asSharedFlow()

    private var translationJob: kotlinx.coroutines.Job? = null
    private var isCompositionActive = true

    // Job terjemahan jalan di scope sendiri, bukan scope composable:
    // menutup lirik di tengah proses sebelumnya membatalkan job dan
    // hasilnya tidak pernah tersimpan, jadi terjemahan terasa "ke-reset"
    // tiap dibuka lagi. Sekarang prosesnya selesai dan tersimpan ke DB
    // walau lirik ditutup.
    private val translationScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    // Lagu yang terjemahannya sedang ditampilkan. Hasil terjemahan lagu
    // lama yang selesai belakangan tetap disimpan ke DB, tapi tidak boleh
    // menyalakan toggle/status untuk lagu yang sekarang tampil.
    @Volatile
    private var latestTranslationSongId: String? = null

    // Cache translations in memory to avoid redundant API calls during a session
    private val translationCache = ConcurrentHashMap<String, List<String>>()

    // Catatan mesin per lagu ditulis dari scope sendiri (fire-and-forget):
    // onSuccess Result bukan suspend lambda, jadi edit DataStore tidak
    // bisa dipanggil langsung dari sana.
    private val recordScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    /**
     * Ingat mesin terjemahan per lagu (tanpa ubah skema DB): lagu yang
     * terakhir diterjemahkan biasa dicatat id-nya, lagu yang terakhir
     * diterjemahkan AI dihapus dari catatan. Dipakai loadTranslationsFromDatabase
     * untuk menyalakan toggle yang benar saat lagu dibuka lagi.
     */
    private fun recordTranslationSource(context: Context, songId: String, source: TranslationSource) {
        if (songId.isBlank()) return
        recordScope.launch {
            try {
                context.dataStore.edit { prefs ->
                    val current = prefs[PlainTranslatedSongIdsKey] ?: emptySet()
                    prefs[PlainTranslatedSongIdsKey] =
                        if (source == TranslationSource.PLAIN) current + songId else current - songId
                }
            } catch (e: Exception) {
                Timber.e(e, "Failed to record translation source")
            }
        }
    }

    // Map of language codes to full names for better AI understanding
    private val LanguageCodeToName = mapOf(
        "en" to "English",
        "es" to "Spanish",
        "fr" to "French",
        "de" to "German",
        "it" to "Italian",
        "pt" to "Portuguese",
        "ru" to "Russian",
        "ja" to "Japanese",
        "ko" to "Korean",
        "zh" to "Chinese",
        "ar" to "Arabic",
        "hi" to "Hindi",
        "bn" to "Bengali",
        "pa" to "Punjabi",
        "tr" to "Turkish",
        "vi" to "Vietnamese",
        "th" to "Thai",
        "id" to "Indonesian",
        "pl" to "Polish",
        "nl" to "Dutch",
        "sv" to "Swedish",
        "uk" to "Ukrainian"
    )

    fun setCompositionActive(active: Boolean) {
        isCompositionActive = active
    }

    fun triggerManualTranslation(source: TranslationSource = TranslationSource.AI) {
        _manualTrigger.tryEmit(source)
    }

    fun triggerClearTranslations() {
        _clearTranslationsTrigger.tryEmit(Unit)
        _hasActiveTranslations.value = false
        _activeTranslationSource.value = null
        // Hapus juga cache memori: kalau tidak, terjemahan berikutnya (atau
        // "Muat ulang") langsung memakai cache lama tanpa fetch ulang — dan
        // translateLyrics malah menulis cache itu kembali ke DB. Sampah dari
        // satu respons model yang gagal pun jadi hidup selamanya selama sesi.
        translationCache.clear()
    }

    fun clearTranslations(lyrics: LyricsEntity): LyricsEntity {
        return lyrics.copy(
            translatedLyrics = "",
            translationLanguage = "",
            translationMode = ""
        )
    }

    fun cancelTranslation() {
        // Sengaja TIDAK membatalkan job: terjemahan yang sedang jalan
        // harus selesai dan tersimpan walau view lirik ditutup. Yang
        // dibersihkan hanya status chip yang bisa nyangkut.
        // View lirik sudah tidak ada: reset juga status Success supaya
        // chip "Lirik diterjemahkan" tidak beku. Sebelumnya hanya
        // Translating yang di-reset, jadi kalau job ke-cancel di dalam
        // jendela delay(3000) auto-hide, status tertahan di Success
        // dan chip nyangkut selamanya saat lirik dibuka lagi.
        // Error ikut di-reset: kartu merah punya masalah yang sama —
        // tanpa ini, error dari lagu sebelumnya tetap nongol saat
        // lirik dibuka lagi, karena tidak ada yang mengubah status
        // Error menjadi Idle.
        if (_status.value is TranslationStatus.Translating ||
            _status.value is TranslationStatus.Success ||
            _status.value is TranslationStatus.Error
        ) {
            _status.value = TranslationStatus.Idle
        }
    }

    private fun getCacheKey(text: String, mode: String, targetLanguage: String, systemPrompt: String = ""): String {
        // Prompt custom WAJIB ikut kunci cache. Tanpa itu, ganti prompt
        // tidak pernah berpengaruh: lagu yang sama selalu kena cache hasil
        // prompt lama dan API tidak pernah dipanggil lagi.
        return "${text.hashCode()}_${mode}_${targetLanguage}_${systemPrompt.hashCode()}"
    }

    /**
     * True kalau kegagalan ini soal konektivitas (offline, DNS gagal, dsb),
     * bukan soal kredensial/kuota — yang seperti itu tidak perlu ditampilkan
     * sebagai kartu error merah di atas lirik.
     */
    private fun isNetworkError(error: Throwable): Boolean {
        var cause: Throwable? = error
        while (cause != null) {
            if (cause is IOException) return true
            cause = cause.cause
        }
        val message = error.message.orEmpty()
        return NETWORK_ERROR_MARKERS.any { message.contains(it, ignoreCase = true) }
    }

    private val NETWORK_ERROR_MARKERS = listOf(
        "Unable to resolve host",
        "No address associated with hostname",
        "Network is unreachable",
        "Connection refused",
        "Connection reset",
        "Failed to connect",
        "timed out",
    )

    /**
     * Attempts to parse partial translation content from the AI.
     * This allows updating the UI progressively during streaming.
     */
    private fun tryParsePartialTranslation(content: String, expectedLines: Int): List<String> {
        // AI usually returns lines separated by newlines or numbered lists
        val lines = content.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            // Remove common AI formatting like "1. ", "Line 1: ", etc.
            .map { line ->
                line.replace(Regex("^\\d+\\.\\s*"), "")
                    .replace(Regex("^Line\\s+\\d+:\\s*", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("^-\\s*"), "")
            }
        
        return lines
    }

    fun loadTranslationsFromDatabase(
        lyrics: List<LyricsEntry>,
        lyricsEntity: LyricsEntity?,
        targetLanguage: String,
        mode: String,
        plainTranslatedSongIds: Set<String> = emptySet(),
    ) {
        if (lyricsEntity == null || lyricsEntity.translatedLyrics.isNullOrBlank()) {
            _hasActiveTranslations.value = false
            _activeTranslationSource.value = null
            lyrics.forEach { it.translatedTextFlow.value = null }
            return
        }
        
        // Bahasa harus cocok (kalau tercatat). Mode yang beda jangan
        // membuat terjemahan tersimpan hilang dari tampilan: mode cuma
        // gaya, dan user yang ganti mode di pengaturan tetap berhak
        // melihat terjemahan yang sudah dibuat sampai dia menerjemahkan
        // ulang sendiri. Ini salah satu jalur "besoknya hilang": cache
        // memori sudah kosong setelah app restart, lalu pemuatan dari DB
        // ditolak gara-gara mode.
        if (lyricsEntity.translationLanguage.isNotBlank() &&
            lyricsEntity.translationLanguage != targetLanguage
        ) {
            _hasActiveTranslations.value = false
            _activeTranslationSource.value = null
            lyrics.forEach { it.translatedTextFlow.value = null }
            return
        }
        
        latestTranslationSongId = lyricsEntity.id
        val translatedLines = lyricsEntity.translatedLyrics.split("\n")
        val nonEmptyEntries = lyrics.filter { it.text.isNotBlank() }

        // Terapkan sebanyak yang ada. Sebelumnya kalau jumlah baris
        // terjemahan lebih sedikit dari baris lirik sekarang (mis. lirik
        // di-upgrade ke versi per kata dengan baris background tambahan),
        // terjemahan tersimpan tidak dipasang sama sekali dan terlihat
        // hilang padahal ada di DB.
        if (translatedLines.isNotEmpty()) {
            var transIndex = 0
            var applied = false
            lyrics.forEach { entry ->
                if (entry.text.isNotBlank() && transIndex < translatedLines.size) {
                    // Terjemahan kosong ("") jangan dipasang: UI menampilkannya
                    // sebagai "()" — baris tanpa terjemahan harus tetap null.
                    val translation = translatedLines[transIndex]
                    if (translation.isNotBlank()) {
                        entry.translatedTextFlow.value = translation
                        applied = true
                    }
                    transIndex++
                }
            }

            // Also cache them
            val fullText = nonEmptyEntries.joinToString("\n") { it.text }
            val cacheKey = getCacheKey(fullText, mode, targetLanguage)
            translationCache[cacheKey] = translatedLines
            _hasActiveTranslations.value = applied
            // Sumbernya ditebak dari catatan per lagu, bukan selalu AI:
            // terjemahan tersimpan tidak membawa info mesinnya, dan pemuatan
            // ulang inilah yang sebelumnya membalik toggle biasa yang baru
            // ditekan menjadi AI (upsert translateLyrics memicu LaunchedEffect
            // di lyrics view). Catatan diperbarui sebelum DB disimpan, jadi
            // pemuatan ulang langsung menurunkan sumber yang benar.
            _activeTranslationSource.value =
                if (!applied) {
                    null
                } else if (lyricsEntity.id in plainTranslatedSongIds) {
                    TranslationSource.PLAIN
                } else {
                    TranslationSource.AI
                }
        }
    }

    fun translateLyrics(
        lyrics: List<LyricsEntry>,
        targetLanguage: String,
        apiKey: String,
        baseUrl: String,
        model: String,
        mode: String,
        scope: CoroutineScope,
        context: Context,
        provider: String = "OpenRouter",
        deeplApiKey: String = "",
        deeplFormality: String = "default",
        useStreaming: Boolean = true,
        songId: String = "",
        database: MusicDatabase? = null,
        systemPrompt: String = "",
        source: TranslationSource = TranslationSource.AI,
    ) {
        translationJob?.cancel()
        latestTranslationSongId = songId.ifBlank { null }
        _status.value = TranslationStatus.Translating

        // Terjemahan lama TIDAK dibersihkan di awal: kalau prosesnya gagal
        // (offline, provider error, level terkunci), terjemahan yang sudah
        // tampil + tersimpan harus tetap ada. Baris diganti hanya saat
        // hasil baru benar-benar datang (cache/streaming/sukses).

        translationJob =
            translationScope.launch {
                try {
                    // Validate inputs — provider gratis (Google/DeepLFree/KNZAPI) tidak butuh key
                    val effectiveApiKey = if (provider == "DeepL") deeplApiKey else apiKey
                    val isKeylessProvider = provider == "Google" || provider == "DeepLFree" || provider == "KNZAPI"
                    if (!isKeylessProvider && effectiveApiKey.isBlank()) {
                        _status.value = TranslationStatus.Error(context.getString(com.metrolist.music.R.string.ai_error_api_key_required))
                        return@launch
                    }

                    if (lyrics.isEmpty()) {
                        _status.value = TranslationStatus.Error(context.getString(com.metrolist.music.R.string.ai_error_no_lyrics))
                        return@launch
                    }

                    // Filter out empty lines and keep track of their indices
                    val nonEmptyEntries =
                        lyrics.mapIndexedNotNull { index, entry ->
                            if (entry.text.isNotBlank()) index to entry else null
                        }

                    if (nonEmptyEntries.isEmpty()) {
                        _status.value = TranslationStatus.Error(context.getString(com.metrolist.music.R.string.ai_error_lyrics_empty))
                        return@launch
                    }

                    // Create text from non-empty lines only
                    val fullText = nonEmptyEntries.joinToString("\n") { it.second.text }

                    // Check cache first
                    val cacheKey = getCacheKey(fullText, mode, targetLanguage, systemPrompt)
                    val cachedTranslations = translationCache[cacheKey]
                    if (cachedTranslations != null && cachedTranslations.size >= nonEmptyEntries.size) {
                        // Use cached translations
                        var applied = false
                        nonEmptyEntries.forEachIndexed { idx, (originalIndex, _) ->
                            if (idx < cachedTranslations.size) {
                                val translation = cachedTranslations[idx]
                                if (translation.isNotBlank()) {
                                    lyrics[originalIndex].translatedTextFlow.value = translation
                                    applied = true
                                }
                            }
                        }
                        _hasActiveTranslations.value = applied
                        _activeTranslationSource.value = if (applied) source else null
                        _status.value = TranslationStatus.Success

                        // Catat mesinnya sebelum menyimpan ke DB (lihat recordTranslationSource).
                        if (applied) recordTranslationSource(context, songId, source)

                        // Persist cached translations to DB so loadTranslationsFromDatabase can't
                        // overwrite them with a stale empty entity (e.g. after an untranslate race).
                        if (songId.isNotBlank() && database != null) {
                            try {
                                // Lirik transient (YouTube Music/Subtitle)
                                // memang tidak disimpan (keputusan Kanz),
                                // jadi terjemahannya juga tidak dipersist.
                                val currentLyrics = database.lyrics(songId).first()
                                if (currentLyrics != null && currentLyrics.translatedLyrics.isNullOrBlank()) {
                                    // Langsung (thread IO), bukan database.query
                                    // async: status sukses tidak boleh mendahului
                                    // tulisan DB-nya.
                                    database.upsert(
                                        currentLyrics.copy(
                                            translatedLyrics = cachedTranslations.joinToString("\n"),
                                            translationLanguage = targetLanguage,
                                            translationMode = mode,
                                        ),
                                    )
                                }
                            } catch (e: Exception) {
                                Timber.e(e, "Failed to persist cached translations to database")
                            }
                        }

                        delay(3000)
                        if (_status.value is TranslationStatus.Success) {
                            _status.value = TranslationStatus.Idle
                        }
                        return@launch
                    }

                    // Offline: jangan panggil provider sama sekali. Terjemahan
                    // itu best-effort; lirik asli tetap tampil tanpa kartu error.
                    // (Cek di sini, setelah cache — terjemahan yang sudah
                    // tersimpan tetap dipakai saat offline.)
                    if (!context.isInternetConnected()) {
                        _status.value = TranslationStatus.Idle
                        return@launch
                    }

                    // Validate language for all modes
                    if (targetLanguage.isBlank()) {
                        _status.value = TranslationStatus.Error(context.getString(com.metrolist.music.R.string.ai_error_language_required))
                        return@launch
                    }

                    // Convert language code to full language name for better AI understanding
                    val fullLanguageName =
                        LanguageCodeToName[targetLanguage]
                            ?: try {
                                Locale.forLanguageTag(targetLanguage).displayLanguage.takeIf { it.isNotBlank() && it != targetLanguage }
                            } catch (e: Exception) {
                                null
                            }
                            ?: targetLanguage

                    val result =
                        if (provider == "DeepLFree") {
                            Timber.d("Using DeepL free (mobile endpoint), fallback Google")
                            DeeplFreeService.translate(
                                text = fullText,
                                targetLanguage = targetLanguage,
                            )
                        } else if (provider == "KNZAPI") {
                            // KNZAPI hanya untuk level 50 ke atas — dicek di sini
                            // juga (bukan cuma di picker) supaya level yang turun
                            // (mis. habis restore backup) langsung menghentikan
                            // pemakaian provider ini.
                            val level = levelForTotalExp(context.dataStore.data.first()[LevelTotalExpKey] ?: 0L)
                            if (level < KnzApiService.KNZAPI_MIN_LEVEL) {
                                _status.value = TranslationStatus.Error(context.getString(com.metrolist.music.R.string.ai_error_knzapi_level_locked))
                                return@launch
                            }
                            Timber.d("Using KNZAPI for translation")
                            KnzApiService.translate(
                                text = fullText,
                                targetLanguage = fullLanguageName,
                                mode = mode,
                                customSystemPrompt = systemPrompt,
                            )
                        } else if (provider == "Google") {
                            Timber.d("Using Google free translation")
                            GoogleFreeService.translate(
                                text = fullText,
                                targetLanguage = targetLanguage,
                            )
                        } else if (provider == "DeepL") {
                            Timber.d("Using DeepL for translation")
                            // DeepL only supports translation mode
                            DeepLService.translate(
                                text = fullText,
                                targetLanguage = targetLanguage,
                                apiKey = deeplApiKey,
                                formality = deeplFormality,
                            )
                        } else if (useStreaming && provider != "Custom") {
                            Timber.d("Using streaming for translation with provider: $provider")
                            // Use streaming for supported providers
                            var translatedLines: List<String>? = null
                            var hasError = false
                            var errorMessage = ""
                            val contentAccumulator = StringBuilder()

                            OpenRouterStreamingService
                                .streamTranslation(
                                    text = fullText,
                                    targetLanguage = fullLanguageName,
                                    apiKey = apiKey,
                                    baseUrl = baseUrl,
                                    model = model,
                                    mode = mode,
                                    customSystemPrompt = systemPrompt,
                                ).collect { chunk ->
                                    Timber.v("Received streaming chunk: $chunk")
                                    when (chunk) {
                                        is OpenRouterStreamingService.StreamChunk.Content -> {
                                            // Accumulate content for progressive parsing
                                            contentAccumulator.append(chunk.text)

                                            // Try to parse partial content and update UI progressively
                                            val partialContent = contentAccumulator.toString()
                                            val partialResult = tryParsePartialTranslation(partialContent, nonEmptyEntries.size)
                                            if (partialResult.isNotEmpty()) {
                                                // Update lyrics with partial translations as they become available
                                                partialResult.forEachIndexed { idx, translation ->
                                                    if (idx < nonEmptyEntries.size && translation.isNotBlank()) {
                                                        val originalIndex = nonEmptyEntries[idx].first
                                                        lyrics[originalIndex].translatedTextFlow.value = translation
                                                    }
                                                }
                                                _status.value = TranslationStatus.Translating
                                            }
                                        }

                                        is OpenRouterStreamingService.StreamChunk.Complete -> {
                                            Timber.d("Streaming complete with ${chunk.translatedLines.size} lines")
                                            translatedLines = chunk.translatedLines
                                        }

                                        is OpenRouterStreamingService.StreamChunk.Error -> {
                                            Timber.e("Streaming error: ${chunk.message}")
                                            hasError = true
                                            errorMessage = chunk.message
                                        }
                                    }
                                }

                            Timber.d("Streaming collection complete. hasError=$hasError, translatedLines=${translatedLines?.size}")
                            if (hasError) {
                                Result.failure(Exception(errorMessage))
                            } else if (translatedLines != null) {
                                Result.success(translatedLines)
                            } else {
                                Result.failure(Exception("No translation received"))
                            }
                        } else {
                            Timber.d("Using non-streaming for translation")
                            // Use non-streaming for Custom provider or when streaming is disabled
                            OpenRouterService.translate(
                                text = fullText,
                                targetLanguage = fullLanguageName,
                                apiKey = apiKey,
                                baseUrl = baseUrl,
                                model = model,
                                mode = mode,
                                customSystemPrompt = systemPrompt,
                            )
                        }

                    result
                        .onSuccess { translatedLines ->
                            // View lirik boleh sudah ditutup: hasil tetap
                            // di-cache + disimpan ke DB. Hanya status UI
                            // yang dijaga supaya tidak menyalakan toggle
                            // lagu lain.
                            val isLatestSong = songId.isBlank() || latestTranslationSongId == songId

                            // Cache the translations
                            val cacheKey = getCacheKey(fullText, mode, targetLanguage, systemPrompt)
                            translationCache[cacheKey] = translatedLines

                            // Catat mesinnya sebelum menyimpan ke DB: pemuatan ulang
                            // yang dipicu upsert langsung menurunkan sumber yang benar.
                            if (translatedLines.any { it.isNotBlank() }) {
                                recordTranslationSource(context, songId, source)
                            }

                            // Save to database if songId is provided
                            if (songId.isNotBlank() && database != null) {
                                try {
                                    val currentLyrics = database.lyrics(songId).first()
                                    if (currentLyrics != null) {
                                        database.upsert(
                                            currentLyrics.copy(
                                                translatedLyrics = translatedLines.joinToString("\n"),
                                                translationLanguage = targetLanguage,
                                                translationMode = mode,
                                            ),
                                        )
                                    }
                                } catch (e: Exception) {
                                    Timber.e(e, "Failed to save translated lyrics to database")
                                }
                            }

                            // Map translations back to original non-empty entries only
                            val expectedCount = nonEmptyEntries.size

                            when {
                                translatedLines.size >= expectedCount -> {
                                    // Perfect match or more - map to non-empty entries
                                    var applied = false
                                    nonEmptyEntries.forEachIndexed { idx, (originalIndex, _) ->
                                        val translation = translatedLines[idx]
                                        if (translation.isNotBlank()) {
                                            lyrics[originalIndex].translatedTextFlow.value = translation
                                            applied = true
                                        }
                                    }
                                    if (isLatestSong) {
                                        _hasActiveTranslations.value = applied
                                        _activeTranslationSource.value = if (applied) source else null
                                        _status.value = TranslationStatus.Success
                                    }
                                }

                                translatedLines.size < expectedCount -> {
                                    // Fewer translations than expected - map what we have
                                    var applied = false
                                    translatedLines.forEachIndexed { idx, translation ->
                                        if (idx < nonEmptyEntries.size && translation.isNotBlank()) {
                                            val originalIndex = nonEmptyEntries[idx].first
                                            lyrics[originalIndex].translatedTextFlow.value = translation
                                            applied = true
                                        }
                                    }
                                    if (isLatestSong) {
                                        _hasActiveTranslations.value = applied
                                        _activeTranslationSource.value = if (applied) source else null
                                        _status.value = TranslationStatus.Success
                                    }
                                }
                            }

                            // Auto-hide success message after 3 seconds.
                            // Tanpa guard isCompositionActive: flag itu milik
                            // bersama dua lyrics view, jadi bisa false saat
                            // delay berakhir padahal chip masih tampil.
                            delay(3000)
                            if (_status.value is TranslationStatus.Success) {
                                _status.value = TranslationStatus.Idle
                            }
                        }
                        .onFailure { error ->
                            if (!isCompositionActive) {
                                return@onFailure
                            }

                            // Gagal koneksi (mis. offline): diam saja, jangan
                            // tampilkan pesan error mentah di atas lirik.
                            if (isNetworkError(error)) {
                                _status.value = TranslationStatus.Idle
                                return@onFailure
                            }

                            val errorMessage = error.message ?: context.getString(com.metrolist.music.R.string.ai_error_unknown)

                            // Show error in UI
                            _status.value = TranslationStatus.Error(errorMessage)

                            // Kartu error merah jangan nyangkut: sembunyikan
                            // sendiri setelah 5 detik, seperti Success (3 detik).
                            // Sebelumnya tidak ada yang mengubah status Error
                            // menjadi Idle, jadi kartunya nempel selamanya —
                            // bahkan sampai lagu berikutnya — sampai user
                            // menekan terjemah lagi secara manual.
                            delay(5000)
                            if (_status.value is TranslationStatus.Error) {
                                _status.value = TranslationStatus.Idle
                            }
                        }
                } catch (e: Exception) {
                    // Ignore cancellation exceptions or if composition is no longer active
                    if (e !is kotlinx.coroutines.CancellationException && isCompositionActive) {
                        // Gagal koneksi (mis. jaringan putus di tengah jalan):
                        // diam saja, jangan tampilkan pesan error mentah.
                        if (isNetworkError(e)) {
                            _status.value = TranslationStatus.Idle
                        } else {
                            val errorMessage = e.message ?: context.getString(com.metrolist.music.R.string.ai_error_translation_failed)
                            _status.value = TranslationStatus.Error(errorMessage)

                            // Sama seperti di onFailure: jangan biarkan kartu
                            // error nyangkut selamanya.
                            delay(5000)
                            if (_status.value is TranslationStatus.Error) {
                                _status.value = TranslationStatus.Idle
                            }
                        }
                    }
                }
            }
    }

    sealed class TranslationStatus {
        data object Idle : TranslationStatus()
        data object Translating : TranslationStatus()
        data object Success : TranslationStatus()
        data class Error(val message: String) : TranslationStatus()
    }
}
