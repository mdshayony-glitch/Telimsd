package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettingsState
import com.example.data.media.MediaUtils
import com.example.data.model.BadgeTier
import com.example.data.model.UserPrivateInfo
import com.example.data.model.UserProfile
import com.example.ui.components.AlapConfirmDialog
import com.example.ui.components.BadgeAvatar
import com.example.ui.components.GoldenProPillButton
import com.example.ui.components.VerifiedBadgeIcon
import com.example.ui.theme.LocalAlapColors

@Composable
fun SettingsTab(
    me: UserProfile?,
    privateInfo: UserPrivateInfo?,
    settings: AppSettingsState,
    storageBytes: Long,
    onUpdateProfile: (String, String) -> Unit,
    onUpdatePrivacy: (Boolean, Boolean, Boolean, Boolean) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onSelectWallpaper: (String) -> Unit,
    onSelectFontSize: (String) -> Unit,
    onToggleAppLock: (Boolean, String?) -> Unit,
    onToggleAutoWifi: (Boolean) -> Unit,
    onToggleAutoMobile: (Boolean) -> Unit,
    onToggleMsgSound: (Boolean) -> Unit,
    onToggleCallRing: (Boolean) -> Unit,
    onToggleVibration: (Boolean) -> Unit,
    onClearCache: () -> Unit,
    onMessageSupport: () -> Unit,
    onOpenSubscription: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onLogout: () -> Unit,
) {
    val badge = me?.effectiveBadge() ?: BadgeTier.NONE
    var showProfileEditor by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    var nameDraft by remember(me) { mutableStateOf(me?.displayName.orEmpty()) }
    var bioDraft by remember(me) { mutableStateOf(me?.bio.orEmpty()) }
    var pinDraft by remember { mutableStateOf("") }

    val divider = LocalAlapColors.current.subtleDivider

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("settings_list"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Profile Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BadgeAvatar(
                            name = me?.displayName ?: "আমি",
                            photoUrl = me?.photoUrl,
                            badge = badge,
                            size = 62.dp,
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(me?.displayName.orEmpty().ifBlank { "সদস্য" }, style = MaterialTheme.typography.titleLarge)
                                VerifiedBadgeIcon(badge, size = 20.dp)
                            }
                            Text(
                                text = me?.bio?.takeIf { it.isNotBlank() } ?: "Teli MS ব্যবহার করছি",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(4.dp))
                            val exp = me?.subscriptionExpiry?.toDate()?.time
                            Text(
                                text = if (exp != null && badge in setOf(BadgeTier.BLUE, BadgeTier.YELLOW, BadgeTier.RED))
                                    "${badge.labelBn} • মেয়াদ: ${MediaUtils.formatDateBn(exp)}"
                                else badge.labelBn,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(onClick = { showProfileEditor = true }) {
                            Icon(Icons.Filled.Edit, contentDescription = "প্রোফাইল সম্পাদনা")
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    GoldenProPillButton(
                        label = "👑 প্রো / ব্যাজ নবায়ন করুন",
                        onClick = onOpenSubscription,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // 2. Account & Security
        item {
            SettingsCard(title = "অ্যাকাউন্ট ও নিরাপত্তা", icon = Icons.Filled.Security) {
                SettingsInfoRow("ইমেইল", privateInfo?.email ?: "যুক্ত নেই")
                HorizontalDivider(color = divider, thickness = 0.6.dp)
                SettingsToggleRow(
                    title = "অ্যাপ লক (পিন)",
                    subtitle = "অ্যাপ খোলার সময় পিন চাইবে",
                    checked = settings.appLockEnabled,
                    onCheckedChange = { enable ->
                        if (enable) showPinDialog = true else onToggleAppLock(false, null)
                    },
                )
                HorizontalDivider(color = divider, thickness = 0.6.dp)
                SettingsInfoRow(
                    "ব্লক করা ব্যবহারকারী",
                    "${MediaUtils.toBengaliDigits((privateInfo?.blockedUsers?.size ?: 0).toString())} জন",
                )
            }
        }

        // 3. Privacy
        item {
            SettingsCard(title = "প্রাইভেসি", icon = Icons.Filled.PrivacyTip) {
                val ls = me?.privacyLastSeen != false
                val onl = me?.privacyOnline != false
                val ph = me?.privacyPhoto != false
                val rr = me?.privacyReadReceipts != false
                SettingsToggleRow("সর্বশেষ দেখা (Last Seen)", "অন্যদের দেখান", ls) {
                    onUpdatePrivacy(it, onl, ph, rr)
                }
                HorizontalDivider(color = divider, thickness = 0.6.dp)
                SettingsToggleRow("অনলাইন স্ট্যাটাস", "সবুজ বিন্দু দেখান", onl) {
                    onUpdatePrivacy(ls, it, ph, rr)
                }
                HorizontalDivider(color = divider, thickness = 0.6.dp)
                SettingsToggleRow("প্রোফাইল ছবি", "সবার জন্য দৃশ্যমান", ph) {
                    onUpdatePrivacy(ls, onl, it, rr)
                }
                HorizontalDivider(color = divider, thickness = 0.6.dp)
                SettingsToggleRow("রিড রিসিপ্ট (নীল টিক)", "মেসেজ পড়লে নীল টিক পাঠান", rr) {
                    onUpdatePrivacy(ls, onl, ph, it)
                }
            }
        }

        // 4. Chat & Theme
        item {
            SettingsCard(title = "চ্যাট ও থিম", icon = Icons.Filled.DarkMode) {
                SettingsToggleRow("ডার্ক মোড", "চোখের আরামের জন্য গাঢ় থিম", settings.darkMode, onToggleDarkMode)
                HorizontalDivider(color = divider, thickness = 0.6.dp)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.Wallpaper, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text("ওয়ালপেপার", style = MaterialTheme.typography.bodyLarge)
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("default" to "স্বাভাবিক", "emerald" to "এমেরাল্ড", "midnight" to "নাইট", "sand" to "বালুকা").forEach { (k, label) ->
                        FilterChip(
                            selected = settings.wallpaperKey == k,
                            onClick = { onSelectWallpaper(k) },
                            label = { Text(label, maxLines = 1) },
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.TextFields, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text("ফন্টের আকার", style = MaterialTheme.typography.bodyLarge)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("small" to "ছোট", "medium" to "মাঝারি", "large" to "বড়").forEach { (k, label) ->
                        FilterChip(
                            selected = settings.fontSizeKey == k,
                            onClick = { onSelectFontSize(k) },
                            label = { Text(label) },
                        )
                    }
                }
            }
        }

        // 5. Storage & Data
        item {
            SettingsCard(title = "স্টোরেজ ও ডাটা", icon = Icons.Filled.Storage) {
                SettingsInfoRow("ফোনে ব্যবহৃত লোকাল স্টোরেজ", MediaUtils.formatBytesBn(storageBytes))
                HorizontalDivider(color = divider, thickness = 0.6.dp)
                SettingsToggleRow("ওয়াই-ফাই অটো ডাউনলোড", "ছবি ও ভয়েস স্বয়ংক্রিয় সেভ", settings.autoDownloadWifi, onToggleAutoWifi)
                HorizontalDivider(color = divider, thickness = 0.6.dp)
                SettingsToggleRow("মোবাইল ডাটা অটো ডাউনলোড", "ডাটা ব্যবহার করে সেভ করুন", settings.autoDownloadMobile, onToggleAutoMobile)
                HorizontalDivider(color = divider, thickness = 0.6.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onClearCache() }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.CleaningServices, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("ক্যাশ পরিষ্কার করুন", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                }
            }
        }

        // 6. Notifications
        item {
            SettingsCard(title = "নোটিফিকেশন", icon = Icons.Filled.Notifications) {
                SettingsToggleRow("মেসেজ সাউন্ড", "নতুন বার্তায় শব্দ বাজবে", settings.messageSound, onToggleMsgSound)
                HorizontalDivider(color = divider, thickness = 0.6.dp)
                SettingsToggleRow("কল রিংটোন", "ইনকামিং কলে রিং বাজবে", settings.callRingtone, onToggleCallRing)
                HorizontalDivider(color = divider, thickness = 0.6.dp)
                SettingsToggleRow("ভাইব্রেশন", "কল ও বার্তায় ভাইব্রেশন", settings.vibrationEnabled, onToggleVibration)
            }
        }

        // 7. Support, Privacy Policy & Logout
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    SettingsActionRow(Icons.Filled.SupportAgent, "সাপোর্ট (ওনার / অ্যাডমিনকে মেসেজ)", onClick = onMessageSupport)
                    HorizontalDivider(color = divider, thickness = 0.6.dp)
                    SettingsActionRow(Icons.Filled.Policy, "প্রাইভেসি পলিসি", onClick = onOpenPrivacyPolicy)
                    HorizontalDivider(color = divider, thickness = 0.6.dp)
                    SettingsActionRow(
                        Icons.AutoMirrored.Filled.ExitToApp,
                        "লগআউট",
                        tint = MaterialTheme.colorScheme.error,
                        onClick = { showLogoutConfirm = true },
                    )
                }
            }
        }
    }

    if (showProfileEditor) {
        AlertDialog(
            onDismissRequest = { showProfileEditor = false },
            title = { Text("প্রোফাইল সম্পাদনা") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { if (it.length <= 80) nameDraft = it },
                        label = { Text("নাম") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = bioDraft,
                        onValueChange = { if (it.length <= 240) bioDraft = it },
                        label = { Text("পরিচিতি (Bio)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateProfile(nameDraft, bioDraft)
                    showProfileEditor = false
                }) { Text("সংরক্ষণ করুন") }
            },
            dismissButton = { TextButton(onClick = { showProfileEditor = false }) { Text("বাতিল") } },
        )
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("নতুন ৪ সংখ্যার পিন সেট করুন") },
            text = {
                OutlinedTextField(
                    value = pinDraft,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinDraft = it },
                    label = { Text("পিন") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onToggleAppLock(true, pinDraft)
                        pinDraft = ""
                        showPinDialog = false
                    },
                    enabled = pinDraft.length >= 4,
                ) { Text("চালু করুন") }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("বাতিল") } },
        )
    }

    if (showLogoutConfirm) {
        AlapConfirmDialog(
            title = "লগআউট করবেন?",
            message = "আপনার ফোনে সেভ থাকা চ্যাটগুলো এই ডিভাইসেই নিরাপদ থাকবে। আপনি আবার Google দিয়ে লগইন করতে পারবেন।",
            confirmText = "লগআউট",
            isDestructive = true,
            onConfirm = {
                showLogoutConfirm = false
                onLogout()
            },
            onDismiss = { showLogoutConfirm = false },
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(6.dp))
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge, color = tint, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
