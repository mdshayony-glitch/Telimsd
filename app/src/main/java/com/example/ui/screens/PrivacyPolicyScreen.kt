package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.statusBarsPadding().padding(horizontal = 6.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("privacy_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "ফিরে যান")
                }
                Text("প্রাইভেসি পলিসি", style = MaterialTheme.typography.titleLarge)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                PolicySection(
                    icon = Icons.Filled.PhoneAndroid,
                    title = "১. লোকাল-ফার্স্ট স্টোরেজ",
                    body = "আপনার সমস্ত ব্যক্তিগত চ্যাট ইতিহাস, ভয়েস বার্তা, ছবি, স্ট্যাটাস এবং সাধারণ ওয়ার্ল্ড পোস্ট সরাসরি আপনার নিজের ফোনে সংরক্ষিত থাকে। আমাদের ক্লাউড সার্ভারে আপনার চ্যাট সংরক্ষণ করা হয় না।",
                )
            }
            item {
                PolicySection(
                    icon = Icons.Filled.CloudOff,
                    title = "২. ন্যূনতম মেটাডেটা ও ডেলিভারি কিউ",
                    body = "অ্যাকাউন্ট শনাক্তকরণ, ভেরিফায়েড ব্যাজ, সাবস্ক্রিপশন স্ট্যাটাস এবং রিয়েল-টাইম কল সিগন্যালিংয়ের জন্য শুধুমাত্র প্রয়োজনীয় মেটাডেটা Firebase-এ রাখা হয়। বার্তা পৌঁছে যাওয়ার সাথে সাথেই অস্থায়ী ডেলিভারি কিউ (temp_queue) থেকে মুছে ফেলা হয়।",
                )
            }
            item {
                PolicySection(
                    icon = Icons.Filled.VerifiedUser,
                    title = "৩. ডাটা বিক্রি করা হয় না",
                    body = "আমরা কখনোই ব্যবহারকারীর ব্যক্তিগত তথ্য, ইমেইল, অথবা চ্যাট কোনো তৃতীয় পক্ষের কাছে বিক্রি বা বিজ্ঞাপনের উদ্দেশ্যে শেয়ার করি না।",
                )
            }
            item {
                PolicySection(
                    icon = Icons.Filled.Block,
                    title = "৪. ব্লক ও অ্যাকাউন্ট নিয়ন্ত্রণ",
                    body = "আপনি যেকোনো সময় অন্য ব্যবহারকারীকে ব্লক করতে পারবেন, ক্যাশ পরিষ্কার করতে পারবেন এবং আপনার অ্যাকাউন্টের গোপনীয়তা (Last Seen, Online Status, Read Receipts) সম্পূর্ণভাবে নিয়ন্ত্রণ করতে পারবেন।",
                )
            }
        }
    }
}

@Composable
private fun PolicySection(icon: ImageVector, title: String, body: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(8.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
