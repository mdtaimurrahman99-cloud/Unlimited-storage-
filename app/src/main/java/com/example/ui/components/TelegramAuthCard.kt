package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.preferences.UserSettings
import com.example.ui.theme.CloudflareOrange
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.liquidGlass
import com.example.ui.viewmodel.TelegramOtpStep
import com.example.ui.viewmodel.TelegramOtpUiState

@Composable
fun TelegramAuthCard(
    settings: UserSettings,
    otpState: TelegramOtpUiState,
    onSendOtp: (
        countryCode: String,
        phone: String,
        apiId: String,
        apiHash: String,
        storageTarget: String,
        accountName: String
    ) -> Unit,
    onVerifyOtp: (String) -> Unit,
    onResendOtp: () -> Unit,
    onEditPhone: () -> Unit,
    onSwitchStorageTarget: (String) -> Unit,
    onLogoutTelegram: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassSurfaceCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .liquidGlass(
                                shape = RoundedCornerShape(12.dp),
                                isSelected = true,
                                selectedBorderColor = if (settings.telegramSessionConnected) EmeraldTertiary else TelegramBlue
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (settings.telegramSessionConnected) Icons.Rounded.VerifiedUser else Icons.Rounded.PhoneAndroid,
                            contentDescription = null,
                            tint = if (settings.telegramSessionConnected) EmeraldTertiary else TelegramBlue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Telegram Account & OTP Login",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (settings.telegramSessionConnected) {
                                "Connected • ${settings.telegramStorageTarget}"
                            } else {
                                "Phone + 5-digit OTP authentication"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (settings.telegramSessionConnected) EmeraldTertiary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = if (settings.telegramSessionConnected) "CONNECTED" else otpState.step.name,
                label = "telegram_otp_transition"
            ) { mode ->
                when (mode) {
                    "CONNECTED" -> {
                        TelegramConnectedBadge(
                            settings = settings,
                            onSwitchTarget = onSwitchStorageTarget,
                            onLogout = onLogoutTelegram
                        )
                    }

                    TelegramOtpStep.OTP_VERIFY.name -> {
                        TelegramOtpVerifyStep(
                            otpState = otpState,
                            onVerify = onVerifyOtp,
                            onResend = onResendOtp,
                            onEditPhone = onEditPhone
                        )
                    }

                    else -> {
                        TelegramPhoneEntryStep(
                            initialCountryCode = settings.telegramCountryCode.ifBlank { otpState.countryCode },
                            initialPhone = settings.telegramPhoneNumber.ifBlank { otpState.phoneNumber },
                            initialApiId = settings.telegramApiId.ifBlank { otpState.apiId },
                            initialApiHash = settings.telegramApiHash.ifBlank { otpState.apiHash },
                            initialTarget = settings.telegramStorageTarget.ifBlank { otpState.storageTarget },
                            initialName = otpState.accountName.ifBlank { "Telegram User" },
                            error = otpState.error,
                            onSendOtp = onSendOtp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TelegramPhoneEntryStep(
    initialCountryCode: String,
    initialPhone: String,
    initialApiId: String,
    initialApiHash: String,
    initialTarget: String,
    initialName: String,
    error: String?,
    onSendOtp: (String, String, String, String, String, String) -> Unit
) {
    var countryCode by remember(initialCountryCode) { mutableStateOf(initialCountryCode) }
    var phone by remember(initialPhone) { mutableStateOf(initialPhone) }
    var accountName by remember(initialName) { mutableStateOf(initialName) }
    var apiId by remember(initialApiId) { mutableStateOf(initialApiId) }
    var apiHash by remember(initialApiHash) { mutableStateOf(initialApiHash) }
    var storageTarget by remember(initialTarget) { mutableStateOf(initialTarget) }
    var showApiFields by remember { mutableStateOf(initialApiId.isNotBlank() || initialApiHash.isNotBlank()) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("+880" to "BD +880", "+1" to "US +1", "+44" to "UK +44", "+91" to "IN +91", "+971" to "AE +971").forEach { (code, label) ->
                FilterChip(
                    selected = countryCode == code,
                    onClick = { countryCode = code },
                    label = { Text(label) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = countryCode,
                onValueChange = { countryCode = it.take(6) },
                label = { Text("Code") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier
                    .width(96.dp)
                    .testTag("telegram_country_code_input")
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Phone Number") },
                placeholder = { Text("1712345678") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier
                    .weight(1f)
                    .testTag("telegram_phone_input")
            )
        }

        OutlinedTextField(
            value = accountName,
            onValueChange = { accountName = it },
            label = { Text("Account Label") },
            placeholder = { Text("My Telegram Drive") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = "Storage Destination",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Saved Messages", "Cloud Bucket Channel").forEach { target ->
                FilterChip(
                    selected = storageTarget == target,
                    onClick = { storageTarget = target },
                    label = { Text(target) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        TextButton(
            onClick = { showApiFields = !showApiFields }
        ) {
            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Optional Telegram API ID & API Hash")
            Spacer(Modifier.width(4.dp))
            Icon(if (showApiFields) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
        }

        AnimatedVisibility(visible = showApiFields) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = apiId,
                    onValueChange = { apiId = it.filter { ch -> ch.isDigit() } },
                    label = { Text("API ID (Optional)") },
                    placeholder = { Text("e.g. 20401928") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiHash,
                    onValueChange = { apiHash = it.trim() },
                    label = { Text("API Hash (Optional)") },
                    placeholder = { Text("32-char hex hash") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (!error.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        Button(
            onClick = { onSendOtp(countryCode, phone, apiId, apiHash, storageTarget, accountName) },
            colors = ButtonDefaults.buttonColors(
                containerColor = TelegramBlue,
                contentColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("telegram_send_otp_button")
        ) {
            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text("Send OTP", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TelegramOtpVerifyStep(
    otpState: TelegramOtpUiState,
    onVerify: (String) -> Unit,
    onResend: () -> Unit,
    onEditPhone: () -> Unit
) {
    var otpCode by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Enter 5-digit OTP sent to",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${otpState.countryCode} ${otpState.phoneNumber}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            TextButton(onClick = onEditPhone) {
                Text("Change")
            }
        }

        // 5-Digit Segmented OTP Input
        BasicTextField(
            value = otpCode,
            onValueChange = { next ->
                val digits = next.filter { it.isDigit() }.take(5)
                otpCode = digits
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("telegram_otp_input"),
            decorationBox = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    repeat(5) { idx ->
                        val ch = otpCode.getOrNull(idx)?.toString() ?: ""
                        val focused = otpCode.length == idx || (otpCode.length == 5 && idx == 4)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .liquidGlass(
                                    shape = RoundedCornerShape(14.dp),
                                    isSelected = focused,
                                    selectedBorderColor = TelegramBlue
                                )
                                .border(
                                    width = if (focused) 1.5.dp else 0.dp,
                                    color = if (focused) TelegramBlue else Color.Transparent,
                                    shape = RoundedCornerShape(14.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = ch,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        )

        // Demo OTP Helper + Timer + Resend Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CloudflareOrange.copy(alpha = 0.16f),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { otpCode = otpState.demoCode }
                    .testTag("telegram_demo_otp_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = CloudflareOrange,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Demo OTP: ${otpState.demoCode}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CloudflareOrange,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (otpState.countdownSeconds > 0) {
                    Text(
                        text = "00:%02d".format(otpState.countdownSeconds),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(4.dp))
                }
                TextButton(
                    onClick = onResend,
                    enabled = otpState.countdownSeconds == 0,
                    modifier = Modifier.testTag("telegram_resend_otp_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Resend")
                }
            }
        }

        if (!otpState.error.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = otpState.error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        Button(
            onClick = { onVerify(otpCode) },
            colors = ButtonDefaults.buttonColors(
                containerColor = TelegramBlue,
                contentColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("telegram_verify_otp_button")
        ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Verify & Connect", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TelegramConnectedBadge(
    settings: UserSettings,
    onSwitchTarget: (String) -> Unit,
    onLogout: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(18.dp),
                    isSelected = true,
                    selectedBorderColor = EmeraldTertiary
                )
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(TelegramBlue.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = settings.telegramAccountName.firstOrNull()?.uppercase() ?: "T",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TelegramBlue
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = settings.telegramAccountName.ifBlank { "Telegram User" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = settings.formattedTelegramPhone,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    MiniBadge(
                        text = settings.telegramStorageTarget,
                        bg = EmeraldTertiary.copy(alpha = 0.22f),
                        fg = EmeraldTertiary
                    )
                    if (settings.telegramApiId.isNotBlank()) {
                        MiniBadge(
                            text = "API ${settings.telegramApiId}",
                            bg = TelegramBlue.copy(alpha = 0.22f),
                            fg = TelegramBlue
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Saved Messages", "Cloud Bucket Channel").forEach { target ->
                FilterChip(
                    selected = settings.telegramStorageTarget == target,
                    onClick = { onSwitchTarget(target) },
                    label = { Text(target, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        OutlinedButton(
            onClick = onLogout,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("telegram_logout_button")
        ) {
            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Switch Account / Logout")
        }
    }
}
