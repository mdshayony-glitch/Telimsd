package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.LocalMessage
import com.example.data.media.MediaUtils
import com.example.data.model.UserProfile
import com.example.ui.components.BadgeAvatar
import com.example.ui.components.EmojiPackPickerSheet
import com.example.ui.components.VerifiedBadgeIcon
import com.example.ui.theme.LocalAlapColors
import com.example.ui.theme.StatusSeenBlue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    me: UserProfile,
    peer: UserProfile,
    messages: List<LocalMessage>,
    online: Boolean,
    isTyping: Boolean,
    isBlocked: Boolean,
    wallpaperKey: String,
    callsEnabled: Boolean,
    onBack: () -> Unit,
    onSendText: (String, LocalMessage?) -> Unit,
    onSendImage: (android.net.Uri) -> Unit,
    onSendVoice: (String, Int) -> Unit,
    onTypingChange: (Boolean) -> Unit,
    onEditMessage: (LocalMessage, String) -> Unit,
    onDeleteMessage: (LocalMessage) -> Unit,
    onReactMessage: (LocalMessage, String) -> Unit,
    onStartCall: (Boolean) -> Unit,
    onToggleBlock: () -> Unit,
    onOpenSubscription: () -> Unit,
    onToast: (String) -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val ext = LocalAlapColors.current
    val listState = rememberLazyListState()

    var inputText by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<LocalMessage?>(null) }
    var editTarget by remember { mutableStateOf<LocalMessage?>(null) }
    var selectedMsg by remember { mutableStateOf<LocalMessage?>(null) }
    var showEmojiSheet by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var playingMsgId by remember { mutableStateOf<String?>(null) }

    val canCallPeer = callsEnabled && peer.canBeCalledBy(me)

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onSendImage(uri)
    }

    val audioPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            if (MediaUtils.startVoiceRecording(context)) {
                isRecording = true
            } else {
                onToast("ভয়েস রেকর্ড শুরু করা যায়নি।")
            }
        } else {
            onToast("ভয়েস বার্তার জন্য মাইক্রোফোন অনুমতি প্রয়োজন।")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            MediaUtils.stopVoiceRecordingDiscard()
            MediaUtils.stopPlayback()
            onTypingChange(false)
        }
    }

    val filteredMessages = remember(messages, searchQuery) {
        if (searchQuery.isBlank()) messages
        else messages.filter { it.text.contains(searchQuery, ignoreCase = true) }
    }

    LaunchedEffect(filteredMessages.size) {
        if (filteredMessages.isNotEmpty()) {
            listState.animateScrollToItem(filteredMessages.lastIndex)
        }
    }

    val wallpaperRes = when (wallpaperKey) {
        "emerald" -> R.drawable.img_chat_wallpaper_light
        "midnight" -> R.drawable.img_chat_wallpaper_dark
        else -> if (ext.isDark) R.drawable.img_chat_wallpaper_dark else R.drawable.img_chat_wallpaper_light
    }
    val previewWallpaper = if (LocalInspectionMode.current) painterResource(wallpaperRes) else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding(),
    ) {
        // Sticky Chat App Bar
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
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "ফিরে যান")
                    }
                    BadgeAvatar(
                        name = peer.displayName,
                        photoUrl = if (peer.privacyPhoto) peer.photoUrl else null,
                        badge = peer.effectiveBadge(),
                        size = 38.dp,
                        online = online && peer.privacyOnline,
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = peer.displayName.ifBlank { peer.userRole.labelBn },
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            VerifiedBadgeIcon(peer.effectiveBadge(), size = 16.dp)
                        }
                        Text(
                            text = when {
                                isTyping -> "টাইপ করছেন..."
                                online && peer.privacyOnline -> "অনলাইন"
                                peer.isStaff -> "অফিসিয়াল ${peer.userRole.labelBn}"
                                else -> "লোকাল-ফার্স্ট এনক্রিপ্টেড"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isTyping || online) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    // CRITICAL CALL RULE: hide/disable call buttons on Owner/Admin chats for regular users
                    if (canCallPeer) {
                        IconButton(
                            onClick = { onStartCall(false) },
                            modifier = Modifier.testTag("chat_audio_call_button"),
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = "অডিও কল")
                        }
                        IconButton(
                            onClick = { onStartCall(true) },
                            modifier = Modifier.testTag("chat_video_call_button"),
                        ) {
                            Icon(Icons.Filled.Videocam, contentDescription = "ভিডিও কল")
                        }
                    } else if (peer.isStaff && !me.isStaff) {
                        IconButton(
                            onClick = { onToast("ওনার বা অ্যাডমিনকে কল করা যাবে না। আপনি মেসেজ পাঠাতে পারেন।") },
                            modifier = Modifier.testTag("call_restricted_indicator"),
                        ) {
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = "স্টাফ কল সীমাবদ্ধ",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "আরও অপশন")
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("চ্যাটে খুঁজুন") },
                                leadingIcon = { Icon(Icons.Filled.Search, null) },
                                onClick = { showMenu = false; showSearch = !showSearch },
                            )
                            if (!peer.isStaff) {
                                DropdownMenuItem(
                                    text = { Text(if (isBlocked) "ব্লক সরান" else "ব্লক করুন") },
                                    leadingIcon = { Icon(Icons.Filled.Block, null) },
                                    onClick = { showMenu = false; onToggleBlock() },
                                )
                            }
                        }
                    }
                }
                AnimatedVisibility(showSearch) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("বার্তা খুঁজুন...") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = { searchQuery = ""; showSearch = false }) {
                                Icon(Icons.Filled.Close, contentDescription = "বন্ধ করুন")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // Messages area with textured wallpaper
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AsyncImage(
                model = wallpaperRes,
                contentDescription = null,
                placeholder = previewWallpaper,
                error = previewWallpaper,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (wallpaperKey == "sand" && !ext.isDark) {
                Box(modifier = Modifier.fillMaxSize().background(Color(0xFFF3ECE0).copy(alpha = 0.8f)))
            }
            if (filteredMessages.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    ) {
                        Text(
                            text = if (peer.isStaff && !me.isStaff)
                                "আপনি ${peer.userRole.labelBn}কে সরাসরি মেসেজ পাঠাতে পারেন। (কল সেবা বন্ধ)"
                            else
                                "আপনার কথোপকথন সরাসরি এই ফোনে সেভ থাকে। প্রথম বার্তা পাঠান!",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(filteredMessages, key = { it.messageId }) { msg ->
                        MessageBubble(
                            msg = msg,
                            isMine = msg.senderId == me.resolvedUid,
                            isPlayingVoice = playingMsgId == msg.messageId,
                            onPlayVoice = {
                                val b64 = msg.mediaBase64 ?: return@MessageBubble
                                if (playingMsgId == msg.messageId) {
                                    MediaUtils.stopPlayback()
                                    playingMsgId = null
                                } else {
                                    playingMsgId = msg.messageId
                                    MediaUtils.playBase64Voice(context, b64) { playingMsgId = null }
                                }
                            },
                            onLongClick = { if (!msg.isDeleted) selectedMsg = msg },
                        )
                    }
                }
            }
        }

        // Reply / Edit preview strip
        AnimatedVisibility(replyTarget != null || editTarget != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (editTarget != null) Icons.Filled.Edit else Icons.Filled.Reply,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    val replyLabel = replyTarget?.let { rt ->
                        when {
                            rt.text.isNotBlank() -> "উত্তর: ${rt.text}"
                            rt.mediaType == "image" -> "উত্তর: 📷 ছবি"
                            rt.mediaType == "voice" -> "উত্তর: 🎤 ভয়েস বার্তা"
                            else -> "উত্তর"
                        }
                    }
                    Text(
                        text = editTarget?.let { "সম্পাদনা: ${it.text}" } ?: replyLabel.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { replyTarget = null; editTarget = null; inputText = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "বাতিল", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Native Input Composer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                IconButton(
                    onClick = { showEmojiSheet = true },
                    modifier = Modifier.testTag("open_emoji_button"),
                ) {
                    Icon(
                        Icons.Filled.EmojiEmotions,
                        contentDescription = "ইমোজি প্যাক",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = inputText,
                    onValueChange = {
                        inputText = it
                        onTypingChange(it.isNotBlank())
                    },
                    placeholder = { Text(if (isRecording) "রেকর্ডিং চলছে..." else "বার্তা লিখুন...") },
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.testTag("attach_image_button"),
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = "ছবি পাঠান")
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input"),
                )
                Spacer(Modifier.width(6.dp))
                val hasText = inputText.isNotBlank()
                Surface(
                    onClick = {
                        when {
                            hasText -> {
                                val et = editTarget
                                if (et != null) {
                                    onEditMessage(et, inputText)
                                    editTarget = null
                                } else {
                                    onSendText(inputText, replyTarget)
                                    replyTarget = null
                                }
                                inputText = ""
                                onTypingChange(false)
                            }
                            isRecording -> {
                                isRecording = false
                                val enc = MediaUtils.stopVoiceRecordingAndEncode()
                                if (enc != null) onSendVoice(enc.first, enc.second)
                                else onToast("ভয়েস বার্তা সংরক্ষণ করা যায়নি।")
                            }
                            else -> {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    if (MediaUtils.startVoiceRecording(context)) isRecording = true
                                    else onToast("ভয়েস রেকর্ড শুরু করা যায়নি।")
                                } else {
                                    audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        }
                    },
                    shape = CircleShape,
                    color = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_send_or_voice_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when {
                                hasText -> Icons.AutoMirrored.Filled.Send
                                isRecording -> Icons.Filled.Stop
                                else -> Icons.Filled.Mic
                            },
                            contentDescription = if (hasText) "পাঠান" else if (isRecording) "থামান" else "ভয়েস রেকর্ড",
                            tint = Color.White,
                        )
                    }
                }
            }
        }
    }

    if (showEmojiSheet) {
        EmojiPackPickerSheet(
            currentTier = me.effectiveBadge(),
            onDismiss = { showEmojiSheet = false },
            onEmojiSelected = { emoji ->
                inputText += emoji
                onTypingChange(true)
                showEmojiSheet = false
            },
            onUpgradeClick = onOpenSubscription,
        )
    }

    selectedMsg?.let { target ->
        ModalBottomSheet(onDismissRequest = { selectedMsg = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    listOf("❤️", "👍", "😂", "🔥", "😮", "🙏").forEach { em ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .combinedClickable(onClick = {
                                    onReactMessage(target, em)
                                    selectedMsg = null
                                })
                                .padding(10.dp),
                        ) {
                            Text(em, fontSize = 22.sp)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                TextButton(
                    onClick = { replyTarget = target; selectedMsg = null },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Reply, null)
                    Spacer(Modifier.width(8.dp))
                    Text("উত্তর দিন")
                }
                val canEdit = target.senderId == me.resolvedUid &&
                    target.mediaType == "none" &&
                    (System.currentTimeMillis() - target.timestamp) <= 15 * 60_000L
                if (canEdit) {
                    TextButton(
                        onClick = {
                            editTarget = target
                            inputText = target.text
                            selectedMsg = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.Edit, null)
                        Spacer(Modifier.width(8.dp))
                        Text("সম্পাদনা করুন (১৫ মিনিটের মধ্যে)")
                    }
                }
                if (target.senderId == me.resolvedUid) {
                    TextButton(
                        onClick = { onDeleteMessage(target); selectedMsg = null },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Text("মুছে ফেলুন", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    msg: LocalMessage,
    isMine: Boolean,
    isPlayingVoice: Boolean,
    onPlayVoice: () -> Unit,
    onLongClick: () -> Unit,
) {
    val ext = LocalAlapColors.current
    val bg = if (isMine) ext.bubbleOut else ext.bubbleIn
    val align = if (isMine) Alignment.End else Alignment.Start
    val imgBitmap = remember(msg.mediaBase64) {
        if (msg.mediaType == "image") MediaUtils.decodeBase64ToImageBitmap(msg.mediaBase64) else null
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = align,
    ) {
        Surface(
            color = bg,
            shape = RoundedCornerShape(
                topStart = 14.dp,
                topEnd = 14.dp,
                bottomStart = if (isMine) 14.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 14.dp,
            ),
            shadowElevation = 1.dp,
            modifier = Modifier
                .widthIn(max = 290.dp)
                .combinedClickable(onClick = {}, onLongClick = onLongClick),
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                if (!msg.replyToText.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    ) {
                        Text(
                            text = msg.replyToText,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                if (imgBitmap != null && !msg.isDeleted) {
                    Image(
                        bitmap = imgBitmap,
                        contentDescription = "শেয়ার করা ছবি",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                    Spacer(Modifier.height(4.dp))
                }
                if (msg.mediaType == "voice" && !msg.isDeleted) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 4.dp),
                    ) {
                        IconButton(onClick = onPlayVoice) {
                            Icon(
                                imageVector = if (isPlayingVoice) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = "ভয়েস চালান",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Text(
                            text = "ভয়েস বার্তা • ${MediaUtils.formatDurationBn(msg.mediaDurationSec)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                if (msg.text.isNotBlank()) {
                    Text(
                        text = msg.text,
                        style = MaterialTheme.typography.bodyLarge,
                        fontStyle = if (msg.isDeleted) FontStyle.Italic else FontStyle.Normal,
                        color = if (msg.isDeleted) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (msg.isEdited && !msg.isDeleted) {
                        Text(
                            text = "সম্পাদিত",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = MediaUtils.formatTimeBn(msg.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (isMine && !msg.isDeleted) {
                        val icon = if (msg.status == "sent") Icons.Filled.Done else Icons.Filled.DoneAll
                        val tint = if (msg.status == "seen") StatusSeenBlue else MaterialTheme.colorScheme.onSurfaceVariant
                        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
        if (!msg.reaction.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier.padding(top = 2.dp, start = 6.dp, end = 6.dp),
            ) {
                Text(
                    text = msg.reaction,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}
