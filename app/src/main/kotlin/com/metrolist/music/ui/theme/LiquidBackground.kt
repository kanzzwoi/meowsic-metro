/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.annotation.DrawableRes
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import java.io.File
import com.metrolist.music.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Latar bergelombang lembut: biru tua -> hitam, sedikit biru muda di puncak.
 *
 * Prinsip desain: TENANG. Hanya beberapa pita lebar yang saling menumpuk
 * dengan peralihan halus, bukan pola ramai. Percobaan sebelumnya membuat
 * marmer berbintik (banyak pita kecil bertumpuk) sehingga terlihat seperti
 * kaca pecah - itu dibuang.
 *
 * Setiap pita adalah Path tertutup yang diisi gradien vertikal dari
 * transparan -> warna -> transparan, sehingga tepinya melebur sendiri tanpa
 * perlu blur GPU. Ringan: satu Canvas, animasi hanya menggeser fase kurva,
 * bukan ukuran layout, jadi tidak memicu re-layout.
 */
@Composable
fun LiquidGradientBackground(
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    seedColor: Color = DefaultThemeColor,
    // null = hitam polos (tanpa gambar wallpaper).
    @DrawableRes wallpaperRes: Int? = R.drawable.meowsic_background,
    // Wallpaper kustom dari galeri (sudah di-crop 9:16); kalau ada, ini yang dipakai.
    customWallpaperFile: File? = null,
    // Kegelapan wallpaper 0-100 (0 = normal seperti sekarang, 100 = hitam total).
    dim: Int = 0,
    // Buram wallpaper 0-100 (0 = tajam seperti sekarang).
    blur: Int = 0,
) {
    val baseTop = Color(0xFF0C1E40)
    val baseBottom = Color(0xFF030710)

    Box(modifier = modifier.fillMaxSize()) {
        if (customWallpaperFile == null && wallpaperRes == null) {
            // Pilihan "hitam pekat": satu drawRect, paling ringan.
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(color = Color.Black)
            }
        } else {
            // Dasar gradient (statis, sekali gambar) — juga jadi fallback
            // kalau gambar wallpaper gagal di-decode di perangkat tertentu.
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(brush = Brush.verticalGradient(colors = listOf(baseTop, baseBottom)))
            }

            WallpaperImage(
                wallpaperRes = wallpaperRes,
                customWallpaperFile = customWallpaperFile,
                blur = blur,
                modifier = Modifier.fillMaxSize(),
            )

            // Lapisan gelap di atas wallpaper, di bawah semua konten.
            if (dim > 0) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = dim.coerceIn(0, 100) / 100f)),
                )
            }
        }
    }
}

/**
 * Gambar wallpaper (kustom dari file atau drawable bawaan) dengan buram
 * opsional skala 0-100. Buramnya dihitung dari bitmap kecil (stack blur)
 * supaya jalan di semua versi Android — Modifier.blur cuma jalan di
 * Android 12+, padahal HP utama user masih Android 10.
 */
@Composable
fun WallpaperImage(
    @DrawableRes wallpaperRes: Int?,
    customWallpaperFile: File?,
    blur: Int,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val sourceKey =
        customWallpaperFile?.let { "${it.absolutePath}-${it.lastModified()}" }
            ?: "res-$wallpaperRes"
    // Bucket per 2 supaya geser slider tidak menghitung ulang tiap angka.
    val blurBucket = (blur.coerceIn(0, 100) / 2) * 2
    Box(modifier = modifier) {
        key(sourceKey) {
            val blurred by
                produceState<ImageBitmap?>(initialValue = null, blurBucket) {
                    if (blurBucket <= 0 ||
                        (customWallpaperFile == null && wallpaperRes == null)
                    ) {
                        value = null
                        return@produceState
                    }
                    value =
                        withContext(Dispatchers.Default) {
                            runCatching {
                                decodeWallpaperBitmap(context, wallpaperRes, customWallpaperFile)
                                    ?.let { source ->
                                        stackBlur(
                                            source,
                                            radius = (blurBucket * 0.45f).roundToInt().coerceIn(1, 45),
                                        ).asImageBitmap()
                                    }
                            }.getOrNull()
                        }
                }

            val blurredBitmap = blurred
            if (blurredBitmap != null) {
                // Versi buram sudah jadi: gambar tajam di bawahnya tidak
                // perlu digambar lagi (overdraw full-screen tiap frame).
                Image(
                    bitmap = blurredBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (customWallpaperFile != null) {
                // Decode sinkron frame pertama: AsyncImage bikin gradient biru
                // default kelihatan sekilas sebelum file selesai di-decode.
                // Di-downsample ke ukuran layar: file kustom bisa jauh lebih
                // besar dari layar dan bitmap full-res-nya membebani GPU/RAM
                // di HP kentang, padahal yang tampil cuma seukuran layar.
                val bitmap =
                    remember(customWallpaperFile.absolutePath, customWallpaperFile.lastModified()) {
                        runCatching {
                            decodeCustomWallpaper(context, customWallpaperFile)?.asImageBitmap()
                        }.getOrNull()
                    }
                bitmap?.let {
                    Image(
                        bitmap = it,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else if (wallpaperRes != null) {
                Image(
                    painter = painterResource(wallpaperRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/**
 * Decode wallpaper kustom dengan inSampleSize supaya hasil decode tidak
 * jauh lebih besar dari layar (tetap >= layar di kedua sisi sebelum
 * sampling berikutnya, jadi ContentScale.Crop tidak kehilangan ketajaman
 * yang terlihat). Decode sinkron seperti sebelumnya, jadi tidak ada flash
 * wallpaper default.
 */
private fun decodeCustomWallpaper(context: Context, file: File): Bitmap? {
    val metrics = context.resources.displayMetrics
    val targetWidth = maxOf(metrics.widthPixels, 1)
    val targetHeight = maxOf(metrics.heightPixels, 1)
    val bounds =
        BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        return BitmapFactory.decodeFile(file.absolutePath)
    }
    var sampleSize = 1
    while (bounds.outWidth / (sampleSize * 2) >= targetWidth &&
        bounds.outHeight / (sampleSize * 2) >= targetHeight
    ) {
        sampleSize *= 2
    }
    val options =
        BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inScaled = false
        }
    return BitmapFactory.decodeFile(file.absolutePath, options)
}

/** Decode wallpaper jadi bitmap kecil (lebar maks 480) buat bahan blur. */
internal fun decodeWallpaperBitmap(
    context: Context,
    @DrawableRes wallpaperRes: Int?,
    customWallpaperFile: File?,
): Bitmap? {
    val options =
        BitmapFactory.Options().apply {
            inSampleSize = 2
            inScaled = false
        }
    val decoded =
        when {
            customWallpaperFile != null ->
                BitmapFactory.decodeFile(customWallpaperFile.absolutePath, options)
            wallpaperRes != null ->
                BitmapFactory.decodeResource(context.resources, wallpaperRes, options)
            else -> null
        } ?: return null
    val maxWidth = 480
    if (decoded.width <= maxWidth) return decoded
    val scale = maxWidth.toFloat() / decoded.width
    val scaled =
        Bitmap.createScaledBitmap(
            decoded,
            maxWidth,
            (decoded.height * scale).roundToInt().coerceAtLeast(1),
            true,
        )
    if (scaled !== decoded) decoded.recycle()
    return scaled
}

/**
 * Stack blur (Mario Klingemann) di atas salinan bitmap. Tepi di-clamp
 * (pixel tepi diulang) supaya tidak ada pinggiran transparan/gelap.
 * Alpha dipaksa opak — wallpaper memang opak.
 */
private fun stackBlur(source: Bitmap, radius: Int): Bitmap {
    if (radius < 1) return source
    val w = source.width
    val h = source.height
    val wm = w - 1
    val hm = h - 1
    val wh = w * h
    val div = radius + radius + 1
    val r = IntArray(wh)
    val g = IntArray(wh)
    val b = IntArray(wh)
    var rSum: Int
    var gSum: Int
    var bSum: Int
    var p: Int
    var yp: Int
    var yi: Int
    var yw: Int
    val vMin = IntArray(maxOf(w, h))
    var divSum = (div + 1) shr 1
    divSum *= divSum
    val dv = IntArray(256 * divSum) { it / divSum }
    val stack = Array(div) { IntArray(3) }
    var stackPointer: Int
    var stackStart: Int
    var sir: IntArray
    var rbs: Int
    val r1 = radius + 1
    var routsum: Int
    var goutsum: Int
    var boutsum: Int
    var rinsum: Int
    var ginsum: Int
    var binsum: Int
    val pixels = IntArray(wh)
    source.getPixels(pixels, 0, w, 0, 0, w, h)

    yw = 0
    yi = 0
    for (y in 0 until h) {
        rinsum = 0
        ginsum = 0
        binsum = 0
        routsum = 0
        goutsum = 0
        boutsum = 0
        rSum = 0
        gSum = 0
        bSum = 0
        for (i in -radius..radius) {
            p = pixels[yi + minOf(wm, maxOf(i, 0))]
            sir = stack[i + radius]
            sir[0] = (p and 0xff0000) shr 16
            sir[1] = (p and 0x00ff00) shr 8
            sir[2] = p and 0x0000ff
            rbs = r1 - abs(i)
            rSum += sir[0] * rbs
            gSum += sir[1] * rbs
            bSum += sir[2] * rbs
            if (i > 0) {
                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]
            } else {
                routsum += sir[0]
                goutsum += sir[1]
                boutsum += sir[2]
            }
        }
        stackPointer = radius
        for (x in 0 until w) {
            r[yi] = dv[rSum]
            g[yi] = dv[gSum]
            b[yi] = dv[bSum]
            rSum -= routsum
            gSum -= goutsum
            bSum -= boutsum
            stackStart = stackPointer - radius + div
            sir = stack[stackStart % div]
            routsum -= sir[0]
            goutsum -= sir[1]
            boutsum -= sir[2]
            if (y == 0) vMin[x] = minOf(x + radius + 1, wm)
            p = pixels[yw + vMin[x]]
            sir[0] = (p and 0xff0000) shr 16
            sir[1] = (p and 0x00ff00) shr 8
            sir[2] = p and 0x0000ff
            rinsum += sir[0]
            ginsum += sir[1]
            binsum += sir[2]
            rSum += rinsum
            gSum += ginsum
            bSum += binsum
            stackPointer = (stackPointer + 1) % div
            sir = stack[stackPointer % div]
            routsum += sir[0]
            goutsum += sir[1]
            boutsum += sir[2]
            rinsum -= sir[0]
            ginsum -= sir[1]
            binsum -= sir[2]
            yi++
        }
        yw += w
    }
    for (x in 0 until w) {
        rinsum = 0
        ginsum = 0
        binsum = 0
        routsum = 0
        goutsum = 0
        boutsum = 0
        rSum = 0
        gSum = 0
        bSum = 0
        yp = -radius * w
        for (i in -radius..radius) {
            yi = maxOf(0, yp) + x
            sir = stack[i + radius]
            sir[0] = r[yi]
            sir[1] = g[yi]
            sir[2] = b[yi]
            rbs = r1 - abs(i)
            rSum += sir[0] * rbs
            gSum += sir[1] * rbs
            bSum += sir[2] * rbs
            if (i > 0) {
                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]
            } else {
                routsum += sir[0]
                goutsum += sir[1]
                boutsum += sir[2]
            }
            if (i < hm) yp += w
        }
        yi = x
        stackPointer = radius
        for (y in 0 until h) {
            pixels[yi] =
                0xff000000.toInt() or (dv[rSum] shl 16) or (dv[gSum] shl 8) or dv[bSum]
            rSum -= routsum
            gSum -= goutsum
            bSum -= boutsum
            stackStart = stackPointer - radius + div
            sir = stack[stackStart % div]
            routsum -= sir[0]
            goutsum -= sir[1]
            boutsum -= sir[2]
            if (x == 0) vMin[y] = minOf(y + radius + 1, hm) * w
            p = x + vMin[y]
            sir[0] = r[p]
            sir[1] = g[p]
            sir[2] = b[p]
            rinsum += sir[0]
            ginsum += sir[1]
            binsum += sir[2]
            rSum += rinsum
            gSum += ginsum
            bSum += binsum
            stackPointer = (stackPointer + 1) % div
            sir = stack[stackPointer % div]
            routsum += sir[0]
            goutsum += sir[1]
            boutsum += sir[2]
            rinsum -= sir[0]
            ginsum -= sir[1]
            binsum -= sir[2]
            yi += w
        }
    }
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    out.setPixels(pixels, 0, w, 0, 0, w, h)
    return out
}

/**
 * Menggambar satu pita gelombang yang melebur.
 *
 * Pita dibentuk dua kurva (atas & bawah) yang dipisahkan [thickness], lalu
 * diisi gradien vertikal sehingga tepinya tidak pernah terlihat keras.
 */
private fun DrawScope.band(
    verticalFraction: Float,
    amplitude: Float,
    phase: Float,
    color: Color,
    alpha: Float,
    thickness: Float,
    drift: Float,
    swell: Float,
    frequency: Float,
) {
    val w = size.width
    val h = size.height
    val baseY = h * verticalFraction
    val amp = h * amplitude * (0.75f + swell * 0.5f)
    val half = h * thickness / 2f

    val shift = (drift + phase) * 2f * Math.PI.toFloat()
    val startX = -w * 0.2f
    val endX = w * 1.2f
    val steps = 40

    fun yAt(t: Float): Float =
        baseY +
            kotlin.math.sin(t * frequency * Math.PI.toFloat() + shift) * amp +
            kotlin.math.sin(t * 0.55f * Math.PI.toFloat() + shift * 1.7f) * amp * 0.42f

    val path = Path()
    for (i in 0..steps) {
        val t = i / steps.toFloat()
        val x = startX + (endX - startX) * t
        val y = yAt(t) - half
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    for (i in steps downTo 0) {
        val t = i / steps.toFloat()
        val x = startX + (endX - startX) * t
        path.lineTo(x, yAt(t) + half)
    }
    path.close()

    val topY = baseY - amp - half
    val bottomY = baseY + amp + half
    drawPath(
        path = path,
        brush =
            Brush.verticalGradient(
                colors =
                    listOf(
                        Color.Transparent,
                        color.copy(alpha = alpha * 0.85f),
                        color.copy(alpha = alpha),
                        color.copy(alpha = alpha * 0.85f),
                        Color.Transparent,
                    ),
                startY = topY,
                endY = bottomY,
            ),
    )

    // Kilau tipis di puncak pita.
    val glow = Path()
    for (i in 0..steps) {
        val t = i / steps.toFloat()
        val x = startX + (endX - startX) * t
        val y = yAt(t) - half * 0.35f
        if (i == 0) glow.moveTo(x, y) else glow.lineTo(x, y)
    }
    drawPath(
        path = glow,
        brush =
            Brush.horizontalGradient(
                colors =
                    listOf(
                        Color.Transparent,
                        Color(0xFFCFE4FA).copy(alpha = alpha * 0.55f),
                        Color.Transparent,
                    ),
                startX = 0f,
                endX = w,
            ),
        style = Stroke(width = 2f),
    )
}
