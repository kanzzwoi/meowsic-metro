/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.metrolist.music.R
import com.metrolist.music.viewmodels.RecapData
import com.metrolist.music.viewmodels.RecapRange
import com.metrolist.music.viewmodels.RecapUiState
import com.metrolist.music.viewmodels.RecapViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

// Teks-teks Raport Meowsic (konten berbahasa Indonesia sesuai permintaan
// pengguna), sengaja ditulis sebagai konstanta di sini, bukan string
// resource — raport ini memang berbahasa Indonesia.
private const val RECAP_COVER_BRAND = "MEOWSIC"
private const val RECAP_WATERMARK_BRAND = "meowsic"
private const val RECAP_WEBSITE = "meowsic.web.id"
private const val RECAP_TOP_SONGS_TITLE = "5 Lagu Favorit"
private const val RECAP_TOP_SONGS_SUBTITLE = "lagu yang paling sering kamu putar"
private const val RECAP_TOP_ARTISTS_TITLE = "5 Artis Favorit"
private const val RECAP_TOP_ARTISTS_SUBTITLE = "artis yang paling sering kamu dengarkan"
private const val RECAP_TOP_ALBUMS_TITLE = "5 Album Favorit"
private const val RECAP_TOP_ALBUMS_SUBTITLE = "album yang paling sering kamu putar"
private const val RECAP_CLOSING_TEXT =
    "RAPORT ANDA TELAH USAI. AYOK PUSH LAGI LAGUNYA UNTUK TAHUN DEPAN."
private const val RECAP_MINUTES_LABEL = "Menit Mendengarkan"
private const val RECAP_TOTAL_SONGS_LABEL = "Total Lagu"
private const val RECAP_TOTAL_ARTISTS_LABEL = "Total Artis"
// Label kolom slide ringkasan: mengikuti kata-kata pengguna secara
// literal (sama seperti referensi Spotify Wrapped).
private const val RECAP_SUMMARY_TOP_ARTISTS = "Top Artists"
private const val RECAP_SUMMARY_TOP_SONGS = "Top Songs"
private const val RECAP_SAVED_MESSAGE = "Tersimpan di galeri"
private const val RECAP_SAVE_FAILED_MESSAGE = "Gagal menyimpan"
// Struk nota (Receiptify): teks hiasan ala struk, bukan string resource.
private const val RECAP_RECEIPT_SUBTITLE = "NOTA MUSIK"
private const val RECAP_RECEIPT_AUTH_CODE = "333578"
private const val RECAP_RECEIPT_BARCODE_TEXT = "meowsic.web.id"
private const val RECAP_RECEIPT_THANKS = "THANK YOU FOR LISTENING!"

private const val SLIDE_DURATION_MS = 5000
private const val SLIDE_COUNT = 7

// Warna desain mockup (skrip PIL di ~/workspace/drafts, kanvas 720x1280 —
// semua ukuran dp di bawah = px mockup / 2).
private val RECAP_INK = Color(0xFF111111)
private val RECAP_GRAY = Color(0xFF6B7280)
private val RECAP_SUB_DARK = Color(0xFF374151) // sub "Lagu teratas: ..." (dipekatin)
private val RECAP_CARD = Color(0xFFF3F4F6)
private val RECAP_DIVIDER = Color(0xFFD1D5DB)
private val RECAP_WATERMARK_GRAY = Color(0xFF9CA3AF)
private val RECAP_YEAR_BLUE = Color(0xFF1E3A8A)
private val RECAP_MUTED = Color(0xFF5A5A5A)

/**
 * Font bundel buat Raport (file dari ~/workspace/drafts/fonts — Space
 * Grotesk itu variable font, jadi tiap weight didaftarkan lewat
 * FontVariation, bukan file terpisah). Space Grotesk gantiin Manrope +
 * Quicksand di semua slide (kecuali tahun/brand = Archivo Black dan
 * nota = monospace), sesuai mockup v7/v17 yang user setujui.
 */
private val RecapArchivoBlack = FontFamily(Font(R.font.archivo_black))
private val RecapSpaceGrotesk =
    FontFamily(
        Font(R.font.space_grotesk, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
        Font(R.font.space_grotesk, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
        Font(R.font.space_grotesk, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
        Font(R.font.space_grotesk, FontWeight.ExtraBold, variationSettings = FontVariation.Settings(FontVariation.weight(800))),
    )

/**
 * Gradient tiap slide (hanya jadi alas transisi / fallback — slide 1-5
 * ketutup penuh gambar latarnya). Indeks: 0 sampul, 1 lagu, 2 nota,
 * 3 artis, 4 album, 5 ringkasan, 6 penutup.
 */
private val RECAP_SLIDE_GRADIENTS =
    listOf(
        Color(0xFF5B21B6) to Color(0xFF1E1040), // 0 sampul: ungu gelap
        Color(0xFFEA580C) to Color(0xFF991B1B), // 1 lagu: oranye -> merah
        Color(0xFFF3F4F6) to Color(0xFFE5E7EB), // 2 nota: abu terang
        Color(0xFFDB2777) to Color(0xFF6D28D9), // 3 artis: pink -> ungu
        Color(0xFF4338CA) to Color(0xFF1E3A8A), // 4 album: indigo -> biru
        Color(0xFFDC2626) to Color(0xFF4C1D95), // 5 ringkasan: merah -> ungu gelap
        Color(0xFF3B0764) to Color(0xFF1E1B4B), // 6 penutup: ungu gelap
    )

/**
 * Slide yang latarnya gambar kiriman user, bukan gradient
 * (indeks slide -> drawable). Gambar menutup penuh (Crop) dan
 * lingkaran dekoratif dimatikan di slide itu (gambarnya sudah
 * ramai sendiri); sampul dan penutup tetap gradient + lingkaran.
 */
private val RECAP_SLIDE_BACKGROUNDS =
    mapOf(
        1 to R.drawable.recap_songs_bg,
        2 to R.drawable.recap_receipt_bg,
        3 to R.drawable.recap_artists_bg,
        4 to R.drawable.recap_albums_bg,
        5 to R.drawable.recap_summary_bg,
    )

/**
 * Raport tahunan Meowsic ala story (Spotify Wrapped): layar penuh,
 * segmen progres di atas, maju otomatis tiap 5 detik, ketuk kanan =
 * slide berikut, ketuk kiri = slide sebelumnya, tahan = jeda timer.
 * Tombol unduh di kanan atas menyimpan slide yang sedang tampil
 * sebagai PNG ke galeri (Pictures/Meowsic).
 * Dibuka dari tombol Bagikan di layar Statistik.
 *
 * Slide tampil NATIVE 9:16: kotak 9:16 di tengah layar, sisa
 * atas-bawah hitam polos — sama persis dengan hasil unduhan
 * (tidak ada lagi center-crop + gambar ulang watermark).
 */
@Composable
fun RecapScreen(
    onDismiss: () -> Unit,
    viewModel: RecapViewModel = hiltViewModel(),
) {
    val recapState by viewModel.recapState.collectAsStateWithLifecycle()
    BackHandler(onBack = onDismiss)
    Dialog(
        onDismissRequest = onDismiss,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                // Biar dialog menutup SELURUH jendela sampai balik
                // navigation bar (tanpa ini, strip bawah layar malah
                // menampilkan konten layar Statistik di belakangnya).
                decorFitsSystemWindows = false,
            ),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    // Lapisan dasar (gradient sampul) kalau-kalau ada celah
                    // transparan saat transisi antar slide.
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                RECAP_SLIDE_GRADIENTS[0].first,
                                RECAP_SLIDE_GRADIENTS[0].second,
                            ),
                        ),
                    ),
        ) {
            when (val state = recapState) {
                RecapUiState.Loading -> RecapLoading()
                is RecapUiState.Empty -> RecapEmpty(text = state.text, onDismiss = onDismiss)
                is RecapUiState.Ready -> RecapStory(data = state.data, onDismiss = onDismiss)
            }
        }
    }
}

/**
 * Dialog pilihan rentang Wrapped — muncul pas tombol Wrapped di layar
 * Statistik dipencet. Pilih satu = langsung buka Raport rentang itu.
 * Pilihannya ngambil dari data yang benar-benar ada di HP ini (tahun &
 * bulan yang punya minimal satu putaran), jadi tiap HP tampilannya
 * menyesuaikan datanya sendiri. Tahun/bulan berjalan selalu ikut
 * masuk daftar supaya pilihan default tetap kelihatan.
 */
@Composable
fun RecapRangePickerDialog(
    currentRange: RecapRange,
    years: List<Int>,
    months: List<YearMonth>,
    onSelect: (RecapRange) -> Unit,
    onDismiss: () -> Unit,
) {
    val now = LocalDate.now()
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = "Pilih Wrapped",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.sp,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Rentang waktu buat Raport lo",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 0.sp,
                )
                Spacer(Modifier.height(16.dp))
                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        RecapRangeOption(
                            title = "Semua Statistik",
                            subtitle = "Sejak awal memakai Meowsic",
                            iconRes = R.drawable.recap_clock,
                            selected = currentRange is RecapRange.AllTime,
                            onClick = { onSelect(RecapRange.AllTime) },
                        )
                    }
                    if (years.isNotEmpty()) {
                        item { RecapRangeSectionHeader(text = "Tahunan") }
                        items(years) { year ->
                            RecapRangeOption(
                                title = "$year",
                                subtitle =
                                    if (year == now.year) "1 Januari $year – hari ini"
                                    else "1 Januari – 31 Desember $year",
                                iconRes = R.drawable.recap_calendar,
                                selected = currentRange == RecapRange.Year(year),
                                onClick = { onSelect(RecapRange.Year(year)) },
                            )
                        }
                    }
                    if (months.isNotEmpty()) {
                        item { RecapRangeSectionHeader(text = "Bulanan") }
                        items(months) { ym ->
                            val monthName =
                                Month.of(ym.monthValue)
                                    .getDisplayName(TextStyle.FULL, Locale.forLanguageTag("id"))
                            RecapRangeOption(
                                title = "$monthName ${ym.year}",
                                subtitle =
                                    if (ym == YearMonth.now()) "1 $monthName ${ym.year} – hari ini"
                                    else "1 – ${ym.lengthOfMonth()} $monthName ${ym.year}",
                                iconRes = R.drawable.ic_toolbar_moon,
                                selected = currentRange == RecapRange.Month(ym.year, ym.monthValue),
                                onClick = { onSelect(RecapRange.Month(ym.year, ym.monthValue)) },
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = "Batal",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecapRangeSectionHeader(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        letterSpacing = 2.sp,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
    )
}

@Composable
private fun RecapRangeOption(
    title: String,
    subtitle: String,
    iconRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    // Putih polos, tanpa gradasi: aksennya onSurface (putih di mode
    // gelap, hitam di mode terang) supaya tetap kelihatan di dua tema.
    val accent = MaterialTheme.colorScheme.onSurface
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color =
                        if (selected) accent
                        else MaterialTheme.colorScheme.outlineVariant,
                    shape = shape,
                )
                .clickable(onClick = onClick)
                .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.surface,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 0.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        if (selected) {
            Box(
                modifier =
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.check),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            Box(
                modifier =
                    Modifier
                        .size(28.dp)
                        .border(
                            width = 2.dp,
                            color = MaterialTheme.colorScheme.outline,
                            shape = CircleShape,
                        ),
            )
        }
    }
}

@Composable
private fun RecapLoading() {
    RecapSlideBackground(slide = 0) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            CircularProgressIndicator(color = Color.White)
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun RecapEmpty(text: String, onDismiss: () -> Unit) {
    RecapSlideBackground(slide = 0) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            Text(
                text = text,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
                letterSpacing = 0.sp
            )
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = onDismiss) {
                Text(text = "Tutup", color = Color.White,
                    letterSpacing = 0.sp)
            }
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun RecapStory(
    data: RecapData,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var currentSlide by remember { mutableIntStateOf(0) }
    var paused by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    // Animatable baru tiap slide, jadi progres selalu mulai dari 0.
    // Nilainya dipertahankan saat dijeda (tombol pause hanya menghentikan
    // LaunchedEffect di bawah, bukan mereset animasi).
    val progress = remember(currentSlide) { Animatable(0f) }
    // Layer penangkap gambar slide (tombol unduh): direkam di
    // drawWithContent tiap slide, jadi yang tersimpan hanya konten
    // slide — bukan segmen progres / tombol atas.
    val graphicsLayer = rememberGraphicsLayer()

    val goNext: () -> Unit = {
        if (currentSlide < SLIDE_COUNT - 1) currentSlide++ else onDismiss()
    }
    val goPrev: () -> Unit = {
        if (currentSlide > 0) currentSlide--
    }

    // Timer slide: maju otomatis tiap 5 detik, berhenti di slide terakhir.
    LaunchedEffect(currentSlide, paused) {
        if (paused) return@LaunchedEffect
        if (currentSlide == SLIDE_COUNT - 1) return@LaunchedEffect
        val remaining =
            ((1f - progress.value) * SLIDE_DURATION_MS).toInt().coerceAtLeast(0)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = remaining, easing = LinearEasing),
        )
        currentSlide++
    }

    // Unduh slide yang sedang tampil sebagai PNG ke galeri. Timer
    // dijeda dulu supaya slide tidak keburu pindah saat menyimpan.
    val onDownload: () -> Unit = {
        if (!saving) {
            saving = true
            scope.launch {
                paused = true
                try {
                    // Tunggu transisi fade (300ms) selesai supaya yang
                    // terekam benar-benar slide sekarang, bukan sisa slide
                    // sebelumnya.
                    delay(350)
                    val bitmap = graphicsLayer.toImageBitmap()
                    val fileName = "meowsic-raport-2026-slide-${currentSlide + 1}"
                    val ok = downloadRecapImage(context, bitmap, fileName)
                    Toast.makeText(
                        context,
                        if (ok) RECAP_SAVED_MESSAGE else RECAP_SAVE_FAILED_MESSAGE,
                        Toast.LENGTH_SHORT,
                    ).show()
                } catch (_: Exception) {
                    Toast.makeText(context, RECAP_SAVE_FAILED_MESSAGE, Toast.LENGTH_SHORT).show()
                } finally {
                    paused = false
                    saving = false
                }
            }
        }
    }

    // Sampul + penutup gelap (ikon putih), slide 1-5 terang (ikon hitam
    // supaya kebaca di atas background putih).
    val darkTopUi = currentSlide == 0 || currentSlide == SLIDE_COUNT - 1
    val topUiColor = if (darkTopUi) Color.White else Color.Black.copy(alpha = 0.7f)

    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { offset ->
                            if (offset.x > size.width / 2f) goNext() else goPrev()
                        },
                        onPress = {
                            paused = true
                            tryAwaitRelease()
                            if (!saving) paused = false
                        },
                    )
                },
        contentAlignment = Alignment.Center,
    ) {
        // Kotak slide 9:16 — lebar = lebar layar (atau tinggi layar x
        // 9/16 kalau layarnya lebih lebar dari 9:16), sisanya hitam.
        val slideWidth = minOf(maxWidth, maxHeight * 9f / 16f)
        val slideHeight = slideWidth * 16f / 9f
        Box(modifier = Modifier.size(slideWidth, slideHeight)) {
            AnimatedContent(
                targetState = currentSlide,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier.fillMaxSize(),
            ) { slide ->
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .drawWithContent {
                                // Rekam isi slide ke GraphicsLayer untuk
                                // unduhan, lalu gambar normal ke layar.
                                // (DrawScope.drawLayer sudah dihapus di
                                // Compose 1.12 — pola record + drawContent
                                // ini penggantinya.)
                                graphicsLayer.record {
                                    this@drawWithContent.drawContent()
                                }
                                drawContent()
                            },
                ) {
                    RecapSlideContent(slide = slide, data = data)
                }
            }

            // Segmen progres + tombol unduh/tutup, di atas slide
            // (di luar rekaman unduhan, jadi tidak ikut tersimpan).
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    for (i in 0 until SLIDE_COUNT) {
                        val segmentProgress =
                            when {
                                i < currentSlide -> 1f
                                i == currentSlide -> progress.value
                                else -> 0f
                            }
                        RecapProgressSegment(
                            progress = segmentProgress,
                            dark = !darkTopUi,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    IconButton(
                        onClick = onDownload,
                        enabled = !saving,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.download),
                            contentDescription = null,
                            tint = topUiColor,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.close),
                            contentDescription = null,
                            tint = topUiColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecapProgressSegment(
    progress: Float,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val base = if (dark) Color.Black else Color.White
    Box(
        modifier =
            modifier
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(base.copy(alpha = 0.3f)),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .background(if (dark) base.copy(alpha = 0.7f) else base),
        )
    }
}

@Composable
private fun RecapSlideContent(
    slide: Int,
    data: RecapData,
) {
    when (slide) {
        0 -> RecapCoverSlide(data = data)
        1 -> RecapTopSongsSlide(data = data)
        2 -> RecapReceiptSlide(data = data)
        3 -> RecapTopArtistsSlide(data = data)
        4 -> RecapTopAlbumsSlide(data = data)
        5 -> RecapSummarySlide(data = data)
        else -> RecapClosingSlide()
    }
}

/**
 * Latar tiap slide: gradient sendiri + dua lingkaran dekoratif
 * tembus pandang (sebagian di luar layar) supaya latar tidak datar.
 * Slide yang ada di RECAP_SLIDE_BACKGROUNDS pakai gambar latar
 * full-bleed, tanpa gradient dan tanpa lingkaran.
 * Isi slide diposisikan sendiri oleh tiap composable (ukuran mockup
 * 720x1280 px -> dp = px / 2, lebar desain 360dp).
 */
@Composable
private fun RecapSlideBackground(
    slide: Int,
    content: @Composable BoxScope.() -> Unit,
) {
    val (top, bottom) = RECAP_SLIDE_GRADIENTS[slide]
    val backgroundRes = RECAP_SLIDE_BACKGROUNDS[slide]
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(top, bottom))),
    ) {
        if (backgroundRes != null) {
            Image(
                painter = painterResource(backgroundRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier =
                    Modifier
                        .size(280.dp)
                        .offset(x = 190.dp, y = (-90).dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.07f)),
            )
            Box(
                modifier =
                    Modifier
                        .size(220.dp)
                        .offset(x = (-110).dp, y = 480.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.06f)),
            )
        }
        content()
    }
}

/** Pill kecil tembus pandang untuk label (tahun, website, jumlah). */
@Composable
private fun RecapPill(
    text: String,
    modifier: Modifier = Modifier,
    alpha: Float = 0.15f,
) {
    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = alpha))
                .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            letterSpacing = 0.sp
        )
    }
}

/**
 * Slide 0 — sampul. TIDAK DIUBAH dari desain lama (logo 200dp +
 * MEOWSIC + pill tahun + footer watermark), hanya sekarang tampil
 * di dalam kotak 9:16. Logo pakai meowsic_logo (kepala kucing
 * transparan) APA ADANYA tanpa tint — BUKAN ic_launcher_foreground
 * yang background-nya putih.
 */
@Composable
private fun RecapCoverSlide(data: RecapData) {
    RecapSlideBackground(slide = 0) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            Image(
                painter = painterResource(R.drawable.meowsic_logo),
                contentDescription = null,
                modifier = Modifier.size(200.dp),
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = RECAP_COVER_BRAND,
                style = MaterialTheme.typography.displayMedium.copy(letterSpacing = 6.sp),
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
            RecapPill(text = data.range.coverPill)
            Spacer(Modifier.weight(1f))
            RecapWatermarkFooter()
        }
    }
}

/**
 * Slide 6 — penutup. TIDAK DIUBAH dari desain lama. Logo APA ADANYA
 * tanpa tint. Footer watermark di bawah menggantikan pill web supaya
 * URL tidak dobel.
 */
@Composable
private fun RecapClosingSlide() {
    RecapSlideBackground(slide = 6) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            Image(
                painter = painterResource(R.drawable.meowsic_logo),
                contentDescription = null,
                modifier = Modifier.size(96.dp),
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = RECAP_CLOSING_TEXT,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
                letterSpacing = 0.sp
            )
            Spacer(Modifier.weight(1f))
            RecapWatermarkFooter()
        }
    }
}

/**
 * Watermark footer ala referensi Wrapped (logo + URL di bawah):
 * logo Meowsic ASLI tanpa tint 40dp + "meowsic" tebal di kiri,
 * "meowsic.web.id" kecil di kanan. Hanya dipakai sampul + penutup
 * (slide daftar + nota + ringkasan punya footer sendiri).
 */
@Composable
private fun RecapWatermarkFooter() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Image(
            painter = painterResource(R.drawable.meowsic_logo),
            contentDescription = null,
            modifier = Modifier.size(40.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = RECAP_WATERMARK_BRAND,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            letterSpacing = 0.sp
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = RECAP_WEBSITE,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.75f),
            letterSpacing = 0.sp
        )
    }
}

/**
 * Watermark "2026" raksasa di belakang judul slide daftar (Archivo
 * Black 115sp, #9CA3AF, rata tengah, ujung atas di y=5dp mockup).
 * Mockup menempelkan hasil crop kotak glyph-nya; Compose Text
 * menyisakan ascent font di atas cap, jadi offset dikompensasi
 * (-13dp) supaya ujung hurufnya tetap di dekat y=5dp.
 */
@Composable
private fun BoxScope.RecapYearWatermark(year: Int) {
    Text(
        text = "$year",
        fontFamily = RecapArchivoBlack,
        fontSize = 115.sp,
        color = RECAP_WATERMARK_GRAY,
        maxLines = 1,
        modifier =
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-13).dp),
        letterSpacing = 0.sp
    )
}

/** Judul + subjudul slide daftar, posisi persis mockup v7 (px / 2):
 *  di BAWAH watermark "2026" (judul y=97dp, subjudul y=127dp),
 *  bukan numpang di tengah watermark kayak sebelumnya. */
@Composable
private fun BoxScope.RecapListHeader(
    title: String,
    subtitle: String,
) {
    Text(
        text = title,
        fontFamily = RecapSpaceGrotesk,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 23.sp,
        color = RECAP_INK,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
            Modifier
                .align(Alignment.TopStart)
                .offset(x = 20.dp, y = 97.dp),
        letterSpacing = 0.sp
    )
    Text(
        text = subtitle,
        fontFamily = RecapSpaceGrotesk,
        fontSize = 12.sp,
        color = RECAP_GRAY,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
            Modifier
                .align(Alignment.TopStart)
                .offset(x = 20.dp, y = 127.dp),
        letterSpacing = 0.sp
    )
}

/**
 * Footer tumpuk gaya slide ringkasan (logo + "meowsic" +
 * "meowsic.web.id" di bawahnya), DI TENGAH slide — dipakai slide
 * lagu, artis, dan album (fy=1087px mockup -> y=543dp). Slide album
 * pakai yOffset 571dp: kontennya geser +28dp ikut header v7, jadi
 * footer ikut turun supaya jarak 13dp dari grid bawah tetap sama.
 */
@Composable
private fun BoxScope.RecapStackedFooter(yOffset: Dp = 543.dp) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier =
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = yOffset)
                .fillMaxWidth(),
    ) {
        Image(
            painter = painterResource(R.drawable.meowsic_logo),
            contentDescription = null,
            modifier = Modifier.size(28.dp),
        )
        Spacer(Modifier.width(4.dp))
        Column {
            Text(
                text = RECAP_WATERMARK_BRAND,
                fontFamily = RecapSpaceGrotesk,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                color = RECAP_INK,
                letterSpacing = 0.sp
            )
            Text(
                text = RECAP_WEBSITE,
                fontFamily = RecapSpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = RECAP_GRAY,
                letterSpacing = 0.sp
            )
        }
    }
}

/**
 * Slide 1 — 5 lagu favorit, geometri persis mockup v7: judul di
 * y=97dp (di bawah watermark), 5 baris mulai y=152dp (pitch 64dp,
 * artwork 56dp, jumlah putar rata kanan), kartu statistik
 * (20,472)-(340,537)dp, footer tumpuk di tengah y=543dp.
 */
@Composable
private fun RecapTopSongsSlide(data: RecapData) {
    RecapSlideBackground(slide = 1) {
        RecapYearWatermark(data.year)
        RecapListHeader(
            title = RECAP_TOP_SONGS_TITLE,
            subtitle = RECAP_TOP_SONGS_SUBTITLE,
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier =
                Modifier
                    .align(Alignment.TopStart)
                    .offset(y = 152.dp)
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth(),
        ) {
            data.topSongs.take(5).forEachIndexed { index, song ->
                RecapTopListRow(
                    rank = index + 1,
                    thumbnailUrl = song.thumbnailUrl,
                    title = song.title,
                    subtitle = song.artist,
                    trailing = "${song.playCount}x",
                )
            }
        }
        RecapSongStatsCard(
            totalTimeMs = data.totalTimeMs,
            totalSongs = data.totalSongs,
            modifier =
                Modifier
                    .align(Alignment.TopStart)
                    .offset(y = 472.dp)
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth(),
        )
        RecapStackedFooter()
    }
}

/**
 * Slide 3 — 5 artis favorit, geometri SAMA PERSIS kayak slide lagu
 * (judul y=97dp, baris y=152dp pitch 64dp, kartu 472-537dp, footer
 * tengah y=543dp), tapi TANPA jumlah putar per artis dan sub "Lagu
 * teratas: ..." warna #374151 (dipekatin). Foto artis = foto artis
 * asli (bukan artwork lagu) — lihat fetchArtistThumbnail di
 * RecapViewModel.
 */
@Composable
private fun RecapTopArtistsSlide(data: RecapData) {
    RecapSlideBackground(slide = 3) {
        RecapYearWatermark(data.year)
        RecapListHeader(
            title = RECAP_TOP_ARTISTS_TITLE,
            subtitle = RECAP_TOP_ARTISTS_SUBTITLE,
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier =
                Modifier
                    .align(Alignment.TopStart)
                    .offset(y = 152.dp)
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth(),
        ) {
            data.topArtists.take(5).forEachIndexed { index, artist ->
                RecapTopListRow(
                    rank = index + 1,
                    thumbnailUrl = artist.thumbnailUrl,
                    title = artist.name,
                    subtitle = "Lagu teratas: ${artist.topSong.title}",
                    subtitleColor = RECAP_SUB_DARK,
                )
            }
        }
        RecapArtistStatsCard(
            totalArtists = data.totalArtists,
            modifier =
                Modifier
                    .align(Alignment.TopStart)
                    .offset(y = 472.dp)
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth(),
        )
        RecapStackedFooter()
    }
}

/**
 * Satu baris daftar (lagu/artis): rank besar + artwork persegi 56dp
 * + judul tebal 1 baris + subjudul, jumlah putar (opsional) rata
 * kanan. Posisi teks persis mockup: judul y+7dp, subjudul y+28dp
 * dari atas baris.
 */
@Composable
private fun RecapTopListRow(
    rank: Int,
    thumbnailUrl: String?,
    title: String,
    subtitle: String,
    subtitleColor: Color = RECAP_GRAY,
    trailing: String? = null,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(56.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .width(35.dp)
                    .fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "$rank",
                fontFamily = RecapSpaceGrotesk,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 27.sp,
                color = RECAP_INK,
                letterSpacing = 0.sp
            )
        }
        Spacer(Modifier.width(7.5.dp))
        Box(
            modifier =
                Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color.Black.copy(alpha = 0.06f)),
        ) {
            RecapArtwork(
                url = thumbnailUrl,
                size = 56.dp,
                shape = RoundedCornerShape(5.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Spacer(Modifier.height(7.dp))
            Text(
                text = title,
                fontFamily = RecapSpaceGrotesk,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                color = RECAP_INK,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                letterSpacing = 0.sp
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                fontFamily = RecapSpaceGrotesk,
                fontSize = 12.sp,
                color = subtitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                letterSpacing = 0.sp
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier.fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = trailing,
                    fontFamily = RecapSpaceGrotesk,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    color = RECAP_INK,
                    letterSpacing = 0.sp
                )
            }
        }
    }
}

/**
 * Kartu dua statistik di bawah daftar lagu: "Menit Mendengarkan"
 * dan "Total Lagu". Tinggi 65dp, #F3F4F6, divider 1x40dp di tengah.
 */
@Composable
private fun RecapSongStatsCard(
    totalTimeMs: Long,
    totalSongs: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .height(65.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(RECAP_CARD),
    ) {
        RecapStat(
            label = RECAP_MINUTES_LABEL,
            value = formatRecapTotalMinutes(totalTimeMs),
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier.fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier =
                    Modifier
                        .width(1.dp)
                        .height(40.dp)
                        .background(RECAP_DIVIDER),
            )
        }
        RecapStat(
            label = RECAP_TOTAL_SONGS_LABEL,
            value = formatIndonesianNumber(totalSongs.toLong()),
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * Kartu satu statistik di bawah daftar artis: "Total Artis" (jumlah
 * artis berbeda yang diputar sepanjang tahun), full-width, gaya sama
 * seperti kartu statistik slide lagu.
 */
@Composable
private fun RecapArtistStatsCard(
    totalArtists: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .height(65.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(RECAP_CARD),
    ) {
        RecapStat(
            label = RECAP_TOTAL_ARTISTS_LABEL,
            value = formatIndonesianNumber(totalArtists.toLong()),
            modifier = Modifier.weight(1f),
        )
    }
}

/** Satu statistik di kartu: label 11sp + angka 22sp, isi kartu
 *  di tengah vertikal (dulu Spacer 11dp di atas bikin angka mepet
 *  bawah kartu, karena line box font Compose lebih tinggi dari
 *  mockup PIL). */
@Composable
private fun RecapStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            fontFamily = RecapSpaceGrotesk,
            fontSize = 11.sp,
            color = RECAP_GRAY,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            letterSpacing = 0.sp
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            fontFamily = RecapSpaceGrotesk,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 22.sp,
            color = RECAP_INK,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            letterSpacing = 0.sp
        )
    }
}

/**
 * Slide 4 — 5 album favorit, opsi C (kartu grid) persis mockup:
 * #1 kartu lebar (20,152)-(340,302)dp, #2-#5 grid 2x2 kartu
 * 154x116dp di y=314dp dan y=442dp. Jumlah putar per album
 * ditampilkan (RecapAlbum.playCount). Footer tumpuk di tengah
 * y=571dp (ikut geser +28dp kayak kontennya, jarak dari grid
 * bawah tetap 13dp). Teks hitam/abu-abu karena background terang.
 */
@Composable
private fun RecapTopAlbumsSlide(data: RecapData) {
    RecapSlideBackground(slide = 4) {
        RecapYearWatermark(data.year)
        RecapListHeader(
            title = RECAP_TOP_ALBUMS_TITLE,
            subtitle = RECAP_TOP_ALBUMS_SUBTITLE,
        )
        data.topAlbums.firstOrNull()?.let { album ->
            RecapAlbumHeroCard(
                album = album,
                modifier =
                    Modifier
                        .align(Alignment.TopStart)
                        .offset(x = 20.dp, y = 152.dp)
                        .size(320.dp, 150.dp),
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier =
                Modifier
                    .align(Alignment.TopStart)
                    .offset(x = 20.dp, y = 314.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RecapAlbumGridCard(album = data.topAlbums.getOrNull(1), rank = 2)
                RecapAlbumGridCard(album = data.topAlbums.getOrNull(2), rank = 3)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RecapAlbumGridCard(album = data.topAlbums.getOrNull(3), rank = 4)
                RecapAlbumGridCard(album = data.topAlbums.getOrNull(4), rank = 5)
            }
        }
        RecapStackedFooter(yOffset = 571.dp)
    }
}

/** Kartu hero album #1: artwork 110dp + "ALBUM #1" + nama (max 2 baris) + artis + jumlah putar. */
@Composable
private fun RecapAlbumHeroCard(
    album: com.metrolist.music.viewmodels.RecapAlbum,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(10.dp))
                .background(RECAP_CARD),
    ) {
        Box(
            modifier =
                Modifier
                    .offset(x = 12.dp, y = 12.dp)
                    .size(110.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.06f)),
        ) {
            RecapArtwork(
                url = album.thumbnailUrl,
                size = 110.dp,
                shape = RoundedCornerShape(6.dp),
            )
        }
        Column(
            modifier =
                Modifier
                    .offset(x = 134.dp, y = 26.dp)
                    .width(174.dp),
        ) {
            Text(
                text = "ALBUM #1",
                fontFamily = RecapSpaceGrotesk,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 11.sp,
                color = RECAP_GRAY,
                letterSpacing = 0.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = album.title,
                fontFamily = RecapSpaceGrotesk,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp,
                lineHeight = 22.sp,
                color = RECAP_INK,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                letterSpacing = 0.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = album.artist,
                fontFamily = RecapSpaceGrotesk,
                fontSize = 12.sp,
                color = RECAP_GRAY,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                letterSpacing = 0.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${album.playCount}x diputar",
                fontFamily = RecapSpaceGrotesk,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp,
                color = RECAP_INK,
                letterSpacing = 0.sp
            )
        }
    }
}

/** Satu kartu grid album #2-#5: artwork 42dp + rank + jumlah putar + nama + artis. */
@Composable
private fun RecapAlbumGridCard(
    album: com.metrolist.music.viewmodels.RecapAlbum?,
    rank: Int,
) {
    Box(
        modifier =
            Modifier
                .size(154.dp, 116.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(RECAP_CARD),
    ) {
        if (album == null) return@Box
        Box(
            modifier =
                Modifier
                    .offset(x = 8.dp, y = 8.dp)
                    .size(42.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color.Black.copy(alpha = 0.06f)),
        ) {
            RecapArtwork(
                url = album.thumbnailUrl,
                size = 42.dp,
                shape = RoundedCornerShape(5.dp),
            )
        }
        Text(
            text = "$rank",
            fontFamily = RecapSpaceGrotesk,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 20.sp,
            color = RECAP_INK,
            modifier = Modifier.offset(x = 58.dp, y = 12.dp),
            letterSpacing = 0.sp
        )
        Text(
            text = "${album.playCount}x",
            fontFamily = RecapSpaceGrotesk,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 11.sp,
            color = RECAP_GRAY,
            modifier = Modifier.offset(x = 58.dp, y = 35.dp),
            letterSpacing = 0.sp
        )
        Text(
            text = album.title,
            fontFamily = RecapSpaceGrotesk,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 13.sp,
            color = RECAP_INK,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .offset(x = 8.dp, y = 61.dp)
                    .width(138.dp),
            letterSpacing = 0.sp
        )
        Text(
            text = album.artist,
            fontFamily = RecapSpaceGrotesk,
            fontSize = 11.sp,
            color = RECAP_GRAY,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .offset(x = 8.dp, y = 79.dp)
                    .width(138.dp),
            letterSpacing = 0.sp
        )
    }
}

/**
 * Slide 2 — struk NOTA MUSIK ala Receiptify, sesudah slide lagu.
 * Nama dari ListenTogetherUsernameKey (fallback "human" kalau kosong), tanggal =
 * hari recap dibuka (Inggris kapital), 10 lagu teratas + durasi
 * asli dari DB, TOTAL = jumlah durasi, barcode Code 128 ASLI buat
 * "meowsic.web.id" (ZXing core). Font isi monospace, judul Archivo
 * Black. Geometri persis mockup (px / 2).
 */
@Composable
private fun RecapReceiptSlide(data: RecapData) {
    val dateText = remember { formatReceiptDate(LocalDate.now()) }
    val name = data.username.uppercase(Locale.ENGLISH)
    val songs = data.topSongs.take(10)
    val totalSeconds =
        songs.sumOf { if (it.durationSeconds >= 0) it.durationSeconds else 0 }
    RecapSlideBackground(slide = 2) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(22.dp))
            Text(
                text = RECAP_COVER_BRAND,
                fontFamily = RecapArchivoBlack,
                fontSize = 30.sp,
                lineHeight = 36.sp,
                color = RECAP_INK,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
                letterSpacing = 0.sp
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = RECAP_RECEIPT_SUBTITLE,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                color = RECAP_INK,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
                letterSpacing = 0.sp
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "ORDER #0001 FOR $name",
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                color = RECAP_INK,
                letterSpacing = 0.sp
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = dateText,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                color = RECAP_INK,
                letterSpacing = 0.sp
            )
            Spacer(Modifier.height(6.dp))
            RecapDashedLine()
            Spacer(Modifier.height(11.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "QTY",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    color = RECAP_INK,
                    modifier = Modifier.width(30.dp),
                    letterSpacing = 0.sp
                )
                Text(
                    text = "ITEM",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    color = RECAP_INK,
                    modifier = Modifier.weight(1f),
                    letterSpacing = 0.sp
                )
                Text(
                    text = "AMT",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(34.dp),
                    color = RECAP_INK,
                    letterSpacing = 0.sp
                )
            }
            Spacer(Modifier.height(3.dp))
            RecapDashedLine()
            Spacer(Modifier.height(9.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                songs.forEachIndexed { index, song ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "%02d".format(index + 1),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            lineHeight = 12.sp,
                            color = RECAP_INK,
                            modifier = Modifier.width(30.dp),
                            letterSpacing = 0.sp
                        )
                        Text(
                            text = "${song.title} - ${song.artist}".uppercase(Locale.ENGLISH),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            lineHeight = 12.sp,
                            color = RECAP_INK,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                            letterSpacing = 0.sp
                        )
                        Text(
                            text = formatReceiptDuration(song.durationSeconds),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            lineHeight = 12.sp,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(34.dp),
                            color = RECAP_INK,
                            letterSpacing = 0.sp
                        )
                    }
                }
            }
            Spacer(Modifier.height(3.dp))
            RecapDashedLine()
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "ITEM COUNT:",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    color = RECAP_INK,
                    modifier = Modifier.weight(1f),
                    letterSpacing = 0.sp
                )
                Text(
                    text = "${songs.size}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    color = RECAP_INK,
                    letterSpacing = 0.sp
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "TOTAL:",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    color = RECAP_INK,
                    modifier = Modifier.weight(1f),
                    letterSpacing = 0.sp
                )
                Text(
                    text = formatReceiptDuration(totalSeconds),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    color = RECAP_INK,
                    letterSpacing = 0.sp
                )
            }
            Spacer(Modifier.height(6.dp))
            RecapDashedLine()
            Spacer(Modifier.height(10.dp))
            Text(
                text = "CARD #: **** **** **** ${data.year}",
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                color = RECAP_INK,
                letterSpacing = 0.sp
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "AUTH CODE: $RECAP_RECEIPT_AUTH_CODE",
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                color = RECAP_INK,
                letterSpacing = 0.sp
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "CARDHOLDER: $name",
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                color = RECAP_INK,
                letterSpacing = 0.sp
            )
            Spacer(Modifier.height(9.dp))
            Text(
                text = RECAP_RECEIPT_THANKS,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                color = RECAP_INK,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
                letterSpacing = 0.sp
            )
            Spacer(Modifier.height(8.dp))
            RecapBarcode(
                text = RECAP_RECEIPT_BARCODE_TEXT,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = RECAP_RECEIPT_BARCODE_TEXT,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = RECAP_INK,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
                letterSpacing = 0.sp
            )
        }
    }
}

/** Garis putus-putus ala struk (8px on / 6px off mockup -> 4dp / 3dp). */
@Composable
private fun RecapDashedLine(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxWidth().height(2.dp)) {
        val dashWidth = 4.dp.toPx()
        val gapWidth = 3.dp.toPx()
        val y = 1.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawLine(
                color = RECAP_GRAY,
                start = Offset(x, y),
                end = Offset(minOf(x + dashWidth, size.width), y),
                strokeWidth = 2.dp.toPx(),
            )
            x += dashWidth + gapWidth
        }
    }
}

/** Barcode Code 128 (ZXing) di atas putih polos supaya bisa discan. */
@Composable
private fun RecapBarcode(
    text: String,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(text) { encodeCode128Bitmap(text, 640, 112) }
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier = modifier.size(160.dp, 28.dp),
    )
}

private fun encodeCode128Bitmap(
    text: String,
    width: Int,
    height: Int,
): Bitmap {
    val blank = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    blank.eraseColor(android.graphics.Color.WHITE)
    return runCatching {
        val matrix = MultiFormatWriter().encode(text, BarcodeFormat.CODE_128, width, height)
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        for (x in 0 until width) {
            for (y in 0 until height) {
                bmp.setPixel(
                    x,
                    y,
                    if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE,
                )
            }
        }
        bmp
    }.getOrDefault(blank)
}

/**
 * Slide 5 — ringkasan, geometri persis mockup v17: konten dipusatkan
 * vertikal di kotak 9:16. Strip tahun 38dp: tanggal "dd MMM" biru tua
 * tebal 10sp NEMPEL di atas tahun, tahun Archivo Black biru tua
 * #1E3A8A vertikal arah B — angka 2 di BAWAH, ngadep kiri
 * (rotate(-90f)), tinta bawahnya PAS di ujung bawah foto.
 *
 * Mekanismenya: (1) strip Column tingginya DIPATOK 141dp (= tinggi
 * foto) — JANGAN pakai fillMaxHeight() di dalam Row: di Compose itu
 * bikin Row-nya ikut melar setinggi kotak slide, foto nempel di atas,
 * tahun jatuh ke bawah, dan daftar/statistik/footer kedodor keluar
 * layar (itu yang terjadi di debug88); (2) lineHeight EKSPLISIT di tanggal (10sp) dan
 * tahun (49sp) — Text tanpa lineHeight mewarisi lineHeight 24sp dari
 * MaterialTheme bodyLarge (kebocoran yang sama kayak letterSpacing
 * 0.5sp di debug86): tanggal 10sp dapat kotak baris 24dp, dorong
 * tahun 15dp ke bawah + celah tanggal-tahun jadi 23dp. (3) Box tahun
 * 127dp, isi strip 2+10+2+127 = 141dp pas penuh, textAlign Center
 * biar pusat tinta = pusat kotak — tanpa Center, tinta geser 4dp ke
 * bawah habis di-rotate. Foto KOTAK 141dp, dua kolom (lagu KIRI /
 * artis KANAN, rank "1.", judul 1 baris + "...", Space Grotesk
 * Bold), statistik (menit auto-shrink + Total Lagu), footer tumpuk
 * di KIRI. Footer ini MENGGANTIKAN watermark slide — unduhan tidak
 * menggambar watermark tambahan (lihat downloadRecapImage).
 */
@Composable
private fun RecapSummarySlide(data: RecapData) {
    val dateText =
        remember {
            LocalDate.now()
                .format(DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH))
                .uppercase(Locale.ENGLISH)
        }
    RecapSlideBackground(slide = 5) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            // Blok foto: strip tahun + foto lagu #1 + foto artis #1.
            // Arrangement.Center: isi baris ini lebarnya tetap (38+141+8
            // +141 = 328dp + padding 32dp = 360dp), jadi di HP yang
            // slide-nya lebih lebar dari 360dp (mis. 411dp) baris foto
            // tetap di tengah, bukan nempel kiri. Di HP 360dp tidak ada
            // yang berubah (isi sudah pas penuh).
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                // Strip tahun: tanggal di ATAS (rata dengan atas foto),
                // tahun 49sp mengisi sampai BAWAH (rata dengan bawah
                // foto). Diukur dari desain user 2026-12-02: foto 141dp,
                // tinta "2026" 125.5dp x 34.5dp -> font 49sp (tinta
                // 126.6dp x 34.9dp dari file fontnya). Isi strip
                // 2+10+2+127 = 141dp = tinggi foto, pas penuh.
                Column(
                    modifier = Modifier.width(38.dp).height(141.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = dateText,
                        fontFamily = RecapSpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        lineHeight = 10.sp,
                        color = RECAP_YEAR_BLUE,
                        letterSpacing = 0.sp
                    )
                    Spacer(Modifier.height(2.dp))
                    Box(
                        modifier = Modifier.size(38.dp, 127.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${data.year}",
                            fontFamily = RecapArchivoBlack,
                            fontSize = 49.sp,
                            lineHeight = 49.sp,
                            color = RECAP_YEAR_BLUE,
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.requiredWidth(132.dp).rotate(-90f),
                            letterSpacing = 0.sp
                        )
                    }
                }
                RecapSummaryThumbnail(url = data.topSongs.firstOrNull()?.thumbnailUrl)
                Spacer(Modifier.width(8.dp))
                RecapSummaryThumbnail(url = data.topArtists.firstOrNull()?.thumbnailUrl)
            }
            Spacer(Modifier.height(32.dp))
            // Dua kolom daftar.
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                RecapSummaryRankColumn(
                    header = RECAP_SUMMARY_TOP_SONGS,
                    items = data.topSongs.take(5).map { it.title },
                    modifier = Modifier.weight(1f),
                )
                RecapSummaryRankColumn(
                    header = RECAP_SUMMARY_TOP_ARTISTS,
                    items = data.topArtists.take(5).map { it.name },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(32.dp))
            // Statistik: menit (auto-shrink) + Total Lagu di x=220dp.
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
            ) {
                Column(modifier = Modifier.width(192.dp)) {
                    Text(
                        text = RECAP_MINUTES_LABEL,
                        fontFamily = RecapSpaceGrotesk,
                        fontSize = 13.sp,
                        color = RECAP_MUTED,
                        letterSpacing = 0.sp
                    )
                    Spacer(Modifier.height(2.dp))
                    RecapSummaryMinutes(value = formatRecapTotalMinutes(data.totalTimeMs))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = RECAP_TOTAL_SONGS_LABEL,
                        fontFamily = RecapSpaceGrotesk,
                        fontSize = 13.sp,
                        color = RECAP_MUTED,
                        letterSpacing = 0.sp
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = formatIndonesianNumber(data.totalSongs.toLong()),
                        fontFamily = RecapSpaceGrotesk,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 44.sp,
                        color = RECAP_INK,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        letterSpacing = 0.sp
                    )
                }
            }
            Spacer(Modifier.height(32.dp))
            // Footer tumpuk di KIRI (logo + "meowsic" + web.id di bawahnya).
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(R.drawable.meowsic_logo),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.width(6.dp))
                Column {
                    Text(
                        text = RECAP_WATERMARK_BRAND,
                        fontFamily = RecapSpaceGrotesk,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = RECAP_INK,
                        letterSpacing = 0.sp
                    )
                    Text(
                        text = RECAP_WEBSITE,
                        fontFamily = RecapSpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = RECAP_INK,
                        letterSpacing = 0.sp
                    )
                }
            }
            Spacer(Modifier.weight(1f))
        }
    }
}

/**
 * Angka menit auto-shrink (mulai 44sp, mengecil selangkah sampai muat
 * di kolom 192dp, lantai 20sp) — jangan jadi "..." seperti dulu.
 */
@Composable
private fun RecapSummaryMinutes(value: String) {
    var fontSize by remember(value) { mutableStateOf(44.sp) }
    Text(
        text = value,
        fontFamily = RecapSpaceGrotesk,
        fontWeight = FontWeight.ExtraBold,
        fontSize = fontSize,
        color = RECAP_INK,
        maxLines = 1,
        onTextLayout = { result ->
            if (result.hasVisualOverflow && fontSize > 20.sp) {
                fontSize = (fontSize.value * 0.9f).sp
            }
        },
        letterSpacing = 0.sp
    )
}

/**
 * Satu thumbnail ringkasan: persegi sudut membulat 3dp (bukan
 * lingkaran), ukuran 141dp. Kalau URL null, yang tampil kotak
 * placeholder warna tembus pandang. allowHardware(false) sama
 * seperti RecapArtwork: supaya artwork tidak kosong di hasil
 * unduhan GraphicsLayer.
 */
@Composable
private fun RecapSummaryThumbnail(
    url: String?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val request =
        remember(url) {
            ImageRequest.Builder(context)
                .data(url)
                .allowHardware(false)
                .build()
        }
    Box(
        modifier =
            modifier
                .size(141.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.Black.copy(alpha = 0.06f)),
    ) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** Satu kolom peringkat ringkasan: header + 5 baris "1. nama" (Space Grotesk Bold). */
@Composable
private fun RecapSummaryRankColumn(
    header: String,
    items: List<String>,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = header,
            fontFamily = RecapSpaceGrotesk,
            fontSize = 13.sp,
            color = RECAP_MUTED,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            letterSpacing = 0.sp
        )
        Spacer(Modifier.height(7.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items.forEachIndexed { index, item ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.height(24.dp),
                ) {
                    Text(
                        text = "${index + 1}.",
                        fontFamily = RecapSpaceGrotesk,
                        fontSize = 13.sp,
                        color = RECAP_INK,
                        modifier = Modifier.width(18.dp),
                        letterSpacing = 0.sp
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = item,
                        fontFamily = RecapSpaceGrotesk,
                        fontSize = 13.sp,
                        color = RECAP_INK,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                        letterSpacing = 0.sp
                    )
                }
            }
        }
    }
}

/**
 * Sampul lagu/artis/album. allowHardware(false) sengaja: bitmap
 * hardware tidak bisa digambar ke canvas software saat tombol unduh
 * menangkap slide lewat GraphicsLayer — tanpa ini artwork di hasil
 * unduhan bisa kosong.
 */
@Composable
private fun RecapArtwork(
    url: String?,
    size: Dp,
    shape: Shape,
) {
    val context = LocalContext.current
    val request =
        remember(url) {
            ImageRequest.Builder(context)
                .data(url)
                .allowHardware(false)
                .build()
        }
    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier =
            Modifier
                .size(size)
                .clip(shape),
    )
}

/**
 * Angka gaya Indonesia: kelompokkan per 3 digit dengan titik
 * ("720" tetap "720", 12000 jadi "12.000", 94222 jadi "94.222").
 */
private fun formatIndonesianNumber(value: Long): String {
    val digits = value.toString()
    val out = StringBuilder()
    var count = 0
    for (i in digits.indices.reversed()) {
        if (count == 3) {
            out.append('.')
            count = 0
        }
        out.append(digits[i])
        count++
    }
    return out.reverse().toString()
}

/** Total waktu (ms) jadi total menit, mis. "720" atau "12.000". */
private fun formatRecapTotalMinutes(totalMs: Long): String =
    formatIndonesianNumber(totalMs / 60_000)

/** Durasi lagu (detik) jadi "m:ss" ala struk; "-1" (tidak ada) jadi "--:--". */
private fun formatReceiptDuration(seconds: Int): String =
    if (seconds < 0) "--:--" else "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"

/** Tanggal struk: hari recap dibuka, Inggris kapital ("WEDNESDAY, DECEMBER 2, 2026"). */
private fun formatReceiptDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.ENGLISH))
        .uppercase(Locale.ENGLISH)

/**
 * Simpan bitmap slide Raport sebagai PNG ke Pictures/Meowsic
 * (masuk galeri), mengikuti pola downloadStatsImage di StatsShare.kt
 * (MediaStore + IS_PENDING di API 29+), tapi ke koleksi Images
 * bukan Downloads. Di bawah API 29, file dipindai manual supaya
 * muncul di galeri.
 *
 * Bitmap yang masuk SUDAH 9:16 (kotak slide yang direkam
 * GraphicsLayer) — tidak ada lagi center-crop, dan tidak ada lagi
 * gambar ulang watermark: tiap slide sudah punya footer sendiri.
 */
suspend fun downloadRecapImage(
    context: Context,
    bitmap: ImageBitmap,
    fileName: String,
): Boolean =
    withContext(Dispatchers.IO) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values =
                    ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, "$fileName.png")
                        put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                        put(
                            MediaStore.MediaColumns.RELATIVE_PATH,
                            Environment.DIRECTORY_PICTURES + "/Meowsic",
                        )
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                val uri =
                    context.contentResolver.insert(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        values,
                    ) ?: return@runCatching false
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, out)
                } ?: return@runCatching false
                val complete =
                    ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                context.contentResolver.update(uri, complete, null, null)
                true
            } else {
                val dir =
                    File(
                        Environment.getExternalStoragePublicDirectory(
                            Environment.DIRECTORY_PICTURES,
                        ),
                        "Meowsic",
                    )
                dir.mkdirs()
                val file = File(dir, "$fileName.png")
                FileOutputStream(file).use { out ->
                    bitmap.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(file.absolutePath),
                    arrayOf("image/png"),
                    null,
                )
                true
            }
        }.getOrDefault(false)
    }
