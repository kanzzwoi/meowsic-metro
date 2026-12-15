/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.component

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.metrolist.music.constants.FloatingNavBarGap
import com.metrolist.music.constants.NavigationBarHeight
import com.metrolist.music.constants.SlimNavBarHeight
import com.metrolist.music.ui.screens.Screens
import com.metrolist.music.ui.theme.staticGlassBackground
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

@Stable
private fun isRouteSelected(currentRoute: String?, screenRoute: String, navigationItems: List<Screens>): Boolean {
    if (currentRoute == null) return false
    if (currentRoute == screenRoute) return true
    if (navigationItems.any { it.route == screenRoute } &&
        currentRoute.startsWith("$screenRoute/")) return true

    // Fix: match the route template, not the resolved route
    if (screenRoute == "search_input" &&
        (currentRoute.startsWith("search/") || currentRoute == "search/{query}")) return true

    return false
}

@Composable
fun AppNavigationRail(
    navigationItems: List<Screens>,
    currentRoute: String?,
    onItemClick: (Screens, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    pureBlack: Boolean = false,
    onSearchLongClick: (() -> Unit)? = null,
    onHomeLongHold: (() -> Unit)? = null,
) {
    val containerColor = if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainer
    val haptics = LocalHapticFeedback.current
    val viewConfiguration = LocalViewConfiguration.current

    NavigationRail(
        modifier = modifier,
        containerColor = containerColor
    ) {
        Spacer(modifier = Modifier.weight(1f))

        navigationItems.forEach { screen ->
            val isSelected = remember(currentRoute, screen.route) {
                isRouteSelected(currentRoute, screen.route, navigationItems)
            }
            val currentIsSelected by rememberUpdatedState(isSelected)
            val iconRes = remember(isSelected, screen) {
                if (isSelected) screen.iconIdActive else screen.iconIdInactive
            }

            val isSearchItem = screen == Screens.Search && onSearchLongClick != null
            val isHomeHoldItem = screen == Screens.Home && onHomeLongHold != null
            val interactionSource = remember { MutableInteractionSource() }

            // Long press detection using InteractionSource
            if (isSearchItem || isHomeHoldItem) {
                LaunchedEffect(interactionSource) {
                    var isLongClick = false
                    interactionSource.interactions.collectLatest { interaction ->
                        when (interaction) {
                            is PressInteraction.Press -> {
                                isLongClick = false
                                delay(if (isHomeHoldItem) 15_000L else viewConfiguration.longPressTimeoutMillis)
                                isLongClick = true
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (isHomeHoldItem) onHomeLongHold.invoke() else onSearchLongClick?.invoke()
                            }
                            is PressInteraction.Release -> {
                                if (!isLongClick) {
                                    onItemClick(screen, currentIsSelected)
                                }
                            }
                            is PressInteraction.Cancel -> {
                                isLongClick = false
                            }
                        }
                    }
                }
            }

            NavigationRailItem(
                selected = isSelected,
                onClick = {
                    if (!isSearchItem && !isHomeHoldItem) {
                        onItemClick(screen, currentIsSelected)
                    }
                    // Long presses are handled via InteractionSource
                },
                interactionSource = interactionSource,
                icon = {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = stringResource(screen.titleId)
                    )
                }
            )
        }

        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
fun AppNavigationBar(
    navigationItems: List<Screens>,
    currentRoute: String?,
    onItemClick: (Screens, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    pureBlack: Boolean = false,
    slimNav: Boolean = false,
    onSearchLongClick: (() -> Unit)? = null,
    onHomeLongHold: (() -> Unit)? = null,
    glass: Boolean = false,
    hazeState: HazeState? = null,
    staticGlassBitmap: ImageBitmap? = null,
) {
    val containerColor = if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainer
    val contentColor = if (pureBlack) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
    val haptics = LocalHapticFeedback.current
    val viewConfiguration = LocalViewConfiguration.current

    // Nav bar memakai NavigationBar bawaan Material3 (bukan komponen kustom),
    // sesuai panduan Android: ukuran, padding, dan indikator aktif mengikuti
    // standar platform. Efek kaca hanya diterapkan pada containerColor dan
    // pembungkus pil, sehingga tata letak tidak melenceng.
    Column(
        modifier = modifier,
        // Center, bukan Bottom: isi nav bar harus di tengah pil supaya ikon
        // dan label tidak terdorong keluar area.
        verticalArrangement = Arrangement.Center,
    ) {
        GlassNavBarContainer(glass = glass, pureBlack = pureBlack, slimNav = slimNav, hazeState = hazeState, staticGlassBitmap = staticGlassBitmap) {
            // Isi pil dibangun manual (Row + item), BUKAN NavigationBar Material3.
            // NavigationBar punya tinggi minimum 80dp dan padding inset sendiri;
            // saat dipaksa muat di pil 58dp, ikonnya terpotong dan hanya label
            // yang tersisa. Dengan Row, ukuran ikon/label sepenuhnya terkendali
            // dan pasti muat di dalam pil.
            val itemContentColor =
                if (glass) Color.White.copy(alpha = 0.75f) else contentColor
            val selectedContentColor =
                if (glass) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
            val selectedIndicatorColor =
                if (glass) {
                    Color.White.copy(alpha = 0.16f)
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                }

            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                navigationItems.forEach { screen ->
                    val isSelected = remember(currentRoute, screen.route) {
                        isRouteSelected(currentRoute, screen.route, navigationItems)
                    }
                    val currentIsSelected by rememberUpdatedState(isSelected)
                    val iconRes = remember(isSelected, screen) {
                        if (isSelected) screen.iconIdActive else screen.iconIdInactive
                    }

                    val isSearchItem = screen == Screens.Search && onSearchLongClick != null
                    val isHomeHoldItem = screen == Screens.Home && onHomeLongHold != null
                    val interactionSource = remember { MutableInteractionSource() }

                    if (isSearchItem || isHomeHoldItem) {
                        LaunchedEffect(interactionSource) {
                            var isLongClick = false
                            interactionSource.interactions.collectLatest { interaction ->
                                when (interaction) {
                                    is PressInteraction.Press -> {
                                        isLongClick = false
                                        delay(if (isHomeHoldItem) 15_000L else viewConfiguration.longPressTimeoutMillis)
                                        isLongClick = true
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        if (isHomeHoldItem) onHomeLongHold.invoke() else onSearchLongClick?.invoke()
                                    }
                                    is PressInteraction.Release -> {
                                        if (!isLongClick) onItemClick(screen, currentIsSelected)
                                    }
                                    is PressInteraction.Cancel -> isLongClick = false
                                }
                            }
                        }
                    }

                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(percent = 50))
                                .then(
                                    if (isSelected) {
                                        Modifier.background(selectedIndicatorColor)
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = {
                                        if (!isSearchItem && !isHomeHoldItem) {
                                            onItemClick(screen, currentIsSelected)
                                        }
                                    },
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                painter = painterResource(id = iconRes),
                                contentDescription = stringResource(screen.titleId),
                                tint = if (isSelected) selectedContentColor else itemContentColor,
                                modifier = Modifier.size(22.dp),
                            )
                            if (!slimNav) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = stringResource(screen.titleId),
                                    color = if (isSelected) selectedContentColor else itemContentColor,
                                    fontSize = 10.sp,
                                    lineHeight = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Wadah nav bar bergaya kaca (liquid glass).
 *
 * Saat [glass] false, tampil seperti sebelumnya: persegi penuh dengan warna
 * permukaan solid, sehingga perilaku lama tetap utuh.
 *
 * Saat [glass] true, kontainer menjadi pil yang mengapung dengan:
 * - latar semi-transparan (frosted tipis, bukan blur konten asli),
 * - border tipis terang di tepi atas sebagai pantulan cahaya,
 * - bayangan lembut agar terlepas dari latar.
 *
 * Sengaja TIDAK memakai blur per-frame agar tidak membebani GPU; kesan kaca
 * dibangun dari transparansi + border + bayangan.
 */
@Composable
private fun GlassNavBarContainer(
    glass: Boolean,
    pureBlack: Boolean,
    slimNav: Boolean,
    hazeState: HazeState? = null,
    staticGlassBitmap: ImageBitmap? = null,
    content: @Composable () -> Unit,
) {
    if (!glass) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .background(if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(modifier = Modifier.fillMaxWidth().height(if (slimNav) SlimNavBarHeight else NavigationBarHeight)) {
                Box(modifier = Modifier.fillMaxWidth().fillMaxHeight()) { content() }
            }
        }
        return
    }

    // Warna kaca: abu-abu gelap transparan dengan border tipis terang,
    // mengikuti referensi desain (nav bar mengambang, bukan hitam pekat).
    val glassTint = Color(0xFF2A2E36).copy(alpha = 0.72f)
    val rimColor = Color.White.copy(alpha = 0.22f)

    // Tinggi pil ditetapkan eksplisit, dan jarak mengapung ditambahkan
    // sebagai padding di LUAR tinggi itu.
    //
    // URUTAN MODIFIER PENTING: .height() harus SEBELUM .padding(bottom).
    // Kalau padding ditaruh lebih dulu, ia memakan tinggi tersebut
    // (58dp - 14dp = 44dp) sehingga NavigationBarItem kehabisan ruang dan
    // ikonnya hilang.
    val pillHeight = if (slimNav) SlimNavBarHeight else NavigationBarHeight
    val density = LocalDensity.current
    val systemBottom = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }

    // Style blur nav bar: blur beneran (Haze) hanya di SDK 32+. Di SDK
    // <=30 blurEnabled(true) memaksa RenderScript eksperimental yang
    // dihitung ulang tiap frame scroll (biaya terbesar di HP Android 10,
    // rasa 30fps di semua layar); di SDK 31 Haze me-recapture sumber
    // pada setiap perubahan snapshot state. Di bawah 32 dipakai bitmap
    // wallpaper buram statis (StaticGlass.kt) dengan tint yang sama.
    // Radius/tint/alpha tidak diubah.
    val navHazeStyle = remember {
        HazeBlurStyle {
            blurEnabled(Build.VERSION.SDK_INT >= 32)
            blurRadius(18.dp)
            noiseFactor(0f)
            backgroundColor(Color(0xFF2A2E36).copy(alpha = 0.45f))
            colorEffects(
                listOf(
                    HazeColorEffect.tint(Color.White.copy(alpha = 0.08f)),
                ),
            )
            fallbackColorEffect(HazeColorEffect.tint(Color(0xFF2A2E36).copy(alpha = 0.72f)))
        }
    }

    // STRUKTUR: jarak mengapung dan tinggi pil dipisah total.
    // Padding bawah (gap + area tombol sistem) dipasang di Box luar, bukan di
    // dalam pil. Sebelumnya padding ditaruh di dalam Column yang ikut di-clip
    // sehingga bentuk pilnya setinggi pil+gap (78dp) dengan 20dp kosong di
    // bawah — hasilnya pil tampak gendut dan isinya terdorong ke atas.
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(horizontal = 20.dp)
                .padding(bottom = FloatingNavBarGap + systemBottom),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(pillHeight)
                    .shadow(elevation = 10.dp, shape = RoundedCornerShape(percent = 50), clip = false)
                    .clip(RoundedCornerShape(percent = 50))
                    .then(
                        if (Build.VERSION.SDK_INT >= 32) {
                            // Tint dasar selalu digambar di bawah blur: kalau
                            // sumber blur lagi kosong (mis. habis dari rute
                            // login), pil tidak jadi transparan total.
                            Modifier
                                .background(glassTint)
                                .then(
                                    if (hazeState != null) {
                                        // Blur beneran dari konten di belakang pil
                                        // (wallpaper + isi layar, ditandai
                                        // hazeSource di MainActivity).
                                        Modifier.hazeBlur(
                                            input = HazeInput.Sources(hazeState),
                                            style = navHazeStyle,
                                        )
                                    } else {
                                        Modifier.background(glassTint)
                                    },
                                )
                        } else {
                            // SDK < 32: bitmap wallpaper buram statis (bias
                            // bawah, posisi pil), tint sama kayak style Haze.
                            // Bitmap null (wallpaper hitam/belum jadi) jatuh
                            // ke scrim fallback.
                            Modifier.staticGlassBackground(
                                bitmap = staticGlassBitmap,
                                tint = Color(0xFF2A2E36).copy(alpha = 0.72f),
                                fallbackTint = glassTint,
                                verticalBias = 1f,
                            )
                        },
                    )
                    .border(
                        width = 1.dp,
                        color = rimColor,
                        shape = RoundedCornerShape(percent = 50),
                    ),
            verticalArrangement = Arrangement.Center,
        ) {
            content()
        }
    }
}
