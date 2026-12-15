/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.component

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import android.text.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.metrolist.music.LocalDatabase
import com.metrolist.music.LocalListenTogetherManager
import com.metrolist.music.LocalPlayerConnection
import com.metrolist.music.R
import com.metrolist.music.constants.AiProviderKey
import com.metrolist.music.constants.LyricsBlurKey
import com.metrolist.music.constants.LyricsThumbnailTopKey
import com.metrolist.music.constants.AiSystemPromptKey
import com.metrolist.music.constants.DeeplApiKey
import com.metrolist.music.constants.DeeplFormalityKey
import com.metrolist.music.constants.LyricsClickKey
import com.metrolist.music.constants.LyricsRomanizeAsMainKey
import com.metrolist.music.constants.LyricsRomanizeCyrillicByLineKey
import com.metrolist.music.constants.LyricsRomanizeList
import com.metrolist.music.constants.LyricsTextPositionKey
import com.metrolist.music.constants.OpenRouterApiKey
import com.metrolist.music.constants.OpenRouterBaseUrlKey
import com.metrolist.music.constants.OpenRouterDefaultBaseUrl
import com.metrolist.music.constants.OpenRouterDefaultModel
import com.metrolist.music.constants.OpenRouterModelKey
import com.metrolist.music.constants.PlainTranslatedSongIdsKey
import com.metrolist.music.constants.PlayerBackgroundStyle
import com.metrolist.music.constants.PlayerBackgroundStyleKey
import com.metrolist.music.constants.RespectAgentPositioningKey
import com.metrolist.music.constants.ShowIntervalIndicatorKey
import com.metrolist.music.constants.TranslateLanguageKey
import com.metrolist.music.constants.TranslateModeKey
import com.metrolist.music.db.entities.LyricsEntity.Companion.LYRICS_NOT_FOUND
import com.metrolist.music.lyrics.LyricsEntry
import com.metrolist.music.lyrics.LyricsTranslationHelper
import com.metrolist.music.lyrics.LyricsUtils.findActiveLineIndices
import com.metrolist.music.lyrics.LyricsUtils.findCurrentLineIndex
import com.metrolist.music.lyrics.lyricsTextLooksSynced
import com.metrolist.music.ui.component.shimmer.ShimmerHost
import com.metrolist.music.ui.component.shimmer.TextPlaceholder
import com.metrolist.music.ui.screens.settings.LyricsPosition
import com.metrolist.music.ui.screens.settings.defaultList
import com.metrolist.music.ui.utils.fadingEdge
import com.metrolist.music.utils.ComposeToImage
import com.metrolist.music.utils.rememberEnumPreference
import com.metrolist.music.utils.rememberPreference
import com.metrolist.music.viewmodels.LyricsViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val LYRICS_ANCHOR_RATIO = 0.5f
private val LYRICS_ITEM_FALLBACK_HEIGHT_DP = 68.dp
private val LYRICS_ITEM_GAP_DP = 16.dp
private val LYRICS_FADE_TOP_DP = 130.dp
private val LYRICS_FADE_BOTTOM_DP = 160.dp
private const val LYRICS_PREVIEW_TIME = 8000L

// Geser lebih dulu sebelum baris berikutnya dinyanyikan: jangkar pindah
// selama jeda sunyi antara kata terakhir baris sekarang dan kata pertama
// baris berikutnya (dibatasi 350-500ms), jadi daftar sudah bergerak
// sebelum liriknya mulai. Animasi transisinya sendiri tetap yang lama.
// Konstanta Metrolist (LyricsRetiming.kt): look-ahead 500ms + stagger
// lead 160ms, durasi scroll maks 450ms, spring zeta dinamis 0.73-0.85
// tergantung jarak antar baris.
private const val LYRICS_SCROLL_LEAD_MIN_MS = 500L
private const val LYRICS_SCROLL_LEAD_MAX_MS = 660L

// Lirik per kalimat: nyala baris aktif dimajukan sebesar durasi animasi
// terangnya (tween alpha 250ms di LyricsLine), supaya baris sudah terang
// penuh tepat saat mulai dinyanyikan — bukan baru mulai menyala saat itu
// lalu terang penuh 250ms kemudian (terasa telat/tidak pas). Mode
// kata-per-kata tidak dimajukan: nyalanya mengikuti waktu tiap kata.
private const val LYRICS_LINE_HIGHLIGHT_LEAD_MS = 250L

// Blur per jarak dari baris aktif, nilai BitChord persis.
private val LYRICS_BLUR_FALLOFF_DP = floatArrayOf(0f, 1f, 1f, 1.7f, 2.4f)

private fun lyricsSpringZeta(lines: List<LyricsEntry>, currentIndex: Int): Float {
    val current = lines.getOrNull(currentIndex) ?: return 0.78f
    val next = (currentIndex + 1 until lines.size)
        .firstOrNull { !lines[it].isBackground }
        ?.let { lines[it] } ?: return 0.78f
    val gapMs = (next.time - current.time).coerceIn(0L, 2500L)
    val t = gapMs / 2500f
    return 0.85f + (0.73f - 0.85f) * t
}

private fun lyricsScrollLeadMs(lines: List<LyricsEntry>, positionMs: Long): Long {
    var current = -1
    for (i in lines.indices) {
        if (!lines[i].isBackground && lines[i].time <= positionMs) current = i
    }
    if (current < 0) return LYRICS_SCROLL_LEAD_MIN_MS
    var next: LyricsEntry? = null
    for (i in current + 1 until lines.size) {
        if (!lines[i].isBackground) {
            next = lines[i]
            break
        }
    }
    val nextLine = next ?: return LYRICS_SCROLL_LEAD_MIN_MS
    val endMs = lines[current].words?.lastOrNull()?.endTime?.times(1000)?.toLong()
        ?: (lines[current].time + (nextLine.time - lines[current].time) * 3 / 4)
    return (nextLine.time - endMs).coerceIn(LYRICS_SCROLL_LEAD_MIN_MS, LYRICS_SCROLL_LEAD_MAX_MS)
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class
)
@SuppressLint("UnusedBoxWithConstraintsScope", "StringFormatInvalid")
@Composable
fun ExperimentalLyrics(
    sliderPositionProvider: () -> Long?,
    modifier: Modifier = Modifier,
    showLyrics: Boolean,
    lyricsViewModel: LyricsViewModel = hiltViewModel()
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val database = LocalDatabase.current
    val density = LocalDensity.current
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val listenTogetherManager = LocalListenTogetherManager.current
    val isGuest = listenTogetherManager?.isInRoom == true && !listenTogetherManager.isHost

    val lyricsTextPosition by rememberEnumPreference(LyricsTextPositionKey, LyricsPosition.LEFT)
    val changeLyrics by rememberPreference(LyricsClickKey, true)
    val romanizeLyricsList = rememberPreference(LyricsRomanizeList, "")
    val romanizeAsMain by rememberPreference(LyricsRomanizeAsMainKey, false)
    val romanizeCyrillicByLine by rememberPreference(LyricsRomanizeCyrillicByLineKey, false)
    val respectAgentPositioning by rememberPreference(RespectAgentPositioningKey, false)
    val showIntervalIndicator by rememberPreference(ShowIntervalIndicatorKey, true)
    val lyricsThumbnailTop by rememberPreference(LyricsThumbnailTopKey, false)
    val lyricsBlur by rememberPreference(LyricsBlurKey, false)
    
    // AI Translation Preferences
    val openRouterApiKey by rememberPreference(OpenRouterApiKey, "")
    val deeplApiKey by rememberPreference(DeeplApiKey, "")
    val aiProvider by rememberPreference(AiProviderKey, "Google")
    val openRouterBaseUrl by rememberPreference(OpenRouterBaseUrlKey, OpenRouterDefaultBaseUrl)
    val openRouterModel by rememberPreference(OpenRouterModelKey, OpenRouterDefaultModel)
    val translateLanguage by rememberPreference(TranslateLanguageKey, "id")
    val translateMode by rememberPreference(TranslateModeKey, "Literal")
    val plainTranslatedSongIds by rememberPreference(PlainTranslatedSongIdsKey, emptySet())
    val deeplFormality by rememberPreference(DeeplFormalityKey, "default")
    val aiSystemPrompt by rememberPreference(AiSystemPromptKey, "")
    
    val scope = rememberCoroutineScope()

    val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
    val translationStatus by LyricsTranslationHelper.status.collectAsStateWithLifecycle()
    val currentLyricsEntity by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
    var lastValidLyricsEntity by remember { mutableStateOf<com.metrolist.music.db.entities.LyricsEntity?>(null) }
    
    LaunchedEffect(currentLyricsEntity) {
        if (currentLyricsEntity != null) {
            lastValidLyricsEntity = currentLyricsEntity
        }
    }
    
    val lyricsEntity = remember(currentLyricsEntity, translationStatus) {
        if (currentLyricsEntity != null) {
            currentLyricsEntity
        } else if (translationStatus is LyricsTranslationHelper.TranslationStatus.Translating || translationStatus is LyricsTranslationHelper.TranslationStatus.Success) {
            lastValidLyricsEntity
        } else {
            null
        }
    }
    val currentSong by playerConnection.currentSong.collectAsStateWithLifecycle(initialValue = null)
    val lyrics = remember(lyricsEntity) { lyricsEntity?.lyrics?.trim() }

    // Loading yang deterministik: selama lirik lagu INI belum ada di DB,
    // tampilkan placeholder. Sebelumnya indikator cuma muncul kalau
    // lyrics == null, jadi kadang lirik lagu sebelumnya masih nongol
    // (tanpa loading) dan kadang placeholder-nya cuma sekilas.
    val isTranslatingLyrics =
        translationStatus is LyricsTranslationHelper.TranslationStatus.Translating ||
            translationStatus is LyricsTranslationHelper.TranslationStatus.Success
    val isLoadingLyrics =
        !isTranslatingLyrics && (lyricsEntity == null || (mediaMetadata?.id?.let { lyricsEntity.id != it } == true))

    val playerBackground by rememberEnumPreference(
        key = PlayerBackgroundStyleKey,
        defaultValue = PlayerBackgroundStyle.default
    )

    val enabledLanguages = remember(romanizeLyricsList.value) {
        if (romanizeLyricsList.value.isEmpty()) {
            defaultList
        } else {
            romanizeLyricsList.value.split(",").map { entry ->
                val (lang, checked) = entry.split(":")
                Pair(lang, checked.toBoolean())
            }
        }.filter { it.second }.map { it.first }
    }

    val lines by lyricsViewModel.lines.collectAsStateWithLifecycle()
    val mergedLyricsList by lyricsViewModel.mergedLyricsList.collectAsStateWithLifecycle()

    LaunchedEffect(lyrics, enabledLanguages, romanizeCyrillicByLine, showIntervalIndicator) {
        lyricsViewModel.processLyrics(lyrics, enabledLanguages, romanizeCyrillicByLine, showIntervalIndicator)
    }

    val isSynced = remember(lyrics) { lyricsTextLooksSynced(lyrics) }
    val hasWordTimings = remember(lines) { lines.any { it.words?.isNotEmpty() == true } }

    // Instance pre-warm (showLyrics=false) tidak boleh menandai komposisi
    // aktif / membersihkan status saat dibuang.
    DisposableEffect(showLyrics) {
        if (showLyrics) LyricsTranslationHelper.setCompositionActive(true)
        onDispose {
            if (showLyrics) {
                LyricsTranslationHelper.setCompositionActive(false)
                LyricsTranslationHelper.cancelTranslation()
            }
        }
    }
    
    LaunchedEffect(lines, lyricsEntity, translateLanguage, translateMode, plainTranslatedSongIds) {
        if (lines.isNotEmpty() && lyricsEntity != null) {
            LyricsTranslationHelper.loadTranslationsFromDatabase(
                lyrics = lines,
                lyricsEntity = lyricsEntity,
                targetLanguage = translateLanguage,
                mode = translateMode,
                plainTranslatedSongIds = plainTranslatedSongIds,
            )
        }
    }
    
    LaunchedEffect(
        showLyrics, 
        lines, 
        aiProvider, 
        openRouterApiKey, 
        deeplApiKey, 
        openRouterBaseUrl, 
        openRouterModel, 
        translateLanguage, 
        translateMode,
        deeplFormality,
        aiSystemPrompt,
        currentSong,
        database
    ) {
        LyricsTranslationHelper.manualTrigger.collectLatest { source ->
            val isKeyless = aiProvider == "Google" || aiProvider == "DeepLFree" || aiProvider == "KNZAPI"
            val effectiveApiKey = if (aiProvider == "DeepL") deeplApiKey else openRouterApiKey
            if (showLyrics && lines.isNotEmpty()) {
                // Toggle biasa selalu pakai Google Translate; toggle AI pakai
                // provider yang dipilih di pengaturan. Tanpa key? Fallback ke
                // Google gratis, bukan toast error
                val (useKey, useProvider) =
                    if (source == LyricsTranslationHelper.TranslationSource.PLAIN) {
                        "" to "Google"
                    } else if (isKeyless || effectiveApiKey.isNotBlank()) {
                        openRouterApiKey to aiProvider
                    } else {
                        "" to "Google"
                    }
                LyricsTranslationHelper.translateLyrics(
                    lyrics = lines,
                    targetLanguage = translateLanguage,
                    apiKey = useKey,
                    baseUrl = openRouterBaseUrl,
                    model = openRouterModel,
                    mode = translateMode,
                    scope = scope,
                    context = context,
                    provider = useProvider,
                    deeplApiKey = deeplApiKey,
                    deeplFormality = deeplFormality,
                    useStreaming = true,
                    songId = currentSong?.id ?: "",
                    database = database,
                    systemPrompt = aiSystemPrompt,
                    source = source,
                )
            }
        }
    }
    
    val expressiveAccent = when (playerBackground) {
        PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.primary
        PlayerBackgroundStyle.BLUR, PlayerBackgroundStyle.GRADIENT -> Color.White
    }

    var activeLineIndices by remember { mutableStateOf(emptySet<Int>()) }
    // Ala v14 (LyricsView.kt: initialPlaybackListIndex +
    // rememberLazyListState(initialFirstVisibleItemIndex)): jangkar awal
    // langsung di baris yang sedang dinyanyikan, dihitung saat komposisi
    // — bukan di LaunchedEffect setelah frame pertama. Sebelumnya jangkar
    // mulai dari 0/-1, jadi buka lirik nampilin atas lagu dulu baru
    // ngescroll ke bawah (kadang dengan animasi 750ms).
    val liveLineAtOpen = remember(lines) {
        val livePosition =
            runCatching { playerConnection.player.currentPosition }.getOrDefault(0L) +
                (currentSong?.song?.lyricsOffset ?: 0)
        findCurrentLineIndex(lines, livePosition)
    }
    var scrollTargetIndex by remember(lines) { mutableIntStateOf(liveLineAtOpen) }
    var previousScrollActiveIndices by remember { mutableStateOf(emptySet<Int>()) }

    // Posisi dibaca lewat provider, bukan sebagai nilai: nilai posisi
    // berubah tiap frame, dan membacanya di body composable ini membuat
    // SELURUH daftar lirik recompose tiap frame (sumber patah-patah
    // transisi kata). Provider hanya dibaca baris aktif/indikator.
    val currentPositionStateObj = remember { mutableLongStateOf(0L) }
    var currentPositionState by currentPositionStateObj
    val currentPositionProvider = remember { { currentPositionStateObj.longValue } }
    var deferredCurrentLineIndex by remember(lines) { mutableIntStateOf(liveLineAtOpen.coerceAtLeast(0)) }
    var lastPreviewTime by rememberSaveable { mutableLongStateOf(0L) }
    var isSeeking by remember { mutableStateOf(false) }
    var showProgressDialog by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showColorPickerDialog by remember { mutableStateOf(false) }
    var shareDialogData by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var isSelectionModeActive by rememberSaveable { mutableStateOf(false) }
    val selectedIndices = remember { mutableStateListOf<Int>() }
    var showMaxSelectionToast by remember { mutableStateOf(false) }
    var isAutoScrollEnabled by rememberSaveable { mutableStateOf(true) }

    BackHandler(enabled = isSelectionModeActive) {
        isSelectionModeActive = false
        selectedIndices.clear()
    }

    val maxSelectionLimit = 5
    LaunchedEffect(showMaxSelectionToast) {
        if (showMaxSelectionToast) {
            Toast.makeText(context, context.getString(R.string.max_selection_limit, maxSelectionLimit), Toast.LENGTH_SHORT).show()
            showMaxSelectionToast = false
        }
    }

    var lastMainMaxSeen by remember(lyrics, lines) { mutableIntStateOf(-1) }
    var smoothPositionForSync by remember { mutableLongStateOf(0L) }

    LaunchedEffect(showLyrics, lyrics, lines) {
        // Instance pre-warm tidak menjalankan loop posisi per frame.
        if (!showLyrics) return@LaunchedEffect
        if (lyrics.isNullOrEmpty() || lines.isEmpty()) {
            activeLineIndices = emptySet()
            return@LaunchedEffect
        }
        
        var lastPlayerPos = playerConnection.player.currentPosition
        var lastUpdateTime = System.currentTimeMillis()
        
        while (isActive) {
            withFrameNanos { _ -> }
            val now = System.currentTimeMillis()
            val sliderPosition = sliderPositionProvider()
            isSeeking = sliderPosition != null
            
            val position = if (isSeeking) {
                sliderPosition!!
            } else {
                val playerPos = playerConnection.player.currentPosition
                if (playerPos != lastPlayerPos) {
                    lastPlayerPos = playerPos
                    lastUpdateTime = now
                }
                val elapsed = now - lastUpdateTime
                lastPlayerPos + (if (playerConnection.player.isPlaying) elapsed else 0)
            }
            
            currentPositionState = position
            smoothPositionForSync = position
            
            val lyricsOffset = currentSong?.song?.lyricsOffset ?: 0
            val effectivePosition = position + lyricsOffset
            
            val highlightLeadMs = if (hasWordTimings) 0L else LYRICS_LINE_HIGHLIGHT_LEAD_MS
            val initialActiveIndices =
                findActiveLineIndices(lines, effectivePosition + highlightLeadMs)
            val leadMs = lyricsScrollLeadMs(lines, effectivePosition)
            val scrollActiveIndicesRaw = findActiveLineIndices(lines, effectivePosition + leadMs)
            
            val scrollActiveIndices = scrollActiveIndicesRaw.toMutableSet()
            for (i in scrollActiveIndicesRaw) {
                if (lines.getOrNull(i)?.isBackground == true) {
                    for (j in i - 1 downTo 0) {
                        if (lines.getOrNull(j)?.isBackground == false) {
                            scrollActiveIndices.add(j)
                            break
                        }
                    }
                }
            }
            
            val newActiveIndices = initialActiveIndices.toMutableSet()
            for (i in initialActiveIndices) {
                if (lines.getOrNull(i)?.isBackground == true) {
                    for (j in i - 1 downTo 0) {
                        if (lines.getOrNull(j)?.isBackground == false) {
                            newActiveIndices.add(j)
                            break
                        }
                    }
                }
            }

            val scrollMax = scrollActiveIndices
                .filter { lines.getOrNull(it)?.isBackground == false }
                .maxOrNull() ?: (scrollActiveIndices.maxOrNull() ?: -1)

            val isCurrentTargetStillActive = scrollTargetIndex in scrollActiveIndices
            val anyStillActive = scrollActiveIndices.isNotEmpty()

            val shouldScroll = when {
                isSeeking -> true
                // If current target just ended and there are other active lines, scroll to the new max
                !isCurrentTargetStillActive && anyStillActive && scrollMax > scrollTargetIndex -> true
                
                // If current target just ended and no other active lines
                !isCurrentTargetStillActive && !anyStillActive && previousScrollActiveIndices.isNotEmpty() -> true
                
                // If we don't have a target yet and lines became active
                scrollTargetIndex == -1 && anyStillActive -> true
                
                // New line started while nothing was active before
                previousScrollActiveIndices.isEmpty() && anyStillActive && scrollMax > scrollTargetIndex -> true

                else -> false
            }

            if (shouldScroll) {
                val targetToScroll = when {
                    isSeeking -> scrollMax
                    !isCurrentTargetStillActive && anyStillActive -> scrollMax
                    !isCurrentTargetStillActive && !anyStillActive -> {
                        (lastMainMaxSeen + 1 until lines.size).firstOrNull {
                            lines.getOrNull(it)?.isBackground == false
                        } ?: scrollTargetIndex
                    }
                    else -> scrollMax
                }
                if (targetToScroll != -1 && (isSeeking || targetToScroll > scrollTargetIndex)) {
                    scrollTargetIndex = targetToScroll
                }
            }
            
            if (scrollMax > lastMainMaxSeen && scrollMax != -1) {
                lastMainMaxSeen = scrollMax
            }
            
            previousScrollActiveIndices = scrollActiveIndices
            activeLineIndices = newActiveIndices
        }
    }

    LaunchedEffect(isSeeking, lastPreviewTime) {
        if (isSeeking) {
            lastPreviewTime = 0L
        } else if (lastPreviewTime != 0L) {
            delay(LYRICS_PREVIEW_TIME)
            lastPreviewTime = 0L
        }
    }

    LaunchedEffect(scrollTargetIndex, isAutoScrollEnabled) {
        if (scrollTargetIndex != -1 && isAutoScrollEnabled) {
            deferredCurrentLineIndex = scrollTargetIndex
        }
    }

    var userManualOffset by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(lyrics, lines) {
        isAutoScrollEnabled = true
        userManualOffset = 0f
        // Jangkar ulang langsung ke baris yang sedang dinyanyikan (bukan
        // -1/0): kalau lirik ke-load ulang saat tampilan terbuka, daftar
        // tidak jatuh ke atas lagu lalu ngescroll turun dengan animasi.
        val livePosition =
            runCatching { playerConnection.player.currentPosition }.getOrDefault(0L) +
                (currentSong?.song?.lyricsOffset ?: 0)
        val liveLine = findCurrentLineIndex(lines, livePosition)
        scrollTargetIndex = liveLine
        deferredCurrentLineIndex = liveLine.coerceAtLeast(0)
        isSelectionModeActive = false
        selectedIndices.clear()
        previousScrollActiveIndices = emptySet()
    }
    
    var flingJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val velocityTracker = remember { VelocityTracker() }
    val decayAnimSpec = remember { exponentialDecay<Float>(frictionMultiplier = 1.8f) }
    // Tinggi baris dan status layout awal di-key ke LAGU, bukan ke teks
    // lirik: ganti provider di lagu yang sama tidak boleh mengosongkan
    // tinggi terukur dan menyalakan lagi mode lompat-tanpa-animasi
    // (isInitialLayout), karena itu yang bikin transisi lirik ngeskip/
    // loncat setelah cari lirik dan gonta-ganti provider. Tinggi lama
    // dipakai sebagai perkiraan sampai baris provider baru terukur,
    // lalu posisi menyesuaikan dengan geser halus. Lagu berganti atau
    // lirik dibuka ulang: layout awal snap seperti sebelumnya.
    val itemHeights = remember(mediaMetadata?.id) { mutableStateMapOf<Int, Int>() }
    var isInitialLayout by remember(mediaMetadata?.id, showLyrics) { mutableStateOf(true) }

    // Dipindah ke sini (dulu di atas, sebelum itemHeights dideklarasi) supaya
    // saat terjemahan dimatikan tinggi baris ikut direset.
    // Key Unit, bukan lines: mematikan terjemahan mengubah lines, dan
    // collector yang restart bisa melewatkan emit clear (SharedFlow tanpa
    // replay) sehingga reset di bawah tidak pernah jalan.
    val latestLines by rememberUpdatedState(lines)
    LaunchedEffect(Unit) {
        LyricsTranslationHelper.clearTranslationsTrigger.collectLatest {
            latestLines.forEach { it.translatedTextFlow.value = null }
            // Ukur ulang tinggi baris: itemHeights menyimpan tinggi lama
            // (dengan terjemahan) dan posisi baris tidak menutup — ruang
            // kosong bekas terjemahan tertinggal. Reset tinggi, offset
            // manual, dan nyalakan lagi auto-scroll supaya posisi baris
            // dihitung ulang dari nol seperti keluar-masuk full player.
            itemHeights.clear()
            userManualOffset = 0f
            isAutoScrollEnabled = true
        }
    }

    val activeListIndex by remember(mergedLyricsList, deferredCurrentLineIndex) {
        derivedStateOf {
            mergedLyricsList.indexOfFirst { 
                (it is LyricsListItem.Line && it.index == deferredCurrentLineIndex) ||
                (it is LyricsListItem.Indicator && it.afterLineIndex == deferredCurrentLineIndex)
            }.coerceAtLeast(0)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(showLyrics) {
        val activity = context as? Activity
        if (showLyrics) activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    BoxWithConstraints(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize().padding(bottom = 12.dp)
    ) {
        val maxHeightPx = constraints.maxHeight.toFloat()
        val lineHeightPx = with(density) { LYRICS_ITEM_FALLBACK_HEIGHT_DP.toPx() }
        val indicatorHeightPx = with(density) { 72.dp.toPx() }
        // Jangkar ala v14: TENGAH blok lirik aktif tepat di tengah
        // viewport. Dulu yang dijangkar ATAS blok di 35% tinggi layar —
        // baris panjang (3 baris) + terjemahan di bawahnya membuat tengah
        // blok jatuh jauh di bawah tengah layar, jadi lirik kelihatan
        // terlalu kebawah. v14 menengahkan blok aktif ((top+bottom)/2 di
        // rasio 0.5); di sini sama: 50% dikurangi setengah tinggi blok
        // aktif (terukur, atau fallback kalau belum terukur).
        val activeItem = mergedLyricsList.getOrNull(activeListIndex)
        val activeHeightPx =
            itemHeights[activeListIndex]?.toFloat()
                ?: (if (activeItem is LyricsListItem.Indicator) indicatorHeightPx else lineHeightPx)
        val anchorY = if (lyricsThumbnailTop) {
            with(density) { 28.dp.toPx() }
        } else {
            maxHeightPx * LYRICS_ANCHOR_RATIO - activeHeightPx / 2f
        }

        // Use a more permissive fallback for constraints to prevent "locks" if items are not measured yet
        val constraintLineHeightPx = with(density) { 120.dp.toPx() }

        // Snapshot tinggi baris lewat derivedStateOf: sebelumnya
        // itemHeights.toMap() dipanggil 3x di key remember pada SETIAP
        // recompose (salin map + bandingkan isi), padahal tinggi hanya
        // berubah saat baris terukur. Sekarang salinan hanya dibuat
        // saat ada tinggi yang benar-benar berubah.
        val itemHeightsSnapshot by remember(itemHeights) {
            derivedStateOf { itemHeights.toMap() }
        }

        val positions = remember(itemHeightsSnapshot, activeListIndex, mergedLyricsList) {
            val map = mutableMapOf<Int, Float>()
            if (activeListIndex == -1 || mergedLyricsList.isEmpty()) return@remember map
            
            map[activeListIndex] = 0f
            var currentY = 0f
            for (i in activeListIndex - 1 downTo 0) {
                val item = mergedLyricsList[i]
                val height = itemHeights[i]?.toFloat() ?: (if (item is LyricsListItem.Indicator) indicatorHeightPx else lineHeightPx)
                val noGap = (item as? LyricsListItem.Line)?.entry?.isBackground == true || item is LyricsListItem.Indicator
                currentY -= (height + if (noGap) 0f else with(density) { LYRICS_ITEM_GAP_DP.toPx() })
                map[i] = currentY
            }
            currentY = 0f
            for (i in activeListIndex until mergedLyricsList.size - 1) {
                val currentItem = mergedLyricsList[i]
                val nextItem = mergedLyricsList[i + 1]
                val height = itemHeights[i]?.toFloat() ?: (if (currentItem is LyricsListItem.Indicator) indicatorHeightPx else lineHeightPx)
                val nextNoGap = (nextItem as? LyricsListItem.Line)?.entry?.isBackground == true || nextItem is LyricsListItem.Indicator
                currentY += (height + if (nextNoGap) 0f else with(density) { LYRICS_ITEM_GAP_DP.toPx() })
                map[i + 1] = currentY
            }
            map
        }

        val minOffset = remember(itemHeightsSnapshot, mergedLyricsList, activeListIndex, anchorY) {
            if (mergedLyricsList.isEmpty() || activeListIndex == -1) return@remember 0f
            val totalBelow = (activeListIndex until mergedLyricsList.size - 1).sumOf { i ->
                val currentItem = mergedLyricsList[i]
                val nextItem = mergedLyricsList[i + 1]
                val height = itemHeights[i]?.toFloat() ?: (if (currentItem is LyricsListItem.Indicator) indicatorHeightPx else constraintLineHeightPx)
                val nextNoGap = (nextItem as? LyricsListItem.Line)?.entry?.isBackground == true || nextItem is LyricsListItem.Indicator
                (height + if (nextNoGap) 0f else with(density) { LYRICS_ITEM_GAP_DP.toPx() }).toDouble()
            }.toFloat()
            val lastItem = mergedLyricsList.last()
            val lastHeight = itemHeights[mergedLyricsList.size - 1]?.toFloat() ?: (if (lastItem is LyricsListItem.Indicator) indicatorHeightPx else constraintLineHeightPx)
            with(density) { 100.dp.toPx() } - anchorY - totalBelow - lastHeight
        }

        val maxOffset = remember(itemHeightsSnapshot, mergedLyricsList, activeListIndex, maxHeightPx, anchorY) {
            if (mergedLyricsList.isEmpty() || activeListIndex == -1) return@remember 0f
            val totalAbove = (0 until activeListIndex).sumOf { i ->
                val item = mergedLyricsList[i]
                val height = itemHeights[i]?.toFloat() ?: (if (item is LyricsListItem.Indicator) indicatorHeightPx else constraintLineHeightPx)
                val noGap = (item as? LyricsListItem.Line)?.entry?.isBackground == true || item is LyricsListItem.Indicator
                (height + if (noGap) 0f else with(density) { LYRICS_ITEM_GAP_DP.toPx() }).toDouble()
            }.toFloat()
            maxHeightPx - with(density) { 150.dp.toPx() } - anchorY + totalAbove
        }

        // Clamp to real content bounds only. minOffset/maxOffset already use conservative height
        // fallbacks (constraintLineHeightPx) for items not yet measured; a large buffer here caused
        // effectively unbounded overscroll away from the lyrics.
        val scrollClampMin = minOf(minOffset, maxOffset)
        val scrollClampMax = maxOf(minOffset, maxOffset)

        LaunchedEffect(scrollClampMin, scrollClampMax) {
            if (userManualOffset < scrollClampMin || userManualOffset > scrollClampMax) {
                userManualOffset = userManualOffset.coerceIn(scrollClampMin, scrollClampMax)
            }
        }

        LaunchedEffect(isAutoScrollEnabled, lines) {
            if (isAutoScrollEnabled) {
                val start = userManualOffset
                if (abs(start) < 1f) {
                    userManualOffset = 0f
                    return@LaunchedEffect
                }
                val anim = Animatable(start)
                var lastValue = start
                anim.animateTo(0f, tween((abs(start) / 4f).toInt().coerceIn(200, 600), easing = FastOutSlowInEasing)) {
                    userManualOffset += (value - lastValue)
                    lastValue = value
                }
                userManualOffset = 0f
            }
        }

        LaunchedEffect(showLyrics, lyrics, mergedLyricsList.size) {
            if (showLyrics && mergedLyricsList.isNotEmpty()) {
                // Jangkar ke baris yang sedang dinyanyikan SEBELUM fade-in
                // selesai, supaya daftar tidak melompat dari awal lagu ke
                // baris aktif setelah dibuka. v14 menghindari ini dengan
                // LazyColumn yang langsung mulai di baris aktif
                // (initialFirstVisibleItemIndex); di sini jangkarnya
                // disamakan dulu ke posisi putar saat ini (termasuk offset
                // lirik lagu), jadi jendela ukur di bawah sudah mengukur
                // baris yang benar dan snap awal langsung tepat.
                val livePosition =
                    runCatching { playerConnection.player.currentPosition }.getOrDefault(0L) +
                        (currentSong?.song?.lyricsOffset ?: 0)
                val liveLine = findCurrentLineIndex(lines, livePosition)
                if (liveLine >= 0) {
                    deferredCurrentLineIndex = liveLine
                    scrollTargetIndex = liveLine
                }
                // Snap hanya layout pertama lagu ini / saat lirik dibuka.
                // Efek ini juga jalan saat provider lirik diganti di lagu
                // yang sama; di situ daftar harus bergeser halus ke baris
                // aktif provider baru, bukan lompat tanpa animasi.
                if (isInitialLayout) {
                    snapshotFlow {
                        val h = itemHeights.toMap()
                        val windowStart = (activeListIndex - 6).coerceAtLeast(0)
                        val windowEnd = (activeListIndex + 8).coerceAtMost(mergedLyricsList.size - 1)
                        (windowStart..windowEnd).all { h.containsKey(it) }
                    }.first { it }
                    isInitialLayout = false
                }
            }
        }

        // Snap (isInitialLayout) hanya untuk lompatan jauh (seek / buka
        // lirik di tengah lagu), BUKAN tiap ganti baris biasa. Sebelumnya
        // efek ini jalan tiap activeListIndex berubah dan menyalakan
        // isInitialLayout kalau ada baris ±3 yang belum terukur — selama
        // itu animationSpec semua baris jadi snap(), jadi daftar lirik
        // teleport ke baris berikutnya tanpa geser (bug langka yang
        // dilaporkan Kanz: transisi kata kaku, langsung lompat ke bawah).
        // Pindah baris biasa (langkah kecil) biar spring yang jalan;
        // tinggi fallback dipakai sampai baris baru terukur.
        var previousActiveListIndex by remember(mergedLyricsList) { mutableIntStateOf(-1) }
        LaunchedEffect(activeListIndex) {
            val jumpedFar = previousActiveListIndex >= 0 &&
                abs(activeListIndex - previousActiveListIndex) > 3
            previousActiveListIndex = activeListIndex
            if (jumpedFar && mergedLyricsList.isNotEmpty()) {
                val h = itemHeights.toMap()
                val windowStart = (activeListIndex - 3).coerceAtLeast(0)
                val windowEnd = (activeListIndex + 3).coerceAtMost(mergedLyricsList.size - 1)
                val needsMeasurement = (windowStart..windowEnd).any { !h.containsKey(it) }
                if (needsMeasurement) {
                    isInitialLayout = true
                    snapshotFlow {
                        val hh = itemHeights.toMap()
                        (windowStart..windowEnd).all { hh.containsKey(it) }
                    }.first { it }
                    isInitialLayout = false
                }
            }
        }

        val latestResyncLyrics by rememberUpdatedState(
            newValue = {
                flingJob?.cancel()
                var target = scrollTargetIndex
                if (target == -1) {
                    target =
                        findActiveLineIndices(
                            lines,
                            currentPositionState + (currentSong?.song?.lyricsOffset ?: 0),
                        ).maxOrNull() ?: -1
                }
                if (target != -1) {
                    val listIdx =
                        mergedLyricsList.indexOfFirst {
                            it is LyricsListItem.Line && it.index == target
                        }.coerceAtLeast(0)
                    userManualOffset += positions[listIdx] ?: 0f
                    deferredCurrentLineIndex = target
                    scrollTargetIndex = target
                }
                isAutoScrollEnabled = true
            },
        )

        LyricsTranslationHeader(
            status = translationStatus,
            modifier = Modifier.zIndex(1f).padding(top = 56.dp)
        )

        if (lyrics == LYRICS_NOT_FOUND && !isLoadingLyrics) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = stringResource(R.string.lyrics_not_found), fontSize = 20.sp, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.alpha(0.5f))
            }
        } else if (isLoadingLyrics) {
             Column(modifier = Modifier.padding(top = 100.dp)) {
                 ShimmerHost { repeat(10) { Box(contentAlignment = when (lyricsTextPosition) {
                     LyricsPosition.LEFT -> Alignment.CenterStart; LyricsPosition.CENTER -> Alignment.Center; else -> Alignment.CenterEnd
                 }, modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp)) { TextPlaceholder() } } }
             }
        } else {
            // Ala v14 (LyricsView.kt): fade dibatasi max 1/4 tinggi wadah.
            // Tanpa batas ini, di landscape (~360dp) fade 130+160dp menelan
            // ~80% panel — baris aktif + terjemahannya ikut pudar.
            // Mode thumbnail di atas: baris aktif nempel di atas, fade
            // atas 130dp bakal bikin dia pudar kayak belum nyala.
            val fadeTop = if (lyricsThumbnailTop) 28.dp else minOf(LYRICS_FADE_TOP_DP, maxHeight / 4)
            val fadeBottom = minOf(LYRICS_FADE_BOTTOM_DP, maxHeight / 4)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .fadingEdge(top = fadeTop, bottom = fadeBottom)
                    .clipToBounds()
                    .nestedScroll(remember {
                        object : NestedScrollConnection {
                            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                                if (source == NestedScrollSource.UserInput) isAutoScrollEnabled = false
                                if (!isSelectionModeActive) lastPreviewTime = System.currentTimeMillis()
                                return super.onPostScroll(consumed, available, source)
                            }
                            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                                isAutoScrollEnabled = false
                                if (!isSelectionModeActive) lastPreviewTime = System.currentTimeMillis()
                                return super.onPostFling(consumed, available)
                            }
                        }
                    })
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                if (isInitialLayout) continue
                                flingJob?.cancel()
                                velocityTracker.resetTracking()
                                isAutoScrollEnabled = false
                                lastPreviewTime = System.currentTimeMillis()
                                velocityTracker.addPosition(down.uptimeMillis, down.position)
                                verticalDrag(down.id) { change ->
                                    userManualOffset = (userManualOffset + change.positionChange().y).coerceIn(scrollClampMin, scrollClampMax)
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    change.consume()
                                }
                                val velocity = velocityTracker.calculateVelocity().y
                                flingJob = scope.launch {
                                    AnimationState(initialValue = userManualOffset, initialVelocity = velocity).animateDecay(decayAnimSpec) {
                                        val clamped = value.coerceIn(scrollClampMin, scrollClampMax)
                                        userManualOffset = clamped
                                        if (value != clamped) cancelAnimation()
                                    }
                                }
                            }
                        }
                    }
            ) {
                val lyricsOffsetVal = (currentSong?.song?.lyricsOffset ?: 0).toLong()

                // Hanya compose baris di jendela terlihat (+buffer 3/4
                // layar di atas/bawah). Sebelumnya SEMUA baris lagu
                // di-compose + diukur teksnya saat lirik dibuka dan ikut
                // recompose tiap frame — itu yang bikin transisi masuk
                // lirik sangat patah-patah. Tinggi baris yang sudah
                // terukur tetap tersimpan di itemHeights, jadi scroll
                // manual ke baris jauh tetap memakai tinggi asli.
                // derivedStateOf: range hanya berubah saat scroll melewati
                // batas baris, bukan tiap frame.
                val visibleRange by remember(positions, anchorY, maxHeightPx, mergedLyricsList, activeListIndex) {
                    derivedStateOf {
                        if (mergedLyricsList.isEmpty()) {
                            IntRange.EMPTY
                        } else {
                            val bufferPx = maxHeightPx * 0.5f
                            var first = -1
                            var last = -1
                            for (i in mergedLyricsList.indices) {
                                val target = anchorY +
                                    (positions[i] ?: ((i - activeListIndex) * lineHeightPx)) +
                                    userManualOffset
                                if (target >= -bufferPx && target <= maxHeightPx + bufferPx) {
                                    if (first == -1) first = i
                                    last = i
                                }
                            }
                            // Minimal ±10 dari baris aktif: layout awal
                            // menunggu tinggi baris -6..+8 terukur, dan
                            // di landscape jendela terlihat lebih sempit
                            // dari itu — tanpa minimum ini penantiannya
                            // tidak pernah selesai.
                            val center = activeListIndex.coerceIn(0, mergedLyricsList.lastIndex)
                            val rangeFirst = if (first == -1) center else minOf(first, center)
                            val rangeLast = if (last == -1) center else maxOf(last, center)
                            minOf(rangeFirst - 2, center - 10).coerceAtLeast(0)..
                                maxOf(rangeLast + 2, center + 10).coerceAtMost(mergedLyricsList.lastIndex)
                        }
                    }
                }

                mergedLyricsList.forEachIndexed { listIndex, listItem ->
                    if (listIndex !in visibleRange) return@forEachIndexed
                    // Key per posisi daftar, bukan per isi baris: ganti
                    // provider mengganti semua isi baris, dan key isi
                    // membuat animasi geser tiap baris mulai lagi dari
                    // posisi akhir (loncat). Key posisi mempertahankan
                    // animasi gesernya, jadi daftar meluncur halus ke
                    // posisi provider baru. Lagu berganti tetap snap
                    // lewat isInitialLayout.
                    key(listIndex) {
                        val targetOffset = anchorY + positions.getOrDefault(listIndex, (listIndex - activeListIndex) * lineHeightPx)
                        val frozenOffset = remember { mutableFloatStateOf(targetOffset) }
                        LaunchedEffect(isAutoScrollEnabled, targetOffset, isInitialLayout) {
                            if (isAutoScrollEnabled || isInitialLayout) frozenOffset.floatValue = targetOffset
                        }
                        // Semua baris digerakkan BARENG dengan tween yang sama.
                        // Sebelumnya tiap baris diberi jeda (stagger) berdasarkan
                        // jaraknya dari baris aktif — baris dekat jangkar jalan
                        // duluan dan menabrak baris di atasnya yang belum jalan,
                        // jadi pas pindah lirik teksnya kelihatan numpuk.
                        // Transisi ala Metrolist: spring (bukan tween 750ms)
                        // dengan zeta dinamis dari jarak ke baris berikutnya,
                        // supaya geraknya organik dan selesai sebelum baris
                        // berikutnya dinyanyikan.
                        val animatedOffset by animateFloatAsState(
                            targetValue = if (isAutoScrollEnabled) targetOffset else frozenOffset.floatValue,
                            // Baris jauh dari jangkar tidak perlu ikut
                            // spring (di luar layar); snap saja supaya
                            // tidak ada puluhan animasi jalan bareng.
                            animationSpec = if (isInitialLayout || !isAutoScrollEnabled ||
                                abs(listIndex - activeListIndex) > 10
                            ) snap()
                                            else {
                                                spring(
                                                    dampingRatio = lyricsSpringZeta(lines, deferredCurrentLineIndex),
                                                    stiffness = 200f,
                                                    visibilityThreshold = 0.5f,
                                                )
                                            },
                            label = "lyricOffset_$listIndex"
                        )

                        val blurDistance = when (listItem) {
                            is LyricsListItem.Line -> abs(listItem.index - deferredCurrentLineIndex)
                            is LyricsListItem.Indicator -> abs(listItem.afterLineIndex - deferredCurrentLineIndex)
                        }
                        // Blur hanya dianimasikan/dipasang kalau fiturnya
                        // nyala; sebelumnya tiap baris punya animasi blur
                        // + Modifier.blur(0.dp) walau blur mati.
                        val blurRadius = if (lyricsBlur) {
                            val animatedBlur by animateDpAsState(
                                targetValue = if (!isAutoScrollEnabled || isSelectionModeActive || deferredCurrentLineIndex < 0 || blurDistance == 0) {
                                    0.dp
                                } else {
                                    LYRICS_BLUR_FALLOFF_DP[minOf(blurDistance, 4)].dp
                                },
                                animationSpec = tween(400, easing = FastOutSlowInEasing),
                                label = "lyricBlur_$listIndex"
                            )
                            animatedBlur
                        } else {
                            0.dp
                        }
                        Box(
                            modifier = Modifier.fillMaxWidth().layout { m, c ->
                                val p = m.measure(c.copy(maxHeight = Constraints.Infinity))
                                layout(p.width, 0) { p.place(0, 0) }
                            }.offset { IntOffset(0, (animatedOffset + userManualOffset).roundToInt()) }
                                .then(
                                    if (lyricsBlur && blurRadius > 0.dp) {
                                        Modifier.blur(blurRadius, BlurredEdgeTreatment.Unbounded)
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            when (listItem) {
                                is LyricsListItem.Indicator -> {
                                    IntervalIndicatorWithPosition(
                                        item = listItem,
                                        positionProvider = currentPositionProvider,
                                        lyricsOffset = lyricsOffsetVal,
                                        isAutoScrollEnabled = isAutoScrollEnabled,
                                        color = expressiveAccent,
                                        modifier = Modifier.fillMaxWidth().onSizeChanged { itemHeights[listIndex] = it.height }.padding(horizontal = 24.dp).wrapContentWidth(Alignment.CenterHorizontally),
                                    )
                                }
                                is LyricsListItem.Line -> {
                                    val index = listItem.index
                                    val item = listItem.entry
                                    val isActiveLine = activeLineIndices.contains(index)
                                    val pairedMainLineIndex = if (item.isBackground) (index - 1 downTo 0).firstOrNull { lines.getOrNull(it)?.isBackground == false } ?: -1 else -1
                                    
                                    val bgVisible = item.isBackground && (activeLineIndices.contains(pairedMainLineIndex) || activeLineIndices.contains(index))
                                    val pairedMainTime = if (pairedMainLineIndex != -1) lines[pairedMainLineIndex].time else null
                                    
                                    LyricsLine(
                                        index = index, item = item, isSynced = isSynced,
                                        isActiveLine = isActiveLine,
                                        bgVisible = bgVisible, isSelected = selectedIndices.contains(index),
                                        isSelectionModeActive = isSelectionModeActive, currentPositionProvider = currentPositionProvider,
                                        pairedMainTime = pairedMainTime,
                                        lyricsOffset = (currentSong?.song?.lyricsOffset ?: 0).toLong(),
                                        playerConnection = playerConnection, lyricsTextSize = 36f, lyricsLineSpacing = 1.3f,
                                        expressiveAccent = expressiveAccent, lyricsTextPosition = lyricsTextPosition,
                                        respectAgentPositioning = respectAgentPositioning, isAutoScrollEnabled = isAutoScrollEnabled,
                                        displayedCurrentLineIndex = deferredCurrentLineIndex, romanizeAsMain = romanizeAsMain,
                                        enabledLanguages = enabledLanguages, romanizeLyrics = currentSong?.romanizeLyrics == true,
                                        onSizeChanged = { itemHeights[listIndex] = it },
                                        onClick = {
                                            if (isSelectionModeActive) {
                                                if (selectedIndices.contains(index)) {
                                                    selectedIndices.remove(index)
                                                    if (selectedIndices.isEmpty()) isSelectionModeActive = false
                                                } else if (selectedIndices.size < maxSelectionLimit) selectedIndices.add(index)
                                                else showMaxSelectionToast = true
                                            } else if (changeLyrics && !isGuest) {
                                                if (item.time < playerConnection.player.duration + 30000L) {
                                                    playerConnection.seekTo((item.time - (currentSong?.song?.lyricsOffset ?: 0)).coerceAtLeast(0))
                                                } else {
                                                    scrollTargetIndex = index
                                                    deferredCurrentLineIndex = index
                                                }
                                                isAutoScrollEnabled = true
                                                lastPreviewTime = 0L
                                            }
                                        },
                                        onLongClick = {
                                            if (!isSelectionModeActive) {
                                                isSelectionModeActive = true
                                                selectedIndices.add(index)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        LyricsActionOverlay(
            modifier = Modifier.align(Alignment.BottomCenter),
            isAutoScrollEnabled = isAutoScrollEnabled, isSynced = isSynced,
            isSelectionModeActive = isSelectionModeActive, anySelected = selectedIndices.isNotEmpty(),
            onSyncClick = latestResyncLyrics,
            onCancelSelection = { isSelectionModeActive = false; selectedIndices.clear() },
            onShareSelection = {
                val text = selectedIndices.sorted().mapNotNull { lines.getOrNull(it)?.text }.joinToString("\n")
                if (text.isNotBlank()) {
                    shareDialogData = Triple(text, mediaMetadata?.title ?: "", mediaMetadata?.artists?.joinToString { it.name } ?: "")
                    showShareDialog = true
                }
                isSelectionModeActive = false; selectedIndices.clear()
            }
        )
    }

    if (showProgressDialog) {
        BasicAlertDialog(onDismissRequest = {}) {
            Card(shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Box(Modifier.padding(32.dp)) { Text(stringResource(R.string.generating_image) + "\n" + stringResource(R.string.please_wait)) }
            }
        }
    }

    if (showShareDialog && shareDialogData != null) {
        val (txt, title, arts) = shareDialogData!!
        LyricsShareDialog(
            txt = txt, title = title, arts = arts, songId = mediaMetadata?.id ?: "",
            onDismiss = { showShareDialog = false },
            onShareAsImage = {
                showShareDialog = false
                showColorPickerDialog = true
            }
        )
    }

    if (showColorPickerDialog && shareDialogData != null) {
        val (txt, title, arts) = shareDialogData!!
        LyricsColorPickerDialog(
            txt = txt, title = title, arts = arts, thumbnailUrl = mediaMetadata?.thumbnailUrl,
            lyricsTextPosition = lyricsTextPosition,
            onDismiss = { showColorPickerDialog = false },
            onShare = { bgColor, textColor, secTextColor, style, aspectRatio, lyricsSizeScale, lyricsAlignment ->
                showColorPickerDialog = false
                showProgressDialog = true
                scope.launch {
                    try {
                        val image = ComposeToImage.createLyricsImage(
                            context, mediaMetadata?.thumbnailUrl, title, arts, txt,
                            (configuration.screenWidthDp * density.density).toInt(),
                            (configuration.screenHeightDp * density.density).toInt(),
                            bgColor.toArgb(),
                            when(style) {
                                LyricsBackgroundStyle.SOLID -> LyricsBackgroundStyle.SOLID
                                LyricsBackgroundStyle.BLUR -> LyricsBackgroundStyle.BLUR
                                LyricsBackgroundStyle.GRADIENT -> LyricsBackgroundStyle.GRADIENT
                            },
                            textColor.toArgb(), secTextColor.toArgb(),
                            lyricsAlignment,
                            aspectRatio = aspectRatio,
                            lyricsSizeScale = lyricsSizeScale,
                        )
                        val uri = ComposeToImage.saveBitmapAsFile(context, image, "lyrics_${System.currentTimeMillis()}")
                        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }, context.getString(R.string.share_lyrics)))
                    } catch (e: Exception) {
                        Toast.makeText(context, context.getString(R.string.failed_to_create_image, e.message), Toast.LENGTH_SHORT).show()
                    } finally {
                        showProgressDialog = false
                    }
                }
            },
            onDownload = { bgColor, textColor, secTextColor, style, aspectRatio, lyricsSizeScale, lyricsAlignment ->
                showColorPickerDialog = false
                showProgressDialog = true
                scope.launch {
                    try {
                        val image = ComposeToImage.createLyricsImage(
                            context, mediaMetadata?.thumbnailUrl, title, arts, txt,
                            (configuration.screenWidthDp * density.density).toInt(),
                            (configuration.screenHeightDp * density.density).toInt(),
                            bgColor.toArgb(),
                            when(style) {
                                LyricsBackgroundStyle.SOLID -> LyricsBackgroundStyle.SOLID
                                LyricsBackgroundStyle.BLUR -> LyricsBackgroundStyle.BLUR
                                LyricsBackgroundStyle.GRADIENT -> LyricsBackgroundStyle.GRADIENT
                            },
                            textColor.toArgb(), secTextColor.toArgb(),
                            lyricsAlignment,
                            aspectRatio = aspectRatio,
                            lyricsSizeScale = lyricsSizeScale,
                        )
                        ComposeToImage.saveBitmapAsFile(context, image, "lyrics_${System.currentTimeMillis()}")
                        Toast.makeText(context, context.getString(R.string.saved_to_gallery), Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Toast.makeText(context, context.getString(R.string.failed_to_create_image, e.message), Toast.LENGTH_SHORT).show()
                    } finally {
                        showProgressDialog = false
                    }
                }
            }
        )
    }
}


/**
 * Indikator jeda yang membaca posisi lewat provider di scope-nya sendiri,
 * supaya update posisi per frame hanya me-recompose indikator ini, bukan
 * seluruh daftar lirik.
 */
@Composable
private fun IntervalIndicatorWithPosition(
    item: LyricsListItem.Indicator,
    positionProvider: () -> Long,
    lyricsOffset: Long,
    isAutoScrollEnabled: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val currentEffectivePosition = positionProvider() + lyricsOffset
    val visible =
        isAutoScrollEnabled &&
            currentEffectivePosition >= item.gapStartMs &&
            currentEffectivePosition <= item.gapEndMs - 650L
    IntervalIndicator(
        item.gapStartMs,
        item.gapEndMs - 650L,
        currentEffectivePosition,
        visible,
        color,
        modifier,
    )
}
