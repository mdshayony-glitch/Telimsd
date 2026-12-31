package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

enum class BadgeTier(val key: String, val labelBn: String, val pinnedLimit: Int, val fileLimitLabelBn: String) {
    NONE("none", "ফ্রি সদস্য", 1, "১৫ MB"),
    BLUE("blue", "নরমাল ভেরিফায়েড", 2, "১০০ MB"),
    YELLOW("yellow", "মিডিয়াম গোল্ড", 5, "৫০০ MB HD"),
    RED("red", "ভিআইপি শিল্ড", Int.MAX_VALUE, "২ GB"),
    ADMIN("admin", "অ্যাডমিন", Int.MAX_VALUE, "আনলিমিটেড"),
    OWNER("owner", "ওনার", Int.MAX_VALUE, "আনলিমিটেড");

    companion object {
        fun fromKey(raw: String?): BadgeTier =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: NONE
    }
}

enum class UserRole(val key: String, val labelBn: String) {
    USER("user", "সদস্য"),
    ADMIN("admin", "অ্যাডমিন"),
    OWNER("owner", "ওনার");

    companion object {
        fun fromKey(raw: String?): UserRole =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: USER
    }
}

object EmojiPacks {
    val free = listOf(
        "😀", "😃", "😄", "😁", "😆", "😅", "😂", "🤣",
        "😊", "😇", "🙂", "🙃", "😉", "😌", "😍", "🥰",
        "😘", "😋", "😜", "🤪", "👍", "🙏", "❤️", "🎉",
    )
    val blue = listOf(
        "💙", "💠", "💎", "🧊", "🦋", "🐬", "🐳", "🌊",
        "❄️", "🫧", "🌀", "🔵", "🔹", "🟦", "🌐", "🩵",
        "✨", "💫", "🌟", "🎶", "🎧", "🕊️", "🪽", "🔷",
    )
    val gold = listOf(
        "💛", "🌟", "⭐", "✨", "⚡", "🏆", "🥇", "🏅",
        "🎖️", "⚜️", "🌻", "🌼", "🍯", "👑", "🔔", "💡",
        "🪙", "💰", "🌞", "☀️", "🟡", "🔶", "🟨", "🎇",
    )
    val vip = listOf(
        "🔥", "❤️‍🔥", "👑", "🦁", "🐉", "🌹", "🥀", "💋",
        "💄", "💎", "🍷", "🥂", "🏎️", "🏍️", "🛩️", "🏰",
        "🌋", "⚡", "💥", "🧨", "🩸", "❤️", "🔴", "🟥",
    )
    val staff = listOf(
        "🛡️", "🔱", "👑", "⭐", "🚀", "🏛️", "⚔️", "🗝️",
        "🔒", "🔓", "⚙️", "📊", "📢", "📣", "🎯", "🎖️",
        "💎", "🔥", "⚡", "🌐", "👁️", "🧿", "🪪", "✅",
    )

    fun isPackUnlocked(packKey: String, tier: BadgeTier): Boolean = when (packKey) {
        "free" -> true
        "blue" -> tier in setOf(BadgeTier.BLUE, BadgeTier.YELLOW, BadgeTier.RED, BadgeTier.ADMIN, BadgeTier.OWNER)
        "gold" -> tier in setOf(BadgeTier.YELLOW, BadgeTier.RED, BadgeTier.ADMIN, BadgeTier.OWNER)
        "vip" -> tier in setOf(BadgeTier.RED, BadgeTier.ADMIN, BadgeTier.OWNER)
        "staff" -> tier in setOf(BadgeTier.ADMIN, BadgeTier.OWNER)
        else -> false
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val bio: String? = null,
    val role: String = "user",
    val badge: String = "none",
    val subscriptionExpiry: Timestamp? = null,
    @get:PropertyName("isBanned") @PropertyName("isBanned") val isBanned: Boolean = false,
    val privacyLastSeen: Boolean = true,
    val privacyOnline: Boolean = true,
    val privacyPhoto: Boolean = true,
    val privacyReadReceipts: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val resolvedUid: String get() = uid.ifBlank { id }
    val userRole: UserRole get() = UserRole.fromKey(role)
    val isStaff: Boolean get() = userRole == UserRole.OWNER || userRole == UserRole.ADMIN

    /** Auto-reverts paid badges to NONE once subscriptionExpiry passes */
    fun effectiveBadge(nowMillis: Long = System.currentTimeMillis()): BadgeTier {
        if (userRole == UserRole.OWNER) return BadgeTier.OWNER
        if (userRole == UserRole.ADMIN) return BadgeTier.ADMIN
        val raw = BadgeTier.fromKey(badge)
        if (raw in setOf(BadgeTier.BLUE, BadgeTier.YELLOW, BadgeTier.RED)) {
            val exp = subscriptionExpiry?.toDate()?.time
            if (exp != null && exp < nowMillis) return BadgeTier.NONE
        }
        return raw
    }

    fun canBeCalledBy(caller: UserProfile): Boolean {
        if (caller.isStaff) return true
        return !this.isStaff
    }
}

@Keep
@IgnoreExtraProperties
data class UserPrivateInfo(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String? = null,
    val blockedUsers: List<String> = emptyList(),
    val twoStepEnabled: Boolean = false,
    val twoStepPinHash: String? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppConfig(
    val appName: String = "Teli MS",
    val maintenance: Boolean = false,
    val maintenanceMessage: String? = null,
    val bkashNumber: String? = null,
    val nagadNumber: String? = null,
    val supportNote: String? = null,
    val features: Map<String, Boolean> = mapOf(
        "status" to true,
        "world" to true,
        "calls" to true,
    ),
) {
    val statusEnabled: Boolean get() = features["status"] != false
    val worldEnabled: Boolean get() = features["world"] != false
    val callsEnabled: Boolean get() = features["calls"] != false
}

@Keep
@IgnoreExtraProperties
data class SubscriptionPlan(
    @DocumentId val id: String = "",
    val name: String = "",
    val badge: String = "blue",
    val price7: Double = 0.0,
    val price15: Double = 0.0,
    val price30: Double = 0.0,
    val price90: Double = 0.0,
    val perks: List<String> = emptyList(),
    val storageLabel: String? = null,
    val pinnedChatsLimit: Long = 2L,
    val active: Boolean = true,
    val sortOrder: Long = 0L,
) {
    fun priceFor(days: Int): Double = when (days) {
        7 -> price7
        15 -> price15
        30 -> price30
        90 -> price90
        else -> price30
    }
}

@Keep
@IgnoreExtraProperties
data class PaymentRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val planId: String = "",
    val planBadge: String = "blue",
    val durationDays: Long = 30L,
    val amount: Double = 0.0,
    val method: String = "bkash",
    val trxId: String = "",
    val senderNumber: String? = null,
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class OfficialWorldPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorRole: String = "owner",
    val authorBadge: String = "owner",
    val authorPhoto: String? = null,
    val content: String = "",
    val imageBase64: String? = null,
    val pinned: Boolean = false,
    val likedBy: List<String> = emptyList(),
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class OfficialPostComment(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorBadge: String = "none",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TempQueuePacket(
    @DocumentId val id: String = "",
    val packetType: String = "message",
    val senderId: String = "",
    val receiverId: String = "",
    val messageId: String = "",
    val conversationId: String = "",
    val text: String? = null,
    val mediaType: String? = null,
    val mediaBase64: String? = null,
    val mediaDurationSec: Long? = null,
    val replyToId: String? = null,
    val replyToText: String? = null,
    val reaction: String? = null,
    val receiptStatus: String? = null,
    val typing: Boolean? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CallSignal(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val callerBadge: String = "none",
    val callerRole: String = "user",
    val receiverId: String = "",
    val receiverName: String = "",
    val receiverBadge: String = "none",
    val receiverRole: String = "user",
    val callType: String = "audio",
    val status: String = "ringing",
    val sdpOffer: String? = null,
    val sdpAnswer: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class IceCandidateDoc(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val sdpMid: String = "",
    val sdpMLineIndex: Long = 0L,
    val candidate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PresenceInfo(
    @DocumentId val id: String = "",
    val userId: String = "",
    val online: Boolean = false,
    @ServerTimestamp val lastSeen: Timestamp? = null,
    val typingTo: String? = null,
)

fun canonicalConversationId(uidA: String, uidB: String): String =
    listOf(uidA, uidB).sorted().joinToString("_")
