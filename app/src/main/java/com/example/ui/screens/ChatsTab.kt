package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.LocalConversation
import com.example.data.media.MediaUtils
import com.example.data.model.PresenceInfo
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.components.BadgeAvatar
import com.example.ui.components.VerifiedBadgeIcon
import com.example.ui.theme.BadgeAdminPurple
import com.example.ui.theme.BadgeOwnerGold
import com.example.ui.theme.LocalAlapColors
import com.example.ui.theme.StatusSeenBlue

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatsTab(
    currentUserId: String,
    users: List<UserProfile>,
    conversations: List<LocalConversation>,
    presenceMap: Map<String, PresenceInfo>,
    typingPeers: Set<String>,
    searchQuery: String,
    onOpenChat: (UserProfile) -> Unit,
    onTogglePin: (String, Boolean) -> Unit,
) {
    val convMap = remember(conversations) { conversations.associateBy { it.peerId } }

    val orderedUsers = remember(users, conversations, currentUserId, searchQuery) {
        val others = users.filter { it.resolvedUid != currentUserId }
        val filtered = if (searchQuery.isBlank()) others else others.filter {
            it.displayName.contains(searchQuery, ignoreCase = true) ||
                it.userRole.labelBn.contains(searchQuery, ignoreCase = true)
        }
        val owners = filtered.filter { it.userRole == UserRole.OWNER }
        val admins = filtered.filter { it.userRole == UserRole.ADMIN }
        val regular = filtered.filter { it.userRole == UserRole.USER }
            .sortedWith(
                compareByDescending<UserProfile> { convMap[it.resolvedUid]?.isPinned == true }
                    .thenByDescending { convMap[it.resolvedUid]?.lastMessageTime ?: 0L }
                    .thenBy { it.displayName.lowercase() }
            )
        Triple(owners, admins, regular)
    }

    val (owners, admins, regulars) = orderedUsers

    if (owners.isEmpty() && admins.isEmpty() && regulars.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Filled.ChatBubbleOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(56.dp),
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = if (searchQuery.isBlank()) "কোনো চ্যাট পাওয়া যায়নি" else "খোঁজার সাথে কোনো সদস্য মেলেনি",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "নতুন সদস্যরা যুক্ত হলেই এখানে তালিকা দেখা যাবে।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }

    val divider = LocalAlapColors.current.subtleDivider

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("chats_list"),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        if (owners.isNotEmpty() || admins.isNotEmpty()) {
            item(key = "header_staff") {
                SectionChipHeader(
                    icon = Icons.Filled.SupportAgent,
                    title = "পিনকৃত অফিসিয়াল টিম",
                    accent = BadgeOwnerGold,
                )
            }
            items(owners + admins, key = { "staff_${it.resolvedUid}" }) { user ->
                ChatUserRow(
                    user = user,
                    conv = convMap[user.resolvedUid],
                    currentUserId = currentUserId,
                    online = presenceMap[user.resolvedUid]?.online == true && user.privacyOnline,
                    isTyping = user.resolvedUid in typingPeers,
                    isPinnedVisual = true,
                    onClick = { onOpenChat(user) },
                    onLongClick = {},
                )
                HorizontalDivider(
                    color = divider,
                    thickness = 0.6.dp,
                    modifier = Modifier.padding(start = 78.dp),
                )
            }
        }

        if (regulars.isNotEmpty()) {
            item(key = "header_regular") {
                SectionChipHeader(
                    icon = null,
                    title = "সকল কথোপকথন",
                    accent = MaterialTheme.colorScheme.primary,
                )
            }
            items(regulars, key = { "user_${it.resolvedUid}" }) { user ->
                val conv = convMap[user.resolvedUid]
                ChatUserRow(
                    user = user,
                    conv = conv,
                    currentUserId = currentUserId,
                    online = presenceMap[user.resolvedUid]?.online == true && user.privacyOnline,
                    isTyping = user.resolvedUid in typingPeers,
                    isPinnedVisual = conv?.isPinned == true,
                    onClick = { onOpenChat(user) },
                    onLongClick = { onTogglePin(user.resolvedUid, conv?.isPinned == true) },
                )
                HorizontalDivider(
                    color = divider,
                    thickness = 0.6.dp,
                    modifier = Modifier.padding(start = 78.dp),
                )
            }
        }
    }
}

@Composable
private fun SectionChipHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    title: String,
    accent: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatUserRow(
    user: UserProfile,
    conv: LocalConversation?,
    currentUserId: String,
    online: Boolean,
    isTyping: Boolean,
    isPinnedVisual: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val badge = user.effectiveBadge()
    val subtitle = when {
        isTyping -> "টাইপ করছেন..."
        conv != null && conv.lastMessage.isNotBlank() -> conv.lastMessage
        user.userRole == UserRole.OWNER -> "অফিসিয়াল ওনার • সাপোর্টের জন্য মেসেজ করুন"
        user.userRole == UserRole.ADMIN -> "অফিসিয়াল অ্যাডমিন • মেসেজ পাঠাতে ট্যাপ করুন"
        else -> user.bio?.takeIf { it.isNotBlank() } ?: "Teli MS-এ কথা বলুন"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("chat_row_${user.resolvedUid}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BadgeAvatar(
            name = user.displayName,
            photoUrl = if (user.privacyPhoto) user.photoUrl else null,
            badge = badge,
            size = 50.dp,
            online = online,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = user.displayName.ifBlank { user.userRole.labelBn },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                VerifiedBadgeIcon(tier = badge, size = 16.dp)
                if (user.isStaff) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (user.userRole == UserRole.OWNER) BadgeOwnerGold.copy(alpha = 0.22f)
                        else BadgeAdminPurple.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = user.userRole.labelBn,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (user.userRole == UserRole.OWNER) Color(0xFFB27B00) else BadgeAdminPurple,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!isTyping && conv != null && conv.lastSenderId == currentUserId) {
                    val icon = if (conv.lastStatus == "sent") Icons.Filled.Done else Icons.Filled.DoneAll
                    val tint = if (conv.lastStatus == "seen") StatusSeenBlue else MaterialTheme.colorScheme.onSurfaceVariant
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isTyping) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            if (conv != null && conv.lastMessageTime > 0L) {
                Text(
                    text = MediaUtils.formatTimeBn(conv.lastMessageTime),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (conv.unreadCount > 0) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (isPinnedVisual) {
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = "পিন করা",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(14.dp),
                    )
                }
                if (conv != null && conv.unreadCount > 0) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = MediaUtils.toBengaliDigits(conv.unreadCount.toString()),
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
