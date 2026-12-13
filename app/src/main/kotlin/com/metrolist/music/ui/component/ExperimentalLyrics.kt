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
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import android.text.Layout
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
import com.metrolist.music.constants.AiSystemPromptKey
import com.metrolist.music.constants.DeeplApiKey
import com.metrolist.music.constants.DeeplFormalityKey
import com.metrolist.music.constants.LyricsClickKey
import com.metrolist.music.constants.LyricsBlurKey
import com.metrolist.music.constants.LyricsThumbnailTopKey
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

private val LYRICS_ITEM_GAP_DP = 16.dp
private val LYRICS_FADE_TOP_DP = 130.dp
private val LYRICS_FADE_BOTTOM_DP = 160.dp
private const val LYRICS_PREVIEW_TIME = 8000L

// Mekanisme gerak lirik diadaptasi dari BitChord (GPL-3.0,
// github.com/kushagrasinghx/BitChord, PlayerLyrics.kt): daftar digeser
// sebagai satu animasi scroll bersama yang mulai jalan selama jeda sunyi
// sebelum baris berikutnya dinyanyikan, jadi barisnya sudah sampai di
// tempat pas kata pertamanya bunyi. Satu kurva easing yang sama dipakai
// scroll dan redup baris, dan baris di belakang jangkar menyusul dengan
// jeda kecil (stagger) yang dihitung dari satu jam bersama, bukan animasi
// per baris. Tampilan barisnya sendiri tidak diubah.
// Blur per jarak dari baris aktif, nilai BitChord persis.
private val LYRICS_BLUR_FALLOFF_DP = floatArrayOf(0f, 1f, 1f, 1.7f, 2.4f)

internal val LyricsMotionEasing = CubicBezierEasing(0.41f, 0f, 0.12f, 0.99f)
private const val LYRICS_SCROLL_LEAD_MIN_MS = 350L
private const val LYRICS_SCROLL_LEAD_MAX_MS = 500L
private const val LYRICS_SETTLE_MS = 400
private const val LYRICS_STAGGER_STEPS = 3
private const val LYRICS_STAGGER_FRACTION = 0.06f

/** Satu perpindahan jangkar: sejauh apa daftar bergerak dan berapa lama. */
private class LyricsScrollRun(val id: Int, val delta: Float, val durationMs: Int) {
    /** Baris terakhir yang menyusul tiba sekian lama setelah daftar berangkat. */
    val spanMs: Float get() = durationMs * (1f + LYRICS_STAGGER_FRACTION * LYRICS_STAGGER_STEPS)
}

/**
 * Berapa lama sebelum baris berikutnya mulai dinyanyikan daftar mulai
 * bergerak ke sana — sekaligus durasi geraknya, angka yang sama.
 *
 * Itu jeda sunyi antara kata terakhir baris yang sedang dinyanyikan dan
 * kata pertama baris berikutnya, dibatasi di kedua ujungnya: jeda itu di
 * satu lagu cuma tarikan napas, di lagu lain setengah bait, dan dua-duanya
 * bukan yang enak dibaca. Baris tanpa timing per kata tidak punya akhir
 * yang pasti, jadi akhirnya dianggap di tiga perempat jalan ke baris
 * berikutnya.
 */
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

    DisposableEffect(Unit) {
        LyricsTranslationHelper.setCompositionActive(true)
        onDispose {
            LyricsTranslationHelper.setCompositionActive(false)
            LyricsTranslationHelper.cancelTranslation()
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
    var currentLeadMs by remember { mutableLongStateOf(LYRICS_SCROLL_LEAD_MIN_MS) }
    var previousScrollActiveIndices by remember { mutableStateOf(emptySet<Int>()) }

    // State object, bukan delegate: posisi berubah tiap frame dan
    // membacanya di komposisi bikin seluruh daftar recompose tiap
    // frame. Yang butuh posisi membaca .longValue di derivedState
    // atau di baris aktif saja, ala LyricClock BitChord.
    val currentPositionState = remember { mutableLongStateOf(0L) }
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

    LaunchedEffect(lyrics, lines) {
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
            
            currentPositionState.longValue = position
            smoothPositionForSync = position
            
            val lyricsOffset = currentSong?.song?.lyricsOffset ?: 0
            val effectivePosition = position + lyricsOffset
            
            val initialActiveIndices = findActiveLineIndices(lines, effectivePosition)
            // Jangkar pindah duluan selama jeda sebelum baris berikutnya
            // dinyanyikan (scroll lead ala BitChord), jadi daftar naik
            // sebelum liriknya mulai, bukan mengejar sesudahnya. Sorotan
            // baris aktif tetap di posisi sebenarnya.
            val leadMs = lyricsScrollLeadMs(lines, effectivePosition)
            currentLeadMs = leadMs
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

    LaunchedEffect(lyrics, lines) {
        isAutoScrollEnabled = true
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
    
    // Terjemahan dimatikan: teks terjemahan dibersihkan dan auto-scroll
    // dinyalakan lagi. Tinggi baris diurus LazyColumn, jadi tidak ada
    // peta tinggi yang perlu direset.
    LaunchedEffect(lines) {
        LyricsTranslationHelper.clearTranslationsTrigger.collectLatest {
            lines.forEach { it.translatedTextFlow.value = null }
            isAutoScrollEnabled = true
        }
    }

    val focusListIndex by remember(mergedLyricsList, deferredCurrentLineIndex) {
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

    // Mesin geraknya: LazyColumn (cuma baris yang kelihatan yang
    // di-compose) digeser satu animasi bersama. Dulu semua baris
    // di-compose terus dan tiap baris dianimasikan sendiri-sendiri
    // pakai offset fase layout — itu yang bikin patah-patah di HP rendah.
    val listState = rememberLazyListState()
    var placed by remember(lines) { mutableStateOf(false) }
    var run by remember(lines) { mutableStateOf(LyricsScrollRun(0, 0f, LYRICS_SETTLE_MS)) }
    val since = remember(lines) { mutableFloatStateOf(0f) }
    LaunchedEffect(run.id) {
        if (run.id == 0) return@LaunchedEffect
        animate(
            initialValue = 0f,
            targetValue = run.spanMs,
            animationSpec = tween(run.spanMs.toInt(), easing = LinearEasing),
        ) { value, _ -> since.floatValue = value }
    }
    // LayoutInfo berubah tiap frame scroll; yang diamati cuma tingginya
    // supaya seluruh daftar tidak di-recompose tiap piksel.
    val viewportHeight by remember(listState) {
        derivedStateOf { listState.layoutInfo.viewportSize.height }
    }
    // Celah di atas baris jangkar (padding atas item), supaya yang
    // ditengahkan tetap isi barisnya, persis jangkar lama.
    val focusGapPx = with(density) {
        val focusItem = mergedLyricsList.getOrNull(focusListIndex)
        if (focusListIndex > 0 && focusItem is LyricsListItem.Line && !focusItem.entry.isBackground) {
            LYRICS_ITEM_GAP_DP.toPx()
        } else {
            0f
        }
    }
    // Di mana baris setinggi [size] harus duduk, dalam koordinat offset
    // daftarnya sendiri, supaya tengah isinya tepat di tengah viewport.
    // Tengahnya dihitung dari viewportStartOffset/viewportEndOffset
    // persis kayak BitChord — koordinat offset item itu bergeser oleh
    // content padding, jadi viewportHeight / 2 saja meleset sejauh
    // padding atasnya dan baris aktifnya nempel di bawah, bukan tengah.
    val focusOffset: (Int) -> Int = { size ->
        val info = listState.layoutInfo
        val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
        if (lyricsThumbnailTop) {
            // Mode thumbnail di atas ala BitChord: atas baris aktif
            // nempel 28dp di bawah header, baris sebelumnya kepotong
            // di atasnya. Ukuran baris saling menghapus di rumus ini.
            center - viewportHeight / 2 + with(density) { 28.dp.roundToPx() }
        } else {
            center - ((size + focusGapPx) / 2).toInt()
        }
    }

    val selectionActiveNow by rememberUpdatedState(isSelectionModeActive)
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                isAutoScrollEnabled = false
                if (!selectionActiveNow) lastPreviewTime = System.currentTimeMillis()
            }
        }
    }

    // Ditutup lalu dibuka lagi: jangkar langsung di baris yang sedang
    // dinyanyikan, tanpa animasi mengejar dari posisi terakhir.
    LaunchedEffect(showLyrics) {
        if (!showLyrics) placed = false
    }

    LaunchedEffect(focusListIndex, isAutoScrollEnabled, mergedLyricsList, showLyrics, viewportHeight) {
        if (!showLyrics || !isAutoScrollEnabled || !isSynced) return@LaunchedEffect
        if (mergedLyricsList.isEmpty() || focusListIndex !in mergedLyricsList.indices) {
            return@LaunchedEffect
        }
        // Padding atas setengah viewport baru ada seframe setelah
        // viewport-nya ada; menempatkan baris sebelum itu bikin dia
        // meleset sejauh padding itu dari tengah.
        snapshotFlow { listState.layoutInfo }.first {
            it.viewportSize.height > 0 && it.beforeContentPadding > 0
        }
        if (!placed) {
            listState.scrollToItem(focusListIndex, scrollOffset = -focusOffset(0))
            // Tinggi baris baru ketahuan setelah ter-layout, dan
            // menengahkan butuh setengahnya.
            listState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.index == focusListIndex }
                ?.let { listState.scrollBy((it.offset - focusOffset(it.size)).toFloat()) }
            placed = true
            return@LaunchedEffect
        }
        val visible = listState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.index == focusListIndex }
        if (visible != null) {
            // Kasus biasa pindah ke baris berikutnya: jaraknya ketahuan,
            // jadi geraknya dikasih durasi jeda run-up-nya sendiri dan
            // kurva yang sama dengan baris yang menyusul.
            val distance = (visible.offset - focusOffset(visible.size)).toFloat()
            if (abs(distance) < 1f) return@LaunchedEffect
            val span = currentLeadMs.toInt()
            run = LyricsScrollRun(run.id + 1, distance, span)
            listState.animateScrollBy(
                value = distance,
                animationSpec = tween(durationMillis = span, easing = LyricsMotionEasing),
            )
        } else {
            // Di luar layar — habis seek, atau jeda panjang yang dilewati.
            // Jaraknya tidak ketahuan tanpa me-layout barisnya, jadi
            // diserahkan ke scroll bertahap bawaan daftar.
            listState.animateScrollToItem(focusListIndex, scrollOffset = -focusOffset(0))
            listState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.index == focusListIndex }
                ?.let {
                    val distance = (it.offset - focusOffset(it.size)).toFloat()
                    if (abs(distance) >= 1f) {
                        run = LyricsScrollRun(run.id + 1, distance, LYRICS_SETTLE_MS)
                        listState.animateScrollBy(
                            value = distance,
                            animationSpec = tween(LYRICS_SETTLE_MS, easing = LyricsMotionEasing),
                        )
                    }
                }
        }
    }

    val latestResyncLyrics by rememberUpdatedState(
        newValue = {
            var target = scrollTargetIndex
            if (target == -1) {
                target =
                    findActiveLineIndices(
                        lines,
                        currentPositionState.longValue + (currentSong?.song?.lyricsOffset ?: 0),
                    ).maxOrNull() ?: -1
            }
            if (target != -1) {
                deferredCurrentLineIndex = target
                scrollTargetIndex = target
            }
            isAutoScrollEnabled = true
        },
    )

    BoxWithConstraints(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize().padding(bottom = 12.dp)
    ) {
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
            // Dari maxHeight wadahnya, bukan dari viewportHeight terukur:
            // padding atas ini harus sudah benar sejak frame pertama.
            // Kalau dia berubah dari 0 ke setengah viewport setelah
            // daftar ter-layout, semua baris bergeser turun setengah
            // viewport dan jangkarnya jadi nempel di bawah, bukan tengah.
            val halfViewport = maxHeight / 2
            val lyricsOffsetVal = (currentSong?.song?.lyricsOffset ?: 0).toLong()
            val lyricsOffsetForItems = lyricsOffsetVal
            LazyColumn(
                state = listState,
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
                    }),
                // Setengah viewport di atas baris pertama dan di bawah
                // baris terakhir, supaya keduanya juga bisa ditengahkan.
                contentPadding = PaddingValues(
                    top = if (lyricsThumbnailTop) 28.dp else halfViewport,
                    bottom = if (lyricsThumbnailTop) maxHeight * 0.86f else halfViewport,
                ),
            ) {
                itemsIndexed(
                    mergedLyricsList,
                    key = { _, item ->
                        when (item) {
                            is LyricsListItem.Line -> "line-${item.index}"
                            is LyricsListItem.Indicator -> "ind-${item.afterLineIndex}"
                        }
                    },
                ) { listIndex, listItem ->
                    // Baris di belakang jangkar menyusul; yang ditinggalkan
                    // tiba barengan. Ditahan melawan gerakan daftarnya
                    // sendiri: daftar sudah membawa baris ini sebagian
                    // jalan, jadi mengembalikan yang belum jadi haknya
                    // yang membuatnya tertinggal. Satu kurva buat keduanya,
                    // jadi baris tanpa jeda diam persis terhadap daftar.
                    val behind = if (run.delta >= 0f) listIndex - focusListIndex else focusListIndex - listIndex
                    val staggerDelay = behind.coerceIn(0, LYRICS_STAGGER_STEPS) *
                        LYRICS_STAGGER_FRACTION * run.durationMs
                    // Blur baris tidak aktif ala BitChord: makin jauh dari
                    // baris aktif makin blur. Modifier.blur cuma jalan di
                    // Android 12+, di bawahnya no-op dan redup alpha yang
                    // bawa hierarkinya. Scroll manual / mode pilih /
                    // belum ada baris aktif: blur hilang biar kebaca.
                    val blurLineIndex = when (listItem) {
                        is LyricsListItem.Line -> listItem.index
                        is LyricsListItem.Indicator -> listItem.afterLineIndex
                    }
                    val blurDistance = kotlin.math.abs(blurLineIndex - deferredCurrentLineIndex)
                    val blurRadius by animateDpAsState(
                        targetValue = if (
                            !lyricsBlur || !isAutoScrollEnabled || isSelectionModeActive ||
                            deferredCurrentLineIndex < 0 || blurDistance == 0
                        ) {
                            0.dp
                        } else {
                            LYRICS_BLUR_FALLOFF_DP[blurDistance.coerceAtMost(LYRICS_BLUR_FALLOFF_DP.lastIndex)].dp
                        },
                        animationSpec = tween(LYRICS_SETTLE_MS, easing = LyricsMotionEasing),
                        label = "lyricsBlur",
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                top = if (listIndex > 0 && listItem is LyricsListItem.Line && !listItem.entry.isBackground) {
                                    LYRICS_ITEM_GAP_DP
                                } else {
                                    0.dp
                                }
                            )
                            .graphicsLayer {
                                translationY = if (staggerDelay <= 0f) {
                                    0f
                                } else {
                                    val elapsed = since.floatValue
                                    run.delta * (
                                        LyricsMotionEasing.transform(
                                            (elapsed / run.durationMs).coerceIn(0f, 1f)
                                        ) - LyricsMotionEasing.transform(
                                            ((elapsed - staggerDelay) / run.durationMs).coerceIn(0f, 1f)
                                        )
                                    )
                                }
                            }
                            .blur(blurRadius, BlurredEdgeTreatment.Unbounded)
                    ) {
                        when (listItem) {
                            is LyricsListItem.Indicator -> {
                                val visible by remember(listItem, isAutoScrollEnabled) {
                                    derivedStateOf {
                                        val pos = currentPositionState.longValue + lyricsOffsetForItems
                                        isAutoScrollEnabled &&
                                            pos >= listItem.gapStartMs &&
                                            pos <= listItem.gapEndMs - 650L
                                    }
                                }
                                val indicatorPosition by remember(listItem) {
                                    derivedStateOf {
                                        if (visible) currentPositionState.longValue + lyricsOffsetForItems else listItem.gapStartMs
                                    }
                                }
                                IntervalIndicator(listItem.gapStartMs, listItem.gapEndMs - 650L, indicatorPosition, visible, expressiveAccent,
                                    Modifier.fillMaxWidth().padding(horizontal = 24.dp).wrapContentWidth(Alignment.CenterHorizontally))
                            }
                            is LyricsListItem.Line -> {
                                val index = listItem.index
                                val item = listItem.entry
                                val isActiveLine = activeLineIndices.contains(index)
                                val pairedMainLineIndex = if (item.isBackground) (index - 1 downTo 0).firstOrNull { lines.getOrNull(it)?.isBackground == false } ?: -1 else -1

                                val bgVisible by remember(item, pairedMainLineIndex, activeLineIndices) {
                                    derivedStateOf {
                                        val pos = currentPositionState.longValue + lyricsOffsetForItems
                                        val isInGapWithMain = if (item.isBackground && pairedMainLineIndex != -1) {
                                            val pairedMainLine = lines[pairedMainLineIndex]
                                            pos >= pairedMainLine.time && pos <= item.time
                                        } else false
                                        item.isBackground && (activeLineIndices.contains(pairedMainLineIndex) || activeLineIndices.contains(index) || isInGapWithMain)
                                    }
                                }

                                LyricsLine(
                                    index = index, item = item, isSynced = isSynced,
                                    isActiveLine = isActiveLine,
                                    bgVisible = bgVisible, isSelected = selectedIndices.contains(index),
                                    isSelectionModeActive = isSelectionModeActive, positionState = currentPositionState,
                                    lyricsOffset = (currentSong?.song?.lyricsOffset ?: 0).toLong(),
                                    playerConnection = playerConnection, lyricsTextSize = 36f, lyricsLineSpacing = 1.3f,
                                    expressiveAccent = expressiveAccent, lyricsTextPosition = lyricsTextPosition,
                                    respectAgentPositioning = respectAgentPositioning, isAutoScrollEnabled = isAutoScrollEnabled,
                                    displayedCurrentLineIndex = deferredCurrentLineIndex, romanizeAsMain = romanizeAsMain,
                                    enabledLanguages = enabledLanguages, romanizeLyrics = currentSong?.romanizeLyrics == true,
                                    onSizeChanged = {},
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
