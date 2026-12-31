package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.BadgeTier
import com.example.data.model.EmojiPacks
import com.example.ui.theme.BadgeAdminIndigo
import com.example.ui.theme.BadgeAdminPurple
import com.example.ui.theme.BadgeBlue
import com.example.ui.theme.BadgeBlueDeep
import com.example.ui.theme.BadgeGold
import com.example.ui.theme.BadgeGoldDeep
import com.example.ui.theme.BadgeOwnerAmber
import com.example.ui.theme.BadgeOwnerGold
import com.example.ui.theme.BadgeVipCrimson
import com.example.ui.theme.BadgeVipRed
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldMid
import com.example.ui.theme.GoldTextDark
import com.example.ui.theme.StatusOnline

fun badgeRingBrush(tier: BadgeTier): Brush = when (tier) {
    BadgeTier.BLUE -> Brush.linearGradient(listOf(BadgeBlue, BadgeBlueDeep))
    BadgeTier.YELLOW -> Brush.linearGradient(listOf(GoldLight, BadgeGold, BadgeGoldDeep))
    BadgeTier.RED -> Brush.linearGradient(listOf(BadgeVipRed, BadgeVipCrimson, Color(0xFFFF5252)))
    BadgeTier.ADMIN -> Brush.linearGradient(listOf(BadgeAdminPurple, BadgeAdminIndigo))
    BadgeTier.OWNER -> Brush.linearGradient(listOf(BadgeOwnerGold, GoldMid, BadgeOwnerAmber))
    BadgeTier.NONE -> Brush.linearGradient(listOf(Color(0xFFB0BEC5), Color(0xFF90A4AE)))
}

fun badgeAccentColor(tier: BadgeTier): Color = when (tier) {
    BadgeTier.BLUE -> BadgeBlue
    BadgeTier.YELLOW -> BadgeGold
    BadgeTier.RED -> BadgeVipRed
    BadgeTier.ADMIN -> BadgeAdminPurple
    BadgeTier.OWNER -> BadgeOwnerGold
    BadgeTier.NONE -> Color.Gray
}

@Composable
fun BadgeAvatar(
    name: String,
    photoUrl: String?,
    badge: BadgeTier,
    size: Dp = 50.dp,
    online: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val ringWidth = when (badge) {
        BadgeTier.OWNER, BadgeTier.RED, BadgeTier.ADMIN -> 3.dp
        BadgeTier.YELLOW, BadgeTier.BLUE -> 2.5.dp
        BadgeTier.NONE -> 1.5.dp
    }
    val initial = name.trim().firstOrNull()?.uppercase() ?: "আ"
    Box(modifier = modifier.size(size + 6.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (badge == BadgeTier.OWNER || badge == BadgeTier.RED) {
                        Modifier.shadow(elevation = 6.dp, shape = CircleShape, spotColor = badgeAccentColor(badge))
                    } else Modifier
                )
                .border(width = ringWidth, brush = badgeRingBrush(badge), shape = CircleShape)
                .padding(ringWidth + 2.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f),
                        )
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (!photoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = "$name এর প্রোফাইল ছবি",
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Text(
                    text = initial,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.4f).sp,
                )
            }
        }
        if (online) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(StatusOnline)
            )
        }
    }
}

@Composable
fun VerifiedBadgeIcon(
    tier: BadgeTier,
    size: Dp = 18.dp,
    modifier: Modifier = Modifier,
) {
    if (tier == BadgeTier.NONE) return
    when (tier) {
        BadgeTier.OWNER -> {
            Icon(
                imageVector = Icons.Filled.WorkspacePremium,
                contentDescription = "ওনার ব্যাজ",
                tint = BadgeOwnerGold,
                modifier = modifier.size(size),
            )
        }
        BadgeTier.ADMIN -> {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = "অ্যাডমিন ব্যাজ",
                tint = BadgeAdminPurple,
                modifier = modifier.size(size),
            )
        }
        BadgeTier.RED -> {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = "ভিআইপি শিল্ড ব্যাজ",
                tint = BadgeVipRed,
                modifier = modifier.size(size),
            )
        }
        BadgeTier.YELLOW -> {
            Icon(
                imageVector = Icons.Filled.Verified,
                contentDescription = "গোল্ড ভেরিফায়েড ব্যাজ",
                tint = BadgeGold,
                modifier = modifier.size(size),
            )
        }
        BadgeTier.BLUE -> {
            Icon(
                imageVector = Icons.Filled.Verified,
                contentDescription = "নরমাল ব্লু ভেরিফায়েড ব্যাজ",
                tint = BadgeBlue,
                modifier = modifier.size(size),
            )
        }
        BadgeTier.NONE -> Unit
    }
}

@Composable
fun GoldenProPillButton(
    label: String = "👑 প্রো",
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, GoldLight),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("golden_subscription_button")
            .shadow(4.dp, RoundedCornerShape(999.dp), spotColor = GoldMid),
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(listOf(GoldLight, GoldMid, GoldDeep))
                )
                .padding(horizontal = 14.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = GoldTextDark,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmojiPackPickerSheet(
    currentTier: BadgeTier,
    onDismiss: () -> Unit,
    onEmojiSelected: (String) -> Unit,
    onUpgradeClick: () -> Unit,
) {
    val packs = remember {
        listOf(
            Triple("free", "ফ্রি", EmojiPacks.free),
            Triple("blue", "ব্লু", EmojiPacks.blue),
            Triple("gold", "গোল্ড", EmojiPacks.gold),
            Triple("vip", "ভিআইপি", EmojiPacks.vip),
            Triple("staff", "স্টাফ", EmojiPacks.staff),
        )
    }
    var selectedPack by remember { mutableStateOf("free") }
    val activePack = packs.first { it.first == selectedPack }
    val unlocked = EmojiPacks.isPackUnlocked(selectedPack, currentTier)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "ইমোজি প্যাক সমূহ",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(packs) { (key, title, _) ->
                    val isUnlocked = EmojiPacks.isPackUnlocked(key, currentTier)
                    val isSelected = key == selectedPack
                    val bg by animateColorAsState(
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        label = "emoji_tab_bg",
                    )
                    Surface(
                        onClick = { selectedPack = key },
                        shape = RoundedCornerShape(999.dp),
                        color = bg,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (!isUnlocked) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "লক করা প্যাক",
                                    tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                            Text(
                                text = title,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            if (!unlocked) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "আনলক প্রয়োজন",
                            tint = GoldDeep,
                            modifier = Modifier.size(32.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "এই এক্সক্লুসিভ ইমোজি প্যাকটি আনলক করতে সাবস্ক্রিপশন আপগ্রেড করুন।",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(12.dp))
                        GoldenProPillButton(
                            label = "👑 প্রো আপগ্রেড করুন",
                            onClick = {
                                onDismiss()
                                onUpgradeClick()
                            },
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(6),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    modifier = Modifier.height(220.dp),
                ) {
                    items(activePack.third) { emoji ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onEmojiSelected(emoji) }
                                .padding(6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = emoji, fontSize = 26.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AlapConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    dismissText: String = "বাতিল",
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                ),
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(dismissText)
            }
        },
    )
}
