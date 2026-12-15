/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.player

import com.metrolist.music.lyrics.upsertLyricsKeepingTranslation

import androidx.activity.compose.BackHandler
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Player.STATE_ENDED
import androidx.navigation.NavController
import androidx.palette.graphics.Palette
import com.metrolist.music.LocalNavController
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.metrolist.music.LocalDatabase
import com.metrolist.music.LocalDownloadUtil
import com.metrolist.music.LocalListenTogetherManager
import com.metrolist.music.LocalPlayerConnection
import com.metrolist.music.R
import com.metrolist.music.constants.CropAlbumArtKey
import com.metrolist.music.constants.DarkModeKey
import com.metrolist.music.constants.HidePlayerThumbnailKey
import com.metrolist.music.constants.HideStatusBarOnFullscreenKey
import com.metrolist.music.constants.KeepScreenOn
import com.metrolist.music.constants.LyricsThumbnailTopKey
import com.metrolist.music.constants.PlayerBackgroundStyle
import com.metrolist.music.constants.PlayerBackgroundStyleKey
import com.metrolist.music.constants.PlayerThumbnailStyle
import com.metrolist.music.constants.PlayerThumbnailStyleKey
import com.metrolist.music.constants.PlayerButtonsStyle
import com.metrolist.music.constants.PlayerButtonsStyleKey
import com.metrolist.music.constants.PreferWordSyncedLyricsKey
import com.metrolist.music.constants.PlayerHorizontalPadding
import com.metrolist.music.constants.QueuePeekHeight
import com.metrolist.music.constants.SleepTimerDefaultKey
import com.metrolist.music.constants.SleepTimerFadeOutKey
import com.metrolist.music.constants.SleepTimerStopAfterCurrentSongKey
import com.metrolist.music.constants.SliderStyle
import com.metrolist.music.constants.SliderStyleKey
import com.metrolist.music.constants.SquigglySliderKey
import com.metrolist.music.constants.ThumbnailCornerRadius
import com.metrolist.music.constants.UseNewPlayerDesignKey
import com.metrolist.music.db.entities.LyricsEntity
import com.metrolist.music.extensions.metadata
import com.metrolist.music.extensions.togglePlayPause
import com.metrolist.music.listentogether.RoomRole
import com.metrolist.music.models.MediaMetadata
import com.metrolist.music.ui.component.BottomSheet
import com.metrolist.music.ui.component.BottomSheetState
import com.metrolist.music.ui.component.LocalBottomSheetPageState
import com.metrolist.music.ui.component.LocalMenuState
import com.metrolist.music.ui.component.Lyrics
import com.metrolist.music.ui.component.PlayerSliderTrack
import com.metrolist.music.ui.component.ResizableIconButton
import com.metrolist.music.ui.component.SquigglySlider
import com.metrolist.music.ui.component.WavySlider
import com.metrolist.music.ui.component.rememberBottomSheetState
import com.metrolist.music.ui.menu.PlayerMenu
import com.metrolist.music.ui.screens.settings.DarkMode
import com.metrolist.music.ui.theme.PlayerColorExtractor
import com.metrolist.music.ui.theme.PlayerSliderColors
import com.metrolist.music.ui.utils.ShowMediaInfo
import com.metrolist.music.ui.utils.ShowOffsetDialog
import com.metrolist.music.ui.utils.resize
import com.metrolist.music.utils.dataStore
import com.metrolist.music.utils.MeowsicLinks
import com.metrolist.music.utils.makeTimeString
import com.metrolist.music.utils.rememberEnumPreference
import com.metrolist.music.utils.rememberPreference
import com.metrolist.music.utils.safeDataStoreEdit
import dagger.hilt.android.EntryPointAccessors
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.ArtistItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt
import com.metrolist.music.ui.component.Icon as MIcon
import com.metrolist.music.constants.SleepTimerDefaultKey
import com.metrolist.music.constants.SleepTimerFadeOutKey
import com.metrolist.music.constants.SleepTimerStopAfterCurrentSongKey


@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun BottomSheetPlayer(
    state: BottomSheetState,
    navController: NavController,
    modifier: Modifier = Modifier,
    pureBlack: Boolean,
) {
    val context = LocalContext.current
    val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val menuState = LocalMenuState.current
    val sleepTimerDefaultSetTemplate = stringResource(R.string.sleep_timer_default_set)
    val copiedTitleStr = stringResource(R.string.copied_title)
    val copiedArtistStr = stringResource(R.string.copied_artist)
    val bottomSheetPageState = LocalBottomSheetPageState.current
    val playerConnection = LocalPlayerConnection.current ?: return

    val (useNewPlayerDesign, onUseNewPlayerDesignChange) =
        rememberPreference(
            UseNewPlayerDesignKey,
            defaultValue = true,
        )
    val (hidePlayerThumbnail, onHidePlayerThumbnailChange) = rememberPreference(HidePlayerThumbnailKey, false)
    val (hideStatusBarOnFullscreen) = rememberPreference(HideStatusBarOnFullscreenKey, false)
    val cropAlbumArt by rememberPreference(CropAlbumArtKey, false)
    val lyricsThumbnailTop by rememberPreference(LyricsThumbnailTopKey, false)

    var showInlineLyrics by rememberSaveable {
        mutableStateOf(false)
    }

    // Arah transisi lirik terakhir. Masuk lirik: shared element artwork
    // mengecil ke baris judul. Keluar lirik: persis versi GitHub lama,
    // crossfade polos tanpa shared element kecil->besar.
    var lyricsExitTransition by remember { mutableStateOf(false) }

    // Tahan pre-warm lirik selama crossfade keluar berjalan. Tanpa ini,
    // pre-warm langsung compose InlineLyricsView kedua (tersembunyi) di
    // frame yang sama saat lirik asli masih fade keluar, jadi transisi
    // keluar membayar dua komposisi lirik sekaligus dan patah-patah.
    var lyricsPrewarmHeld by remember { mutableStateOf(false) }
    LaunchedEffect(lyricsPrewarmHeld) {
        if (lyricsPrewarmHeld) {
            delay(450)
            lyricsPrewarmHeld = false
        }
    }

    // Setelah crossfade keluar selesai, kembalikan flag arah ke false
    // supaya artwork besar memakai shared element lagi selagi diam di
    // full player. Shared element butuh bounds awal yang sudah
    // terdaftar sebelum transisi masuk dimulai; kalau modifier-nya baru
    // muncul di frame yang sama saat lirik dibuka, transisi masuk
    // berikutnya jatuh jadi fade polos (masuk pertama smooth, masuk
    // kedua dan seterusnya fade).
    LaunchedEffect(lyricsExitTransition) {
        if (lyricsExitTransition) {
            delay(450)
            lyricsExitTransition = false
        }
    }


    var isFullScreen by rememberSaveable {
        mutableStateOf(false)
    }

    // Mode miring — dipakai juga oleh warna teks & background di bawah,
    // jadi didefinisikan di sini (bukan di dekat layout).
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Thumbnail penuh ala Metrolist v14 (PlayerThumbnailStyle): artwork
    // jadi background full-bleed. Setting = default; tap 1x di thumbnail
    // men-toggle sementara (override, tidak mengubah setting); tap 2x
    // cepat tetap skip detik. v14: fullscreen cuma portrait.
    val (thumbnailStyle, _) =
        rememberEnumPreference(
            PlayerThumbnailStyleKey,
            defaultValue = PlayerThumbnailStyle.COMPACT,
        )
    var fullThumbnailOverride by rememberSaveable {
        mutableStateOf<Boolean?>(null)
    }
    val isFullThumbnail =
        !isLandscape && (fullThumbnailOverride ?: (thumbnailStyle == PlayerThumbnailStyle.FULLSCREEN))

    val playerBackground by rememberEnumPreference(
        key = PlayerBackgroundStyleKey,
        defaultValue = PlayerBackgroundStyle.default,
    )
    val playerButtonsStyle by rememberEnumPreference(
        key = PlayerButtonsStyleKey,
        defaultValue = PlayerButtonsStyle.DEFAULT,
    )

    val isSystemInDarkTheme = isSystemInDarkTheme()
    val darkTheme by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
    val useDarkTheme =
        remember(darkTheme, isSystemInDarkTheme) {
            if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
        }

    val shouldUseDarkButtonColors =
        remember(playerBackground, useDarkTheme) {
            when (playerBackground) {
                PlayerBackgroundStyle.BLUR, PlayerBackgroundStyle.GRADIENT -> true
                PlayerBackgroundStyle.DEFAULT -> useDarkTheme
            }
        }

    val isPlaying by playerConnection.isPlaying.collectAsState()
    val isKeepScreenOn by rememberPreference(KeepScreenOn, false)
    val keepScreenOn = isPlaying && isKeepScreenOn

    DisposableEffect(playerBackground, state.isExpanded, useDarkTheme, keepScreenOn, isFullScreen, hideStatusBarOnFullscreen) {
        val window = (context as? android.app.Activity)?.window
        if (window != null && state.isExpanded) {
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)

            when (playerBackground) {
                PlayerBackgroundStyle.BLUR, PlayerBackgroundStyle.GRADIENT -> {
                    insetsController.isAppearanceLightStatusBars = false
                }

                PlayerBackgroundStyle.DEFAULT -> {
                    insetsController.isAppearanceLightStatusBars = !useDarkTheme
                }
            }

            if (isFullScreen && hideStatusBarOnFullscreen) {
                insetsController.hide(WindowInsetsCompat.Type.statusBars())
                insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                insetsController.show(WindowInsetsCompat.Type.statusBars())
            }

            if (keepScreenOn && state.isExpanded) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }

        onDispose {
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                insetsController.isAppearanceLightStatusBars = !useDarkTheme
                insetsController.show(WindowInsetsCompat.Type.statusBars())
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    BackHandler(enabled = state.isExpanded) {
        state.collapseSoft()
    }

    val onBackgroundColor =
        when (playerBackground) {
            PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.onSurface
        }
    val useBlackBackground =
        remember(isSystemInDarkTheme, darkTheme, pureBlack) {
            val useDarkTheme =
                if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
            useDarkTheme && pureBlack
        }

    val playbackState by playerConnection.playbackState.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
    val currentSong by playerConnection.currentSong.collectAsStateWithLifecycle(initialValue = null)

    // Pre-warm lirik: compose sekali di latar (tidak ditempatkan) setelah
    // player terbuka, supaya komposisi + ukur teks pertama tidak dibayar
    // di tengah transisi tombol lirik. Mode thumbnail bawah area liriknya
    // lebih tinggi dari mode thumbnail atas, jadi frame pertamanya lebih
    // berat dan gerakannya terasa patah-patah.
    // Pre-warm konten full player: compose + layout sekali di latar
    // (tidak ditempatkan) setelah miniplayer settle, supaya frame
    // pertama animasi expand tidak membayar compose seluruh player
    // (shared element, carousel artwork, kontrol, pil antrean) di
    // tengah gerakan. Jeda 700ms supaya tidak berebut frame dengan
    // animasi munculnya miniplayer pas lagu diketuk.
    var playerContentPrewarmed by remember { mutableStateOf(false) }
    LaunchedEffect(state.isCollapsed) {
        if (state.isCollapsed && !playerContentPrewarmed) {
            delay(700)
            playerContentPrewarmed = true
        }
    }

    var lyricsPrewarmed by remember(mediaMetadata?.id) { mutableStateOf(false) }
    LaunchedEffect(state.isExpanded, mediaMetadata?.id, showInlineLyrics) {
        if (state.isExpanded && !showInlineLyrics && !lyricsPrewarmed) {
            // 400ms (sama kayak pre-warm antrean): 900ms terlalu lama,
            // tombol lirik yang diketuk cepat tetap membayar compose
            // lirik pertama di tengah transisi shared element.
            delay(400)
            lyricsPrewarmed = true
        }
    }

    // Lirik di-fetch otomatis begitu lagu dimulai (nggak perlu buka panel lirik
    // dulu). Sebelumnya efek ini ada di InlineLyricsView yang baru tersusun saat
    // panel lirik dibuka, jadi fetch-nya cuma jalan di kondisi itu.
    val database = LocalDatabase.current
    val lyricsForFetch by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
    val preferWordSyncedLyrics by rememberPreference(PreferWordSyncedLyricsKey, true)
    val queueWindowsForLyrics by playerConnection.queueWindows.collectAsStateWithLifecycle(initialValue = emptyList())
    val currentWindowIndexForLyrics by playerConnection.currentWindowIndex.collectAsStateWithLifecycle(initialValue = -1)
    val nextMetadataForLyrics =
        remember(queueWindowsForLyrics, currentWindowIndexForLyrics) {
            if (currentWindowIndexForLyrics >= 0 && currentWindowIndexForLyrics + 1 < queueWindowsForLyrics.size) {
                queueWindowsForLyrics[currentWindowIndexForLyrics + 1].mediaItem.metadata
            } else {
                null
            }
        }

    // Lirik lama dari provider kubu rendah (LrcLib/KuGou/YouTube) di-upgrade
    // sekali per lagu supaya urutan kubu tetap dihormati.
    // Sekali per proses: buang lirik lama yang tersimpan dari kubu paling bawah.
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            try {
                database.withTransaction { deleteLowTierLyrics() }
            } catch (_: Exception) {
            }
        }
    }

    val lowTierLyricsProviders = remember { setOf("LrcLib", "YouTube Music", "YouTube Subtitle") }
    // KuGou sekarang ikut disimpan: liriknya per kata dan sudah stabil.
    val nonCachedLyricsProviders = remember { setOf("YouTube Music", "YouTube Subtitle") }

    // Status app terlihat di layar. Prefetch lagu berikutnya hanya jalan di
    // foreground supaya kuota nggak kepakai saat layar mati.
    var appInForeground by remember {
        mutableStateOf(
            ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED),
        )
    }
    DisposableEffect(Unit) {
        val lifecycle = ProcessLifecycleOwner.get().lifecycle
        val observer =
            androidx.lifecycle.LifecycleEventObserver { _, _ ->
                appInForeground = lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
            }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val preferredLyricsProviders = remember { setOf("BetterLyrics", "Unison", "LyricsPlus") }
    LaunchedEffect(mediaMetadata?.id, lyricsForFetch, appInForeground) {
        val currentMeta = mediaMetadata ?: return@LaunchedEffect
        val cachedForCurrent = lyricsForFetch?.takeIf { it.id == currentMeta.id }
        val entryPoint =
            EntryPointAccessors.fromApplication(
                context.applicationContext,
                com.metrolist.music.di.LyricsHelperEntryPoint::class.java,
            )

        // Lirik sudah ada (dari cache): langsung pakai, tanpa penukaran diam-diam —
        // kecuali toggle per kata nyala dan cache-nya cuma per baris (ala v14:
        // cache cuma dipakai kalau tingkat timingnya sudah sesuai).
        val cachedUsable = cachedForCurrent?.takeIf {
            // Baris "tidak ditemukan" yang terlanjur tersimpan (mis. dari
            // prefetch yang gagal) BUKAN cache yang valid: lagu harus
            // di-fetch ulang, bukan langsung dianggap tidak ada lirik.
            it.lyrics != LyricsEntity.LYRICS_NOT_FOUND &&
                (!preferWordSyncedLyrics ||
                    com.metrolist.music.lyrics.LyricsUtils.lyricsTimingKind(
                        com.metrolist.music.lyrics.LyricsUtils.parseLyrics(it.lyrics),
                    ) >= com.metrolist.music.lyrics.LyricsTimingKind.WORD_SYNCED)
        }
        if (cachedUsable != null) return@LaunchedEffect

        // Lirik yang gagal di-fetch di background (mis. skip lewat notifikasi
        // saat app tidak aktif) jangan di-fetch ulang di background juga —
        // efek ini jalan lagi saat app kembali foreground (appInForeground
        // jadi key) dan fetch diulang di sana. Tanpa ini, hasil NOT_FOUND
        // dari background nempel terus walau provider sebenarnya punya lirik.
        if (!appInForeground && cachedForCurrent?.lyrics == LyricsEntity.LYRICS_NOT_FOUND) return@LaunchedEffect

        // Belum ada lirik: ambil dari provider sesuai urutan (ala v14).
        val startedAt = System.currentTimeMillis()
        val fetched = entryPoint.lyricsHelper().getLyrics(currentMeta)
        com.metrolist.music.lyrics.LyricsStats.lastTrackId = currentMeta.id
        com.metrolist.music.lyrics.LyricsStats.last =
            "%s • %.1f dtk • %s".format(
                fetched.provider,
                (System.currentTimeMillis() - startedAt) / 1000.0,
                if (WORD_TIMING_REGEX.containsMatchIn(fetched.lyrics)) "per kata" else "per baris",
            ) + (com.metrolist.music.lyrics.LyricsStats.detail?.let { " [$it]" } ?: "")
        // Catat hasil fetch ke playback.log: lirik yang kadang muncul kadang
        // tidak itu soal timing — dari log ini kelihatan provider mana yang
        // dicoba, berapa detik masing-masing, dan apakah cap total yang
        // memotong pencarian. Tanpa ini penyebabnya cuma bisa ditebak.
        com.metrolist.music.playback.PlaybackLog.log(
            "lyrics",
            "fetch ${currentMeta.id} ${com.metrolist.music.lyrics.LyricsStats.last}",
        )
        // Kegagalan JANGAN disimpan: dulu LYRICS_NOT_FOUND ditulis permanen
        // sehingga lagu yang sekali gagal terus "tidak ditemukan" walau nanti
        // providernya sudah punya. Sekarang hanya ditampilkan sementara.
        val notFound =
            fetched.lyrics == LyricsEntity.LYRICS_NOT_FOUND ||
                fetched.provider.isBlank()
        if (notFound) {
            playerConnection.setTransientLyrics(LyricsEntity(currentMeta.id, fetched.lyrics, fetched.provider))
            return@LaunchedEffect
        }

        if (fetched.provider in nonCachedLyricsProviders) {
            playerConnection.setTransientLyrics(LyricsEntity(currentMeta.id, fetched.lyrics, fetched.provider))
        } else {
            playerConnection.setTransientLyrics(null)
            withContext(Dispatchers.IO) {
                database.upsertLyricsKeepingTranslation(
                    LyricsEntity(currentMeta.id, fetched.lyrics, fetched.provider),
                )
            }
        }
    }

    // Prefetch lirik lagu berikutnya supaya saat skip sudah siap.
    LaunchedEffect(nextMetadataForLyrics?.id, mediaMetadata?.id, lyricsForFetch?.id, appInForeground) {
        val nextMeta = nextMetadataForLyrics ?: return@LaunchedEffect
        if (!appInForeground) return@LaunchedEffect
        if (lyricsForFetch?.id != mediaMetadata?.id) return@LaunchedEffect
        val existing =
            withContext(Dispatchers.IO) {
                runCatching { database.lyrics(nextMeta.id).first() }.getOrNull()
            }
        // Baris NOT_FOUND yang terlanjur tersimpan bukan alasan untuk skip:
        // lagu itu harus dicoba lagi (provider bisa saja sudah punya liriknya
        // sekarang). Hanya baris lirik yang valid yang menghentikan prefetch.
        if (existing != null && existing.lyrics != LyricsEntity.LYRICS_NOT_FOUND) return@LaunchedEffect
        delay(600)
        val entryPoint =
            EntryPointAccessors.fromApplication(
                context.applicationContext,
                com.metrolist.music.di.LyricsHelperEntryPoint::class.java,
            )
        if (!appInForeground) return@LaunchedEffect
        val fetched = entryPoint.lyricsHelper().getLyrics(nextMeta)
        if (fetched.provider in nonCachedLyricsProviders) return@LaunchedEffect
        // Kegagalan JANGAN disimpan — sama kayak fetch utama di atas:
        // sekali "tidak ditemukan" tertulis permanen, lagu itu tidak akan
        // pernah di-fetch ulang walau providernya sudah punya liriknya.
        if (fetched.lyrics == LyricsEntity.LYRICS_NOT_FOUND || fetched.provider.isBlank()) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            database.upsertLyricsKeepingTranslation(
                LyricsEntity(nextMeta.id, fetched.lyrics, fetched.provider),
            )
        }
    }

    val automix by playerConnection.service.automixItems.collectAsStateWithLifecycle()
    val repeatMode by playerConnection.repeatMode.collectAsStateWithLifecycle()
    val canSkipPrevious by playerConnection.canSkipPrevious.collectAsStateWithLifecycle()
    val canSkipNext by playerConnection.canSkipNext.collectAsStateWithLifecycle()
    val isMuted by playerConnection.isMuted.collectAsStateWithLifecycle()

    val sliderStyle by rememberEnumPreference(SliderStyleKey, SliderStyle.WAVY)
    val squigglySlider by rememberPreference(SquigglySliderKey, defaultValue = true)

    // Listen Together state (reactive)
    val listenTogetherManager = LocalListenTogetherManager.current
    val listenTogetherRoleState = listenTogetherManager?.role?.collectAsStateWithLifecycle(initialValue = RoomRole.NONE)
    val isListenTogetherGuest = listenTogetherRoleState?.value == RoomRole.GUEST

    // Cast state - safely access castConnectionHandler to prevent crashes during service lifecycle changes
    val castHandler =
        remember(playerConnection) {
            try {
                playerConnection.service.castConnectionHandler
            } catch (e: Exception) {
                null
            }
        }
    val isCasting by castHandler?.isCasting?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }
    val castPosition by castHandler?.castPosition?.collectAsStateWithLifecycle() ?: remember { mutableLongStateOf(0L) }
    val castDuration by castHandler?.castDuration?.collectAsStateWithLifecycle() ?: remember { mutableLongStateOf(0L) }
    val castIsPlaying by castHandler?.castIsPlaying?.collectAsState() ?: remember { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(state.isExpanded) {
        if (state.isExpanded) {
            delay(100)
            try {
                focusRequester.requestFocus()
            } catch (e: Exception) {
                // Ignore if focus request fails
            }
        }
    }

    // Use Cast state when casting, otherwise local player
    val effectiveIsPlaying = if (isCasting) castIsPlaying else isPlaying

    // Use State objects for position/duration to pass to MiniPlayer without causing recomposition
    // These states persist across playback state changes to ensure continuous progress updates.
    // Seed from the player's current values so re-entering composition on resume shows the real
    // time immediately instead of flashing 0:00 until the first poll fires. runCatching guards the
    // player-not-ready race; the poll loop corrects duration if it isn't known yet.
    val positionState = remember { mutableLongStateOf(runCatching { playerConnection.player.currentPosition }.getOrDefault(0L)) }
    val durationState = remember {
        mutableLongStateOf(
            (mediaMetadata?.duration?.takeIf { it > 0 }?.toLong()?.times(1000L))
                ?: runCatching { playerConnection.player.duration }.getOrDefault(0L).coerceAtLeast(0L),
        )
    }

    // Convenience accessors for local use
    var position by positionState
    var duration by durationState

    // rememberUpdatedState supaya derivedStateOf membaca nilai cast
    // terbaru; tanpa ini isCasting/castPosition tertangkap nilai awal
    // selamanya. Posisi lokal tetap dibaca di dalam derivedStateOf,
    // jadi update 10x/detik hanya me-recompose pembaca effectivePosition
    // (slider + teks waktu), bukan seluruh player.
    val isCastingState = rememberUpdatedState(isCasting)
    val castPositionState = rememberUpdatedState(castPosition)
    val effectivePosition by remember {
        derivedStateOf {
            if (isCastingState.value) {
                castPositionState.value
            } else {
                position
            }
        }
    }

    var sliderPosition by remember {
        mutableStateOf<Long?>(null)
    }
    // Track when we last manually set position to avoid Cast overwriting it
    var lastManualSeekTime by remember { mutableLongStateOf(0L) }

    var gradientColors by remember {
        mutableStateOf<List<Color>>(emptyList())
    }
    val gradientColorsCache = remember { mutableMapOf<String, List<Color>>() }

    if (!canSkipNext && automix.isNotEmpty()) {
        playerConnection.service.addToQueueAutomix(automix[0], 0)
    }

    val defaultGradientColors = listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceVariant)
    val fallbackColor = MaterialTheme.colorScheme.surface.toArgb()

    LaunchedEffect(mediaMetadata?.id, playerBackground) {
        if (playerBackground == PlayerBackgroundStyle.GRADIENT) {
            val currentMetadata = mediaMetadata
            if (currentMetadata != null && currentMetadata.thumbnailUrl != null) {
                val cachedColors = gradientColorsCache[currentMetadata.id]
                if (cachedColors != null) {
                    gradientColors = cachedColors
                    return@LaunchedEffect
                }
                withContext(Dispatchers.IO) {
                    val request =
                        ImageRequest
                            .Builder(context)
                            .data(currentMetadata.thumbnailUrl)
                            .size(100, 100)
                            .allowHardware(false)
                            .memoryCacheKey("gradient_${currentMetadata.id}")
                            .build()

                    val result = runCatching { context.imageLoader.execute(request) }.getOrNull()
                    if (result != null) {
                        val bitmap = result.image?.toBitmap()
                        if (bitmap != null) {
                            val palette =
                                withContext(Dispatchers.Default) {
                                    Palette
                                        .from(bitmap)
                                        .maximumColorCount(8)
                                        .resizeBitmapArea(100 * 100)
                                        .generate()
                                }
                            val extractedColors =
                                PlayerColorExtractor.extractGradientColors(
                                    palette = palette,
                                    fallbackColor = fallbackColor,
                                )
                            gradientColorsCache[currentMetadata.id] = extractedColors
                            withContext(Dispatchers.Main) { gradientColors = extractedColors }
                        }
                    }
                }
            }
        } else {
            gradientColors = emptyList()
        }
    }

    val TextBackgroundColor by animateColorAsState(
        targetValue =
            if (isFullThumbnail) {
                // Artwork jadi background: teks putih, seperti BLUR/GRADIENT.
                Color.White
            } else {
                when (playerBackground) {
                    PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.onBackground
                    PlayerBackgroundStyle.BLUR -> Color.White
                    PlayerBackgroundStyle.GRADIENT -> Color.White
                }
            },
        label = "TextBackgroundColor",
    )

    val icBackgroundColor by animateColorAsState(
        targetValue =
            if (isFullThumbnail) {
                Color.Black
            } else {
                when (playerBackground) {
                    PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.surface
                    PlayerBackgroundStyle.BLUR -> Color.Black
                    PlayerBackgroundStyle.GRADIENT -> Color.Black
                }
            },
        label = "icBackgroundColor",
    )

    val (textButtonColor, iconButtonColor) =
        when {
            playerBackground == PlayerBackgroundStyle.BLUR ||
                playerBackground == PlayerBackgroundStyle.GRADIENT ||
                isFullThumbnail -> {
                when (playerButtonsStyle) {
                    PlayerButtonsStyle.DEFAULT -> {
                        Pair(Color.White, Color.Black)
                    }

                    PlayerButtonsStyle.PRIMARY -> {
                        Pair(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.onPrimary,
                        )
                    }

                    PlayerButtonsStyle.TERTIARY -> {
                        Pair(
                            MaterialTheme.colorScheme.tertiary,
                            MaterialTheme.colorScheme.onTertiary,
                        )
                    }
                }
            }

            else -> {
                when (playerButtonsStyle) {
                    PlayerButtonsStyle.DEFAULT -> {
                        if (useDarkTheme) {
                            Pair(Color.White, Color.Black)
                        } else {
                            Pair(Color.Black, Color.White)
                        }
                    }

                    PlayerButtonsStyle.PRIMARY -> {
                        Pair(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.onPrimary,
                        )
                    }

                    PlayerButtonsStyle.TERTIARY -> {
                        Pair(
                            MaterialTheme.colorScheme.tertiary,
                            MaterialTheme.colorScheme.onTertiary,
                        )
                    }
                }
            }
        }

    // Separate colors for Previous/Next buttons in PRIMARY/TERTIARY modes
    val (sideButtonContainerColor, sideButtonContentColor) =
        when {
            playerBackground == PlayerBackgroundStyle.BLUR ||
                playerBackground == PlayerBackgroundStyle.GRADIENT -> {
                when (playerButtonsStyle) {
                    PlayerButtonsStyle.DEFAULT -> {
                        Pair(
                            Color.White.copy(alpha = 0.2f),
                            Color.White,
                        )
                    }

                    PlayerButtonsStyle.PRIMARY -> {
                        Pair(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }

                    PlayerButtonsStyle.TERTIARY -> {
                        Pair(
                            MaterialTheme.colorScheme.tertiaryContainer,
                            MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }

            else -> {
                when (playerButtonsStyle) {
                    PlayerButtonsStyle.DEFAULT -> {
                        Pair(
                            MaterialTheme.colorScheme.surfaceContainerHighest,
                            MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    PlayerButtonsStyle.PRIMARY -> {
                        Pair(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }

                    PlayerButtonsStyle.TERTIARY -> {
                        Pair(
                            MaterialTheme.colorScheme.tertiaryContainer,
                            MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }
        }

    val download by LocalDownloadUtil.current
        .getDownload(mediaMetadata?.id ?: "")
        .collectAsStateWithLifecycle(initialValue = null)

    val sleepTimerEnabled =
        remember(
            playerConnection.service.sleepTimer?.triggerTime,
            playerConnection.service.sleepTimer?.pauseWhenSongEnd,
        ) {
            playerConnection.service.sleepTimer?.isActive ?: false
        }

    var sleepTimerTimeLeft by remember {
        mutableLongStateOf(0L)
    }

    LaunchedEffect(sleepTimerEnabled) {
        if (sleepTimerEnabled) {
            while (isActive) {
                sleepTimerTimeLeft =
                    if (playerConnection.service.sleepTimer?.pauseWhenSongEnd == true) {
                        playerConnection.player.duration - playerConnection.player.currentPosition
                    } else {
                        (playerConnection.service.sleepTimer?.triggerTime ?: 0L) - System.currentTimeMillis()
                    }
                delay(1000L)
            }
        }
    }

    val scope = rememberCoroutineScope()
    var showSleepTimerDialog by remember {
        mutableStateOf(false)
    }

    val sleepTimerDefault by rememberPreference(SleepTimerDefaultKey, 30f)
    var sleepTimerValue by remember { mutableFloatStateOf(sleepTimerDefault) }
    val isAtDefault by remember {
        derivedStateOf { sleepTimerValue.roundToInt() == sleepTimerDefault.roundToInt() }
    }
    LaunchedEffect(sleepTimerDefault) { sleepTimerValue = sleepTimerDefault }
    val sleepTimerStopAfterCurrentSong by rememberPreference(SleepTimerStopAfterCurrentSongKey, false)
    val sleepTimerFadeOut by rememberPreference(SleepTimerFadeOutKey, false)


    if (showSleepTimerDialog) {
        AlertDialog(
            properties = DialogProperties(usePlatformDefaultWidth = false),
            onDismissRequest = { showSleepTimerDialog = false },
            icon = {
                Icon(
                    painter = painterResource(R.drawable.bedtime),
                    contentDescription = null,
                )
            },
            title = { Text(stringResource(R.string.sleep_timer)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSleepTimerDialog = false
                        playerConnection.service.sleepTimer?.start(
                            minute = sleepTimerValue.roundToInt(),
                            stopAfterCurrentSong = sleepTimerStopAfterCurrentSong,
                            fadeOut = sleepTimerFadeOut,
                        )
                    },
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSleepTimerDialog = false },
                ) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text =
                            pluralStringResource(
                                R.plurals.minute,
                                sleepTimerValue.roundToInt(),
                                sleepTimerValue.roundToInt(),
                            ),
                        style = MaterialTheme.typography.bodyLarge,
                    )

                    Slider(
                        value = sleepTimerValue,
                        onValueChange = { sleepTimerValue = it },
                        valueRange = 5f..120f,
                        steps = (120 - 5) / 5 - 1,
                    )

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (isAtDefault) {
                            FilledIconButton(
                                onClick = {
                                    scope.launch {
                                        context.safeDataStoreEdit { settings ->
                                            settings[SleepTimerDefaultKey] = sleepTimerValue
                                        }
                                    }
                                    Toast.makeText(
                                        context,
                                        String.format(sleepTimerDefaultSetTemplate, sleepTimerValue.roundToInt()),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                },
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            ) {
                                Text(stringResource(R.string.set_as_default))
                            }
                        } else {
                            OutlinedIconButton(
                                onClick = {
                                    scope.launch {
                                        context.safeDataStoreEdit { settings ->
                                            settings[SleepTimerDefaultKey] = sleepTimerValue
                                        }
                                    }
                                    Toast.makeText(
                                        context,
                                        String.format(sleepTimerDefaultSetTemplate, sleepTimerValue.roundToInt()),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                },
                            ) {
                                Text(stringResource(R.string.set_as_default))
                            }
                        }

                        OutlinedIconButton(
                            onClick = {
                                showSleepTimerDialog = false
                                playerConnection.service.sleepTimer?.start(minute = -1)
                            },
                        ) {
                            Text(stringResource(R.string.end_of_song))
                        }
                    }
                }
            },
        )
    }

    var showChoosePlaylistDialog by rememberSaveable {
        mutableStateOf(false)
    }

    // Position update - only for local playback
    // When casting, we use castPosition directly to avoid sync issues
    // Use isPlaying instead of playbackState to ensure continuous updates during playback
    LaunchedEffect(isPlaying, isCasting) {
        if (!isCasting && isPlaying) {
            while (isActive) {
                delay(100) // Update more frequently for smoother progress bar
                if (sliderPosition == null) { // Only update if user isn't dragging
                    position = playerConnection.player.currentPosition
                    // Don't clobber a valid (metadata-derived) duration with 0/UNSET mid-resolve.
                    playerConnection.player.duration.takeIf { it > 0 }?.let { duration = it }
                }
            }
        }
    }

    // Also update position when playback state changes (e.g., song change, seek)
    LaunchedEffect(playbackState, mediaMetadata?.id) {
        if (!isCasting) {
            position = playerConnection.player.currentPosition
            // Prefer the song's known duration (from metadata, available instantly from the restored
            // queue) so the slider range is right even when restored paused / before the stream
            // resolves; fall back to the player's duration once it is known.
            duration = (mediaMetadata?.duration?.takeIf { it > 0 }?.toLong()?.times(1000L))
                ?: playerConnection.player.duration
        }
    }

    // Auto-switch from repeat one to repeat all when song ends naturally
    var previousMediaId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(playbackState, mediaMetadata?.id) {
        val currentId = mediaMetadata?.id

        previousMediaId = currentId
    }

    // When casting, use Cast position/duration directly
    // But wait a bit after manual seeks to let Cast catch up
    LaunchedEffect(isCasting, castPosition, castDuration) {
        if (isCasting && sliderPosition == null) {
            val timeSinceManualSeek = System.currentTimeMillis() - lastManualSeekTime
            if (timeSinceManualSeek > 1500) {
                // Only update from Cast if we haven't manually seeked recently
                position = castPosition
                if (castDuration > 0) duration = castDuration
            }
        }
    }

    // Mode miring: pill antrean dikecilkan (56dp, bukan 88dp) dan pindah
    // ke kolom kanan, jadi tinggi layar yang pendek tidak perlu lagi
    // dikorbankan untuk pill selebar layar.
    val queuePeekHeight = if (isLandscape) 56.dp else QueuePeekHeight

    // Lebar kolom kontrol di landscape ala v14: dua panel selebar
    // setengah layar (kiri artwork, kanan kontrol), jadi di HP lain
    // pun muat — dulu bobot 0.65 (~39%) bikin baris kontrol yang
    // ukurannya tetap meluber di layar yang lebih sempit dari HP ini.
    // Pil antrean memakai fraksi yang sama supaya selebar kolom kontrol.
    val controlsWeight = 1f
    val controlsFraction = controlsWeight / (1f + controlsWeight)

    val dismissedBound = queuePeekHeight + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()

    val queueSheetState =
        rememberBottomSheetState(
            dismissedBound = dismissedBound,
            expandedBound = state.expandedBound,
            collapsedBound = dismissedBound + 1.dp,
            initialAnchor = 1,
        )

    val bottomSheetBackgroundColor =
        when (playerBackground) {
            PlayerBackgroundStyle.BLUR, PlayerBackgroundStyle.GRADIENT -> {
                MaterialTheme.colorScheme.surfaceContainer
            }

            else -> {
                if (useBlackBackground) {
                    Color.Black
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                }
            }
        }

    // Alpha background dibaca di draw phase (graphicsLayer), BUKAN di
    // scope komposisi ini: membaca state.progress di sini membuat
    // SELURUH BottomSheetPlayer (semua collector, miniplayer, konten
    // full player) recompose tiap frame animasi sheet — masuk, keluar,
    // dan dismiss player semuanya patah-patah karenanya.

    // Crossfade bleed saat toggle thumbnail penuh: dipudarkan masuk/keluar
    // (bukan muncul/hilang langsung) supaya transisinya mulus seperti
    // Metrolist. Bleed selalu di-compose kalau artwork tersedia, jadi
    // bitmap bleed sudah dihitung sebelum tombol ditekan — bukan saat
    // ditekan, yang bikin frame patah.
    val bleedAlpha by animateFloatAsState(
        targetValue = if (isFullThumbnail && !showInlineLyrics) 1f else 0f,
        animationSpec = tween(350),
        label = "bleedAlpha",
    )

    BottomSheet(
        state = state,
        modifier = modifier,
        background = {
            BoxWithConstraints(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(bottomSheetBackgroundColor),
            ) {
                val fullThumbnailUrl = mediaMetadata?.thumbnailUrl
                val density = LocalDensity.current
                val viewportPx =
                    with(density) {
                        IntSize(maxWidth.roundToPx(), maxHeight.roundToPx())
                    }
                // Ala v14: artwork dimuat SEKALI per lagu di sini, sejak
                // player dibuka / lagu berganti — bukan saat tombol thumbnail
                // penuh ditekan. Jadi pas toggle, bitmap sudah di memori dan
                // bleed langsung dihitung tanpa nunggu load.
                val fullscreenArtwork =
                    rememberFullscreenArtworkBitmap(
                        thumbnailUrl = fullThumbnailUrl,
                        targetSize = IntSize(viewportPx.width, (viewportPx.height * 0.66f).roundToInt()),
                    )
                when (playerBackground) {
                    PlayerBackgroundStyle.BLUR -> {
                    // Kunci fade pada thumbnailUrl (bukan hanya target), agar
                    // transisi tidak menggantung ketika thumbnailUrl null
                    // sesaat setelah ganti lagu. key() memaksa gambar baru
                    // dibuat ulang tiap lagu berganti.
                    AnimatedContent(
                        targetState = mediaMetadata?.id,
                        transitionSpec = {
                            fadeIn(tween(400)) togetherWith fadeOut(tween(400))
                        },
                        label = "blurBackground",
                    ) { songId ->
                        val thumbnailUrl =
                            remember(songId, mediaMetadata?.thumbnailUrl) {
                                mediaMetadata?.thumbnailUrl?.let {
                                    if (it.startsWith("http")) it.resize(100, 100) else it
                                }
                            }
                        if (thumbnailUrl != null) {
                            Box(modifier = Modifier.graphicsLayer { alpha = state.progress.coerceIn(0f, 1f) }) {
                                BlurBackground(
                                    thumbnailUrl = thumbnailUrl,
                                    songId = mediaMetadata?.id,
                                    radius = 12,
                                    scrimAlpha = 0.3f,
                                    modifier = Modifier.fillMaxSize(),
                                    fadeIn = true,
                                    // Background animasi ala Metrolist v14.
                                    // Rotasi tetap jalan selama lirik
                                    // terbuka (keputusan Kanz 2026-12-15,
                                    // menghidupkan lagi setelah dibekukan
                                    // di debug130).
                                    animated = true,
                                    isPlaying = isPlaying,
                                )
                            }
                        }
                    }
                }

                PlayerBackgroundStyle.GRADIENT -> {
                    AnimatedContent(
                        targetState = gradientColors,
                        transitionSpec = {
                            fadeIn(tween(800)).togetherWith(fadeOut(tween(800)))
                        },
                        label = "gradientBackground",
                    ) { colors ->
                        if (colors.isNotEmpty()) {
                            val gradientColorStops =
                                if (colors.size >= 3) {
                                    arrayOf(
                                        0.0f to colors[0],
                                        0.5f to colors[1],
                                        1.0f to colors[2],
                                    )
                                } else {
                                    arrayOf(
                                        0.0f to colors[0],
                                        0.6f to colors[0].copy(alpha = 0.7f),
                                        1.0f to Color.Black,
                                    )
                                }
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { alpha = state.progress.coerceIn(0f, 1f) }
                                    .background(Brush.verticalGradient(colorStops = gradientColorStops))
                                    .background(Color.Black.copy(alpha = 0.2f)),
                            )
                        }
                    }
                }

                else -> {
                    PlayerBackgroundStyle.DEFAULT
                }
                }
                // Lapisan atas, ala v14 (FullscreenThumbnailBackground cuma
                // digambar kalau !isLyricsVisible): bleed di-compose begitu
                // artwork tersedia (supaya bitmap-nya sudah siap), tapi
                // HANYA terlihat saat mode penuh + lirik penuh tertutup —
                // visibilitasnya diatur bleedAlpha, bukan dengan muncul /
                // hilang mendadak. Background normal di atas tetap jadi
                // lapisan bawah, jadi layar tidak pernah kosong selagi
                // bleed dihitung.
                if (!hidePlayerThumbnail && fullThumbnailUrl != null) {
                    Box(
                        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = state.progress.coerceIn(0f, 1f) * bleedAlpha },
                    ) {
                        FullscreenArtworkBleed(
                            url = fullThumbnailUrl,
                            artwork = fullscreenArtwork,
                            viewport = viewportPx,
                        )
                    }
                }
            }
        },
        onDismiss =
            if (!isListenTogetherGuest) {
                {
                    playerConnection.service.clearAutomix()
                    playerConnection.player.stop()
                    playerConnection.player.clearMediaItems()
                }
            } else {
                null
            },
        preserveContentWhenCollapsed = playerContentPrewarmed,
        collapsedContent = {
            MiniPlayer(
                positionState = positionState,
                durationState = durationState,
                onClick = { state.expandSoft() },
                onClose = { state.dismiss() },
            )
        },
    ) {
        // Shared element ala Metrolist: artwork besar dan thumbnail kecil di
        // baris judul adalah elemen yang sama, jadi saat tombol lirik
        // ditekan artwork mengecil sambil bergerak ke baris judul —
        // ke bawah pada mode bawaan, ke atas pada mode thumbnail di atas,
        // mengikuti posisi baris judulnya. Tanpa ini keduanya crossfade
        // terpisah dan gerakannya terasa patah-patah.
        SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
        val sharedTransitionScope = this
        val albumArtBoundsTransform =
            remember {
                BoundsTransform { _, _ ->
                    spring(
                        stiffness = Spring.StiffnessMediumLow,
                        dampingRatio = Spring.DampingRatioNoBouncy,
                    )
                }
            }

        // Baris thumbnail + judul + tombol kanan. Dipakai di bawah
        // (bawaan) atau di atas lirik (mode thumbnail di atas).
        val titleRowContent: @Composable (MediaMetadata) -> Unit = { mediaMetadata ->
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PlayerHorizontalPadding),
            ) {
                AnimatedVisibility(
                    visible = showInlineLyrics,
                    enter = expandHorizontally(clip = false) + fadeIn(),
                    // Keluar lirik: lebar thumbnail kecil menyusut sambil
                    // fade (ukuran baris judul ikut bergerak halus, seperti
                    // AnimatedContent versi GitHub lama). Ini bukan shared
                    // element kecil->besar: artwork besar crossfade polos
                    // dan modifier shared-nya mati total saat keluar.
                    // Fade saja tanpa menyusut bikin judul snap geser
                    // setelah animasi selesai.
                    exit = shrinkHorizontally(clip = false) + fadeOut(),
                    label = "ThumbnailAnimation",
                ) {
                    val animatedVisibilityScope = this
                    // Mode thumbnail penuh: artwork besarnya adalah bleed
                    // background, bukan kotak, jadi tidak ada pasangan
                    // shared element — thumbnail kecil cukup fade biasa
                    // (sama seperti Metrolist).
                    val smallArtworkSharedModifier =
                        if (isFullThumbnail || lyricsExitTransition) {
                            Modifier
                        } else {
                            with(sharedTransitionScope) {
                                Modifier.sharedElement(
                                    sharedContentState =
                                        rememberSharedContentState("player_album_art"),
                                    animatedVisibilityScope = animatedVisibilityScope,
                                    boundsTransform = albumArtBoundsTransform,
                                    clipInOverlayDuringTransition =
                                        OverlayClip(
                                            RoundedCornerShape(ThumbnailCornerRadius),
                                        ),
                                )
                            }
                        }
                    Row {
                        if (hidePlayerThumbnail) {
                            Box(
                                modifier =
                                    smallArtworkSharedModifier
                                        .size(if (isLandscape) 48.dp else 56.dp)
                                        .clip(RoundedCornerShape(ThumbnailCornerRadius))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.small_icon),
                                    contentDescription = null,
                                    modifier =
                                        Modifier
                                            .size(32.dp),
                                    tint = textButtonColor.copy(alpha = 0.7f),
                                )
                            }
                        } else {
                            AsyncImage(
                                model = mediaMetadata.thumbnailUrl,
                                contentDescription = null,
                                contentScale = if (cropAlbumArt) ContentScale.Crop else ContentScale.Fit,
                                modifier =
                                    smallArtworkSharedModifier
                                        .size(if (isLandscape) 48.dp else 56.dp)
                                        .clip(RoundedCornerShape(ThumbnailCornerRadius)),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                ) {
                    AnimatedContent(
                        targetState = mediaMetadata.title,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "",
                    ) { title ->
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = TextBackgroundColor,
                            modifier =
                                Modifier
                                    .basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 3000, velocity = 30.dp)
                                    .combinedClickable(
                                        enabled = true,
                                        indication = null,
                                        interactionSource = remember { MutableInteractionSource() },
                                        onClick = {
                                            val albumId = mediaMetadata.album?.id
                                                ?: currentSong?.album?.id
                                                ?: currentSong?.song?.albumId
                                            if (albumId != null) {
                                                navController.navigate("album/$albumId")
                                                state.collapseSoft()
                                            }
                                        },
                                        onLongClick = {
                                            val clip = ClipData.newPlainText(copiedTitleStr, title)
                                            clipboardManager.setPrimaryClip(clip)
                                            Toast
                                                .makeText(context, copiedTitleStr, Toast.LENGTH_SHORT)
                                                .show()
                                        },
                                    ),
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (mediaMetadata.explicit) MIcon.Explicit()

                        if (mediaMetadata.artists.any { it.name.isNotBlank() }) {
                            val annotatedString =
                                buildAnnotatedString {
                                    mediaMetadata.artists.forEachIndexed { index, artist ->
                                        val tag = "artist_${artist.id.orEmpty()}"
                                        pushStringAnnotation(
                                            tag = tag,
                                            annotation = "${artist.id.orEmpty()}|${artist.name}",
                                        )
                                        withStyle(SpanStyle(color = TextBackgroundColor, fontSize = 16.sp)) {
                                            append(artist.name)
                                        }
                                        pop()
                                        if (index != mediaMetadata.artists.lastIndex) append(", ")
                                    }
                                }

                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 3000, velocity = 30.dp)
                                        .padding(end = 12.dp),
                            ) {
                                var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
                                Text(
                                    text = annotatedString,
                                    style = MaterialTheme.typography.titleMedium.copy(color = TextBackgroundColor),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    onTextLayout = { layoutResult = it },
                                    modifier =
                                        Modifier
                                            .pointerInput(annotatedString) {
                                                detectTapGestures(
                                                    onLongPress = {
                                                        val clip =
                                                            ClipData.newPlainText(
                                                                copiedArtistStr,
                                                                annotatedString,
                                                            )
                                                        clipboardManager.setPrimaryClip(clip)
                                                        Toast
                                                            .makeText(
                                                                context,
                                                                copiedArtistStr,
                                                                Toast.LENGTH_SHORT,
                                                            ).show()
                                                    },
                                                    onTap = { tapPosition ->
                                                        val layout = layoutResult ?: return@detectTapGestures
                                                        val offset = layout.getOffsetForPosition(tapPosition)
                                                        val ann =
                                                            annotatedString
                                                                .getStringAnnotations(offset, offset)
                                                                .firstOrNull()
                                                                ?: return@detectTapGestures
                                                        // Format anotasi: "<artistId>|<nama artis>".
                                                        // Lagu dari YouTube sering tidak punya id artis,
                                                        // jadi jatuh ke pencarian nama artis.
                                                        val parts = ann.item.split("|", limit = 2)
                                                        val artistId = parts.getOrNull(0).orEmpty()
                                                        val artistName = parts.getOrNull(1).orEmpty()
                                                        when {
                                                            // Id lokal (LA...) tidak bisa dibuka sebagai halaman
                                                            // artis YouTube; perlakukan seperti tanpa id.
                                                            artistId.startsWith("UC") ||
                                                                artistId.startsWith("FEmusic_library_privately_owned_artist") -> {
                                                                navController.navigate("artist/$artistId")
                                                                state.collapseSoft()
                                                            }
                                                            artistName.isNotBlank() -> {
                                                                // Lagu online sering tanpa id artis. Resolve dulu
                                                                // ke halaman artis lewat pencarian artis YT Music,
                                                                // supaya tap langsung masuk profil artis (bukan
                                                                // cuma buka layar pencarian).
                                                                state.collapseSoft()
                                                                scope.launch {
                                                                    val resolved =
                                                                        runCatching {
                                                                            YouTube
                                                                                .search(artistName, YouTube.SearchFilter.FILTER_ARTIST)
                                                                                .getOrNull()
                                                                                ?.items
                                                                                ?.filterIsInstance<ArtistItem>()
                                                                                ?.firstOrNull()
                                                                                ?.id
                                                                        }.getOrNull()
                                                                    if (!resolved.isNullOrBlank()) {
                                                                        navController.navigate("artist/$resolved")
                                                                    } else {
                                                                        navController.navigate(
                                                                            "search/${android.net.Uri.encode(artistName)}"
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    },
                                                )
                                            },
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                if (true) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AnimatedContent(targetState = showInlineLyrics, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "ExpandLyricsButton") { showLyrics ->
                            if (showLyrics) {
                                Box(
                                    modifier =
                                        Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(24.dp))
                                            .background(textButtonColor)
                                            .clickable { isFullScreen = !isFullScreen },
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.fullscreen),
                                        contentDescription = null,
                                        tint = iconButtonColor,
                                        modifier =
                                            Modifier
                                                .align(Alignment.Center)
                                                .size(24.dp),
                                    )
                                }
                            }
                        }
                        if (showInlineLyrics) {
                            val currentLyrics by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
                            Box(
                                modifier =
                                    Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(textButtonColor)
                                        .clickable {
                                            menuState.show {
                                                com.metrolist.music.ui.menu.LyricsMenu(
                                                    lyricsProvider = { currentLyrics },
                                                    songProvider = { currentSong?.song },
                                                    mediaMetadataProvider = { mediaMetadata },
                                                    onDismiss = menuState::dismiss,
                                                    onShowOffsetDialog = {
                                                        bottomSheetPageState.show {
                                                            ShowOffsetDialog(
                                                                songProvider = { currentSong?.song },
                                                            )
                                                        }
                                                    },
                                                )
                                            }
                                        },
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.more_horiz),
                                    contentDescription = null,
                                    tint = iconButtonColor,
                                    modifier =
                                        Modifier
                                            .align(Alignment.Center)
                                            .size(24.dp),
                                )
                            }
                        }
                    }
                } else {
                    AnimatedContent(targetState = showInlineLyrics, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "ShareButton") { showLyrics ->
                        if (showLyrics) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(textButtonColor)
                                        .clickable { isFullScreen = !isFullScreen },
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.fullscreen),
                                    contentDescription = null,
                                    tint = iconButtonColor,
                                    modifier =
                                        Modifier
                                            .align(Alignment.Center)
                                            .size(24.dp),
                                )
                            }
                        } else {
                            Box(
                                modifier =
                                    Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(textButtonColor)
                                        .clickable {
                                            val intent =
                                                Intent().apply {
                                                    action = Intent.ACTION_SEND
                                                    type = "text/plain"
                                                    putExtra(
                                                        Intent.EXTRA_TEXT,
                                                        MeowsicLinks.songUrl(mediaMetadata.id),
                                                    )
                                                }
                                            context.startActivity(Intent.createChooser(intent, null))
                                        },
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.share),
                                    contentDescription = null,
                                    tint = iconButtonColor,
                                    modifier =
                                        Modifier
                                            .align(Alignment.Center)
                                            .size(24.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.size(12.dp))

                    AnimatedContent(targetState = showInlineLyrics, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "LikeButton") { showLyrics ->
                        if (showLyrics) {
                            val currentLyrics by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
                            Box(
                                modifier =
                                    Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(textButtonColor)
                                        .clickable {
                                            menuState.show {
                                                com.metrolist.music.ui.menu.LyricsMenu(
                                                    lyricsProvider = { currentLyrics },
                                                    songProvider = { currentSong?.song },
                                                    mediaMetadataProvider = { mediaMetadata },
                                                    onDismiss = menuState::dismiss,
                                                    onShowOffsetDialog = {
                                                        bottomSheetPageState.show {
                                                            ShowOffsetDialog(
                                                                songProvider = { currentSong?.song },
                                                            )
                                                        }
                                                    },
                                                )
                                            }
                                        },
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.more_horiz),
                                    contentDescription = null,
                                    tint = iconButtonColor,
                                    modifier =
                                        Modifier
                                            .align(Alignment.Center)
                                            .size(24.dp),
                                )
                            }
                        } else {
                            PlayerMoreMenuButton(
                                mediaMetadata = mediaMetadata,
                                state = state,
                                textButtonColor = textButtonColor,
                                iconButtonColor = iconButtonColor,
                            )
                        }
                    }
                }
            }
        }

        val controlsContent: @Composable ColumnScope.(MediaMetadata, Boolean) -> Unit = { mediaMetadata, showTitleRow ->
            val playPauseRoundness by animateDpAsState(
                targetValue = if (isPlaying) 24.dp else 36.dp,
                animationSpec = tween(durationMillis = 90, easing = LinearEasing),
                label = "playPauseRoundness",
            )

            if (showTitleRow) {
                titleRowContent(mediaMetadata)
            }

            Spacer(Modifier.height(12.dp))

            when (sliderStyle) {
                SliderStyle.DEFAULT -> {
                    Slider(
                        value = (sliderPosition ?: effectivePosition).toFloat(),
                        valueRange = 0f..(if (duration == C.TIME_UNSET) 0f else duration.toFloat()),
                        onValueChange = {
                            if (!isListenTogetherGuest) {
                                sliderPosition = it.toLong()
                            }
                        },
                        onValueChangeFinished = {
                            if (!isListenTogetherGuest) {
                                sliderPosition?.let {
                                    if (isCasting) {
                                        castHandler?.seekTo(it)
                                        lastManualSeekTime = System.currentTimeMillis()
                                    } else {
                                        playerConnection.player.seekTo(it)
                                    }
                                    position = it
                                }
                                sliderPosition = null
                            }
                        },
                        enabled = !isListenTogetherGuest,
                        colors = PlayerSliderColors.getSliderColors(textButtonColor, playerBackground, useDarkTheme),
                        modifier = Modifier.padding(horizontal = PlayerHorizontalPadding),
                    )
                }

                SliderStyle.WAVY -> {
                    if (squigglySlider) {
                        SquigglySlider(
                            value = (sliderPosition ?: effectivePosition).toFloat(),
                            valueRange = 0f..(if (duration == C.TIME_UNSET) 0f else duration.toFloat()),
                            onValueChange = {
                                sliderPosition = it.toLong()
                            },
                            onValueChangeFinished = {
                                sliderPosition?.let {
                                    if (isCasting) {
                                        castHandler?.seekTo(it)
                                        lastManualSeekTime = System.currentTimeMillis()
                                    } else {
                                        playerConnection.player.seekTo(it)
                                    }
                                    position = it
                                }
                                sliderPosition = null
                            },
                            modifier = Modifier.padding(horizontal = PlayerHorizontalPadding),
                            colors = PlayerSliderColors.getSliderColors(textButtonColor, playerBackground, useDarkTheme),
                            // Loop gelombang per-frame hanya saat player
                            // terbuka penuh: konten sekarang ter-pre-warm
                            // saat collapsed, loop-nya tidak boleh jalan
                            // di latar selama home di-scroll.
                            isPlaying = effectiveIsPlaying && state.isExpanded,
                        )
                    } else {
                        WavySlider(
                            value = (sliderPosition ?: effectivePosition).toFloat(),
                            valueRange = 0f..(if (duration == C.TIME_UNSET) 0f else duration.toFloat()),
                            onValueChange = {
                                sliderPosition = it.toLong()
                            },
                            onValueChangeFinished = {
                                sliderPosition?.let {
                                    if (isCasting) {
                                        castHandler?.seekTo(it)
                                        lastManualSeekTime = System.currentTimeMillis()
                                    } else {
                                        playerConnection.player.seekTo(it)
                                    }
                                    position = it
                                }
                                sliderPosition = null
                            },
                            colors = PlayerSliderColors.getSliderColors(textButtonColor, playerBackground, useDarkTheme),
                            modifier = Modifier.padding(horizontal = PlayerHorizontalPadding),
                            isPlaying = effectiveIsPlaying,
                        )
                    }
                }

                SliderStyle.SLIM -> {
                    val sliderValue = (sliderPosition ?: effectivePosition).toFloat()
                    val sliderRange = 0f..(if (duration == C.TIME_UNSET) 0f else duration.toFloat())
                    val sliderState = remember(sliderRange) {
                        SliderState(value = sliderValue, trackRange = sliderRange)
                    }
                    sliderState.value = sliderValue
                    Slider(
                        state = sliderState,
                        onValueChange = {
                            if (!isListenTogetherGuest) {
                                sliderPosition = it.toLong()
                            }
                        },
                        onValueChangeFinished = {
                            if (!isListenTogetherGuest) {
                                sliderPosition?.let {
                                    if (isCasting) {
                                        castHandler?.seekTo(it)
                                        lastManualSeekTime = System.currentTimeMillis()
                                    } else {
                                        playerConnection.player.seekTo(it)
                                    }
                                    position = it
                                }
                                sliderPosition = null
                            }
                        },
                        enabled = !isListenTogetherGuest,
                        thumb = { Spacer(modifier = Modifier.size(0.dp)) },
                        track = { sliderState ->
                            PlayerSliderTrack(
                                sliderState = sliderState,
                                colors = PlayerSliderColors.getSliderColors(textButtonColor, playerBackground, useDarkTheme),
                            )
                        },
                        modifier = Modifier.padding(horizontal = PlayerHorizontalPadding),
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PlayerHorizontalPadding + 4.dp),
            ) {
                Text(
                    text = makeTimeString(sliderPosition ?: effectivePosition),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextBackgroundColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = if (duration != C.TIME_UNSET) makeTimeString(duration) else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextBackgroundColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(12.dp))

            AnimatedVisibility(
                visible = !isFullScreen,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top) + slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            ) {
                Column {
                    if (true) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp),
                        ) {
                            val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsStateWithLifecycle()

                            Row(
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = if (isLandscape) 0.dp else 4.dp)
                                    .height(if (isLandscape) 64.dp else 72.dp),
                            ) {
                                PlayerPlainIcon(
                                    icon = R.drawable.shuffle,
                                    size = 24.dp,
                                    boxSize = if (isLandscape) 48.dp else 56.dp,
                                    isActive = shuffleModeEnabled,
                                    enabled = !isListenTogetherGuest,
                                    tint = TextBackgroundColor,
                                    onClick = {
                                        playerConnection.player.shuffleModeEnabled = !shuffleModeEnabled
                                    },
                                )

                                PlayerPlainIcon(
                                    icon = R.drawable.skip_previous,
                                    size = 24.dp,
                                    boxSize = if (isLandscape) 48.dp else 56.dp,
                                    isActive = true,
                                    enabled = canSkipPrevious && !isListenTogetherGuest,
                                    tint = TextBackgroundColor,
                                    onClick = playerConnection::seekToPrevious,
                                )

                                Box(
                                    modifier =
                                        Modifier
                                            .size(if (isLandscape) 60.dp else 70.dp)
                                            .clip(CircleShape)
                                            .background(textButtonColor)
                                            .clickable {
                                                if (isListenTogetherGuest) {
                                                    playerConnection.toggleMute()
                                                    return@clickable
                                                }
                                                if (isCasting) {
                                                    if (castIsPlaying) {
                                                        castHandler?.pause()
                                                    } else {
                                                        castHandler?.play()
                                                    }
                                                } else if (playbackState == STATE_ENDED) {
                                                    playerConnection.player.seekTo(0, 0)
                                                    playerConnection.player.playWhenReady = true
                                                } else {
                                                    playerConnection.togglePlayPause()
                                                }
                                            }
                                            .focusRequester(focusRequester),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painter =
                                            painterResource(
                                                if (isListenTogetherGuest) {
                                                    if (isMuted) R.drawable.volume_off else R.drawable.volume_up
                                                } else {
                                                    if (effectiveIsPlaying) R.drawable.pause else R.drawable.play
                                                },
                                            ),
                                        contentDescription =
                                            if (isListenTogetherGuest) {
                                                if (isMuted) stringResource(R.string.unmute) else stringResource(R.string.mute)
                                            } else {
                                                if (effectiveIsPlaying) stringResource(R.string.player_pause) else stringResource(R.string.play)
                                            },
                                        tint = iconButtonColor,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }

                                PlayerPlainIcon(
                                    icon = R.drawable.skip_next,
                                    size = 24.dp,
                                    boxSize = if (isLandscape) 48.dp else 56.dp,
                                    isActive = true,
                                    enabled = canSkipNext && !isListenTogetherGuest,
                                    tint = TextBackgroundColor,
                                    onClick = playerConnection::seekToNext,
                                )

                                PlayerPlainIcon(
                                    icon =
                                        if (repeatMode == Player.REPEAT_MODE_ONE) {
                                            R.drawable.repeat_on
                                        } else {
                                            R.drawable.repeat
                                        },
                                    size = 24.dp,
                                    boxSize = if (isLandscape) 48.dp else 56.dp,
                                    isActive = repeatMode != Player.REPEAT_MODE_OFF,
                                    enabled = !isListenTogetherGuest,
                                    tint = TextBackgroundColor,
                                    onClick = {
                                        val next =
                                            if (repeatMode == Player.REPEAT_MODE_ONE) {
                                                Player.REPEAT_MODE_OFF
                                            } else {
                                                Player.REPEAT_MODE_ONE
                                            }
                                        playerConnection.player.setRepeatMode(next)
                                    },
                                )
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = PlayerHorizontalPadding),
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                // Toggle sederhana: OFF <-> Ulang (loop lagu).
                                //
                                // Tidak ada lagi mode "Ulang 1". Sebelumnya dua mode
                                // dibedakan lewat sebuah flag, dan keduanya saling
                                // bertabrakan sehingga perilakunya terbalik. Sekarang
                                // cukup REPEAT_MODE_ONE: ExoPlayer mengulang lagu
                                // terus-menerus sampai user mematikan tombolnya atau
                                // memilih lagu lain.
                                //
                                // Ikon tetap ikon repeat biasa (tanpa angka 1) sesuai
                                // permintaan.
                                ResizableIconButton(
                                    icon =
                                        if (repeatMode == Player.REPEAT_MODE_ONE) {
                                            R.drawable.repeat_on
                                        } else {
                                            R.drawable.repeat
                                        },
                                    color = TextBackgroundColor,
                                    modifier =
                                        Modifier
                                            .size(32.dp)
                                            .padding(4.dp)
                                            .align(Alignment.Center)
                                            .alpha(
                                                if (isListenTogetherGuest || repeatMode == Player.REPEAT_MODE_OFF) 0.5f else 1f,
                                            ),
                                    enabled = !isListenTogetherGuest,
                                    onClick = {
                                        val next =
                                            if (repeatMode == Player.REPEAT_MODE_ONE) {
                                                Player.REPEAT_MODE_OFF
                                            } else {
                                                Player.REPEAT_MODE_ONE
                                            }
                                        playerConnection.player.setRepeatMode(next)
                                    },
                                )
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                ResizableIconButton(
                                    icon = R.drawable.skip_previous,
                                    enabled = canSkipPrevious && !isListenTogetherGuest,
                                    color = TextBackgroundColor,
                                    modifier =
                                        Modifier
                                            .size(32.dp)
                                            .align(Alignment.Center)
                                            .alpha(if (isListenTogetherGuest) 0.5f else 1f),
                                    onClick = playerConnection::seekToPrevious,
                                )
                            }

                            Spacer(Modifier.width(8.dp))

                            Box(
                                modifier =
                                    Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(playPauseRoundness))
                                        .background(textButtonColor)
                                        .clickable {
                                            if (isListenTogetherGuest) {
                                                playerConnection.toggleMute()
                                                return@clickable
                                            }
                                            if (isCasting) {
                                                if (castIsPlaying) {
                                                    castHandler?.pause()
                                                } else {
                                                    castHandler?.play()
                                                }
                                            } else if (playbackState == STATE_ENDED) {
                                                playerConnection.player.seekTo(0, 0)
                                                playerConnection.player.playWhenReady = true
                                            } else {
                                                playerConnection.player.togglePlayPause()
                                            }
                                        }
                                        .focusRequester(focusRequester),
                            ) {
                                Image(
                                    painter =
                                        painterResource(
                                            if (isListenTogetherGuest) {
                                                if (isMuted) R.drawable.volume_off else R.drawable.volume_up
                                            } else if (playbackState ==
                                                STATE_ENDED
                                            ) {
                                                R.drawable.replay
                                            } else if (effectiveIsPlaying) {
                                                R.drawable.pause
                                            } else {
                                                R.drawable.play
                                            },
                                        ),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(iconButtonColor),
                                    modifier =
                                        Modifier
                                            .align(Alignment.Center)
                                            .size(36.dp),
                                )
                            }

                            Spacer(Modifier.width(8.dp))

                            Box(modifier = Modifier.weight(1f)) {
                                ResizableIconButton(
                                    icon = R.drawable.skip_next,
                                    enabled = canSkipNext && !isListenTogetherGuest,
                                    color = TextBackgroundColor,
                                    modifier =
                                        Modifier
                                            .size(32.dp)
                                            .align(Alignment.Center)
                                            .alpha(if (isListenTogetherGuest) 0.5f else 1f),
                                    onClick = playerConnection::seekToNext,
                                )
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                // For episodes, show saved state (inLibrary); for songs, show liked state
                                val isEpisode = currentSong?.song?.isEpisode == true
                                val isFavorite = if (isEpisode) currentSong?.song?.inLibrary != null else currentSong?.song?.liked == true
                                ResizableIconButton(
                                    icon = if (isFavorite) R.drawable.favorite else R.drawable.favorite_border,
                                    color = if (isFavorite) MaterialTheme.colorScheme.error else TextBackgroundColor,
                                    modifier =
                                        Modifier
                                            .size(32.dp)
                                            .padding(4.dp)
                                            .align(Alignment.Center),
                                    onClick = playerConnection::toggleLike,
                                )
                            }
                        }
                    }
                }
            }
        }

        when (LocalConfiguration.current.orientation) {
            Configuration.ORIENTATION_LANDSCAPE -> {
                val density = LocalDensity.current
                // Inset bawah aktual (gesture nav / tombol) — dipakai
                // untuk menghitung ruang pill, bukan angka tetap.
                val safeBottomDp =
                    with(density) { WindowInsets.safeDrawing.getBottom(density).toDp() }

                // Tata letak landscape ala Metrolist v14: dua panel
                // selebar setengah layar yang menyesuaikan tinggi layar
                // yang tersedia (BoxWithConstraints), bukan angka tetap
                // yang cuma pas di satu HP. Tombol tetap desain Meowsic
                // sendiri; yang dicontek hanya strukturnya.
                BoxWithConstraints(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing),
                ) {
                    val compactHeight = maxHeight < 520.dp
                    val horizontalPadding = if (compactHeight) 16.dp else 28.dp
                    val verticalPadding = if (compactHeight) 8.dp else 20.dp
                    // Ruang untuk pill antrean di kanan bawah: tinggi pill
                    // (collapsedBound, sudah termasuk inset bawah)
                    // dikurangi jarak kolom ke tepi bawah layar.
                    val pillBottomPadding =
                        if (isFullScreen) {
                            0.dp
                        } else {
                            (queueSheetState.collapsedBound + 8.dp - safeBottomDp - verticalPadding)
                                .coerceAtLeast(0.dp)
                        }

                    Row(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(vertical = verticalPadding),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Panel kiri: artwork / lirik penuh.
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .padding(horizontal = horizontalPadding)
                                    .nestedScroll(state.preUpPostDownNestedScrollConnection),
                        ) {
                            // Remember lambdas to prevent unnecessary recomposition
                            val currentSliderPosition by rememberUpdatedState(sliderPosition)
                            val sliderPositionProvider = remember { { currentSliderPosition } }
                            val isExpandedProvider = remember(state) { { state.isExpanded } }
                            AnimatedContent(
                                targetState = showInlineLyrics,
                                label = "Lyrics",
                                // Ala Metrolist: lirik fade masuk 400ms
                                // dengan jeda 90ms (artwork mengecil duluan
                                // lewat shared element), artwork fade
                                // keluar 400ms — tanpa scale, yang
                                // me-raster ulang konten lirik berat tiap
                                // frame dan bikin patah.
                                transitionSpec = {
                                    if (targetState) {
                                        fadeIn(animationSpec = tween(400, delayMillis = 90))
                                            .togetherWith(fadeOut(animationSpec = tween(400)))
                                    } else {
                                        // Keluar lirik persis versi GitHub
                                        // lama: crossfade polos.
                                        fadeIn() togetherWith fadeOut()
                                    }
                                },
                            ) { showLyrics ->
                                if (showLyrics) {
                                    InlineLyricsView(
                                        mediaMetadata = mediaMetadata,
                                        showLyrics = showLyrics,
                                        positionProvider = { effectivePosition },
                                    )
                                } else {
                                    val animatedVisibilityScope = this
                                    Thumbnail(
                                        sliderPositionProvider = sliderPositionProvider,
                                        artworkSharedModifier =
                                            if (lyricsExitTransition) {
                                                Modifier
                                            } else with(sharedTransitionScope) {
                                                Modifier.sharedElement(
                                                    sharedContentState =
                                                        rememberSharedContentState("player_album_art"),
                                                    animatedVisibilityScope = animatedVisibilityScope,
                                                    boundsTransform = albumArtBoundsTransform,
                                                    clipInOverlayDuringTransition =
                                                        OverlayClip(
                                                            RoundedCornerShape(ThumbnailCornerRadius * 2),
                                                        ),
                                                )
                                            },
                                        modifier = Modifier.animateContentSize(),
                                        isPlayerExpanded = isExpandedProvider,
                                        isLandscape = true,
                                        isListenTogetherGuest = isListenTogetherGuest,
                                        isFullThumbnail = false,
                                        onToggleFullThumbnail = {},
                                        onCollapse = { state.collapseSoft() },
                                    )
                                }
                            }
                        }

                        // Panel kanan: judul, slider, tombol. Bisa
                        // di-scroll kalau layar terlalu pendek, jadi
                        // tidak terpotong seperti sebelumnya.
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier =
                                Modifier
                                    .weight(controlsWeight)
                                    .fillMaxHeight()
                                    .padding(start = 24.dp, end = 32.dp)
                                    .padding(bottom = pillBottomPadding),
                        ) {
                            BoxWithConstraints(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                            ) {
                                val contentHeight = maxHeight
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .verticalScroll(rememberScrollState())
                                            .heightIn(min = contentHeight),
                                ) {
                                    Spacer(Modifier.weight(1f))

                                    mediaMetadata?.let {
                                        controlsContent(it, true)
                                    }

                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                val bottomPadding by animateDpAsState(
                    targetValue = if (isFullScreen) 0.dp else queueSheetState.collapsedBound,
                    label = "bottomPadding",
                )
                // Mode thumbnail di atas: baris judul pindah ke atas
                // lirik, kontrol bawah tanpa baris judul.
                val thumbnailTopMode = showInlineLyrics && lyricsThumbnailTop
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier =
                        Modifier
                            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
                            .padding(bottom = bottomPadding),
                ) {
                    if (thumbnailTopMode) {
                        // Header jangan masuk ke bawah status bar.
                        Column(
                            modifier = Modifier.windowInsetsPadding(
                                WindowInsets.statusBars.only(WindowInsetsSides.Top),
                            ),
                        ) {
                            Spacer(Modifier.height(12.dp))
                            mediaMetadata?.let {
                                titleRowContent(it)
                            }
                        }
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.weight(1f),
                    ) {
                        // Remember lambdas to prevent unnecessary recomposition
                        val currentSliderPosition by rememberUpdatedState(sliderPosition)
                        val sliderPositionProvider = remember { { currentSliderPosition } }
                        val isExpandedProvider = remember(state) { { state.isExpanded } }
                        AnimatedContent(
                            targetState = showInlineLyrics,
                            label = "Lyrics",
                            // Ala Metrolist: lirik fade masuk 400ms
                            // dengan jeda 90ms (artwork mengecil duluan
                            // lewat shared element ke baris judul —
                            // bawah, atau atas pada mode thumbnail di
                            // atas), artwork fade keluar 400ms. Tanpa
                            // scale: scale me-raster ulang konten lirik
                            // berat tiap frame dan bikin patah.
                            transitionSpec = {
                                if (targetState) {
                                    fadeIn(animationSpec = tween(400, delayMillis = 90))
                                        .togetherWith(fadeOut(animationSpec = tween(400)))
                                } else {
                                    // Keluar lirik persis versi GitHub
                                    // lama: crossfade polos, tanpa shared
                                    // element kecil->besar.
                                    fadeIn() togetherWith fadeOut()
                                }
                            },
                        ) { showLyrics ->
                            if (showLyrics) {
                                InlineLyricsView(
                                    mediaMetadata = mediaMetadata,
                                    showLyrics = showLyrics,
                                    positionProvider = { effectivePosition },
                                )
                            } else {
                                val animatedVisibilityScope = this
                                Thumbnail(
                                    sliderPositionProvider = sliderPositionProvider,
                                    artworkSharedModifier =
                                        if (isFullThumbnail || lyricsExitTransition) {
                                            Modifier
                                        } else {
                                            with(sharedTransitionScope) {
                                                Modifier.sharedElement(
                                                    sharedContentState =
                                                        rememberSharedContentState("player_album_art"),
                                                    animatedVisibilityScope = animatedVisibilityScope,
                                                    boundsTransform = albumArtBoundsTransform,
                                                    clipInOverlayDuringTransition =
                                                        OverlayClip(
                                                            RoundedCornerShape(ThumbnailCornerRadius * 2),
                                                        ),
                                                )
                                            }
                                        },
                                    modifier = Modifier.nestedScroll(state.preUpPostDownNestedScrollConnection),
                                    isPlayerExpanded = isExpandedProvider,
                                    isListenTogetherGuest = isListenTogetherGuest,
                                    isFullThumbnail = isFullThumbnail,
                                    onToggleFullThumbnail = { fullThumbnailOverride = !isFullThumbnail },
                                    onCollapse = { state.collapseSoft() },
                                )
                            }
                        }
                        // Pre-warm di dalam Box artwork/lirik sebagai
                            // overlay matchParentSize yang diukur tapi tidak
                            // ditempatkan. JANGAN taruh di Column dengan
                            // fillMaxSize: fillMaxSize di luar layout{}
                            // memaksa tingginya full layar dan mendorong
                            // judul + kontrol keluar layar (debug131).
                            if (!showInlineLyrics && lyricsPrewarmed && !lyricsPrewarmHeld) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .clearAndSetSemantics { }
                                        .layout { measurable, constraints ->
                                            val placeable = measurable.measure(constraints)
                                            layout(placeable.width, placeable.height) {}
                                        },
                                ) {
                                    InlineLyricsView(
                                        mediaMetadata = mediaMetadata,
                                        showLyrics = false,
                                        positionProvider = { effectivePosition },
                                    )
                                }
                            }
                    }

                    // Baris lirik aktif ala Metrolist v14, di antara artwork dan
                    // judul. Judul ikut turun karena baris ini mengambil ruang
                    // sendiri; saat tidak ada lirik aktif barisnya menutup dan
                    // judul kembali ke posisi semula. Sembunyikan saat tampilan
                    // lirik penuh sedang dibuka supaya tidak ganda.
                    if (!showInlineLyrics) {
                        ActiveLyricLine(
                            positionProvider = { effectivePosition },
                            textColor = TextBackgroundColor,
                            hasBackground = isFullThumbnail,
                        )
                    }

                    mediaMetadata?.let {
                        controlsContent(it, !thumbnailTopMode)
                    }

                    Spacer(Modifier.height(12.dp))
                }
            }
        }

        AnimatedVisibility(
            visible = !isFullScreen,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Top) + slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        ) {
            // Landscape: pill antrean jadi panel kanan selebar kolom
            // kontrol (0.65x saat lirik tampil), bukan selebar layar.
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.BottomEnd,
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(if (isLandscape) controlsFraction else 1f),
                ) {
                    Queue(
                        state = queueSheetState,
                        playerBottomSheetState = state,
                        background =
                            if (useBlackBackground) {
                                Color.Black
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                        onBackgroundColor = onBackgroundColor,
                        TextBackgroundColor = TextBackgroundColor,
                        textButtonColor = textButtonColor,
                        iconButtonColor = iconButtonColor,
                        pureBlack = pureBlack,
                        showInlineLyrics = showInlineLyrics,
                        playerBackground = playerBackground,
                        onToggleLyrics = {
                            lyricsExitTransition = showInlineLyrics
                            if (showInlineLyrics) {
                                lyricsPrewarmHeld = true
                            }
                            showInlineLyrics = !showInlineLyrics
                        },
                    )
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun InlineLyricsView(
    mediaMetadata: MediaMetadata?,
    showLyrics: Boolean,
    positionProvider: () -> Long,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val currentLyrics by playerConnection.currentLyrics.collectAsStateWithLifecycle(initialValue = null)
    val queueWindows by playerConnection.queueWindows.collectAsStateWithLifecycle(initialValue = emptyList())
    val currentWindowIndex by playerConnection.currentWindowIndex.collectAsStateWithLifecycle(initialValue = -1)
    val lyrics =
        remember(currentLyrics) {
            // Filter juga saat baca, supaya lirik yang sudah tersimpan di cache
            // (sebelum filter diperluas) tetap kehilangan baris kredit.
            currentLyrics
                ?.lyrics
                ?.takeUnless { it == LyricsEntity.LYRICS_NOT_FOUND }
                ?.let { com.metrolist.music.lyrics.LyricsUtils.filterLyricsCreditLines(it) }
                ?.trim()
                ?: currentLyrics?.lyrics?.trim()
        }
    val context = LocalContext.current
    val database = LocalDatabase.current
    val coroutineScope = rememberCoroutineScope()

    var appInForeground by remember {
        mutableStateOf(
            ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED),
        )
    }
    DisposableEffect(Unit) {
        val lifecycle = ProcessLifecycleOwner.get().lifecycle
        val observer =
            LifecycleEventObserver { _, _ ->
                appInForeground = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val nextMetadata =
        remember(queueWindows, currentWindowIndex) {
            if (currentWindowIndex >= 0 && currentWindowIndex + 1 < queueWindows.size) {
                queueWindows[currentWindowIndex + 1].mediaItem.metadata
            } else {
                null
            }
        }


    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        when {
            lyrics == null -> {
                ContainedLoadingIndicator()
            }

            lyrics == LyricsEntity.LYRICS_NOT_FOUND -> {
                Text(
                    text = stringResource(R.string.lyrics_not_found),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                )
            }

            else -> {
                val lyricsContent: @Composable () -> Unit = {
                    Lyrics(
                        sliderPositionProvider = positionProvider,
                        modifier = Modifier.padding(horizontal = 24.dp),
                        showLyrics = showLyrics,
                    )
                }
                ProvideTextStyle(
                    value =
                        MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                        ),
                ) {
                    lyricsContent()
                }
            }
        }
    }
}

@Composable
private fun PlayerMoreMenuButton(
    mediaMetadata: MediaMetadata,
    state: BottomSheetState,
    textButtonColor: Color,
    iconButtonColor: Color,
) {
    val navController = LocalNavController.current
    val menuState = LocalMenuState.current
    val bottomSheetPageState = LocalBottomSheetPageState.current

    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(textButtonColor)
                .clickable {
                    menuState.show {
                        PlayerMenu(
                            mediaMetadata = mediaMetadata,
                            playerBottomSheetState = state,
                            onShowDetailsDialog = {
                                mediaMetadata.id.let {
                                    bottomSheetPageState.show {
                                        ShowMediaInfo(it)
                                    }
                                }
                            },
                            onDismiss = menuState::dismiss,
                        )
                    }
                },
    ) {
        Image(
            painter = painterResource(R.drawable.more_horiz),
            contentDescription = null,
            colorFilter = ColorFilter.tint(iconButtonColor),
        )
    }
}


/** LRC dengan timestamp per kata, contoh: <00:12.34>kata. */
private val WORD_TIMING_REGEX = Regex("(?m)^\\s*(<[^>\\n]+:\\d|<\\d+,\\d+,\\d+>)")

@Composable
private fun PlayerSideToggle(
    icon: Int,
    isActive: Boolean,
    enabled: Boolean,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(50))
                .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(id = icon),
            contentDescription = null,
            tint = tint.copy(alpha = if (isActive) 1f else 0.45f),
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
private fun PlayerPlainIcon(
    icon: Int,
    size: Dp,
    isActive: Boolean,
    enabled: Boolean,
    tint: Color,
    onClick: () -> Unit,
    boxSize: Dp = 56.dp,
    corner: Dp = 12.dp,
) {
    Box(
        modifier =
            Modifier
                .size(boxSize)
                .clip(RoundedCornerShape(corner))
                .background(Color.White.copy(alpha = 0.10f))
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.28f),
                    shape = RoundedCornerShape(corner),
                )
                .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(id = icon),
            contentDescription = null,
            tint = tint.copy(alpha = if (isActive) 1f else 0.4f),
            modifier = Modifier.size(size),
        )
    }
}

