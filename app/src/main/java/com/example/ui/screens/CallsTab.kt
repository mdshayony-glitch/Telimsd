package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.LocalCallLog
import com.example.data.media.MediaUtils
import com.example.data.model.BadgeTier
import com.example.data.model.UserProfile
import com.example.ui.components.BadgeAvatar
import com.example.ui.components.VerifiedBadgeIcon
import com.example.ui.theme.LocalAlapColors
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusOnline

@Composable
fun CallsTab(
    me: UserProfile?,
    users: List<UserProfile>,
    callLogs: List<LocalCallLog>,
    onStartCall: (UserProfile, Boolean) -> Unit,
    onToast: (String) -> Unit,
) {
    val callableUsers = users.filter {
        it.resolvedUid != me?.resolvedUid && (me?.let { m -> it.canBeCalledBy(m) } ?: false)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("calls_list"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (callLogs.isNotEmpty()) {
            item {
                Text(
                    "কল ইতিহাস",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            items(callLogs, key = { it.callId }) { log ->
                val targetUser = users.firstOrNull { it.resolvedUid == log.peerId }
                val allowed = me != null && (targetUser?.canBeCalledBy(me) ?: (me.isStaff || log.peerRole == "user"))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BadgeAvatar(
                        name = log.peerName,
                        photoUrl = targetUser?.photoUrl,
                        badge = BadgeTier.fromKey(log.peerBadge),
                        size = 46.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(log.peerName, style = MaterialTheme.typography.titleMedium)
                            VerifiedBadgeIcon(BadgeTier.fromKey(log.peerBadge), size = 15.dp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            val dirIcon = when (log.direction) {
                                "incoming" -> Icons.AutoMirrored.Filled.CallReceived
                                "missed" -> Icons.AutoMirrored.Filled.CallMissed
                                else -> Icons.AutoMirrored.Filled.CallMade
                            }
                            val dirTint = if (log.direction == "missed") StatusDanger else StatusOnline
                            Icon(dirIcon, contentDescription = null, tint = dirTint, modifier = Modifier.size(14.dp))
                            val durationPart = if (log.durationSec > 0) " • ${MediaUtils.formatDurationBn(log.durationSec)}" else ""
                            Text(
                                text = "${if (log.callType == "video") "ভিডিও" else "অডিও"} • ${MediaUtils.formatTimeBn(log.timestamp)}$durationPart",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (allowed && targetUser != null) {
                        IconButton(onClick = { onStartCall(targetUser, log.callType == "video") }) {
                            Icon(
                                imageVector = if (log.callType == "video") Icons.Filled.Videocam else Icons.Filled.Call,
                                contentDescription = "পুনরায় কল করুন",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    } else {
                        IconButton(onClick = { onToast("ওনার বা অ্যাডমিনকে কল করা যাবে না।") }) {
                            Icon(Icons.Filled.Lock, contentDescription = "সীমাবদ্ধ", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                HorizontalDivider(color = LocalAlapColors.current.subtleDivider, thickness = 0.6.dp)
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text(
                "সরাসরি কল করুন",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (callableUsers.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) {
                    Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            "কল করার জন্য কোনো সাধারণ সদস্য এখনো পাওয়া যায়নি। ওনার বা অ্যাডমিনকে সরাসরি মেসেজ করুন।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(callableUsers, key = { "call_peer_${it.resolvedUid}" }) { peer ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BadgeAvatar(name = peer.displayName, photoUrl = peer.photoUrl, badge = peer.effectiveBadge(), size = 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(peer.displayName.ifBlank { "সদস্য" }, style = MaterialTheme.typography.titleMedium)
                        VerifiedBadgeIcon(peer.effectiveBadge(), size = 15.dp)
                    }
                    IconButton(onClick = { onStartCall(peer, false) }) {
                        Icon(Icons.Filled.Call, contentDescription = "অডিও কল", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { onStartCall(peer, true) }) {
                        Icon(Icons.Filled.Videocam, contentDescription = "ভিডিও কল", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                HorizontalDivider(color = LocalAlapColors.current.subtleDivider, thickness = 0.6.dp)
            }
        }
    }
}
