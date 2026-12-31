package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.media.MediaUtils
import com.example.data.model.AppConfig
import com.example.data.model.BadgeTier
import com.example.data.model.PaymentRequest
import com.example.data.model.SubscriptionPlan
import com.example.ui.components.VerifiedBadgeIcon
import com.example.ui.components.badgeAccentColor
import com.example.ui.theme.BkashPink
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldMid
import com.example.ui.theme.GoldTextDark
import com.example.ui.theme.NagadOrange
import com.example.ui.theme.StatusOnline

@Composable
fun SubscriptionScreen(
    appConfig: AppConfig,
    plans: List<SubscriptionPlan>,
    myPayments: List<PaymentRequest>,
    currentBadge: BadgeTier,
    onBack: () -> Unit,
    onSubmitPayment: (SubscriptionPlan, Int, String, String, String, (Boolean, String) -> Unit) -> Unit,
    onToast: (String) -> Unit,
) {
    BackHandler { onBack() }
    val clipboard = LocalClipboardManager.current

    var selectedPlanId by remember(plans) { mutableStateOf(plans.firstOrNull()?.id) }
    var selectedDays by remember { mutableIntStateOf(30) }
    var method by remember { mutableStateOf("bkash") }
    var trxId by remember { mutableStateOf("") }
    var senderNumber by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }

    val selectedPlan = plans.firstOrNull { it.id == selectedPlanId } ?: plans.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Golden Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(GoldLight, GoldMid, GoldDeep)))
                .statusBarsPadding()
                .padding(horizontal = 6.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("subscription_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "ফিরে যান", tint = GoldTextDark)
                }
                Icon(Icons.Filled.WorkspacePremium, null, tint = GoldTextDark, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        "সাবস্ক্রিপশন ও ভেরিফায়েড ব্যাজ",
                        style = MaterialTheme.typography.titleLarge,
                        color = GoldTextDark,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "বর্তমান ব্যাজ: ${currentBadge.labelBn}",
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldTextDark.copy(alpha = 0.85f),
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (plans.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(22.dp)) {
                            Text("প্ল্যান লোড হচ্ছে", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "অ্যাডমিন প্যানেল থেকে সক্রিয় সাবস্ক্রিপশন প্ল্যান যুক্ত করা হলে এখানে সরাসরি প্রদর্শিত হবে।",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                // Duration selector
                item {
                    Text("মেয়াদ নির্বাচন করুন", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(7, 15, 30, 90).forEach { days ->
                            FilterChip(
                                selected = selectedDays == days,
                                onClick = { selectedDays = days },
                                label = { Text("${MediaUtils.toBengaliDigits(days.toString())} দিন", maxLines = 1) },
                            )
                        }
                    }
                }

                // Plan Cards
                items(plans, key = { it.id }) { plan ->
                    val tier = BadgeTier.fromKey(plan.badge)
                    val accent = badgeAccentColor(tier)
                    val selected = plan.id == selectedPlan?.id
                    val price = plan.priceFor(selectedDays)

                    Surface(
                        onClick = { selectedPlanId = plan.id },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        tonalElevation = if (selected) 3.dp else 1.dp,
                        modifier = Modifier.fillMaxWidth().testTag("plan_card_${plan.id}"),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                VerifiedBadgeIcon(tier, size = 24.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(plan.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                Text(
                                    text = "৳ ${MediaUtils.toBengaliDigits(price.toInt().toString())}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = accent,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            if (!plan.storageLabel.isNullOrBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "ফাইল সীমা: ${plan.storageLabel} • পিনকৃত চ্যাট: ${MediaUtils.toBengaliDigits(plan.pinnedChatsLimit.toString())}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (plan.perks.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                plan.perks.forEach { perk ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(vertical = 2.dp),
                                    ) {
                                        Icon(Icons.Filled.CheckCircle, null, tint = accent, modifier = Modifier.size(16.dp))
                                        Text(perk, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }

                // Copyable bKash / Nagad Numbers
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("পেমেন্ট নম্বর (Send Money)", style = MaterialTheme.typography.titleMedium)
                            PaymentNumberRow(
                                label = "বিকাশ",
                                number = appConfig.bkashNumber,
                                color = BkashPink,
                                onCopy = { num ->
                                    clipboard.setText(AnnotatedString(num))
                                    onToast("বিকাশ নম্বর কপি হয়েছে")
                                },
                            )
                            PaymentNumberRow(
                                label = "নগদ",
                                number = appConfig.nagadNumber,
                                color = NagadOrange,
                                onCopy = { num ->
                                    clipboard.setText(AnnotatedString(num))
                                    onToast("নগদ নম্বর কপি হয়েছে")
                                },
                            )
                        }
                    }
                }

                // TrxID Form
                if (selectedPlan != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("TrxID যাচাই অনুরোধ পাঠান", style = MaterialTheme.typography.titleMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = method == "bkash",
                                        onClick = { method = "bkash" },
                                        label = { Text("বিকাশ") },
                                    )
                                    FilterChip(
                                        selected = method == "nagad",
                                        onClick = { method = "nagad" },
                                        label = { Text("নগদ") },
                                    )
                                }
                                OutlinedTextField(
                                    value = senderNumber,
                                    onValueChange = { senderNumber = it },
                                    label = { Text("প্রেরকের নম্বর (ঐচ্ছিক)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = trxId,
                                    onValueChange = { trxId = it },
                                    label = { Text("Transaction ID (TrxID)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("trx_id_input"),
                                )
                                Button(
                                    onClick = {
                                        submitting = true
                                        onSubmitPayment(
                                            selectedPlan,
                                            selectedDays,
                                            method,
                                            trxId,
                                            senderNumber,
                                        ) { ok, msg ->
                                            submitting = false
                                            onToast(msg)
                                            if (ok) {
                                                trxId = ""
                                                senderNumber = ""
                                            }
                                        }
                                    },
                                    enabled = !submitting && trxId.trim().length >= 4,
                                    colors = ButtonDefaults.buttonColors(containerColor = GoldDeep, contentColor = Color.White),
                                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("submit_trx_button"),
                                ) {
                                    Text(if (submitting) "পাঠানো হচ্ছে..." else "অনুরোধ জমা দিন")
                                }
                            }
                        }
                    }
                }
            }

            if (myPayments.isNotEmpty()) {
                item {
                    Text("আমার পেমেন্ট অনুরোধসমূহ", style = MaterialTheme.typography.titleMedium)
                }
                items(myPayments, key = { it.id }) { p ->
                    val statusColor = when (p.status) {
                        "approved" -> StatusOnline
                        "rejected" -> MaterialTheme.colorScheme.error
                        else -> GoldDeep
                    }
                    val statusBn = when (p.status) {
                        "approved" -> "অনুমোদিত"
                        "rejected" -> "প্রত্যাখ্যাত"
                        else -> "অপেক্ষমান"
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("TrxID: ${p.trxId}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${p.method.uppercase()} • ৳${MediaUtils.toBengaliDigits(p.amount.toInt().toString())} • ${MediaUtils.toBengaliDigits(p.durationDays.toString())} দিন",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = statusColor.copy(alpha = 0.14f),
                            ) {
                                Text(
                                    statusBn,
                                    color = statusColor,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentNumberRow(
    label: String,
    number: String?,
    color: Color,
    onCopy: (String) -> Unit,
) {
    val value = number?.takeIf { it.isNotBlank() } ?: "নির্ধারিত হয়নি"
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.08f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, color = color, fontWeight = FontWeight.Bold, modifier = Modifier.width(56.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (!number.isNullOrBlank()) {
                IconButton(onClick = { onCopy(number) }) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "কপি করুন", tint = color)
                }
            }
        }
    }
}
