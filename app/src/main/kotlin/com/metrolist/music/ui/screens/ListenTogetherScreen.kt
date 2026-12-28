/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.metrolist.music.LocalListenTogetherManager
import com.metrolist.music.LocalPlayerAwareWindowInsets
import com.metrolist.music.R
import com.metrolist.music.utils.shareRoomInvite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.metrolist.music.constants.AppBarHeight
import com.metrolist.music.constants.LevelTotalExpKey
import com.metrolist.music.constants.ListenTogetherAvatarBorderKey
import com.metrolist.music.constants.ListenTogetherAvatarPfpKey
import com.metrolist.music.constants.ListenTogetherInTopBarKey
import com.metrolist.music.constants.ListenTogetherUsernameKey
import com.metrolist.music.constants.SecretPfpUnlockedKey
import com.metrolist.music.level.SECRET_PFPS
import com.metrolist.music.level.TOGETHER_BORDER_LEVELS
import com.metrolist.music.level.borderDrawableRes
import com.metrolist.music.level.displayLevel
import com.metrolist.music.level.isValidLevel
import com.metrolist.music.level.levelForTotalExp
import com.metrolist.music.level.pfpDrawableRes
import com.metrolist.music.level.tierForLevel
import com.metrolist.music.listentogether.AcceptedSuggestion
import com.metrolist.music.listentogether.ConnectionState
import com.metrolist.music.listentogether.JoinRequestPayload
import com.metrolist.music.listentogether.ListenTogetherEvent
import com.metrolist.music.listentogether.RoomRole
import com.metrolist.music.listentogether.SuggestionReceivedPayload
import com.metrolist.music.listentogether.RoomChatClient
import com.metrolist.music.listentogether.UserInfo
import com.metrolist.music.ui.component.DefaultDialog
import com.metrolist.music.ui.component.IconButton
import com.metrolist.music.ui.utils.backToMain
import com.metrolist.music.utils.rememberPreference
import kotlinx.coroutines.launch
import androidx.compose.material3.IconButton as MaterialIconButton
import coil3.compose.AsyncImage
import androidx.compose.material3.AlertDialog
import com.metrolist.innertube.YouTube
import com.metrolist.innertube.models.SongItem
import com.metrolist.music.models.toMediaMetadata
import com.metrolist.music.listentogether.TrackInfo
import kotlinx.coroutines.delay
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextField
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.em
import androidx.compose.material3.FilledIconButton
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ColumnScope

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ListenTogetherScreen(
    navController: NavController,
    showTopBar: Boolean = false,
) {
    val context = LocalContext.current
    val listenTogetherManager = LocalListenTogetherManager.current
    val windowInsets = LocalPlayerAwareWindowInsets.current
    val joiningRoomTemplate = stringResource(R.string.joining_room)

    if (listenTogetherManager == null) {
        NotConfiguredContent()
        return
    }

    val connectionState by listenTogetherManager.connectionState.collectAsStateWithLifecycle()
    val roomState by listenTogetherManager.roomState.collectAsStateWithLifecycle()
    val userId by listenTogetherManager.userId.collectAsStateWithLifecycle()
    val pendingJoinRequests by listenTogetherManager.pendingJoinRequests.collectAsStateWithLifecycle()
    val pendingSuggestions by listenTogetherManager.pendingSuggestions.collectAsStateWithLifecycle()
    val acceptedSuggestions by listenTogetherManager.acceptedSuggestions.collectAsStateWithLifecycle()

    // Default HARUS sama dengan MainActivity (false). Kalau beda, saat
    // preference belum pernah disimpan layar ini menggambar TopAppBar sendiri
    // padahal top bar global juga tampil → judul "Bersama" dobel/tumpang tindih.
    val (listenTogetherInTopBar) = rememberPreference(ListenTogetherInTopBarKey, defaultValue = false)
    val shouldShowTopBar = showTopBar || listenTogetherInTopBar

    var savedUsername by rememberPreference(ListenTogetherUsernameKey, "")
    var myAvatarEmoji by rememberPreference(com.metrolist.music.constants.ListenTogetherAvatarEmojiKey, "🎧")
    var myAvatarColor by rememberPreference(com.metrolist.music.constants.ListenTogetherAvatarColorKey, "#7C4DFF")
    var myAvatarBorder by rememberPreference(ListenTogetherAvatarBorderKey, 0)
    var myAvatarPfp by rememberPreference(ListenTogetherAvatarPfpKey, "")
    val secretPfpUnlocked by rememberPreference(SecretPfpUnlockedKey, false)
    val totalExp by rememberPreference(LevelTotalExpKey, 0L)
    val myLevel = levelForTotalExp(totalExp)
    var roomCodeInput by rememberSaveable { mutableStateOf("") }
    var usernameInput by rememberSaveable { mutableStateOf(savedUsername) }

    var isCreatingRoom by rememberSaveable { mutableStateOf(false) }
    var isJoiningRoom by rememberSaveable { mutableStateOf(false) }
    var joinErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    var selectedUserForMenu by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedUsername by rememberSaveable { mutableStateOf<String?>(null) }
    var showProfileEditor by rememberSaveable { mutableStateOf(false) }
    var chatExpanded by rememberSaveable { mutableStateOf(false) }
    var listRequestExpanded by rememberSaveable { mutableStateOf(false) }
    var showSuggestDialog by rememberSaveable { mutableStateOf(false) }
    var chatInput by rememberSaveable { mutableStateOf("") }
    val chatMessages by listenTogetherManager.chatMessages.collectAsStateWithLifecycle()
    val chatError by listenTogetherManager.chatError.collectAsStateWithLifecycle()
    val memberProfiles by listenTogetherManager.memberProfiles.collectAsStateWithLifecycle()
    val chatListState = rememberLazyListState()
    val chatScope = rememberCoroutineScope()

    LaunchedEffect(chatMessages.size) {
        if (chatExpanded && chatMessages.isNotEmpty()) {
            chatScope.launch { chatListState.animateScrollToItem(chatMessages.size - 1) }
        }
    }

    val waitingForApprovalText = stringResource(R.string.waiting_for_approval)
    val invalidRoomCodeText = stringResource(R.string.invalid_room_code)
    val joinRequestDeniedText = stringResource(R.string.join_request_denied)

    LaunchedEffect(savedUsername) {
        if (usernameInput.isBlank() && savedUsername.isNotBlank()) {
            usernameInput = savedUsername
        }
    }

    LaunchedEffect(listenTogetherManager) {
        listenTogetherManager.events.collect { event ->
            when (event) {
                is ListenTogetherEvent.JoinRejected -> {
                    val reason = event.reason
                    joinErrorMessage =
                        when {
                            reason.isNullOrBlank() -> joinRequestDeniedText
                            reason.contains("invalid", ignoreCase = true) -> invalidRoomCodeText
                            else -> "$joinRequestDeniedText: $reason"
                        }
                    isJoiningRoom = false
                    isCreatingRoom = false
                }

                is ListenTogetherEvent.JoinApproved -> {
                    isJoiningRoom = false
                    joinErrorMessage = null
                }

                is ListenTogetherEvent.RoomCreated -> {
                    isCreatingRoom = false
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    val clip = android.content.ClipData.newPlainText("ListenTogetherRoom", event.roomCode)
                    clipboard.setPrimaryClip(clip)
                }

                else -> {}
            }
        }
    }

    val isInRoom = listenTogetherManager.isInRoom
    val isHost = roomState?.hostId == userId

    if (showProfileEditor) {
        ProfileEditorDialog(
            currentEmoji = myAvatarEmoji,
            currentColor = myAvatarColor,
            currentBorder = myAvatarBorder,
            currentPfp = myAvatarPfp,
            secretPfpUnlocked = secretPfpUnlocked,
            userLevel = myLevel,
            username = savedUsername.ifBlank { usernameInput.ifBlank { "Teman" } },
            onDismiss = { showProfileEditor = false },
            onSave = { emoji, color, border, pfp ->
                myAvatarEmoji = emoji
                myAvatarColor = color
                myAvatarBorder = border
                myAvatarPfp = pfp
                showProfileEditor = false
                listenTogetherManager.publishMyProfile(
                    username = savedUsername.ifBlank { usernameInput.ifBlank { "Teman" } },
                    emoji = emoji,
                    color = color,
                    border = if (border > 0) border.toString() else "",
                    pfp = pfp,
                    level = myLevel.toString(),
                )
            },
        )
    }

    if (showSuggestDialog) {
        SuggestSongDialog(
            onDismiss = { showSuggestDialog = false },
            onPick = { song ->
                val meta = song.toMediaMetadata()
                listenTogetherManager.suggestTrack(
                    TrackInfo(
                        id = meta.id,
                        title = meta.title,
                        artist = meta.artists.joinToString { it.name },
                        album = meta.album?.title,
                        duration = meta.duration.toLong(),
                        thumbnail = meta.thumbnailUrl,
                        // Nama pengusul ikut terkirim supaya semua member bisa
                        // lihat siapa yang request di "List Request".
                        suggestedBy = savedUsername.ifBlank { usernameInput.ifBlank { "Teman" } },
                    ),
                )
                showSuggestDialog = false
                Toast.makeText(context, R.string.listen_together_suggestion_sent, Toast.LENGTH_SHORT).show()
            },
        )
    }

    // User action menu dialog
    if (selectedUserForMenu != null && selectedUsername != null) {
        UserActionDialog(
            username = selectedUsername ?: "",
            onKick = {
                selectedUserForMenu?.let {
                    listenTogetherManager.kickUser(it, "Removed by host")
                }
                selectedUserForMenu = null
                selectedUsername = null
            },
            onPermanentKick = {
                selectedUserForMenu?.let { userId ->
                    selectedUsername?.let { username ->
                        listenTogetherManager.blockUser(username)
                        listenTogetherManager.kickUser(userId, R.string.user_blocked_by_host.toString())
                    }
                }
                selectedUserForMenu = null
                selectedUsername = null
            },
            onTransferOwnership = {
                selectedUserForMenu?.let {
                    listenTogetherManager.transferHost(it)
                }
                selectedUserForMenu = null
                selectedUsername = null
            },
            onDismiss = {
                selectedUserForMenu = null
                selectedUsername = null
            },
        )
    }

    val lazyListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val bringIntoViewRequester = remember { BringIntoViewRequester() }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val scrollToTop = backStackEntry?.savedStateHandle?.getStateFlow("scrollToTop", false)?.collectAsStateWithLifecycle()

    LaunchedEffect(scrollToTop?.value) {
        if (scrollToTop?.value == true) {
            lazyListState.animateScrollToItem(0)
            backStackEntry?.savedStateHandle?.set("scrollToTop", false)
        }
    }

    LazyColumn(
        state = lazyListState,
        modifier =
            Modifier
                .fillMaxSize()
                // Latar solid: layar ini penuh teks, wallpaper global yang
                // tembus bikin teks bertabrakan dengan judul bar dan susah
                // dibaca — jadi pakai surface, bukan transparan.
                .background(MaterialTheme.colorScheme.surface)
                // Daftar berhenti di bawah top bar: bar-nya semi transparan,
                // jadi isi yang bergulir di belakangnya menimpa judul.
                .padding(top = windowInsets.asPaddingValues().calculateTopPadding())
                .imePadding(),
        contentPadding =
            PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = if (isInRoom) 8.dp else 16.dp,
                bottom = windowInsets.asPaddingValues().calculateBottomPadding() + 16.dp + AppBarHeight,
            ),
        verticalArrangement = Arrangement.spacedBy(if (isInRoom) 12.dp else 24.dp),
    ) {
        // Saat koneksi sehat, statusnya cukup di kartu sesi paling bawah.
        if (isInRoom && connectionState != ConnectionState.CONNECTED) {
            item {
                ConnectionBanner(
                    connectionState = connectionState,
                    onConnect = { listenTogetherManager.connect() },
                    onDisconnect = { listenTogetherManager.disconnect() },
                    onReconnect = { listenTogetherManager.forceReconnect() },
                )
            }
        } else if (!isInRoom) {
            item {
                HeaderSection(
                    emoji = myAvatarEmoji,
                    colorHex = myAvatarColor,
                    border = if (myAvatarBorder > 0) myAvatarBorder.toString() else "",
                    pfp = myAvatarPfp,
                    onEditProfile = { showProfileEditor = true },
                )
            }
        }

        if (isInRoom) {
            // Room status card
            roomState?.let { room ->
                item {
                    RoomStatusCard(
                        roomCode = room.roomCode,
                        isHost = isHost,
                        context = context,
                    )
                }

                // Connected users
                val connectedUsers = room.usersList.filter { it.isConnected }
                val currentUserIdValue = userId ?: ""
                // Yang menunggu keputusan host ditaruh paling atas supaya tidak terlewat.
                // Pending join requests (host only)
                if (isHost && pendingJoinRequests.isNotEmpty()) {
                    item {
                        PendingJoinRequestsSection(
                            requests = pendingJoinRequests,
                            onApprove = { listenTogetherManager.approveJoin(it) },
                            onReject = { listenTogetherManager.rejectJoin(it, "Rejected by host") },
                        )
                    }
                }

                // Pending suggestions (host only)
                if (isHost && pendingSuggestions.isNotEmpty()) {
                    item {
                        PendingSuggestionsSection(
                            suggestions = pendingSuggestions,
                            onApprove = { listenTogetherManager.approveSuggestion(it) },
                            onReject = { listenTogetherManager.rejectSuggestion(it, "Rejected by host") },
                        )
                    }
                }

                item {
                    ConnectedUsersSection(
                        users = connectedUsers,
                        isHost = isHost,
                        currentUserId = currentUserIdValue,
                        profiles = memberProfiles,
                        ownEmoji = myAvatarEmoji,
                        ownColor = myAvatarColor,
                        ownBorder = if (myAvatarBorder > 0) myAvatarBorder.toString() else "",
                        ownPfp = myAvatarPfp,
                        ownLevel = myLevel.toString(),
                        onEditProfile = { showProfileEditor = true },
                        onUserClick = { clickedUserId, username ->
                            if (isHost && clickedUserId != currentUserIdValue) {
                                selectedUserForMenu = clickedUserId
                                selectedUsername = username
                            }
                        },
                    )
                }

                // List Request: usulan yang sudah disetujui host. Kelihatan
                // host dan semua member, jadi pengusul tahu lagunya masuk.
                if (acceptedSuggestions.isNotEmpty()) {
                    item {
                        AcceptedSuggestionsSection(
                            suggestions = acceptedSuggestions,
                            expanded = listRequestExpanded,
                            onToggle = { listRequestExpanded = !listRequestExpanded },
                        )
                    }
                }

                // Member nggak bisa memutar lagu, jadi kasih jalan sendiri buat usul.
                if (!isHost) {
                    item {
                        SuggestSongCard(onClick = { showSuggestDialog = true })
                    }
                }

                item {
                    ChatPanel(
                        messages = chatMessages,
                        expanded = chatExpanded,
                        onToggle = { chatExpanded = !chatExpanded },
                        input = chatInput,
                        onInputChange = { chatInput = it },
                        onSend = {
                            val message = chatInput.trim().take(RoomChatClient.MAX_CHAT_LENGTH)
                            if (message.isNotBlank()) {
                                listenTogetherManager.sendChatMessage(message)
                                chatInput = ""
                            }
                        },
                        error = chatError,
                        listState = chatListState,
                        currentUserId = currentUserIdValue,
                        profiles = memberProfiles,
                    )
                }
            }

            item {
                SessionCard(
                    connectionState = connectionState,
                    canLeave = roomState != null,
                    onConnect = { listenTogetherManager.connect() },
                    onDisconnect = { listenTogetherManager.disconnect() },
                    onReconnect = { listenTogetherManager.forceReconnect() },
                    onOpenSettings = { navController.navigate("settings/integrations/listen_together") },
                    onLeave = { listenTogetherManager.leaveRoom() },
                )
            }
        } else {
            // Join/Create room section
            item {
                JoinCreateRoomSection(
                    usernameInput = usernameInput,
                    onUsernameChange = { usernameInput = it },
                    roomCodeInput = roomCodeInput,
                    onRoomCodeChange = { roomCodeInput = it },
                    savedUsername = savedUsername,
                    isCreatingRoom =
                        isCreatingRoom &&
                            (
                                connectionState == ConnectionState.CONNECTING ||
                                    connectionState == ConnectionState.RECONNECTING
                            ),
                    isJoiningRoom = isJoiningRoom && connectionState != ConnectionState.ERROR,
                    joinErrorMessage = joinErrorMessage,
                    waitingForApprovalText = waitingForApprovalText,
                    bringIntoViewRequester = bringIntoViewRequester,
                    onCreateRoom = {
                        val username = usernameInput.takeIf { it.isNotBlank() } ?: savedUsername
                        val finalUsername = username.trim().take(RoomChatClient.MAX_USERNAME_LENGTH)
                        if (finalUsername.isNotBlank()) {
                            savedUsername = finalUsername
                            Toast.makeText(context, R.string.creating_room, Toast.LENGTH_SHORT).show()
                            isCreatingRoom = true
                            isJoiningRoom = false
                            joinErrorMessage = null
                            listenTogetherManager.connect()
                            listenTogetherManager.createRoom(finalUsername)
                        } else {
                            Toast.makeText(context, R.string.error_username_empty, Toast.LENGTH_SHORT).show()
                        }
                    },
                    onJoinRoom = {
                        val username = usernameInput.takeIf { it.isNotBlank() } ?: savedUsername
                        val finalUsername = username.trim().take(RoomChatClient.MAX_USERNAME_LENGTH)
                        if (finalUsername.isNotBlank()) {
                            savedUsername = finalUsername
                            Toast
                                .makeText(
                                    context,
                                    String.format(joiningRoomTemplate, roomCodeInput),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            isJoiningRoom = true
                            isCreatingRoom = false
                            joinErrorMessage = null
                            listenTogetherManager.connect()
                            listenTogetherManager.joinRoom(roomCodeInput, finalUsername)
                        } else {
                            Toast.makeText(context, R.string.error_username_empty, Toast.LENGTH_SHORT).show()
                        }
                    },
                    onFieldFocused = {
                        coroutineScope.launch {
                            bringIntoViewRequester.bringIntoView()
                        }
                    },
                )
            }
        }

        if (!isInRoom) {
            item {
                ConnectionStatusRow(
                    connectionState = connectionState,
                    onRetry = { listenTogetherManager.connect() },
                    onDisconnect = { listenTogetherManager.disconnect() },
                    onOpenSettings = { navController.navigate("settings/integrations/listen_together") },
                )
            }
        }

        if (connectionState == ConnectionState.CONNECTED && !isInRoom) {
            item {
                Text(
                    text = stringResource(R.string.listen_together_background_disconnect_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (shouldShowTopBar) {
        TopAppBar(
            title = { Text(stringResource(R.string.together)) },
            navigationIcon = {
                IconButton(
                    onClick = navController::navigateUp,
                    onLongClick = navController::backToMain,
                ) {
                    Icon(
                        painterResource(R.drawable.arrow_back),
                        contentDescription = null,
                    )
                }
            },
        )
    }
}

@Composable
private fun NotConfiguredContent() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.group),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.listen_together),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.listen_together_not_configured),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Avatar sendiri diapit dua teman; ketuk untuk mengubah avatar sebelum masuk room. */
@Composable
private fun HeaderSection(
    emoji: String,
    colorHex: String,
    border: String,
    pfp: String,
    onEditProfile: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((-16).dp),
        ) {
            FriendAvatar(
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            OwnAvatar(
                emoji = emoji,
                colorHex = colorHex,
                border = border,
                pfp = pfp,
                onClick = onEditProfile,
                modifier = Modifier.zIndex(1f),
            )
            FriendAvatar(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.listen_together),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Putar lagu yang sama barengan teman, dari mana saja.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp),
        )
    }
}

@Composable
private fun FriendAvatar(
    containerColor: Color,
    contentColor: Color,
) {
    Box(
        modifier =
            Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.person),
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(30.dp),
        )
    }
}

@Composable
private fun OwnAvatar(
    emoji: String,
    colorHex: String,
    border: String,
    pfp: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fallbackColor = MaterialTheme.colorScheme.primary
    val avatarColor =
        remember(colorHex, fallbackColor) {
            runCatching { Color(android.graphics.Color.parseColor(colorHex)) }.getOrDefault(fallbackColor)
        }

    Box(
        modifier = modifier.size(116.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Cincin sewarna latar memisahkan avatar ini dari dua avatar di belakangnya.
        Box(
            modifier =
                Modifier
                    .size(100.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface),
        )
        Box(
            modifier =
                Modifier
                    .size(90.dp)
                    .clip(CircleShape)
                    .background(avatarColor)
                    .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            val pfpRes = pfpDrawableRes(pfp)
            if (pfpRes != null) {
                Image(
                    painter = painterResource(pfpRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = emoji,
                    style = MaterialTheme.typography.displaySmall,
                )
            }
        }
        borderDrawableRes(border)?.let { borderRes ->
            Image(
                painter = painterResource(borderRes),
                contentDescription = null,
                modifier = Modifier.size(116.dp),
            )
        }
        Surface(
            modifier =
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 10.dp, bottom = 10.dp)
                    .size(30.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.edit),
                    contentDescription = "Ubah avatar",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/**
 * Status koneksi satu baris untuk layar awal. Tidak ada tombol "Hubungkan":
 * membuat atau masuk room sudah menyambung sendiri.
 */
@Composable
private fun ConnectionStatusRow(
    connectionState: ConnectionState,
    onRetry: () -> Unit,
    onDisconnect: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val isError = connectionState == ConnectionState.ERROR
    val isBusy =
        connectionState == ConnectionState.CONNECTING ||
            connectionState == ConnectionState.RECONNECTING

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                )
            } else {
                Box(
                    modifier =
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                when (connectionState) {
                                    ConnectionState.CONNECTED -> MaterialTheme.colorScheme.primary
                                    ConnectionState.ERROR -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            ),
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text =
                when (connectionState) {
                    ConnectionState.CONNECTED -> "Tersambung ke server"
                    ConnectionState.CONNECTING, ConnectionState.RECONNECTING -> "Menyambungkan..."
                    ConnectionState.ERROR -> "Gagal menyambung ke server"
                    ConnectionState.DISCONNECTED -> "Tersambung otomatis saat masuk room"
                },
            style = MaterialTheme.typography.bodyMedium,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (isError) {
            TextButton(onClick = onRetry) {
                Text("Coba lagi")
            }
        } else if (connectionState != ConnectionState.DISCONNECTED) {
            TextButton(onClick = onDisconnect) {
                Text("Putuskan")
            }
        }
        MaterialIconButton(onClick = onOpenSettings) {
            Icon(
                painter = painterResource(R.drawable.settings),
                contentDescription = stringResource(R.string.settings),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun ConnectionStatusContent(
    connectionState: ConnectionState,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onReconnect: () -> Unit,
) {
    val isBusy =
        connectionState == ConnectionState.CONNECTING ||
            connectionState == ConnectionState.RECONNECTING
    val isOffline =
        connectionState == ConnectionState.DISCONNECTED ||
            connectionState == ConnectionState.ERROR

    val label =
        when (connectionState) {
            ConnectionState.CONNECTED -> stringResource(R.string.listen_together_connected)
            ConnectionState.CONNECTING -> stringResource(R.string.listen_together_connecting)
            ConnectionState.RECONNECTING -> stringResource(R.string.listen_together_reconnecting)
            ConnectionState.ERROR -> stringResource(R.string.listen_together_error)
            ConnectionState.DISCONNECTED -> stringResource(R.string.listen_together_disconnected)
        }
    val subtitle =
        when (connectionState) {
            ConnectionState.CONNECTED -> "Tersambung ke server"
            ConnectionState.CONNECTING, ConnectionState.RECONNECTING -> "Menyambungkan..."
            ConnectionState.ERROR -> "Gagal menyambung, coba lagi"
            ConnectionState.DISCONNECTED -> "Belum tersambung ke server"
        }
    val accent =
        when (connectionState) {
            ConnectionState.CONNECTED -> MaterialTheme.colorScheme.primary
            ConnectionState.CONNECTING, ConnectionState.RECONNECTING -> MaterialTheme.colorScheme.tertiary
            ConnectionState.ERROR -> MaterialTheme.colorScheme.error
            ConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
        }

    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = accent,
                )
            } else {
                Box(
                    modifier =
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accent),
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        if (isOffline) {
            Button(
                onClick = onConnect,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text("Hubungkan", fontWeight = FontWeight.SemiBold)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onDisconnect,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text("Putuskan", fontWeight = FontWeight.SemiBold)
                }
                TextButton(
                    onClick = onReconnect,
                    enabled = !isBusy,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text("Ulangi", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
/** Wadah dasar semua kartu di dalam room, supaya sudut dan warnanya seragam. */
@Composable
private fun RoomCard(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = color,
    ) {
        Column(content = content)
    }
}

@Composable
private fun CountPill(count: Int) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun SectionTitle(
    title: String,
    count: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        CountPill(count)
    }
}

/** Kepala kartu yang bisa dilipat (List Request dan Obrolan). */
@Composable
private fun ExpandableHeader(
    iconRes: Int,
    title: String,
    subtitle: String,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(iconRes)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!expanded && subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (count > 0) {
            Spacer(Modifier.width(8.dp))
            CountPill(count)
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            painter = painterResource(if (expanded) R.drawable.expand_less else R.drawable.expand_more),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun IconTile(
    iconRes: Int,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
) {
    Box(
        modifier =
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** Baris lagu dengan sampul, dipakai usulan yang menunggu maupun yang sudah diterima. */
@Composable
private fun TrackRow(
    title: String,
    subtitle: String,
    thumbnail: String?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.queue_music),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            if (!thumbnail.isNullOrBlank()) {
                AsyncImage(
                    model = thumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ConnectionBanner(
    connectionState: ConnectionState,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onReconnect: () -> Unit,
) {
    RoomCard(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        ConnectionStatusContent(
            connectionState = connectionState,
            onConnect = onConnect,
            onDisconnect = onDisconnect,
            onReconnect = onReconnect,
        )
    }
}

@Composable
private fun RoomStatusCard(
    roomCode: String,
    isHost: Boolean,
    context: Context,
) {
    val contentColor = MaterialTheme.colorScheme.onPrimaryContainer

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = contentColor,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.room_code),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = CircleShape,
                    color = contentColor.copy(alpha = 0.12f),
                    contentColor = contentColor,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            painter = painterResource(if (isHost) R.drawable.crown else R.drawable.person),
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text =
                                if (isHost) {
                                    stringResource(R.string.listen_together_you_are_host)
                                } else {
                                    stringResource(R.string.listen_together_you_are_guest)
                                },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = roomCode,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.12.em,
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = 42.sp),
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.fillMaxWidth(),
            )

            if (isHost) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Button(
                        onClick = { shareRoomInvite(context, roomCode) },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.share),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.share), fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }

                    Button(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            val clip = android.content.ClipData.newPlainText("Room Code", roomCode)
                            clipboard.setPrimaryClip(clip)
                            Toast.makeText(context, R.string.copied_to_clipboard, Toast.LENGTH_SHORT).show()
                        },
                        shape = CircleShape,
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = contentColor.copy(alpha = 0.12f),
                                contentColor = contentColor,
                            ),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.content_copy),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.copy_code), fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectedUsersSection(
    users: List<UserInfo>,
    isHost: Boolean,
    currentUserId: String,
    profiles: Map<String, RoomChatClient.UserProfile>,
    ownEmoji: String,
    ownColor: String,
    ownBorder: String,
    ownPfp: String,
    ownLevel: String,
    onEditProfile: () -> Unit,
    onUserClick: (String, String) -> Unit,
) {
    RoomCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp),
        ) {
            SectionTitle(
                title = stringResource(R.string.connected_users),
                count = users.size,
                modifier = Modifier.weight(1f),
            )
            MaterialIconButton(onClick = onEditProfile) {
                Icon(
                    painter = painterResource(R.drawable.edit),
                    contentDescription = "Ubah profil",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp),
        ) {
            Row(
                modifier =
                    Modifier
                        .weight(1f, fill = false)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                users.forEach { user ->
                    val profile = profiles[user.userId]
                    UserAvatar(
                        user = user,
                        isCurrentUser = user.userId == currentUserId,
                        isClickable = isHost && user.userId != currentUserId,
                        emoji = profile?.emoji ?: if (user.userId == currentUserId) ownEmoji else "",
                        colorHex = profile?.color ?: if (user.userId == currentUserId) ownColor else "",
                        border = profile?.border ?: if (user.userId == currentUserId) ownBorder else "",
                        pfp = profile?.pfp ?: if (user.userId == currentUserId) ownPfp else "",
                        level = profile?.level ?: if (user.userId == currentUserId) ownLevel else "",
                        onClick = { onUserClick(user.userId, user.username) },
                    )
                }
            }

            if (isHost && users.size == 1) {
                Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                    Text(
                        text = "Belum ada teman",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Bagikan kodenya supaya mereka bisa ikut dengar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun UserAvatar(
    user: UserInfo,
    isCurrentUser: Boolean,
    isClickable: Boolean,
    emoji: String,
    colorHex: String,
    border: String,
    pfp: String,
    level: String,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
            Modifier
                .width(96.dp)
                .clip(RoundedCornerShape(20.dp))
                .clickable(enabled = isClickable, onClick = onClick)
                .padding(vertical = 4.dp),
    ) {
        // Ukuran tetap: avatar dengan dan tanpa border tetap sejajar.
        Box(
            modifier = Modifier.size(88.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.size(68.dp),
                shape = CircleShape,
                color =
                    if (colorHex.isNotBlank()) {
                        runCatching { Color(android.graphics.Color.parseColor(colorHex)) }.getOrDefault(MaterialTheme.colorScheme.primary)
                    } else {
                        when {
                            user.isHost -> MaterialTheme.colorScheme.primary
                            isCurrentUser -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                    },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (emoji.isNotBlank()) {
                        Text(
                            text = emoji,
                            style = MaterialTheme.typography.headlineMedium,
                        )
                    } else {
                        Text(
                            text = user.username.take(1).uppercase(),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color =
                                when {
                                    user.isHost -> MaterialTheme.colorScheme.onPrimary
                                    isCurrentUser -> MaterialTheme.colorScheme.onSecondary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                        )
                    }
                }
            }

            // Foto profil rahasia menimpa warna + emoji (border tetap di atas).
            pfpDrawableRes(pfp)?.let { pfpRes ->
                Image(
                    painter = painterResource(pfpRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .size(68.dp)
                            .clip(CircleShape),
                )
            }

            // Border level (WebP 1:1) digambar di atas avatar, sedikit lebih besar
            // supaya ring-nya melingkari avatar dan bintang di ujungnya tetap kelihatan.
            // Level tidak valid (cheater): border disembunyikan.
            if (level.isBlank() || isValidLevel(level)) {
                borderDrawableRes(border)?.let { borderRes ->
                    Image(
                        painter = painterResource(borderRes),
                        contentDescription = null,
                        modifier = Modifier.size(88.dp),
                    )
                }
            }

            if (user.isHost || isCurrentUser) {
                Surface(
                    modifier =
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .size(24.dp),
                    shape = CircleShape,
                    color = if (user.isHost) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Icon(
                            painter =
                                painterResource(
                                    if (user.isHost) R.drawable.crown else R.drawable.person,
                                ),
                            contentDescription = null,
                            tint = if (user.isHost) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = user.username,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (isCurrentUser) FontWeight.Bold else FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        )

        // Badge tier + angka level; sembunyi kalau level belum diketahui, dan
        // level tidak valid tampil sebagai label khusus.
        displayLevel(level)?.let { text ->
            val validLevel = level.takeIf { isValidLevel(it) }?.toIntOrNull()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            ) {
                validLevel?.let { lvl ->
                    Image(
                        painter = painterResource(tierForLevel(lvl).badgeRes),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = if (validLevel != null) "Lv $text" else text,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color =
                        validLevel?.let { tierForLevel(it).accent }
                            ?: MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }

        if (user.isHost || isCurrentUser) {
            Text(
                text = stringResource(if (user.isHost) R.string.host_label else R.string.you_label),
                style = MaterialTheme.typography.labelMedium,
                color = if (user.isHost) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
            )
        }
    }
}

@Composable
private fun PendingJoinRequestsSection(
    requests: List<JoinRequestPayload>,
    onApprove: (String) -> Unit,
    onReject: (String) -> Unit,
) {
    RoomCard(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        SectionTitle(
            title = stringResource(R.string.listen_together_join_requests),
            count = requests.size,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
        )

        requests.forEach { request ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = request.username.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                Spacer(Modifier.width(14.dp))
                Text(
                    text = request.username,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                MaterialIconButton(onClick = { onReject(request.userId) }) {
                    Icon(
                        painter = painterResource(R.drawable.close),
                        contentDescription = stringResource(R.string.reject),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.width(4.dp))
                FilledIconButton(onClick = { onApprove(request.userId) }) {
                    Icon(
                        painter = painterResource(R.drawable.check),
                        contentDescription = stringResource(R.string.approve),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun PendingSuggestionsSection(
    suggestions: List<SuggestionReceivedPayload>,
    onApprove: (String) -> Unit,
    onReject: (String) -> Unit,
) {
    RoomCard(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        SectionTitle(
            title = "Usulan lagu",
            count = suggestions.size,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
        )

        suggestions.forEachIndexed { index, suggestion ->
            if (index > 0) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                TrackRow(
                    title = suggestion.trackInfo.title,
                    subtitle = "Dari ${suggestion.fromUsername}",
                    thumbnail = suggestion.trackInfo.thumbnail,
                )
                Spacer(Modifier.height(12.dp))
                // Tombol berlabel: ikon saja bikin host bingung mana yang
                // "setujui" dan mana yang "tolak".
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = { onReject(suggestion.suggestionId) },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.reject), maxLines = 1)
                    }
                    Button(
                        onClick = { onApprove(suggestion.suggestionId) },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.check),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.approve), fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun AcceptedSuggestionsSection(
    suggestions: List<AcceptedSuggestion>,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    // List Request dilipat seperti panel Obrolan: cuma header + jumlah
    // yang kelihatan, daftar lagunya baru muncul kalau dipencet,
    // supaya layar room nggak memanjang ke bawah kalau request banyak.
    RoomCard {
        ExpandableHeader(
            iconRes = R.drawable.queue_music,
            title = "List Request",
            subtitle = suggestions.lastOrNull()?.track?.title.orEmpty(),
            count = suggestions.size,
            expanded = expanded,
            onToggle = onToggle,
        )
        if (expanded) {
            suggestions.forEach { suggestion ->
                TrackRow(
                    title = suggestion.track.title,
                    subtitle =
                        if (suggestion.fromUsername.isNotBlank()) {
                            "${suggestion.track.artist} • Dari ${suggestion.fromUsername}"
                        } else {
                            suggestion.track.artist
                        },
                    thumbnail = suggestion.track.thumbnail,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun JoinCreateRoomSection(
    usernameInput: String,
    onUsernameChange: (String) -> Unit,
    roomCodeInput: String,
    onRoomCodeChange: (String) -> Unit,
    savedUsername: String,
    isCreatingRoom: Boolean,
    isJoiningRoom: Boolean,
    joinErrorMessage: String?,
    waitingForApprovalText: String,
    bringIntoViewRequester: BringIntoViewRequester,
    onCreateRoom: () -> Unit,
    onJoinRoom: () -> Unit,
    onFieldFocused: () -> Unit = {},
) {
    val hasUsername = usernameInput.trim().isNotBlank() || savedUsername.isNotBlank()
    val hasRoomCode = roomCodeInput.length == 8
    // Jangan diikat ke isi kode: mengosongkan kode dulu melempar pengguna balik ke mode host.
    var joinMode by rememberSaveable { mutableStateOf(roomCodeInput.isNotBlank()) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        HostJoinTabs(
            joinSelected = joinMode,
            onSelectHost = { joinMode = false },
            onSelectJoin = { joinMode = true },
        )

        TextField(
            value = usernameInput,
            onValueChange = { onUsernameChange(it.take(RoomChatClient.MAX_USERNAME_LENGTH)) },
            label = { Text("Nama kamu") },
            placeholder = { Text(stringResource(R.string.enter_username)) },
            leadingIcon = {
                Icon(
                    painterResource(R.drawable.person),
                    null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            },
            trailingIcon = {
                if (usernameInput.isNotBlank()) {
                    MaterialIconButton(onClick = { onUsernameChange("") }) {
                        Icon(painterResource(R.drawable.close), null)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            colors = roomFieldColors(),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) onFieldFocused() },
        )

        // Kode room cuma perlu di mode gabung; di mode host disembunyikan
        // supaya form tidak numpuk.
        if (joinMode) {
            TextField(
                value = roomCodeInput,
                onValueChange = { if (it.length <= 8) onRoomCodeChange(it.uppercase()) },
                label = { Text("Kode room") },
                placeholder = { Text("8 huruf dari host") },
                leadingIcon = {
                    Icon(
                        painterResource(R.drawable.group),
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailingIcon = {
                    if (roomCodeInput.isNotBlank()) {
                        MaterialIconButton(onClick = { onRoomCodeChange("") }) {
                            Icon(painterResource(R.drawable.close), null)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                colors = roomFieldColors(),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(bringIntoViewRequester)
                        .onFocusChanged { if (it.isFocused) onFieldFocused() },
            )
        }

        AnimatedVisibility(
            visible = isJoiningRoom,
            enter = fadeIn() + slideInVertically(),
            exit = fadeOut() + slideOutVertically(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = waitingForApprovalText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        AnimatedVisibility(
            visible = joinErrorMessage != null,
            enter = fadeIn() + slideInVertically(),
            exit = fadeOut() + slideOutVertically(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    painterResource(R.drawable.error),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.error,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = joinErrorMessage ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        // Tombol aksi mengikuti saklar: host bikin room, gabung masuk pakai kode.
        if (joinMode) {
            Button(
                onClick = onJoinRoom,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                enabled = hasUsername && hasRoomCode,
                shape = CircleShape,
            ) {
                Icon(
                    painter = painterResource(R.drawable.login),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (hasRoomCode) "Gabung ke room" else "Gabung (isi kode dulu)",
                    fontWeight = FontWeight.SemiBold,
                )
            }
        } else {
            Button(
                onClick = onCreateRoom,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                enabled = hasUsername,
                shape = CircleShape,
            ) {
                if (isCreatingRoom) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = LocalContentColor.current,
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.add),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isCreatingRoom) stringResource(R.string.creating_room) else "Buat room baru",
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/** Kolom isian tanpa garis bawah, menyatu dengan kartu membulat. */
@Composable
private fun roomFieldColors() =
    TextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
    )

/** Saklar pil Host/Gabung ala Metrolist v14: sisi terpilih pakai warna primary. */
@Composable
private fun HostJoinTabs(
    joinSelected: Boolean,
    onSelectHost: () -> Unit,
    onSelectJoin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        HostJoinTab(
            text = "Buat room",
            selected = !joinSelected,
            onClick = onSelectHost,
            modifier = Modifier.weight(1f),
        )
        HostJoinTab(
            text = "Gabung",
            selected = joinSelected,
            onClick = onSelectJoin,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun HostJoinTab(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .height(48.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(
                    if (selected) MaterialTheme.colorScheme.primary
                    else Color.Transparent,
                )
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color =
                if (selected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
/** Urusan sesi di satu kartu: status koneksi, pengaturan, lalu keluar paling bawah. */
@Composable
private fun SessionCard(
    connectionState: ConnectionState,
    canLeave: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onReconnect: () -> Unit,
    onOpenSettings: () -> Unit,
    onLeave: () -> Unit,
) {
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)

    RoomCard {
        if (connectionState == ConnectionState.CONNECTED) {
            ConnectionStatusContent(
                connectionState = connectionState,
                onConnect = onConnect,
                onDisconnect = onDisconnect,
                onReconnect = onReconnect,
            )
            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))
        }
        SessionRow(
            iconRes = R.drawable.settings,
            title = stringResource(R.string.settings),
            color = MaterialTheme.colorScheme.onSurface,
            onClick = onOpenSettings,
        )
        if (canLeave) {
            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))
            SessionRow(
                iconRes = R.drawable.logout,
                title = stringResource(R.string.leave_room),
                color = MaterialTheme.colorScheme.error,
                onClick = onLeave,
            )
        }
    }
}

@Composable
private fun SessionRow(
    iconRes: Int,
    title: String,
    color: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = color,
        )
    }
}

@Composable
private fun ChatPanel(
    messages: List<RoomChatClient.ChatMessage>,
    expanded: Boolean,
    onToggle: () -> Unit,
    input: String,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    error: String?,
    listState: LazyListState,
    currentUserId: String,
    profiles: Map<String, RoomChatClient.UserProfile>,
) {
    RoomCard {
        ExpandableHeader(
            iconRes = R.drawable.chat_bubble,
            title = "Obrolan",
            subtitle = messages.lastOrNull()?.let { "${it.senderName}: ${it.text}" } ?: "Belum ada pesan",
            count = messages.size,
            expanded = expanded,
            onToggle = onToggle,
        )
        if (expanded) {
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                if (messages.isEmpty()) {
                    Text(
                        text = "Belum ada pesan. Sapa teman-temanmu!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().height(260.dp),
                    ) {
                        items(messages) { message ->
                            ChatBubble(
                                message = message,
                                isMe = message.senderId == currentUserId,
                                senderLevel = profiles[message.senderId]?.level.orEmpty(),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextField(
                        value = input,
                        onValueChange = { onInputChange(it.take(RoomChatClient.MAX_CHAT_LENGTH)) },
                        placeholder = { Text("Ketik pesan...") },
                        singleLine = true,
                        shape = CircleShape,
                        colors =
                            TextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    FilledIconButton(
                        onClick = onSend,
                        enabled = input.isNotBlank(),
                        modifier = Modifier.size(52.dp),
                    ) {
                        Icon(painterResource(R.drawable.send), contentDescription = "Kirim")
                    }
                }
                if (input.length >= RoomChatClient.MAX_CHAT_LENGTH) {
                    Text(
                        text = "${input.length}/${RoomChatClient.MAX_CHAT_LENGTH}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 16.dp, top = 6.dp),
                    )
                }
                if (error != null) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 16.dp, top = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: RoomChatClient.ChatMessage,
    isMe: Boolean,
    senderLevel: String,
) {
    val time =
        remember(message.timestamp) {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestamp))
        }
    val contentColor =
        if (isMe) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isMe) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Surface(
            // Sudut kecil menunjuk ke sisi pengirim.
            shape =
                RoundedCornerShape(
                    topStart = 20.dp,
                    topEnd = 20.dp,
                    bottomStart = if (isMe) 20.dp else 6.dp,
                    bottomEnd = if (isMe) 6.dp else 20.dp,
                ),
            color =
                if (isMe) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
            contentColor = contentColor,
            modifier = Modifier.widthIn(max = 260.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                if (!isMe) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        senderLevel.takeIf { isValidLevel(it) }?.toIntOrNull()?.let { lvl ->
                            Image(
                                painter = painterResource(tierForLevel(lvl).badgeRes),
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = message.senderName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        displayLevel(senderLevel)?.let {
                            Text(
                                text = "($it)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFFD54F),
                                maxLines = 1,
                            )
                        }
                    }
                }
                Text(message.text, style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = time,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.7f),
                    modifier = Modifier.align(Alignment.End),
                )
            }
        }
    }
}

/**
 * Satu pilihan di baris "Pilih border": frame 48dp + label level di bawahnya.
 * Yang terkunci tampil redup dan tidak bisa diketik; yang terpilih ditandai
 * centang kecil di pojok kanan bawah.
 */
@Composable
private fun BorderPickerItem(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(56.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(52.dp)
                    .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            content()
            if (selected) {
                Surface(
                    modifier =
                        Modifier
                            .align(Alignment.BottomEnd)
                            .size(18.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            painter = painterResource(R.drawable.check),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            maxLines = 1,
        )
    }
}

@Composable
private fun ProfileEditorDialog(
    currentEmoji: String,
    currentColor: String,
    currentBorder: Int,
    currentPfp: String,
    secretPfpUnlocked: Boolean,
    userLevel: Int,
    username: String,
    onDismiss: () -> Unit,
    onSave: (String, String, Int, String) -> Unit,
) {
    val emojis = listOf("🎧", "😎", "🐱", "🐺", "🦊", "🐼", "🦄", "🌙", "⭐", "🔥", "🌊", "🍿", "🪩", "🚀", "👾", "🌸", "🐸", "🗿", "👽", "🧚", "🦋", "🧸", "🩲")
    val colors = listOf("#7C4DFF", "#FF5252", "#FF6E40", "#FFC400", "#69F0AE", "#18FFFF", "#40C4FF", "#448AFF", "#B388FF", "#F06292", "#AED581", "#FFAB40")
    /** Huruf default: huruf awal nama, dipakai kalau emoji dikosongkan. */
    val initial = username.take(1).uppercase()

    var emoji by remember { mutableStateOf(currentEmoji) }
    var color by remember { mutableStateOf(currentColor) }
    var border by remember { mutableStateOf(currentBorder) }
    var pfp by remember { mutableStateOf(currentPfp) }

    DefaultDialog(
        onDismiss = onDismiss,
        icon = {
            // Tombol Simpan pindah ke kanan atas: isi dialog (ditambah seksi foto
            // profil) sudah terlalu tinggi sampai tombol bawah terpotong.
            // Batal tidak lagi ditampilkan; dialog tetap bisa ditutup lewat
            // tap di luar dialog atau tombol back.
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier.size(84.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(runCatching { Color(android.graphics.Color.parseColor(color)) }.getOrDefault(MaterialTheme.colorScheme.primary)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(emoji.ifBlank { initial }, style = MaterialTheme.typography.headlineMedium)
                    }
                    // Foto profil rahasia menimpa warna + emoji di preview.
                    pfpDrawableRes(pfp)?.let { pfpRes ->
                        Image(
                            painter = painterResource(pfpRes),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(64.dp).clip(CircleShape),
                        )
                    }
                    borderDrawableRes(border)?.let { borderRes ->
                        Image(
                            painter = painterResource(borderRes),
                            contentDescription = null,
                            modifier = Modifier.size(84.dp),
                        )
                    }
                }
                TextButton(
                    onClick = { onSave(emoji, color, border, pfp) },
                    modifier = Modifier.align(Alignment.TopEnd),
                ) {
                    Text("Simpan")
                }
            }
        },
        title = { Text("Profil Saya", fontWeight = FontWeight.Bold) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Pilih border", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                item {
                    BorderPickerItem(
                        label = "Tanpa",
                        selected = border == 0,
                        enabled = true,
                        onClick = { border = 0 },
                    ) {
                        Surface(
                            modifier = Modifier.size(48.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("✕", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                items(TOGETHER_BORDER_LEVELS) { level ->
                    val unlocked = level <= userLevel
                    BorderPickerItem(
                        label = "Lv $level",
                        selected = border == level,
                        enabled = unlocked,
                        onClick = { if (unlocked) border = level },
                    ) {
                        borderDrawableRes(level)?.let { borderRes ->
                            Image(
                                painter = painterResource(borderRes),
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                alpha = if (unlocked) 1f else 0.35f,
                            )
                        }
                    }
                }
            }

            Text("Pilih emoji", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            LazyVerticalGrid(
                columns = GridCells.Fixed(8),
                modifier = Modifier.height(128.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // Pilihan default: huruf awal nama (emoji kosong) — avatar menampilkan hurufnya.
                item {
                    Surface(
                        modifier = Modifier.size(40.dp).clickable { emoji = "" },
                        shape = CircleShape,
                        color = if (emoji.isBlank()) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(initial, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                items(emojis) { item ->
                    Surface(
                        modifier = Modifier.size(40.dp).clickable { emoji = item },
                        shape = CircleShape,
                        color = if (item == emoji) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Box(contentAlignment = Alignment.Center) { Text(item, style = MaterialTheme.typography.titleMedium) }
                    }
                }
            }

            Text("Pilih warna", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            LazyVerticalGrid(
                columns = GridCells.Fixed(6),
                modifier = Modifier.height(96.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(colors) { item ->
                    Surface(
                        modifier = Modifier.size(40.dp).clickable { color = item },
                        shape = CircleShape,
                        color = runCatching { Color(android.graphics.Color.parseColor(item)) }.getOrDefault(MaterialTheme.colorScheme.primary),
                        border = if (item == color) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface) else null,
                    ) {
                        if (item == color) {
                            Box(contentAlignment = Alignment.Center) { Icon(painterResource(R.drawable.check), null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                        }
                    }
                }
            }

            // Foto profil rahasia: hanya muncul kalau easter egg di Tentang sudah kebuka.
            // Dipilih, foto ini menimpa warna + emoji di avatar (border tetap di atas).
            if (secretPfpUnlocked) {
                Text("Foto profil rahasia", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    item {
                        BorderPickerItem(
                            label = "Tanpa",
                            selected = pfp.isBlank(),
                            enabled = true,
                            onClick = { pfp = "" },
                        ) {
                            Surface(
                                modifier = Modifier.size(48.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("✕", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    items(SECRET_PFPS) { (id, res, label) ->
                        BorderPickerItem(
                            label = label,
                            selected = pfp == id,
                            enabled = true,
                            onClick = { pfp = id },
                        ) {
                            Image(
                                painter = painterResource(res),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier =
                                    Modifier
                                        .size(48.dp)
                                        .clip(CircleShape),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserActionDialog(
    username: String,
    onKick: () -> Unit,
    onPermanentKick: () -> Unit,
    onTransferOwnership: () -> Unit,
    onDismiss: () -> Unit,
) {
    DefaultDialog(
        onDismiss = onDismiss,
        icon = {
            Icon(
                painter = painterResource(R.drawable.group),
                contentDescription = null,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.manage_user),
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = username,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        buttons = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Kick button
            Surface(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onKick),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.close),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.kick_user),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = stringResource(R.string.kick_user_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Permanently kick button
            Surface(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onPermanentKick),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.close),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.permanently_kick_user),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(R.string.permanently_kick_user_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Transfer ownership button
            Surface(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onTransferOwnership),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.crown),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.transfer_ownership),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.transfer_ownership_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun SuggestSongCard(onClick: () -> Unit) {
    RoomCard {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClick)
                    .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(
                iconRes = R.drawable.add,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Usulkan lagu",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Cari lagu, lalu kirim ke host untuk disetujui",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                painter = painterResource(R.drawable.arrow_forward),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SuggestSongDialog(
    onDismiss: () -> Unit,
    onPick: (SongItem) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) {
            results = emptyList()
            loading = false
            return@LaunchedEffect
        }
        delay(450)
        loading = true
        YouTube.search(q, YouTube.SearchFilter.FILTER_SONG)
            .onSuccess { result -> results = result.items.filterIsInstance<SongItem>() }
        loading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Usulkan lagu ke host") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Cari judul lagu...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                if (loading) {
                    Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp))
                    }
                }
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    items(results, key = { it.id }) { song ->
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onPick(song) }
                                    .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(
                                model = song.thumbnail,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    song.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    song.artists.joinToString { it.name },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        },
    )
}
