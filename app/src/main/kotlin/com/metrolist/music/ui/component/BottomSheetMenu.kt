/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.component

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.IntOffset
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import com.metrolist.music.ui.theme.staticGlassBackground
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState as rememberMaterialBottomSheetState
import androidx.compose.runtime.Composable
import android.os.Build
import android.view.WindowManager
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val LocalMenuState = compositionLocalOf { MenuState() }

/**
 * Liquid glass gelap OPAK buat sheet/dialog: gradient abu kebiruan ke
 * pekat + tepian terang tipis. Sengaja tidak transparan — belakangnya
 * tidak tembus, tulisan di dalamnya tetap enak dibaca. Cuma dipakai
 * saat tema gelap; tema terang tetap warna permukaan biasa.
 */
@Composable
fun Modifier.darkLiquidGlass(shape: Shape): Modifier {
    val surface = MaterialTheme.colorScheme.surface
    val dark = surface.luminance() < 0.5f
    if (!dark) return this.clip(shape).background(surface)
    return this
        .clip(shape)
        .background(
            Brush.verticalGradient(
                // Agak transparan gelap: belakangnya cuma kelihatan sebagai
                // bayangan warna, tidak sampai mengganggu tulisan. Blur
                // beneran di belakang sheet tidak bisa di Android rendah
                // (sheet itu jendela terpisah; blur jendela cuma Android 12+,
                // Haze cuma bekerja di jendela yang sama).
                colors = listOf(
                    Color(0xFF2A2E36).copy(alpha = 0.62f),
                    Color(0xFF12141C).copy(alpha = 0.72f),
                ),
            ),
        )
        .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
}

@Stable
class MenuState(
    isVisible: Boolean = false,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    var isVisible by mutableStateOf(isVisible)
    var content by mutableStateOf(content)

    fun show(content: @Composable ColumnScope.() -> Unit) {
        isVisible = true
        this.content = content
    }

    fun dismiss() {
        isVisible = false
    }
}

/**
 * Blur beneran di belakang sheet/dialog, khusus Android 12+ (blur antar
 * jendela baru ada di situ). Di bawah itu tidak melakukan apa-apa, kacanya
 * tetap gelap agak transparan seperti biasa.
 */
@Composable
fun WindowBlurBehind(radiusPx: Int = 60) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? DialogWindowProvider)?.window ?: return@SideEffect
        window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        window.attributes = window.attributes.apply {
            blurBehindRadius = radiusPx
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnimatedBottomSheet(
    isVisible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberMaterialBottomSheetState(initialValue = SheetValue.Hidden),
    sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    contentColor: Color = contentColorFor(containerColor),
    tonalElevation: Dp = 0.dp,
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    contentWindowInsets: @Composable () -> WindowInsets = { BottomSheetDefaults.modalWindowInsets },
    properties: ModalBottomSheetProperties = ModalBottomSheetDefaults.properties,
    content: @Composable ColumnScope.() -> Unit,
) {
    var lastContent by remember { mutableStateOf(content) }

    LaunchedEffect(content) {
        if (isVisible) {
            lastContent = content
        }
    }

    LaunchedEffect(isVisible) {
        if (isVisible) {
            sheetState.show()
        } else {
            sheetState.hide()
        }
    }

    if (!sheetState.isVisible && !isVisible) {
        return
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        sheetMaxWidth = sheetMaxWidth,
        shape = shape,
        containerColor = containerColor,
        contentColor = contentColor,
        tonalElevation = tonalElevation,
        scrimColor = scrimColor,
        dragHandle = dragHandle,
        contentWindowInsets = contentWindowInsets,
        properties = properties,
        content = lastContent,
    )
}

/**
 * Menu bawah sebagai overlay di jendela yang sama (bukan ModalBottomSheet
 * jendela terpisah), supaya kacanya bisa nge-blur isi layar di belakangnya
 * pakai Haze di semua Android — fallback yang sama kayak BitChord di bawah
 * Android 12. Isi menu tetap ColumnScope yang sama.
 */
@Composable
fun BottomSheetMenu(
    modifier: Modifier = Modifier,
    state: MenuState,
    hazeState: HazeState? = null,
    background: Color = MaterialTheme.colorScheme.surface,
    staticGlassBitmap: ImageBitmap? = null,
) {
    val focusManager = LocalFocusManager.current
    var lastContent by remember { mutableStateOf(state.content) }
    LaunchedEffect(state.content) {
        if (state.isVisible) lastContent = state.content
    }
    fun dismiss() {
        focusManager.clearFocus()
        state.isVisible = false
    }
    BackHandler(enabled = state.isVisible) { dismiss() }

    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val glassStyle = remember(dark) {
        HazeBlurStyle {
            blurEnabled(Build.VERSION.SDK_INT >= 32)
            blurRadius(24.dp)
            noiseFactor(0f)
            backgroundColor(Color(0xFF12141C).copy(alpha = 0.60f))
            colorEffects(listOf(HazeColorEffect.tint(Color.White.copy(alpha = 0.06f))))
            fallbackColorEffect(HazeColorEffect.tint(Color(0xFF12141C).copy(alpha = 0.80f)))
        }
    }
    var dragY by remember { mutableStateOf(0f) }
    val sheetNestedScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Sheet lagi ketarik: gerakan ke atas balikin dulu.
                if (dragY > 0f && available.y < 0f) {
                    val consumed = available.y.coerceAtLeast(-dragY)
                    dragY += consumed
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // Konten sudah mentok atas dan masih ditarik ke bawah: sheet ikut.
                if (available.y > 0f) {
                    dragY += available.y
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (dragY > 120f) dismiss() else dragY = 0f
                return available
            }
        }
    }
    LaunchedEffect(state.isVisible) { if (state.isVisible) dragY = 0f }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val maxSheetHeight = maxHeight * 0.85f
        AnimatedVisibility(
            visible = state.isVisible,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.30f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { dismiss() },
            )
        }
        AnimatedVisibility(
            visible = state.isVisible,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxSheetHeight)
                    .offset { IntOffset(0, dragY.toInt().coerceAtLeast(0)) }
                    .nestedScroll(sheetNestedScroll)
                    .clip(shape)
                    .then(
                        if (dark && Build.VERSION.SDK_INT < 32) {
                            // SDK < 32: bitmap wallpaper buram statis (bias
                            // bawah, posisi sheet), tint sama kayak style
                            // Haze. Dihitung sekali saat wallpaper berubah,
                            // bukan per frame/drag. Bitmap null jatuh ke
                            // scrim fallback.
                            Modifier.staticGlassBackground(
                                bitmap = staticGlassBitmap,
                                tint = Color(0xFF12141C).copy(alpha = 0.60f),
                                fallbackTint = Color(0xFF12141C).copy(alpha = 0.80f),
                                verticalBias = 1f,
                                highlight = Color.White.copy(alpha = 0.06f),
                            )
                        } else if (dark && hazeState != null) {
                            Modifier.hazeBlur(input = HazeInput.Sources(hazeState), style = glassStyle)
                        } else if (dark) {
                            Modifier.background(Color(0xFF12141C).copy(alpha = 0.80f))
                        } else {
                            Modifier.background(MaterialTheme.colorScheme.surface)
                        },
                    )
                    .border(0.5.dp, Color.White.copy(alpha = 0.10f), shape)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(androidx.compose.ui.Alignment.CenterHorizontally)
                        .padding(vertical = 12.dp)
                        .size(width = 40.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = { if (dragY > 120f) dismiss() else dragY = 0f },
                                onDragCancel = { dragY = 0f },
                            ) { _, amount -> dragY = (dragY + amount).coerceAtLeast(0f) }
                        },
                )
                lastContent(this)
            }
        }
    }
}
