package com.example.ui

import android.app.Application
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.firebase.FirestoreRepository
import com.example.data.firebase.signOutSafely
import com.example.data.local.AlapDatabase
import com.example.data.local.UserPreferences
import com.example.data.model.UserProfile
import com.example.ui.components.BadgeAvatar
import com.example.ui.components.GoldenProPillButton
import com.example.ui.components.VerifiedBadgeIcon
import com.example.ui.screens.AppLockPinScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BannedLockScreen
import com.example.ui.screens.CallOverlayScreen
import com.example.ui.screens.CallsTab
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatsTab
import com.example.ui.screens.MaintenanceScreen
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.SettingsTab
import com.example.ui.screens.StatusTab
import com.example.ui.screens.SubscriptionScreen
import com.example.ui.screens.WorldFeedTab
import com.example.ui.theme.AlapTheme
import com.example.viewmodel.ActiveCallUi
import com.example.viewmodel.AlapViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class AlapTab(
    val labelBn: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    CHATS("চ্যাট", Icons.Filled.Chat, Icons.Outlined.Chat, "tab_chats"),
    STATUS("স্ট্যাটাস", Icons.Filled.DataUsage, Icons.Outlined.DataUsage, "tab_status"),
    WORLD("ওয়ার্ল্ড", Icons.Filled.Public, Icons.Outlined.Public, "tab_world"),
    CALLS("কল", Icons.Filled.Call, Icons.Outlined.Call, "tab_calls"),
    SETTINGS("সেটিংস", Icons.Filled.Settings, Icons.Outlined.Settings, "tab_settings"),
}

private sealed interface OverlayRoute {
    data object None : OverlayRoute
    data class Chat(val peer: UserProfile) : OverlayRoute
    data object Subscription : OverlayRoute
    data object PrivacyPolicy : OverlayRoute
}

@Composable
fun AlapRootApp() {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AlapTheme(darkTheme = false) {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        }
    } else {
        key(user.uid) {
            val vm: AlapViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) as Application
                        val dbId = app.getString(R.string.firestore_database_id)
                        val firestore = FirebaseFirestore.getInstance(dbId)
                        AlapViewModel(
                            app = app,
                            repo = FirestoreRepository(firestore),
                            db = AlapDatabase.getInstance(app),
                            prefs = UserPreferences(app),
                            currentUserId = user.uid,
                            authUser = user,
                        )
                    }
                },
            )
            AuthenticatedAlapShell(vm)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedAlapShell(vm: AlapViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val settings by vm.settings.collectAsStateWithLifecycle()
    val appConfig by vm.appConfig.collectAsStateWithLifecycle()
    val me by vm.myProfile.collectAsStateWithLifecycle()
    val privateInfo by vm.myPrivateInfo.collectAsStateWithLifecycle()
    val allUsers by vm.allUsers.collectAsStateWithLifecycle()
    val conversations by vm.conversations.collectAsStateWithLifecycle()
    val presenceMap by vm.presenceMap.collectAsStateWithLifecycle()
    val typingPeers by vm.typingPeers.collectAsStateWithLifecycle()
    val statuses by vm.localStatuses.collectAsStateWithLifecycle()
    val officialPosts by vm.officialPosts.collectAsStateWithLifecycle()
    val localWorldPosts by vm.localWorldPosts.collectAsStateWithLifecycle()
    val localWorldComments by vm.localWorldComments.collectAsStateWithLifecycle()
    val callLogs by vm.callLogs.collectAsStateWithLifecycle()
    val plans by vm.plans.collectAsStateWithLifecycle()
    val myPayments by vm.myPayments.collectAsStateWithLifecycle()
    val storageBytes by vm.storageBytes.collectAsStateWithLifecycle()
    val activeCall by vm.activeCall.collectAsStateWithLifecycle()
    val appLockUnlocked by vm.appLockUnlocked.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.toastFlow.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var currentTab by remember { mutableStateOf(AlapTab.CHATS) }
    var overlay by remember { mutableStateOf<OverlayRoute>(OverlayRoute.None) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showNewChatSheet by remember { mutableStateOf(false) }

    val visibleTabs = remember(appConfig) {
        buildList {
            add(AlapTab.CHATS)
            if (appConfig.statusEnabled) add(AlapTab.STATUS)
            if (appConfig.worldEnabled) add(AlapTab.WORLD)
            if (appConfig.callsEnabled) add(AlapTab.CALLS)
            add(AlapTab.SETTINGS)
        }
    }
    LaunchedEffect(visibleTabs) {
        if (currentTab !in visibleTabs) currentTab = AlapTab.CHATS
    }

    val performLogout: () -> Unit = {
        signOutSafely(
            credentialManager = credentialManager,
            scope = scope,
            onBeforeSignOut = { vm.prepareSignOut() },
        )
    }

    AlapTheme(darkTheme = settings.darkMode, fontScale = settings.fontScale) {
        // Immediate enforcement: Banned / Maintenance / App Lock
        when {
            me?.isBanned == true -> {
                BannedLockScreen(onSignOut = performLogout)
                return@AlapTheme
            }
            appConfig.maintenance && me?.isStaff != true -> {
                MaintenanceScreen(message = appConfig.maintenanceMessage)
                return@AlapTheme
            }
            settings.appLockEnabled && settings.appLockPinHash.isNotBlank() && !appLockUnlocked -> {
                AppLockPinScreen(
                    onVerifyPin = { vm.unlockAppWithPin(it) },
                    onSignOut = performLogout,
                )
                return@AlapTheme
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            when (val route = overlay) {
                is OverlayRoute.Chat -> {
                    val livePeer = allUsers.firstOrNull { it.resolvedUid == route.peer.resolvedUid } ?: route.peer
                    val msgsFlow = remember(livePeer.resolvedUid) { vm.observeMessages(livePeer.resolvedUid) }
                    val msgs by msgsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
                    val meProfile = me ?: UserProfile(uid = vm.currentUserId, displayName = "আমি")
                    ChatDetailScreen(
                        me = meProfile,
                        peer = livePeer,
                        messages = msgs,
                        online = presenceMap[livePeer.resolvedUid]?.online == true,
                        isTyping = livePeer.resolvedUid in typingPeers,
                        isBlocked = livePeer.resolvedUid in privateInfo?.blockedUsers.orEmpty(),
                        wallpaperKey = settings.wallpaperKey,
                        callsEnabled = appConfig.callsEnabled,
                        onBack = {
                            vm.closeChat()
                            overlay = OverlayRoute.None
                        },
                        onSendText = { txt, reply -> vm.sendTextMessage(livePeer, txt, reply) },
                        onSendImage = { uri -> vm.sendImageMessage(context, livePeer, uri) },
                        onSendVoice = { b64, dur -> vm.sendVoiceMessage(livePeer, b64, dur) },
                        onTypingChange = { typing -> vm.sendTypingIndicator(livePeer.resolvedUid, typing) },
                        onEditMessage = { m, txt -> vm.editMessage(m, txt) },
                        onDeleteMessage = { m -> vm.deleteMessage(m) },
                        onReactMessage = { m, e -> vm.reactToMessage(m, e) },
                        onStartCall = { isVideo -> vm.startCall(livePeer, isVideo) },
                        onToggleBlock = { vm.toggleBlockUser(livePeer.resolvedUid) },
                        onOpenSubscription = {
                            vm.closeChat()
                            overlay = OverlayRoute.Subscription
                        },
                        onToast = { vm.emitToast(it) },
                    )
                }

                OverlayRoute.Subscription -> {
                    SubscriptionScreen(
                        appConfig = appConfig,
                        plans = plans,
                        myPayments = myPayments,
                        currentBadge = me?.effectiveBadge() ?: com.example.data.model.BadgeTier.NONE,
                        onBack = { overlay = OverlayRoute.None },
                        onSubmitPayment = { plan, days, method, trx, sender, cb ->
                            vm.submitSubscriptionPayment(plan, days, method, trx, sender, cb)
                        },
                        onToast = { vm.emitToast(it) },
                    )
                }

                OverlayRoute.PrivacyPolicy -> {
                    PrivacyPolicyScreen(onBack = { overlay = OverlayRoute.None })
                }

                OverlayRoute.None -> {
                    Scaffold(
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp,
                                shadowElevation = 2.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.statusBarsPadding()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        val topLogoPreview = if (LocalInspectionMode.current) {
                                            painterResource(R.drawable.img_teli_ms_logo)
                                        } else null
                                        AsyncImage(
                                            model = R.drawable.img_teli_ms_logo,
                                            contentDescription = "Teli MS লোগো",
                                            placeholder = topLogoPreview,
                                            error = topLogoPreview,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(10.dp)),
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = appConfig.appName,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(
                                            onClick = {
                                                currentTab = AlapTab.CHATS
                                                showSearchBar = !showSearchBar
                                                if (!showSearchBar) searchQuery = ""
                                            },
                                            modifier = Modifier.testTag("top_search_button"),
                                        ) {
                                            Icon(Icons.Filled.Search, contentDescription = "খুঁজুন")
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        GoldenProPillButton(
                                            label = "👑 প্রো",
                                            onClick = { overlay = OverlayRoute.Subscription },
                                        )
                                    }
                                    AnimatedVisibility(showSearchBar && currentTab == AlapTab.CHATS) {
                                        OutlinedTextField(
                                            value = searchQuery,
                                            onValueChange = { searchQuery = it },
                                            placeholder = { Text("নাম বা ভূমিকা দিয়ে খুঁজুন...") },
                                            singleLine = true,
                                            trailingIcon = {
                                                IconButton(onClick = { searchQuery = ""; showSearchBar = false }) {
                                                    Icon(Icons.Filled.Close, contentDescription = "বন্ধ করুন")
                                                }
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }
                        },
                        floatingActionButton = {
                            if (currentTab == AlapTab.CHATS) {
                                FloatingActionButton(
                                    onClick = { showNewChatSheet = true },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.testTag("new_chat_fab"),
                                ) {
                                    Icon(Icons.Filled.Chat, contentDescription = "নতুন চ্যাট শুরু করুন")
                                }
                            }
                        },
                        bottomBar = {
                            NavigationBar(
                                windowInsets = WindowInsets.navigationBars,
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 3.dp,
                            ) {
                                visibleTabs.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.labelBn,
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.labelBn,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        modifier = Modifier.testTag(tab.testTag),
                                    )
                                }
                            }
                        },
                    ) { innerPadding ->
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                            label = "tab_transition",
                        ) { tab ->
                            when (tab) {
                                AlapTab.CHATS -> ChatsTab(
                                    currentUserId = vm.currentUserId,
                                    users = allUsers,
                                    conversations = conversations,
                                    presenceMap = presenceMap,
                                    typingPeers = typingPeers,
                                    searchQuery = searchQuery,
                                    onOpenChat = { peer ->
                                        vm.openChat(peer)
                                        overlay = OverlayRoute.Chat(peer)
                                    },
                                    onTogglePin = { peerId, pinned -> vm.togglePinConversation(peerId, pinned) },
                                )
                                AlapTab.STATUS -> StatusTab(
                                    me = me,
                                    statuses = statuses,
                                    onPostTextStatus = { t, bg -> vm.postTextStatus(t, bg) },
                                    onPostPhotoStatus = { uri, cap -> vm.postPhotoStatus(context, uri, cap) },
                                )
                                AlapTab.WORLD -> WorldFeedTab(
                                    me = me,
                                    officialPosts = officialPosts,
                                    localPosts = localWorldPosts,
                                    localComments = localWorldComments,
                                    onCreatePost = { txt, uri, pin -> vm.createWorldPost(context, txt, uri, pin) },
                                    onToggleOfficialLike = { vm.toggleOfficialLike(it) },
                                    onObserveOfficialComments = { vm.observeOfficialComments(it) },
                                    onAddOfficialComment = { id, t -> vm.addOfficialComment(id, t) },
                                    onToggleLocalLike = { vm.toggleLocalPostLike(it) },
                                    onAddLocalComment = { id, t -> vm.addLocalPostComment(id, t) },
                                )
                                AlapTab.CALLS -> CallsTab(
                                    me = me,
                                    users = allUsers,
                                    callLogs = callLogs,
                                    onStartCall = { peer, isVideo -> vm.startCall(peer, isVideo) },
                                    onToast = { vm.emitToast(it) },
                                )
                                AlapTab.SETTINGS -> SettingsTab(
                                    me = me,
                                    privateInfo = privateInfo,
                                    settings = settings,
                                    storageBytes = storageBytes,
                                    onUpdateProfile = { n, b -> vm.updateProfile(n, b) },
                                    onUpdatePrivacy = { ls, onl, ph, rr -> vm.updatePrivacy(ls, onl, ph, rr) },
                                    onToggleDarkMode = { vm.setDarkMode(it) },
                                    onSelectWallpaper = { vm.setWallpaper(it) },
                                    onSelectFontSize = { vm.setFontSize(it) },
                                    onToggleAppLock = { en, pin -> vm.setAppLock(en, pin) },
                                    onToggleAutoWifi = { vm.setAutoDownloadWifi(it) },
                                    onToggleAutoMobile = { vm.setAutoDownloadMobile(it) },
                                    onToggleMsgSound = { vm.setMessageSound(it) },
                                    onToggleCallRing = { vm.setCallRingtone(it) },
                                    onToggleVibration = { vm.setVibration(it) },
                                    onClearCache = { vm.clearLocalCache() },
                                    onMessageSupport = {
                                        val staff = allUsers.firstOrNull { it.resolvedUid != vm.currentUserId && it.isStaff }
                                        if (staff != null) {
                                            vm.openChat(staff)
                                            overlay = OverlayRoute.Chat(staff)
                                        } else {
                                            vm.emitToast("এখনো কোনো ওনার বা অ্যাডমিন অনলাইনে পাওয়া যায়নি।")
                                        }
                                    },
                                    onOpenSubscription = { overlay = OverlayRoute.Subscription },
                                    onOpenPrivacyPolicy = { overlay = OverlayRoute.PrivacyPolicy },
                                    onLogout = performLogout,
                                )
                            }
                        }
                    }
                }
            }

            // Active / Incoming WebRTC Call Fullscreen Overlay
            if (activeCall !is ActiveCallUi.Idle) {
                CallOverlayScreen(
                    callUi = activeCall,
                    currentUserId = vm.currentUserId,
                    observeSignal = { vm.observeCallSignal(it) },
                    observeIce = { vm.observeIceCandidates(it) },
                    onSendOffer = { id, sdp -> vm.sendOffer(id, sdp) },
                    onSendAnswer = { id, sdp -> vm.sendAnswer(id, sdp) },
                    onSendIce = { id, mid, idx, cand -> vm.sendIce(id, mid, idx, cand) },
                    onAccept = { vm.acceptIncomingCall(it) },
                    onReject = { vm.rejectIncomingCall(it) },
                    onEnd = { vm.endActiveCall() },
                )
            }
        }

        if (showNewChatSheet) {
            val candidates = allUsers.filter { it.resolvedUid != vm.currentUserId }
            ModalBottomSheet(onDismissRequest = { showNewChatSheet = false }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 8.dp, bottom = 24.dp),
                ) {
                    Text("নতুন চ্যাট শুরু করুন", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 10.dp))
                    if (candidates.isEmpty()) {
                        Text(
                            "অন্য কোনো নিবন্ধিত সদস্য এখনো যুক্ত হননি।",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 20.dp),
                        )
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(candidates, key = { it.resolvedUid }) { u ->
                                Surface(
                                    onClick = {
                                        showNewChatSheet = false
                                        vm.openChat(u)
                                        overlay = OverlayRoute.Chat(u)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        BadgeAvatar(u.displayName, u.photoUrl, u.effectiveBadge(), size = 42.dp)
                                        Spacer(Modifier.width(12.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(u.displayName.ifBlank { "সদস্য" }, style = MaterialTheme.typography.titleMedium)
                                            VerifiedBadgeIcon(u.effectiveBadge(), size = 16.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
