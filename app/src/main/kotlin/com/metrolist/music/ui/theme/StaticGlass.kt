/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.theme

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.metrolist.music.utils.stackBlur
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Kaca buram statis buat Android di bawah 12L (SDK < 32).
 *
 * Blur hidup Haze di SDK <= 30 memaksa jalur RenderScript eksperimental
 * yang dihitung ulang tiap frame scroll (biaya terbesar di HP Android 10,
 * rasa 30fps di semua layar), dan di SDK 31 Haze me-recapture sumber pada
 * setiap perubahan snapshot state. Jadi di bawah 32 blur-nya TIDAK hidup:
 * wallpaper di-decode kecil, di-blur sekali di CPU, lalu bitmap hasilnya
 * dipakai ulang sebagai latar pil nav, top bar, dan menu. Tidak ada kerja
 * blur per frame, tidak ada recording hazeSource, tidak ada RenderScript.
 *
 * Bitmap dihitung ulang hanya saat wallpaper/dim berubah. Selama bitmap
 * belum jadi (atau wallpaper hitam pekat), permukaan memakai scrim tint
 * fallback yang sama seperti sebelumnya.
 */
@Composable
fun rememberStaticGlassBitmap(
    @DrawableRes wallpaperRes: Int?,
    customWallpaperFile: File?,
    dim: Int,
    enabled: Boolean = true,
): ImageBitmap? {
    val context = LocalContext.current
    val sourceKey =
        customWallpaperFile?.let { "${it.absolutePath}-${it.lastModified()}" }
            ?: "res-$wallpaperRes"
    // Bucket per 5 supaya geser slider dim tidak menghitung ulang tiap angka.
    val dimBucket = (dim.coerceIn(0, 100) / 5) * 5
    val bitmap by
        produceState<ImageBitmap?>(initialValue = null, sourceKey, dimBucket, enabled) {
            if (!enabled || (customWallpaperFile == null && wallpaperRes == null)) {
                // Hitam pekat: tidak ada yang perlu di-blur, scrim saja.
                value = null
                return@produceState
            }
            value =
                withContext(Dispatchers.Default) {
                    runCatching {
                        val decoded =
                            decodeWallpaperBitmap(context, wallpaperRes, customWallpaperFile)
                                ?: return@runCatching null
                        // Kecilkan ke lebar 240 (sekitar 1/4 layar) sebelum
                        // blur: blur CPU sekali jalan jadi murah, dan hasil
                        // upscale-nya tetap lembut karena memang buram.
                        val targetWidth = 240
                        val small =
                            if (decoded.width > targetWidth) {
                                val scale = targetWidth.toFloat() / decoded.width
                                Bitmap.createScaledBitmap(
                                    decoded,
                                    targetWidth,
                                    (decoded.height * scale).roundToInt().coerceAtLeast(1),
                                    true,
                                )
                            } else {
                                decoded
                            }
                        if (small !== decoded) decoded.recycle()
                        // Radius 12 di bitmap 240px kira-kira setara blur
                        // 18dp di layar 1080px setelah di-upscale.
                        val blurred = small.stackBlur(radius = 12)
                        if (blurred !== small) small.recycle()
                        if (dimBucket > 0) {
                            val canvas = Canvas(blurred)
                            val paint =
                                Paint().apply {
                                    color =
                                        android.graphics.Color.argb(
                                            (dimBucket * 255 / 100),
                                            0,
                                            0,
                                            0,
                                        )
                                }
                            canvas.drawRect(
                                0f,
                                0f,
                                blurred.width.toFloat(),
                                blurred.height.toFloat(),
                                paint,
                            )
                        }
                        blurred.asImageBitmap()
                    }.getOrNull()
                }
        }
    return bitmap
}

/**
 * Latar kaca statis: bitmap wallpaper buram digambar cover-crop dengan
 * bias vertikal sesuai posisi permukaan di layar (0 = atas buat top bar,
 * 1 = bawah buat pil nav dan menu), lalu tint yang sama seperti style
 * Haze hidup di atasnya. Kalau bitmap null, jatuh ke scrim [fallbackTint].
 *
 * Hanya menggambar bitmap yang sudah jadi; tidak ada blur per frame.
 */
fun Modifier.staticGlassBackground(
    bitmap: ImageBitmap?,
    tint: Color,
    fallbackTint: Color,
    verticalBias: Float,
    highlight: Color = Color.White.copy(alpha = 0.08f),
): Modifier =
    drawBehind {
        val image = bitmap
        if (image == null) {
            drawRect(color = fallbackTint)
            return@drawBehind
        }
        val dstWidth = size.width.roundToInt().coerceAtLeast(1)
        val dstHeight = size.height.roundToInt().coerceAtLeast(1)
        // Cover-crop: skala sampai kedua sisi tertutup, potong sisanya.
        val scale =
            maxOf(
                dstWidth.toFloat() / image.width,
                dstHeight.toFloat() / image.height,
            )
        val srcWidth = (dstWidth / scale).roundToInt().coerceIn(1, image.width)
        val srcHeight = (dstHeight / scale).roundToInt().coerceIn(1, image.height)
        val srcX = (image.width - srcWidth) / 2
        val srcY =
            ((image.height - srcHeight) * verticalBias.coerceIn(0f, 1f))
                .roundToInt()
                .coerceIn(0, image.height - srcHeight)
        drawImage(
            image = image,
            srcOffset = IntOffset(srcX, srcY),
            srcSize = IntSize(srcWidth, srcHeight),
            dstSize = IntSize(dstWidth, dstHeight),
        )
        drawRect(color = tint)
        drawRect(color = highlight)
    }
