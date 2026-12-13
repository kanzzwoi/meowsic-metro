/**
 * Meowsic (C) 2026 — AboutScreen kustom Kanzz
 */
package com.metrolist.music.ui.screens.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.metrolist.innertube.models.WatchEndpoint
import com.metrolist.music.BuildConfig
import com.metrolist.music.LocalPlayerAwareWindowInsets
import com.metrolist.music.LocalPlayerConnection
import com.metrolist.music.R
import com.metrolist.music.constants.SecretPfpUnlockedKey
import com.metrolist.music.playback.queues.YouTubeQueue
import com.metrolist.music.ui.utils.backToMain
import com.metrolist.music.utils.rememberPreference

private val GlassCard = Color(0xE6161E2C)
private val GlassBorder = Color(0x2EFFFFFF)
private val AccentBlue = Color(0xFF82BEFA)
private val SoftText = Color(0xFFA8C3E4)

@Composable
private fun AboutLinkRow(
    iconRes: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0x14FFFFFF))
            .border(1.dp, Color(0x1AFFFFFF), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color(0xFF558CCF)),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            Text(subtitle, fontSize = 13.sp, color = SoftText)
        }
        Text(">", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = SoftText)
    }
}

@Composable
fun AboutScreen(
    navController: NavController,
) {
    val uriHandler = LocalUriHandler.current
    val playerConnection = LocalPlayerConnection.current
    val snackbarHostState = remember { SnackbarHostState() }
    val windowInsets = LocalPlayerAwareWindowInsets.current

    var secretPfpUnlocked by rememberPreference(SecretPfpUnlockedKey, false)
    var thanksClickCount by remember { mutableIntStateOf(0) }
    var avatarClickCount by remember { mutableIntStateOf(0) }

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(windowInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .verticalScroll(rememberScrollState()),
        ) {
            // Hero: foto pembuat diburamkan jadi latar
            Box(Modifier.fillMaxWidth().height(330.dp)) {
                AsyncImage(
                    model = R.drawable.kanz_avatar,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().blur(28.dp),
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x66090C12), Color(0xF20B0D12)),
                        ),
                    ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 20.dp)
                        .windowInsetsPadding(windowInsets.only(WindowInsetsSides.Top)),
                ) {
                    Image(
                        painter = painterResource(R.drawable.meowsic_logo),
                        contentDescription = stringResource(R.string.metrolist),
                        modifier = Modifier.size(104.dp),
                    )
                    Text(
                        "MEOWSIC",
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.5).sp,
                        color = Color.White,
                    )
                    Text(
                        "Tanpa iklan, tanpa langganan\ndan tanpa virus",
                        fontSize = 17.sp,
                        lineHeight = 23.sp,
                        color = Color(0xFFCDDEFA),
                    )
                    Spacer(Modifier.height(20.dp))
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Strip info
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(GlassCard)
                        .border(1.dp, GlassBorder, RoundedCornerShape(24.dp))
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Versi", fontSize = 13.sp, color = SoftText)
                        Text(BuildConfig.VERSION_NAME, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Build", fontSize = 13.sp, color = SoftText)
                        Text(
                            if (BuildConfig.DEBUG) "Debug" else BuildConfig.ARCHITECTURE.replaceFirstChar { it.uppercase() },
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Lisensi", fontSize = 13.sp, color = SoftText)
                        Text("GPL-3.0", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }

                // Kartu pembuat
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(GlassCard)
                        .border(1.dp, GlassBorder, RoundedCornerShape(28.dp))
                        .padding(20.dp),
                ) {
                    Surface(
                        onClick = {
                            avatarClickCount++
                            if (avatarClickCount >= 3) {
                                avatarClickCount = 0
                                playerConnection?.playQueue(YouTubeQueue(WatchEndpoint(videoId = "Mh2JWGWvy_Y")))
                            }
                        },
                        shape = CircleShape,
                        color = Color.Transparent,
                        modifier = Modifier
                            .size(88.dp)
                            .border(2.dp, AccentBlue, CircleShape),
                    ) {
                        AsyncImage(
                            model = R.drawable.kanz_avatar,
                            contentDescription = "Kanzz",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                        )
                    }
                    Spacer(Modifier.width(18.dp))
                    Column {
                        Text("Kanzz", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color.White)
                        Text("hamba Allah", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = AccentBlue)
                        Text("Pembuat Meowsic", fontSize = 14.sp, color = SoftText)
                    }
                }

                AboutLinkRow(R.drawable.language, "Website", "meowsic.web.id") {
                    uriHandler.openUri("https://meowsic.web.id")
                }
                AboutLinkRow(R.drawable.whatsapp, "Saluran WhatsApp", "update & info") {
                    uriHandler.openUri("https://whatsapp.com/channel/0029VamAXeQ2975Go0mfiL2y")
                }
                AboutLinkRow(R.drawable.instagram, "Instagram", "@kanzgt") {
                    uriHandler.openUri("https://www.instagram.com/kanzgt")
                }
                AboutLinkRow(R.drawable.favorite, "Dukung Meowsic", "saweria") {
                    uriHandler.openUri("https://saweria.co/ukanz")
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    "Terima kasih sudah berkunjung",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (!secretPfpUnlocked) {
                                thanksClickCount++
                                if (thanksClickCount >= 10) {
                                    thanksClickCount = 0
                                    secretPfpUnlocked = true
                                }
                            }
                        }
                        .padding(vertical = 8.dp),
                )
                Text(
                    text = stringResource(R.string.stands_with_palestine),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SoftText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(40.dp))
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(windowInsets.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)),
        )
    }
}
