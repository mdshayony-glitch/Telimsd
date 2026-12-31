package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.FirestoreRepository
import com.example.data.local.AlapDatabase
import com.example.data.local.AppSettingsState
import com.example.data.local.LocalCallLog
import com.example.data.local.LocalConversation
import com.example.data.local.LocalMessage
import com.example.data.local.LocalStatus
import com.example.data.local.LocalWorldComment
import com.example.data.local.LocalWorldPost
import com.example.data.local.UserPreferences
import com.example.data.media.MediaUtils
import com.example.data.model.AppConfig
import com.example.data.model.BadgeTier
import com.example.data.model.CallSignal
import com.example.data.model.OfficialPostComment
import com.example.data.model.OfficialWorldPost
import com.example.data.model.PaymentRequest
import com.example.data.model.PresenceInfo
import com.example.data.model.SubscriptionPlan
import com.example.data.model.TempQueuePacket
import com.example.data.model.UserPrivateInfo
import com.example.data.model.UserProfile
import com.example.data.model.canonicalConversationId
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

sealed interface ActiveCallUi {
    data object Idle : ActiveCallUi
    data class Outgoing(val callId: String, val peer: UserProfile, val isVideo: Boolean, val statusText: String) : ActiveCallUi
    data class Incoming(val signal: CallSignal, val caller: UserProfile?) : ActiveCallUi
    data class Connected(
        val callId: String,
        val peer: UserProfile,
        val isVideo: Boolean,
        val isCaller: Boolean,
        val connectedAtMillis: Long,
    ) : ActiveCallUi
}

class AlapViewModel(
    private val app: Application,
    private val repo: FirestoreRepository,
    private val db: AlapDatabase,
    private val prefs: UserPreferences,
    val currentUserId: String,
    private val authUser: FirebaseUser?,
) : ViewModel() {

    private val chatDao = db.chatDao()
    private val statusDao = db.statusDao()
    private val localWorldDao = db.localWorldDao()
    private val callLogDao = db.callLogDao()

    private val _toastFlow = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastFlow: SharedFlow<String> = _toastFlow.asSharedFlow()

    private val _activeCall = MutableStateFlow<ActiveCallUi>(ActiveCallUi.Idle)
    val activeCall: StateFlow<ActiveCallUi> = _activeCall.asStateFlow()

    private val _activeChatPeerId = MutableStateFlow<String?>(null)
    val activeChatPeerId: StateFlow<String?> = _activeChatPeerId.asStateFlow()

    private val _typingPeers = MutableStateFlow<Set<String>>(emptySet())
    val typingPeers: StateFlow<Set<String>> = _typingPeers.asStateFlow()

    private val _appLockUnlocked = MutableStateFlow(true)
    val appLockUnlocked: StateFlow<Boolean> = _appLockUnlocked.asStateFlow()

    val settings: StateFlow<AppSettingsState> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettingsState())

    val appConfig: StateFlow<AppConfig> = repo.observeAppConfig(currentUserId)
        .safeCatch("appConfig", AppConfig())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppConfig())

    val myProfile: StateFlow<UserProfile?> = repo.observeMyProfile(currentUserId)
        .safeCatch("myProfile", null)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val myPrivateInfo: StateFlow<UserPrivateInfo?> = repo.observeMyPrivateInfo(currentUserId)
        .safeCatch("myPrivateInfo", null)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allUsers: StateFlow<List<UserProfile>> = repo.observeAllUsers(currentUserId)
        .safeCatch("allUsers", emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val presenceMap: StateFlow<Map<String, PresenceInfo>> = repo.observePresence(currentUserId)
        .safeCatch("presence", emptyMap())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val plans: StateFlow<List<SubscriptionPlan>> = repo.observePlans(currentUserId)
        .safeCatch("plans", emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myPayments: StateFlow<List<PaymentRequest>> = repo.observeMyPayments(currentUserId)
        .safeCatch("payments", emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val officialPosts: StateFlow<List<OfficialWorldPost>> = repo.observeOfficialPosts(currentUserId)
        .safeCatch("officialPosts", emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val conversations: StateFlow<List<LocalConversation>> = chatDao.observeConversations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val localStatuses: StateFlow<List<LocalStatus>> = statusDao.observeActiveStatuses(System.currentTimeMillis())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val localWorldPosts: StateFlow<List<LocalWorldPost>> = localWorldDao.observePosts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val localWorldComments: StateFlow<List<LocalWorldComment>> = localWorldDao.observeAllComments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val callLogs: StateFlow<List<LocalCallLog>> = callLogDao.observeLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val storageBytes: StateFlow<Long> = combine(
        chatDao.observeMessageStorageBytes(),
        chatDao.observeStatusStorageBytes(),
        chatDao.observeWorldStorageBytes(),
    ) { m, s, w -> m + s + w }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    private var queueJob: Job? = null
    private var incomingCallJob: Job? = null
    private var callWatchJob: Job? = null
    private val processedPacketIds = mutableSetOf<String>()
    private var lastTypingSentAtMs: Long = 0L
    private var lastTypingStateSent: Boolean = false
    private var lastTypingPeerId: String? = null

    init {
        viewModelScope.launch {
            repo.ensureUserProfile(
                uid = currentUserId,
                displayName = authUser?.displayName ?: "নতুন সদস্য",
                photoUrl = authUser?.photoUrl?.toString(),
                email = authUser?.email,
            )
            repo.setPresence(online = true)
            statusDao.deleteExpired(System.currentTimeMillis())
        }
        // Only require App Lock once on app launch — do not re-lock when changing theme/settings
        viewModelScope.launch {
            val initial = prefs.settingsFlow.first()
            if (initial.appLockEnabled && initial.appLockPinHash.isNotBlank()) {
                _appLockUnlocked.value = false
            }
        }
        startTempQueueListener()
        startIncomingCallListener()
    }

    private fun <T> kotlinx.coroutines.flow.Flow<T>.safeCatch(tag: String, fallback: T): kotlinx.coroutines.flow.Flow<T> =
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            Log.w("AlapVM", "Stream error in $tag: ${(fsError ?: error).message}")
            emit(fallback)
        }

    fun emitToast(message: String) {
        _toastFlow.tryEmit(message)
    }

    fun unlockAppWithPin(pin: String): Boolean {
        val ok = UserPreferences.hashPin(pin) == settings.value.appLockPinHash
        if (ok) _appLockUnlocked.value = true
        return ok
    }

    // ---- temp_queue Local-First Relay Processor ----

    private fun startTempQueueListener() {
        queueJob?.cancel()
        queueJob = viewModelScope.launch {
            repo.observeIncomingPackets(currentUserId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w("AlapVM", "temp_queue error: ${(fsError ?: error).message}")
                }
                .collect { packets ->
                    for (pkt in packets) {
                        if (pkt.id.isBlank() || pkt.id in processedPacketIds) continue
                        processedPacketIds.add(pkt.id)
                        processIncomingPacket(pkt)
                        // Immediately delete packet from temp_queue after local persistence
                        repo.deleteTempPacket(pkt.id)
                    }
                }
        }
    }

    private suspend fun processIncomingPacket(pkt: TempQueuePacket) {
        val myBlocked = myPrivateInfo.value?.blockedUsers.orEmpty()
        if (pkt.senderId in myBlocked) return

        val senderProfile = allUsers.value.firstOrNull { it.resolvedUid == pkt.senderId }
        val convId = pkt.conversationId.ifBlank { canonicalConversationId(currentUserId, pkt.senderId) }
        val now = pkt.createdAt?.toDate()?.time ?: System.currentTimeMillis()

        when (pkt.packetType) {
            "message" -> {
                val preview = when (pkt.mediaType) {
                    "image" -> "📷 ছবি"
                    "voice" -> "🎤 ভয়েস বার্তা (${MediaUtils.formatDurationBn((pkt.mediaDurationSec ?: 0L).toInt())})"
                    else -> pkt.text.orEmpty()
                }
                val isChatOpen = _activeChatPeerId.value == pkt.senderId
                chatDao.upsertMessage(
                    LocalMessage(
                        messageId = pkt.messageId,
                        conversationId = convId,
                        senderId = pkt.senderId,
                        receiverId = currentUserId,
                        text = pkt.text.orEmpty(),
                        mediaType = pkt.mediaType ?: "none",
                        mediaBase64 = pkt.mediaBase64,
                        mediaDurationSec = (pkt.mediaDurationSec ?: 0L).toInt(),
                        replyToId = pkt.replyToId,
                        replyToText = pkt.replyToText,
                        status = if (isChatOpen) "seen" else "delivered",
                        timestamp = now,
                    )
                )
                val unread = if (isChatOpen) 0 else chatDao.countUnread(convId, currentUserId)
                chatDao.upsertConversation(
                    LocalConversation(
                        peerId = pkt.senderId,
                        peerName = senderProfile?.displayName?.ifBlank { "সদস্য" } ?: "সদস্য",
                        peerPhoto = senderProfile?.photoUrl,
                        peerRole = senderProfile?.role ?: "user",
                        peerBadge = senderProfile?.badge ?: "none",
                        lastMessage = preview,
                        lastMessageTime = now,
                        lastSenderId = pkt.senderId,
                        lastStatus = if (isChatOpen) "seen" else "delivered",
                        unreadCount = unread,
                    )
                )
                // Send delivered/seen receipt back if read receipts allowed
                val sendSeen = isChatOpen && (myProfile.value?.privacyReadReceipts != false)
                repo.sendTempPacket(
                    packetType = "receipt",
                    receiverId = pkt.senderId,
                    messageId = pkt.messageId,
                    conversationId = convId,
                    receiptStatus = if (sendSeen) "seen" else "delivered",
                )
            }

            "receipt" -> {
                val status = pkt.receiptStatus ?: "delivered"
                if (status == "seen") {
                    chatDao.markConversationSeen(convId, currentUserId)
                }
                chatDao.updateMessageStatus(pkt.messageId, status)
                chatDao.updateConversationLastStatus(pkt.senderId, currentUserId, status)
            }

            "typing" -> {
                if (pkt.typing == true) {
                    _typingPeers.value = _typingPeers.value + pkt.senderId
                    viewModelScope.launch {
                        delay(4500)
                        _typingPeers.value = _typingPeers.value - pkt.senderId
                    }
                } else {
                    _typingPeers.value = _typingPeers.value - pkt.senderId
                }
            }

            "edit" -> {
                pkt.text?.let { newText ->
                    chatDao.editMessage(pkt.messageId, newText)
                    val latest = chatDao.getLatestMessage(convId)
                    if (latest?.messageId == pkt.messageId) {
                        chatDao.updateConversationLastMessage(pkt.senderId, newText)
                    }
                }
            }

            "delete" -> {
                chatDao.softDeleteMessage(pkt.messageId)
                val latest = chatDao.getLatestMessage(convId)
                if (latest?.messageId == pkt.messageId) {
                    chatDao.updateConversationLastMessage(pkt.senderId, "এই বার্তাটি মুছে ফেলা হয়েছে")
                }
            }

            "reaction" -> {
                chatDao.setReaction(pkt.messageId, pkt.reaction?.takeIf { it.isNotEmpty() })
            }
        }
    }

    // ---- Chat Operations ----

    fun observeMessages(peerId: String): kotlinx.coroutines.flow.Flow<List<LocalMessage>> =
        chatDao.observeMessages(canonicalConversationId(currentUserId, peerId))

    fun openChat(peer: UserProfile) {
        _activeChatPeerId.value = peer.resolvedUid
        viewModelScope.launch {
            val convId = canonicalConversationId(currentUserId, peer.resolvedUid)
            chatDao.clearUnread(peer.resolvedUid)
            if (myProfile.value?.privacyReadReceipts != false) {
                repo.sendTempPacket(
                    packetType = "receipt",
                    receiverId = peer.resolvedUid,
                    messageId = "seen_${System.currentTimeMillis()}",
                    conversationId = convId,
                    receiptStatus = "seen",
                )
            }
        }
    }

    fun closeChat() {
        _activeChatPeerId.value = null
    }

    fun sendTextMessage(
        peer: UserProfile,
        text: String,
        replyTo: LocalMessage? = null,
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val blocked = myPrivateInfo.value?.blockedUsers.orEmpty()
        if (peer.resolvedUid in blocked) {
            emitToast("এই ব্যবহারকারী ব্লক করা আছেন।")
            return
        }
        val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val convId = canonicalConversationId(currentUserId, peer.resolvedUid)
        val now = System.currentTimeMillis()

        val replyPreview = replyTo?.let {
            when {
                it.text.isNotBlank() -> it.text.take(120)
                it.mediaType == "image" -> "📷 ছবি"
                it.mediaType == "voice" -> "🎤 ভয়েস বার্তা"
                else -> null
            }
        }

        viewModelScope.launch {
            chatDao.upsertMessage(
                LocalMessage(
                    messageId = msgId,
                    conversationId = convId,
                    senderId = currentUserId,
                    receiverId = peer.resolvedUid,
                    text = clean,
                    mediaType = "none",
                    replyToId = replyTo?.messageId,
                    replyToText = replyPreview,
                    status = "sent",
                    timestamp = now,
                )
            )
            chatDao.upsertConversation(
                LocalConversation(
                    peerId = peer.resolvedUid,
                    peerName = peer.displayName.ifBlank { "সদস্য" },
                    peerPhoto = peer.photoUrl,
                    peerRole = peer.role,
                    peerBadge = peer.badge,
                    lastMessage = clean,
                    lastMessageTime = now,
                    lastSenderId = currentUserId,
                    lastStatus = "sent",
                    unreadCount = 0,
                )
            )
            val result = repo.sendTempPacket(
                packetType = "message",
                receiverId = peer.resolvedUid,
                messageId = msgId,
                conversationId = convId,
                text = clean,
                mediaType = "none",
                replyToId = replyTo?.messageId,
                replyToText = replyPreview,
            )
            if (result.isFailure) {
                emitToast("বার্তা পাঠানো যায়নি। ইন্টারনেট সংযোগ পরীক্ষা করুন।")
            }
        }
    }

    fun sendImageMessage(context: Context, peer: UserProfile, uri: Uri) {
        val blocked = myPrivateInfo.value?.blockedUsers.orEmpty()
        if (peer.resolvedUid in blocked) {
            emitToast("এই ব্যবহারকারী ব্লক করা আছেন।")
            return
        }
        viewModelScope.launch {
            val base64 = withContext(Dispatchers.IO) { MediaUtils.compressUriToBase64(context, uri) }
            if (base64 == null) {
                emitToast("ছবি প্রক্রিয়াজাত করা যায়নি।")
                return@launch
            }
            val msgId = "img_${UUID.randomUUID().toString().replace("-", "").take(18)}"
            val convId = canonicalConversationId(currentUserId, peer.resolvedUid)
            val now = System.currentTimeMillis()
            chatDao.upsertMessage(
                LocalMessage(
                    messageId = msgId,
                    conversationId = convId,
                    senderId = currentUserId,
                    receiverId = peer.resolvedUid,
                    text = "",
                    mediaType = "image",
                    mediaBase64 = base64,
                    status = "sent",
                    timestamp = now,
                )
            )
            chatDao.upsertConversation(
                LocalConversation(
                    peerId = peer.resolvedUid,
                    peerName = peer.displayName.ifBlank { "সদস্য" },
                    peerPhoto = peer.photoUrl,
                    peerRole = peer.role,
                    peerBadge = peer.badge,
                    lastMessage = "📷 ছবি",
                    lastMessageTime = now,
                    lastSenderId = currentUserId,
                    lastStatus = "sent",
                    unreadCount = 0,
                )
            )
            val result = repo.sendTempPacket(
                packetType = "message",
                receiverId = peer.resolvedUid,
                messageId = msgId,
                conversationId = convId,
                mediaType = "image",
                mediaBase64 = base64,
            )
            if (result.isFailure) {
                emitToast("ছবি পাঠানো যায়নি। ইন্টারনেট সংযোগ পরীক্ষা করুন।")
            }
        }
    }

    fun sendVoiceMessage(peer: UserProfile, base64: String, durationSec: Int) {
        val blocked = myPrivateInfo.value?.blockedUsers.orEmpty()
        if (peer.resolvedUid in blocked) {
            emitToast("এই ব্যবহারকারী ব্লক করা আছেন।")
            return
        }
        val msgId = "voc_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val convId = canonicalConversationId(currentUserId, peer.resolvedUid)
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            chatDao.upsertMessage(
                LocalMessage(
                    messageId = msgId,
                    conversationId = convId,
                    senderId = currentUserId,
                    receiverId = peer.resolvedUid,
                    text = "",
                    mediaType = "voice",
                    mediaBase64 = base64,
                    mediaDurationSec = durationSec,
                    status = "sent",
                    timestamp = now,
                )
            )
            chatDao.upsertConversation(
                LocalConversation(
                    peerId = peer.resolvedUid,
                    peerName = peer.displayName.ifBlank { "সদস্য" },
                    peerPhoto = peer.photoUrl,
                    peerRole = peer.role,
                    peerBadge = peer.badge,
                    lastMessage = "🎤 ভয়েস বার্তা (${MediaUtils.formatDurationBn(durationSec)})",
                    lastMessageTime = now,
                    lastSenderId = currentUserId,
                    lastStatus = "sent",
                    unreadCount = 0,
                )
            )
            val result = repo.sendTempPacket(
                packetType = "message",
                receiverId = peer.resolvedUid,
                messageId = msgId,
                conversationId = convId,
                mediaType = "voice",
                mediaBase64 = base64,
                mediaDurationSec = durationSec,
            )
            if (result.isFailure) {
                emitToast("ভয়েস বার্তা পাঠানো যায়নি। ইন্টারনেট সংযোগ পরীক্ষা করুন।")
            }
        }
    }

    fun sendTypingIndicator(peerId: String, typing: Boolean) {
        val now = System.currentTimeMillis()
        if (lastTypingPeerId == peerId && typing == lastTypingStateSent) {
            if (!typing || (now - lastTypingSentAtMs) < 2500L) return
        }
        lastTypingPeerId = peerId
        lastTypingStateSent = typing
        lastTypingSentAtMs = now
        viewModelScope.launch {
            repo.sendTempPacket(
                packetType = "typing",
                receiverId = peerId,
                messageId = "typ_$now",
                conversationId = canonicalConversationId(currentUserId, peerId),
                typing = typing,
            )
        }
    }

    fun editMessage(msg: LocalMessage, newText: String) {
        if (msg.senderId != currentUserId || msg.isDeleted) return
        val elapsedMin = (System.currentTimeMillis() - msg.timestamp) / 60_000L
        if (elapsedMin > 15) {
            emitToast("১৫ মিনিটের পর বার্তা সম্পাদনা করা যায় না।")
            return
        }
        val clean = newText.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            chatDao.editMessage(msg.messageId, clean)
            val latest = chatDao.getLatestMessage(msg.conversationId)
            if (latest?.messageId == msg.messageId) {
                chatDao.updateConversationLastMessage(msg.receiverId, clean)
            }
            repo.sendTempPacket(
                packetType = "edit",
                receiverId = msg.receiverId,
                messageId = msg.messageId,
                conversationId = msg.conversationId,
                text = clean,
            )
        }
    }

    fun deleteMessage(msg: LocalMessage) {
        viewModelScope.launch {
            chatDao.softDeleteMessage(msg.messageId)
            val target = if (msg.senderId == currentUserId) msg.receiverId else msg.senderId
            val latest = chatDao.getLatestMessage(msg.conversationId)
            if (latest?.messageId == msg.messageId) {
                chatDao.updateConversationLastMessage(target, "এই বার্তাটি মুছে ফেলা হয়েছে")
            }
            repo.sendTempPacket(
                packetType = "delete",
                receiverId = target,
                messageId = msg.messageId,
                conversationId = msg.conversationId,
            )
        }
    }

    fun reactToMessage(msg: LocalMessage, emoji: String) {
        viewModelScope.launch {
            val next = if (msg.reaction == emoji) null else emoji
            chatDao.setReaction(msg.messageId, next)
            val target = if (msg.senderId == currentUserId) msg.receiverId else msg.senderId
            repo.sendTempPacket(
                packetType = "reaction",
                receiverId = target,
                messageId = msg.messageId,
                conversationId = msg.conversationId,
                reaction = next ?: "",
            )
        }
    }

    fun togglePinConversation(peerId: String, currentlyPinned: Boolean) {
        val tier = myProfile.value?.effectiveBadge() ?: BadgeTier.NONE
        val pinnedCount = conversations.value.count { it.isPinned }
        if (!currentlyPinned && pinnedCount >= tier.pinnedLimit) {
            emitToast("আপনার প্ল্যানে সর্বোচ্চ ${MediaUtils.toBengaliDigits(tier.pinnedLimit.toString())}টি চ্যাট পিন করা যাবে।")
            return
        }
        viewModelScope.launch { chatDao.setPinned(peerId, !currentlyPinned) }
    }

    // ---- Status (Local 24-hour) ----

    fun postTextStatus(text: String, bgColorHex: String) {
        val me = myProfile.value ?: return
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            statusDao.insertStatus(
                LocalStatus(
                    statusId = "st_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                    authorId = currentUserId,
                    authorName = me.displayName.ifBlank { "আমি" },
                    authorBadge = me.effectiveBadge().key,
                    text = clean,
                    bgColorHex = bgColorHex,
                )
            )
            emitToast("২৪ ঘণ্টার স্ট্যাটাস প্রকাশিত হয়েছে।")
        }
    }

    fun postPhotoStatus(context: Context, uri: Uri, caption: String) {
        val me = myProfile.value ?: return
        viewModelScope.launch {
            val base64 = withContext(Dispatchers.IO) { MediaUtils.compressUriToBase64(context, uri) }
            if (base64 == null) {
                emitToast("ছবি লোড করা যায়নি।")
                return@launch
            }
            statusDao.insertStatus(
                LocalStatus(
                    statusId = "st_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                    authorId = currentUserId,
                    authorName = me.displayName.ifBlank { "আমি" },
                    authorBadge = me.effectiveBadge().key,
                    text = caption.trim(),
                    imageBase64 = base64,
                )
            )
            emitToast("ছবির স্ট্যাটাস প্রকাশিত হয়েছে।")
        }
    }

    // ---- World Feed (Official Firebase + Local Device Storage) ----

    fun createWorldPost(context: Context, content: String, imageUri: Uri?, pinIfStaff: Boolean) {
        val me = myProfile.value ?: return
        val clean = content.trim()
        if (clean.isEmpty() && imageUri == null) return
        viewModelScope.launch {
            val base64 = imageUri?.let { uri ->
                withContext(Dispatchers.IO) { MediaUtils.compressUriToBase64(context, uri) }
            }
            if (me.isStaff) {
                val res = repo.createOfficialPost(me, clean.ifBlank { "📷" }, base64, pinIfStaff)
                if (res.isSuccess) emitToast("অফিসিয়াল পোস্ট প্রকাশিত হয়েছে।")
                else emitToast("অফিসিয়াল পোস্ট প্রকাশে সমস্যা হয়েছে।")
            } else {
                localWorldDao.upsertPost(
                    LocalWorldPost(
                        postId = "lw_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                        authorId = currentUserId,
                        authorName = me.displayName.ifBlank { "আমি" },
                        authorBadge = me.effectiveBadge().key,
                        authorPhoto = me.photoUrl,
                        content = clean,
                        imageBase64 = base64,
                    )
                )
                emitToast("পোস্টটি আপনার ফোনে সেভ হয়েছে।")
            }
        }
    }

    fun toggleLocalPostLike(post: LocalWorldPost) {
        viewModelScope.launch {
            val next = !post.likedByMe
            val nextCount = (post.likesCount + if (next) 1 else -1).coerceAtLeast(0)
            localWorldDao.updateLike(post.postId, next, nextCount)
        }
    }

    fun addLocalPostComment(postId: String, text: String) {
        val me = myProfile.value ?: return
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            localWorldDao.insertComment(
                LocalWorldComment(
                    commentId = "lc_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                    postId = postId,
                    authorId = currentUserId,
                    authorName = me.displayName.ifBlank { "আমি" },
                    authorBadge = me.effectiveBadge().key,
                    text = clean,
                )
            )
        }
    }

    fun toggleOfficialLike(post: OfficialWorldPost) {
        viewModelScope.launch {
            repo.toggleOfficialPostLike(post, currentUserId)
        }
    }

    fun observeOfficialComments(postId: String): kotlinx.coroutines.flow.Flow<List<OfficialPostComment>> =
        repo.observeOfficialComments(postId, currentUserId)

    fun addOfficialComment(postId: String, text: String) {
        val me = myProfile.value ?: return
        viewModelScope.launch {
            val res = repo.addOfficialComment(postId, me, text)
            if (res.isFailure) emitToast("কমেন্ট পাঠানো যায়নি।")
        }
    }

    // ---- WebRTC Calling + Critical Staff Call Restriction ----

    private fun startIncomingCallListener() {
        incomingCallJob?.cancel()
        incomingCallJob = viewModelScope.launch {
            repo.observeIncomingCalls(currentUserId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                }
                .collect { calls ->
                    val ringing = calls.firstOrNull { it.status == "ringing" }
                    val cur = _activeCall.value
                    if (ringing != null && cur is ActiveCallUi.Idle) {
                        val caller = allUsers.value.firstOrNull { it.resolvedUid == ringing.callerId }
                        _activeCall.value = ActiveCallUi.Incoming(ringing, caller)
                    } else if (cur is ActiveCallUi.Incoming && calls.none { it.id == cur.signal.id && it.status == "ringing" }) {
                        // Caller canceled/hung up before receiver answered
                        callLogDao.insertLog(
                            LocalCallLog(
                                callId = cur.signal.id,
                                peerId = cur.signal.callerId,
                                peerName = cur.signal.callerName,
                                peerBadge = cur.signal.callerBadge,
                                peerRole = cur.signal.callerRole,
                                callType = cur.signal.callType,
                                direction = "missed",
                            )
                        )
                        _activeCall.value = ActiveCallUi.Idle
                    }
                }
        }
    }

    fun startCall(receiver: UserProfile, isVideo: Boolean) {
        val caller = myProfile.value ?: return
        // CRITICAL CALL RULE
        if (!receiver.canBeCalledBy(caller)) {
            emitToast("ওনার বা অ্যাডমিনকে কল করা যাবে না। দয়া করে মেসেজ করুন।")
            return
        }
        viewModelScope.launch {
            val res = repo.createCallSignal(caller, receiver, if (isVideo) "video" else "audio")
            val callId = res.getOrNull()
            if (callId == null) {
                emitToast(res.exceptionOrNull()?.message ?: "কল শুরু করা যায়নি।")
                return@launch
            }
            _activeCall.value = ActiveCallUi.Outgoing(callId, receiver, isVideo, "কল হচ্ছে...")
            callLogDao.insertLog(
                LocalCallLog(
                    callId = callId,
                    peerId = receiver.resolvedUid,
                    peerName = receiver.displayName.ifBlank { "সদস্য" },
                    peerBadge = receiver.effectiveBadge().key,
                    peerRole = receiver.role,
                    callType = if (isVideo) "video" else "audio",
                    direction = "outgoing",
                )
            )
            watchCallStatus(callId, receiver, isVideo, isCaller = true)
        }
    }

    fun acceptIncomingCall(signal: CallSignal) {
        val peer = allUsers.value.firstOrNull { it.resolvedUid == signal.callerId }
            ?: UserProfile(
                uid = signal.callerId,
                displayName = signal.callerName,
                badge = signal.callerBadge,
                role = signal.callerRole,
            )
        val isVideo = signal.callType == "video"
        viewModelScope.launch {
            repo.updateCallSignal(signal.id, status = "answered")
            _activeCall.value = ActiveCallUi.Connected(
                callId = signal.id,
                peer = peer,
                isVideo = isVideo,
                isCaller = false,
                connectedAtMillis = System.currentTimeMillis(),
            )
            callLogDao.insertLog(
                LocalCallLog(
                    callId = signal.id,
                    peerId = peer.resolvedUid,
                    peerName = peer.displayName,
                    peerBadge = signal.callerBadge,
                    peerRole = signal.callerRole,
                    callType = signal.callType,
                    direction = "incoming",
                )
            )
            watchCallStatus(signal.id, peer, isVideo, isCaller = false)
        }
    }

    fun rejectIncomingCall(signal: CallSignal) {
        viewModelScope.launch {
            repo.updateCallSignal(signal.id, status = "rejected")
            callLogDao.insertLog(
                LocalCallLog(
                    callId = signal.id,
                    peerId = signal.callerId,
                    peerName = signal.callerName,
                    peerBadge = signal.callerBadge,
                    peerRole = signal.callerRole,
                    callType = signal.callType,
                    direction = "missed",
                )
            )
            _activeCall.value = ActiveCallUi.Idle
        }
    }

    fun endActiveCall() {
        val cur = _activeCall.value
        val callId = when (cur) {
            is ActiveCallUi.Outgoing -> cur.callId
            is ActiveCallUi.Connected -> cur.callId
            is ActiveCallUi.Incoming -> cur.signal.id
            is ActiveCallUi.Idle -> return
        }
        val durationSec = if (cur is ActiveCallUi.Connected) {
            ((System.currentTimeMillis() - cur.connectedAtMillis) / 1000L).toInt().coerceAtLeast(0)
        } else 0
        callWatchJob?.cancel()
        _activeCall.value = ActiveCallUi.Idle
        viewModelScope.launch {
            if (durationSec > 0) callLogDao.updateDuration(callId, durationSec)
            repo.updateCallSignal(callId, status = "ended")
        }
    }

    private fun watchCallStatus(callId: String, peer: UserProfile, isVideo: Boolean, isCaller: Boolean) {
        callWatchJob?.cancel()
        callWatchJob = viewModelScope.launch {
            repo.observeCallSignal(callId, currentUserId)
                .catch { }
                .collect { sig ->
                    if (sig == null) return@collect
                    when (sig.status) {
                        "answered" -> {
                            val cur = _activeCall.value
                            if (cur !is ActiveCallUi.Connected) {
                                _activeCall.value = ActiveCallUi.Connected(
                                    callId = callId,
                                    peer = peer,
                                    isVideo = isVideo,
                                    isCaller = isCaller,
                                    connectedAtMillis = System.currentTimeMillis(),
                                )
                            }
                        }
                        "rejected", "ended", "missed" -> {
                            val cur = _activeCall.value
                            if (cur is ActiveCallUi.Connected) {
                                val durationSec = ((System.currentTimeMillis() - cur.connectedAtMillis) / 1000L).toInt().coerceAtLeast(0)
                                if (durationSec > 0) callLogDao.updateDuration(callId, durationSec)
                            } else if (sig.status == "rejected" && isCaller) {
                                callLogDao.updateDirection(callId, "missed")
                            }
                            _activeCall.value = ActiveCallUi.Idle
                            callWatchJob?.cancel()
                        }
                    }
                }
        }
    }

    fun observeCallSignal(callId: String) = repo.observeCallSignal(callId, currentUserId)
    fun observeIceCandidates(callId: String) = repo.observeIceCandidates(callId, currentUserId)
    fun sendOffer(callId: String, sdp: String) = viewModelScope.launch { repo.updateCallSignal(callId, sdpOffer = sdp) }
    fun sendAnswer(callId: String, sdp: String) = viewModelScope.launch { repo.updateCallSignal(callId, sdpAnswer = sdp) }
    fun sendIce(callId: String, mid: String, idx: Int, cand: String) = viewModelScope.launch {
        repo.addIceCandidate(callId, mid, idx, cand)
    }

    // ---- Subscription & TrxID ----

    fun submitSubscriptionPayment(
        plan: SubscriptionPlan,
        durationDays: Int,
        method: String,
        trxId: String,
        senderNumber: String,
        onDone: (Boolean, String) -> Unit,
    ) {
        val me = myProfile.value ?: return
        viewModelScope.launch {
            val res = repo.submitPaymentRequest(
                uid = currentUserId,
                userName = me.displayName.ifBlank { "সদস্য" },
                planId = plan.id,
                planBadge = plan.badge,
                durationDays = durationDays,
                amount = plan.priceFor(durationDays),
                method = method,
                trxId = trxId,
                senderNumber = senderNumber.ifBlank { null },
            )
            if (res.isSuccess) {
                onDone(true, "আপনার TrxID অনুরোধ জমা হয়েছে। যাচাইয়ের পর ব্যাজ চালু হবে।")
            } else {
                onDone(false, res.exceptionOrNull()?.message ?: "অনুরোধ জমা দেওয়া যায়নি।")
            }
        }
    }

    // ---- Profile, Security, Privacy, Preferences ----

    fun updateProfile(displayName: String, bio: String) {
        viewModelScope.launch {
            val res = repo.updateMyProfile(currentUserId, displayName, bio)
            if (res.isSuccess) emitToast("প্রোফাইল আপডেট হয়েছে।")
            else emitToast(res.exceptionOrNull()?.message ?: "প্রোফাইল আপডেট হয়নি।")
        }
    }

    fun updatePrivacy(lastSeen: Boolean, online: Boolean, photo: Boolean, readReceipts: Boolean) {
        viewModelScope.launch {
            repo.updatePrivacy(currentUserId, lastSeen, online, photo, readReceipts)
        }
    }

    fun toggleBlockUser(targetUid: String) {
        val current = myPrivateInfo.value?.blockedUsers.orEmpty()
        val next = if (targetUid in current) current - targetUid else current + targetUid
        viewModelScope.launch {
            val res = repo.updateBlockedUsers(currentUserId, next)
            if (res.isSuccess) {
                emitToast(if (targetUid in next) "ব্যবহারকারীকে ব্লক করা হয়েছে।" else "ব্লক সরানো হয়েছে।")
            }
        }
    }

    fun setDarkMode(v: Boolean) = viewModelScope.launch { prefs.setDarkMode(v) }
    fun setWallpaper(k: String) = viewModelScope.launch { prefs.setWallpaper(k) }
    fun setFontSize(k: String) = viewModelScope.launch { prefs.setFontSize(k) }
    fun setAutoDownloadWifi(v: Boolean) = viewModelScope.launch { prefs.setAutoDownloadWifi(v) }
    fun setAutoDownloadMobile(v: Boolean) = viewModelScope.launch { prefs.setAutoDownloadMobile(v) }
    fun setMessageSound(v: Boolean) = viewModelScope.launch { prefs.setMessageSound(v) }
    fun setCallRingtone(v: Boolean) = viewModelScope.launch { prefs.setCallRingtone(v) }
    fun setVibration(v: Boolean) = viewModelScope.launch { prefs.setVibration(v) }
    fun setAppLock(enabled: Boolean, pin: String? = null) = viewModelScope.launch {
        prefs.setAppLock(enabled, pin)
        if (!enabled) _appLockUnlocked.value = true
        emitToast(if (enabled) "অ্যাপ লক চালু হয়েছে।" else "অ্যাপ লক বন্ধ করা হয়েছে।")
    }

    fun clearLocalCache() {
        viewModelScope.launch {
            statusDao.deleteExpired(System.currentTimeMillis())
            chatDao.pruneOldMedia(System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L)
            withContext(Dispatchers.IO) {
                app.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            }
            emitToast("ফোনের অস্থায়ী ক্যাশ পরিষ্কার হয়েছে।")
        }
    }

    suspend fun prepareSignOut() {
        queueJob?.cancel()
        incomingCallJob?.cancel()
        callWatchJob?.cancel()
        repo.setPresence(online = false)
    }

    override fun onCleared() {
        super.onCleared()
        queueJob?.cancel()
        incomingCallJob?.cancel()
        callWatchJob?.cancel()
    }
}
