package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.LocalStatus
import com.example.data.media.MediaUtils
import com.example.data.model.BadgeTier
import com.example.data.model.UserProfile
import com.example.ui.components.BadgeAvatar
import com.example.ui.components.VerifiedBadgeIcon

@Composable
fun StatusTab(
    me: UserProfile?,
    statuses: List<LocalStatus>,
    onPostTextStatus: (String, String) -> Unit,
    onPostPhotoStatus: (android.net.Uri, String) -> Unit,
) {
    var showTextComposer by remember { mutableStateOf(false) }
    var textDraft by remember { mutableStateOf("") }
    var selectedHex by remember { mutableStateOf("#00695C") }
    var viewingStatus by remember { mutableStateOf<LocalStatus?>(null) }

    val colorChoices = remember {
        listOf("#00695C", "#1565C0", "#6A1B9A", "#C62828", "#EF6C00")
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPostPhotoStatus(uri, "")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("status_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        BadgeAvatar(
                            name = me?.displayName ?: "আমি",
                            photoUrl = me?.photoUrl,
                            badge = me?.effectiveBadge() ?: BadgeTier.NONE,
                            size = 52.dp,
                        )
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("আমার স্ট্যাটাস", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "২৪ ঘণ্টা পর স্বয়ংক্রিয়ভাবে মুছে যাবে",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = { showTextComposer = true },
                        modifier = Modifier.testTag("add_text_status_button"),
                    ) {
                        Icon(Icons.Filled.TextFields, contentDescription = "লেখার স্ট্যাটাস")
                    }
                    IconButton(
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.testTag("add_photo_status_button"),
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = "ছবির স্ট্যাটাস")
                    }
                }
            }
        }

        if (statuses.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("এখনো কোনো সক্রিয় স্ট্যাটাস নেই", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "উপরের বাটন থেকে আপনার ২৪ ঘণ্টার টেক্সট বা ছবির স্ট্যাটাস শেয়ার করুন।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        } else {
            item {
                Text(
                    "সাম্প্রতিক স্ট্যাটাস",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(statuses, key = { it.statusId }) { st ->
                val badge = BadgeTier.fromKey(st.authorBadge)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewingStatus = st },
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BadgeAvatar(name = st.authorName, photoUrl = null, badge = badge, size = 46.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(st.authorName, style = MaterialTheme.typography.titleMedium)
                                VerifiedBadgeIcon(badge, size = 15.dp)
                            }
                            Text(
                                text = if (st.imageBase64 != null) "📷 ছবির স্ট্যাটাস • ${MediaUtils.formatTimeBn(st.createdAtMillis)}"
                                else "${st.text.take(40)} • ${MediaUtils.formatTimeBn(st.createdAtMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showTextComposer) {
        AlertDialog(
            onDismissRequest = { showTextComposer = false },
            title = { Text("নতুন টেক্সট স্ট্যাটাস") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = textDraft,
                        onValueChange = { if (it.length <= 240) textDraft = it },
                        placeholder = { Text("আপনার মনে কী চলছে?") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        colorChoices.forEach { hex ->
                            val c = Color(android.graphics.Color.parseColor(hex))
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(
                                        width = if (hex == selectedHex) 3.dp else 1.dp,
                                        color = if (hex == selectedHex) Color.White else Color.Gray,
                                        shape = CircleShape,
                                    )
                                    .clickable { selectedHex = hex },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onPostTextStatus(textDraft, selectedHex)
                        textDraft = ""
                        showTextComposer = false
                    },
                    enabled = textDraft.isNotBlank(),
                ) {
                    Text("প্রকাশ করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTextComposer = false }) { Text("বাতিল") }
            },
        )
    }

    viewingStatus?.let { st ->
        Dialog(
            onDismissRequest = { viewingStatus = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            val bg = try {
                Color(android.graphics.Color.parseColor(st.bgColorHex))
            } catch (_: Exception) {
                MaterialTheme.colorScheme.primary
            }
            val bmp = remember(st.imageBase64) { MediaUtils.decodeBase64ToImageBitmap(st.imageBase64) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (bmp != null) Color.Black else bg)
                    .clickable { viewingStatus = null },
            ) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = "স্ট্যাটাস ছবি",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = st.text,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.Center).padding(32.dp),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(st.authorName, color = Color.White, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { viewingStatus = null }) {
                        Icon(Icons.Filled.Close, contentDescription = "বন্ধ করুন", tint = Color.White)
                    }
                }
            }
        }
    }
}
