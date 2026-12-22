package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.os.Build
import android.view.WindowManager
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.ui.components.CreateNoteDialog
import com.example.ui.components.MiniBadge
import com.example.ui.components.categoryVisual
import com.example.ui.theme.LocalLiquidGlass
import com.example.ui.theme.PhotosGreen
import com.example.ui.theme.TelefyInk
import com.example.ui.utils.Formatters
import com.example.ui.viewmodel.DisplayFile
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.TelefyUiState
import com.example.ui.viewmodel.TelefyViewModel

private enum class BiometricMode {
    STRONG_OR_CREDENTIAL,
    WEAK_BIOMETRIC,
    UNAVAILABLE
}

private fun detectBiometricMode(context: Context): BiometricMode {
    val bm = BiometricManager.from(context)
    val strongAndCred = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
    } else {
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
    }
    if (bm.canAuthenticate(strongAndCred) == BiometricManager.BIOMETRIC_SUCCESS) {
        return BiometricMode.STRONG_OR_CREDENTIAL
    }
    if (bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS) {
        return BiometricMode.WEAK_BIOMETRIC
    }
    return BiometricMode.UNAVAILABLE
}

@Composable
fun VaultScreen(
    state: TelefyUiState,
    viewModel: TelefyViewModel,
    onPickVaultFiles: () -> Unit,
    onExportVaultFile: (DisplayFile) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val glass = LocalLiquidGlass.current
    var showCreateNoteDialog by remember { mutableStateOf(false) }
    var autoPromptedThisVisit by remember { mutableStateOf(false) }

    // Block screenshots, screen recording, and Recents thumbnails while viewing Private Vault
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    val biometricMode = remember(context) { detectBiometricMode(context) }
    val hasSealedKey = remember(state.settings.isVaultConfigured, state.isVaultUnlocked) {
        state.settings.isVaultConfigured && viewModel.hasBiometricVaultKey()
    }
    val canUseFingerprint = state.settings.isVaultConfigured && biometricMode != BiometricMode.UNAVAILABLE

    val launchBiometricPrompt: () -> Unit = {
        val activity = context as? FragmentActivity
        if (activity == null) {
            viewModel.showMessage("Fingerprint unlock unavailable on this window.")
        } else if (!viewModel.hasBiometricVaultKey()) {
            viewModel.showMessage("Enter your PIN once to enable fingerprint unlock.")
        } else {
            val executor = ContextCompat.getMainExecutor(activity)
            val prompt = BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        val unlocked = viewModel.unlockVaultWithBiometric()
                        if (!unlocked) {
                            viewModel.showMessage("Enter your PIN once to re-enable fingerprint unlock.")
                        }
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                            errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                            errorCode != BiometricPrompt.ERROR_CANCELED
                        ) {
                            viewModel.showMessage(errString.toString())
                        }
                    }
                }
            )
            val builder = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock Private Vault")
                .setSubtitle("Use your fingerprint or device lock to access encrypted files")

            if (biometricMode == BiometricMode.STRONG_OR_CREDENTIAL) {
                val auth = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                } else {
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                }
                builder.setAllowedAuthenticators(auth)
            } else {
                builder
                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                    .setNegativeButtonText("Use PIN")
            }

            runCatching {
                prompt.authenticate(builder.build())
            }.onFailure { err ->
                viewModel.showMessage(err.localizedMessage ?: "Could not open fingerprint prompt")
            }
        }
    }

    // Automatically open fingerprint prompt when returning to a configured Private Vault
    LaunchedEffect(state.isVaultUnlocked, state.settings.isVaultConfigured, biometricMode, hasSealedKey) {
        if (!state.isVaultUnlocked &&
            state.settings.isVaultConfigured &&
            biometricMode != BiometricMode.UNAVAILABLE &&
            hasSealedKey &&
            !autoPromptedThisVisit
        ) {
            autoPromptedThisVisit = true
            launchBiometricPrompt()
        }
    }

    val circleBg = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk
    val circleFg = if (glass.isDark) TelefyInk else Color.White

    Column(modifier = modifier.fillMaxSize()) {
        // Telefy Paper / Silver Glass Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = { viewModel.selectTab(MainTab.HOME) },
                shape = CircleShape,
                color = circleBg,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("vault_back_home_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Home",
                        tint = circleFg,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            Text(
                text = "Private Vault",
                fontSize = 26.sp,
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            if (state.isVaultUnlocked) {
                Surface(
                    onClick = viewModel::lockVaultNow,
                    shape = CircleShape,
                    color = circleBg,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("lock_vault_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "Lock Vault",
                            tint = circleFg,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        if (!state.isVaultUnlocked) {
            VaultLockGate(
                isConfigured = state.settings.isVaultConfigured,
                canUseFingerprint = canUseFingerprint,
                hasSealedKey = hasSealedKey,
                error = state.vaultError,
                onSetup = viewModel::setupVaultPassphrase,
                onUnlock = viewModel::unlockVault,
                onBiometricUnlock = launchBiometricPrompt
            )
        } else {
            // Active Vault Session Card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = if (glass.isDark) 0.dp else 0.5.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = PhotosGreen,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Unlocked · Screen protected",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (state.settings.vaultAutoLockSeconds > 0) {
                                    "Auto-lock in ${state.vaultRemainingSeconds}s · AES-256-GCM"
                                } else {
                                    "Manual lock · AES-256-GCM"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        viewModel.touchVaultSession()
                        onPickVaultFiles()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = circleBg,
                        contentColor = circleFg
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("vault_upload_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Encrypt file", fontWeight = FontWeight.Medium)
                }
                OutlinedButton(
                    onClick = {
                        viewModel.touchVaultSession()
                        showCreateNoteDialog = true
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Icon(Icons.Outlined.NoteAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Secret note", fontWeight = FontWeight.Medium)
                }
            }

            Spacer(Modifier.height(6.dp))

            if (state.vaultFiles.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 112.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Private Vault is empty",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Normal
                            )
                            Text(
                                text = "Add photos, videos, or documents to keep them encrypted with AES-256-GCM and fingerprint lock.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 116.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.vaultFiles, key = { it.entity.id }) { file ->
                        val (icon, tint) = categoryVisual(file.category)
                        Surface(
                            onClick = {
                                viewModel.touchVaultSession()
                                viewModel.openPreview(file)
                            },
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = if (glass.isDark) 0.dp else 0.5.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = file.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = Formatters.formatBytes(file.entity.sizeBytes),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        MiniBadge(
                                            text = "AES-256",
                                            bg = MaterialTheme.colorScheme.surfaceVariant,
                                            fg = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                IconButton(onClick = {
                                    viewModel.touchVaultSession()
                                    onExportVaultFile(file)
                                }) {
                                    Icon(Icons.Outlined.Download, contentDescription = "Decrypt & Export")
                                }
                                IconButton(onClick = {
                                    viewModel.touchVaultSession()
                                    viewModel.removeFileFromVault(file)
                                }) {
                                    Icon(Icons.Outlined.LockOpen, contentDescription = "Move back to Drive")
                                }
                                IconButton(onClick = {
                                    viewModel.touchVaultSession()
                                    viewModel.deleteVaultFile(file)
                                }) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete permanently",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateNoteDialog) {
        CreateNoteDialog(
            onDismiss = { showCreateNoteDialog = false },
            onCreate = { name, content ->
                showCreateNoteDialog = false
                viewModel.createTextDocument(name, content, toVault = true)
            }
        )
    }
}

@Composable
private fun VaultLockGate(
    isConfigured: Boolean,
    canUseFingerprint: Boolean,
    hasSealedKey: Boolean,
    error: String?,
    onSetup: (String) -> Unit,
    onUnlock: (String) -> Unit,
    onBiometricUnlock: () -> Unit
) {
    val glass = LocalLiquidGlass.current
    val circleBg = if (glass.isDark) Color(0xFFF3F4F6) else TelefyInk
    val circleFg = if (glass.isDark) TelefyInk else Color.White

    var passphrase by remember { mutableStateOf("") }
    var confirmPassphrase by remember { mutableStateOf("") }
    var showChars by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(bottom = 96.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = if (glass.isDark) 0.dp else 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Fingerprint / Lock icon badge
                Surface(
                    onClick = { if (canUseFingerprint) onBiometricUnlock() },
                    shape = CircleShape,
                    color = circleBg,
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (canUseFingerprint) Icons.Outlined.Fingerprint else Icons.Outlined.Lock,
                            contentDescription = if (canUseFingerprint) "Unlock with fingerprint" else "Locked Vault",
                            tint = circleFg,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Text(
                    text = if (isConfigured) stringResource(R.string.vault_title) else stringResource(R.string.vault_setup_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = when {
                        !isConfigured -> "Create a PIN to hide and encrypt private files. Fingerprint unlock is enabled automatically afterward."
                        canUseFingerprint && hasSealedKey -> "Touch the fingerprint sensor or enter your PIN. Screenshots are blocked."
                        canUseFingerprint -> "Enter your PIN once to activate fingerprint unlock on this device."
                        else -> "Enter your PIN to access encrypted files. Screenshots are blocked."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text(if (isConfigured) "Vault PIN / Passphrase" else "New PIN (4+ chars)") },
                    leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { showChars = !showChars }) {
                            Icon(
                                imageVector = if (showChars) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = "Toggle visibility"
                            )
                        }
                    },
                    visualTransformation = if (showChars) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_pin_input")
                )

                if (!isConfigured) {
                    OutlinedTextField(
                        value = confirmPassphrase,
                        onValueChange = { confirmPassphrase = it },
                        label = { Text("Confirm PIN") },
                        visualTransformation = if (showChars) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (!error.isNullOrBlank()) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                val canSubmit = if (isConfigured) {
                    passphrase.isNotEmpty()
                } else {
                    passphrase.length >= 4 && passphrase == confirmPassphrase
                }

                Button(
                    onClick = {
                        if (isConfigured) onUnlock(passphrase) else onSetup(passphrase)
                    },
                    enabled = canSubmit,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = circleBg,
                        contentColor = circleFg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("vault_unlock_button")
                ) {
                    Icon(Icons.Outlined.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isConfigured) stringResource(R.string.vault_unlock_pin) else "Enable Private Vault",
                        fontWeight = FontWeight.Medium
                    )
                }

                if (canUseFingerprint) {
                    OutlinedButton(
                        onClick = onBiometricUnlock,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("vault_biometric_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Fingerprint,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Unlock with Fingerprint", fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}
