package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.unit.dp
import com.example.data.local.LocalWorldComment
import com.example.data.local.LocalWorldPost
import com.example.data.media.MediaUtils
import com.example.data.model.BadgeTier
import com.example.data.model.OfficialPostComment
import com.example.data.model.OfficialWorldPost
import com.example.data.model.UserProfile
import com.example.ui.components.BadgeAvatar
import com.example.ui.components.VerifiedBadgeIcon
import com.example.ui.theme.BadgeOwnerGold
import com.example.ui.theme.BadgeVipRed
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorldFeedTab(
    me: UserProfile?,
    officialPosts: List<OfficialWorldPost>,
    localPosts: List<LocalWorldPost>,
    localComments: List<LocalWorldComment>,
    onCreatePost: (String, Uri?, Boolean) -> Unit,
    onToggleOfficialLike: (OfficialWorldPost) -> Unit,
    onObserveOfficialComments: (String) -> Flow<List<OfficialPostComment>>,
    onAddOfficialComment: (String, String) -> Unit,
    onToggleLocalLike: (LocalWorldPost) -> Unit,
    onAddLocalComment: (String, String) -> Unit,
) {
    var draftText by remember { mutableStateOf("") }
    var draftImageUri by remember { mutableStateOf<Uri?>(null) }
    var pinOfficial by remember { mutableStateOf(false) }

    var activeOfficialPostId by remember { mutableStateOf<String?>(null) }
    var activeLocalPostId by remember { mutableStateOf<String?>(null) }
    var commentDraft by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        draftImageUri = uri
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("world_feed_list"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Post Composer Card
        item(key = "world_composer") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BadgeAvatar(
                            name = me?.displayName ?: "আমি",
                            photoUrl = me?.photoUrl,
                            badge = me?.effectiveBadge() ?: BadgeTier.NONE,
                            size = 40.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ওয়ার্ল্ড ফিডে লিখুন", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (me?.isStaff == true) "অফিসিয়াল পোস্ট • সবার কাছে পৌঁছাবে"
                                else "ফোনে সেভ • আপনার ডিভাইসে সংরক্ষিত থাকবে",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { if (it.length <= 2000) draftText = it },
                        placeholder = { Text("আজকের ভাবনা শেয়ার করুন...") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("world_post_input"),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) {
                            Icon(Icons.Filled.Image, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (draftImageUri != null) "ছবি যুক্ত" else "ছবি")
                        }
                        if (me?.isStaff == true) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = pinOfficial, onCheckedChange = { pinOfficial = it })
                                Text("পিন", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Button(
                            onClick = {
                                onCreatePost(draftText, draftImageUri, pinOfficial)
                                draftText = ""
                                draftImageUri = null
                                pinOfficial = false
                            },
                            enabled = draftText.isNotBlank() || draftImageUri != null,
                            modifier = Modifier.testTag("world_post_submit_button"),
                        ) {
                            Text("পোস্ট")
                        }
                    }
                }
            }
        }

        // Official Firebase Posts
        if (officialPosts.isNotEmpty()) {
            item(key = "hdr_official") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Icon(Icons.Filled.Public, null, tint = BadgeOwnerGold, modifier = Modifier.size(18.dp))
                    Text("অফিসিয়াল ঘোষণা ও পোস্ট", style = MaterialTheme.typography.labelLarge)
                }
            }
            items(officialPosts, key = { "off_${it.id}" }) { post ->
                val badge = BadgeTier.fromKey(post.authorBadge)
                val likedByMe = me?.resolvedUid?.let { it in post.likedBy } == true
                WorldPostCard(
                    authorName = post.authorName,
                    authorPhoto = post.authorPhoto,
                    badge = badge,
                    tagLabel = if (post.pinned) "পিনকৃত অফিসিয়াল" else "অফিসিয়াল",
                    isPinned = post.pinned,
                    content = post.content,
                    imageBase64 = post.imageBase64,
                    timestampMillis = post.createdAt?.toDate()?.time ?: 0L,
                    likesCount = post.likesCount.toInt(),
                    commentsCount = post.commentsCount.toInt(),
                    likedByMe = likedByMe,
                    onLikeClick = { onToggleOfficialLike(post) },
                    onCommentClick = { activeOfficialPostId = post.id },
                )
            }
        }

        // Regular Local Posts saved on device
        if (localPosts.isNotEmpty()) {
            item(key = "hdr_local") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Icon(Icons.Filled.PhoneAndroid, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text("আমার ফোনে সেভ করা পোস্ট", style = MaterialTheme.typography.labelLarge)
                }
            }
            items(localPosts, key = { "loc_${it.postId}" }) { post ->
                val cCount = localComments.count { it.postId == post.postId }
                WorldPostCard(
                    authorName = post.authorName,
                    authorPhoto = post.authorPhoto,
                    badge = BadgeTier.fromKey(post.authorBadge),
                    tagLabel = "ফোনে সেভ",
                    isPinned = false,
                    content = post.content,
                    imageBase64 = post.imageBase64,
                    timestampMillis = post.createdAtMillis,
                    likesCount = post.likesCount,
                    commentsCount = cCount,
                    likedByMe = post.likedByMe,
                    onLikeClick = { onToggleLocalLike(post) },
                    onCommentClick = { activeLocalPostId = post.postId },
                )
            }
        }

        if (officialPosts.isEmpty() && localPosts.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Filled.Public, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("ওয়ার্ল্ড ফিড এখনো ফাঁকা", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "প্রথম পোস্টটি লিখে আপনার মতামত শেয়ার করুন।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    // Comments Sheet for Official Post
    activeOfficialPostId?.let { postId ->
        val commentsFlow = remember(postId) { onObserveOfficialComments(postId) }
        val comments by commentsFlow.collectAsState(initial = emptyList())
        ModalBottomSheet(onDismissRequest = { activeOfficialPostId = null; commentDraft = "" }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
            ) {
                Text("কমেন্ট সমূহ", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 10.dp))
                if (comments.isEmpty()) {
                    Text(
                        "এখনো কোনো কমেন্ট নেই। প্রথম কমেন্ট করুন।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().height(220.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(comments, key = { it.id }) { c ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(c.authorName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                        VerifiedBadgeIcon(BadgeTier.fromKey(c.authorBadge), size = 14.dp)
                                    }
                                    Text(c.text, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = commentDraft,
                        onValueChange = { commentDraft = it },
                        placeholder = { Text("কমেন্ট লিখুন...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = {
                        if (commentDraft.isNotBlank()) {
                            onAddOfficialComment(postId, commentDraft)
                            commentDraft = ""
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "পাঠান")
                    }
                }
            }
        }
    }

    // Comments Sheet for Local Post
    activeLocalPostId?.let { postId ->
        val comments = localComments.filter { it.postId == postId }
        ModalBottomSheet(onDismissRequest = { activeLocalPostId = null; commentDraft = "" }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
            ) {
                Text("কমেন্ট সমূহ (ফোনে সেভ)", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 10.dp))
                if (comments.isEmpty()) {
                    Text(
                        "এখনো কোনো কমেন্ট নেই।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().height(220.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(comments, key = { it.commentId }) { c ->
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(c.authorName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                    VerifiedBadgeIcon(BadgeTier.fromKey(c.authorBadge), size = 14.dp)
                                }
                                Text(c.text, style = MaterialTheme.typography.bodyMedium)
                            }
                            HorizontalDivider(thickness = 0.5.dp)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = commentDraft,
                        onValueChange = { commentDraft = it },
                        placeholder = { Text("কমেন্ট লিখুন...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = {
                        if (commentDraft.isNotBlank()) {
                            onAddLocalComment(postId, commentDraft)
                            commentDraft = ""
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "পাঠান")
                    }
                }
            }
        }
    }
}

@Composable
private fun WorldPostCard(
    authorName: String,
    authorPhoto: String?,
    badge: BadgeTier,
    tagLabel: String,
    isPinned: Boolean,
    content: String,
    imageBase64: String?,
    timestampMillis: Long,
    likesCount: Int,
    commentsCount: Int,
    likedByMe: Boolean,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
) {
    val bmp = remember(imageBase64) { MediaUtils.decodeBase64ToImageBitmap(imageBase64) }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BadgeAvatar(name = authorName, photoUrl = authorPhoto, badge = badge, size = 40.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(authorName, style = MaterialTheme.typography.titleMedium)
                        VerifiedBadgeIcon(badge, size = 16.dp)
                    }
                    Text(
                        text = if (timestampMillis > 0L) "$tagLabel • ${MediaUtils.formatDateBn(timestampMillis)}" else tagLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (isPinned) {
                    Icon(Icons.Filled.PushPin, contentDescription = "পিনকৃত", tint = BadgeOwnerGold, modifier = Modifier.size(18.dp))
                }
            }
            if (content.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(content, style = MaterialTheme.typography.bodyLarge)
            }
            if (bmp != null) {
                Spacer(Modifier.height(10.dp))
                Image(
                    bitmap = bmp,
                    contentDescription = "পোস্টের ছবি",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(12.dp)),
                )
            }
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(thickness = 0.5.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                TextButton(onClick = onLikeClick) {
                    Icon(
                        imageVector = if (likedByMe) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "লাইক",
                        tint = if (likedByMe) BadgeVipRed else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("লাইক (${MediaUtils.toBengaliDigits(likesCount.toString())})")
                }
                TextButton(onClick = onCommentClick) {
                    Icon(Icons.Filled.ChatBubbleOutline, contentDescription = "কমেন্ট", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("কমেন্ট (${MediaUtils.toBengaliDigits(commentsCount.toString())})")
                }
            }
        }
    }
}
