package com.example.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.ui.components.CreateNoteDialog
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.MiniBadge
import com.example.ui.components.categoryVisual
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.utils.Formatters
import com.example.ui.viewmodel.DisplayFile
import com.example.ui.viewmodel.TelefyUiState
import com.example.ui.viewmodel.TelefyViewModel

@Composable
fun VaultScreen(
    state: TelefyUiState,
    viewModel: TelefyViewModel,
    onPickVaultFiles: () -> Unit,
    onExportVaultFile: (DisplayFile) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showCreateNoteDialog by remember { mutableStateOf(false) }

    // Block screenshots, screen recording, and Recents thumbnails while viewing Vault
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    val biometricAvailable = remember(context, state.settings.isVaultConfigured) {
        if (!state.settings.isVaultConfigured || !viewModel.hasBiometricVaultKey()) return@remember false
        val bm = BiometricManager.from(context)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        bm.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
    }

    val launchBiometricPrompt: () -> Unit = {
        val activity = context as? FragmentActivity
        if (activity != null) {
            val executor = ContextCompat.getMainExecutor(activity)
            val prompt = BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        val unlocked = viewModel.unlockVaultWithBiometric()
                        if (!unlocked) {
                            viewModel.showMessage("Enter your PIN once to enable biometric unlock.")
                        }
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                            errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                        ) {
                            viewModel.showMessage(errString.toString())
                        }
                    }
                }
            )
            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock Locked Folder")
                .setSubtitle("Verify identity to access AES-256 encrypted files")
                .setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
                .build()
            prompt.authenticate(promptInfo)
        } else {
            viewModel.showMessage("Biometric unlock unavailable on this window.")
        }
    }

    if (!state.isVaultUnlocked) {
        VaultLockGate(
            isConfigured = state.settings.isVaultConfigured,
            biometricAvailable = biometricAvailable,
            error = state.vaultError,
            onSetup = viewModel::setupVaultPassphrase,
            onUnlock = viewModel::unlockVault,
            onBiometricUnlock = launchBiometricPrompt,
            modifier = modifier
        )
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            // Active Vault Session Banner
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EnhancedEncryption,
                        contentDescription = null,
                        tint = EmeraldTertiary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Locked Folder Unlocked",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Timer, null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (state.settings.vaultAutoLockSeconds > 0) {
                                    "Auto-lock in ${state.vaultRemainingSeconds}s • Screen protected"
                                } else {
                                    "Manual lock • Screen protected"
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = viewModel::lockVaultNow,
                        modifier = Modifier.testTag("lock_vault_button")
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Lock")
                    }
                }
            }

            // Vault Actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        viewModel.touchVaultSession()
                        onPickVaultFiles()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vault_upload_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Encrypt File")
                }
                OutlinedButton(
                    onClick = {
                        viewModel.touchVaultSession()
                        showCreateNoteDialog = true
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.NoteAdd, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Secret Note")
                }
            }

            Spacer(Modifier.height(10.dp))

            if (state.vaultFiles.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = EmeraldTertiary,
                            modifier = Modifier.size(54.dp)
                        )
                        Text("Locked Folder is empty", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Move private photos and files here to protect them with streaming AES-256-GCM encryption and screenshot blocking.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.vaultFiles, key = { it.entity.id }) { file ->
                        val (icon, tint) = categoryVisual(file.category)
                        GlassSurfaceCard(
                            onClick = {
                                viewModel.touchVaultSession()
                                viewModel.openPreview(file)
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(30.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = file.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = Formatters.formatBytes(file.entity.sizeBytes),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        MiniBadge(
                                            text = "AES-256",
                                            bg = MaterialTheme.colorScheme.tertiaryContainer,
                                            fg = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                        if (file.entity.isSplit) {
                                            MiniBadge(
                                                text = "${file.entity.chunkCount}P",
                                                bg = MaterialTheme.colorScheme.secondaryContainer,
                                                fg = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                }
                                IconButton(onClick = {
                                    viewModel.touchVaultSession()
                                    onExportVaultFile(file)
                                }) {
                                    Icon(Icons.Rounded.Download, contentDescription = "Decrypt & Export")
                                }
                                IconButton(onClick = {
                                    viewModel.touchVaultSession()
                                    viewModel.removeFileFromVault(file)
                                }) {
                                    Icon(Icons.Rounded.LockOpen, contentDescription = "Move back to Drive")
                                }
                                IconButton(onClick = {
                                    viewModel.touchVaultSession()
                                    viewModel.deleteVaultFile(file)
                                }) {
                                    Icon(
                                        Icons.Rounded.Delete,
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
    biometricAvailable: Boolean,
    error: String?,
    onSetup: (String) -> Unit,
    onUnlock: (String) -> Unit,
    onBiometricUnlock: () -> Unit,
    modifier: Modifier = Modifier
) {
    var passphrase by remember { mutableStateOf("") }
    var confirmPassphrase by remember { mutableStateOf("") }
    var showChars by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_vault_shield),
                    contentDescription = "Private Vault security shield",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(156.dp)
                        .clip(RoundedCornerShape(14.dp))
                )

                Text(
                    text = if (isConfigured) stringResource(R.string.vault_title) else stringResource(R.string.vault_setup_title),
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = if (isConfigured) {
                        "Enter your PIN or use biometrics to unlock private encrypted files. Screenshots are blocked."
                    } else {
                        "Create a PIN to hide and encrypt sensitive photos with streaming AES-256-GCM."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text(if (isConfigured) "Vault PIN / Passphrase" else "New PIN / Passphrase (4+ chars)") },
                    leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { showChars = !showChars }) {
                            Icon(
                                imageVector = if (showChars) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle visibility"
                            )
                        }
                    },
                    visualTransformation = if (showChars) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_pin_input")
                )

                if (!isConfigured) {
                    OutlinedTextField(
                        value = confirmPassphrase,
                        onValueChange = { confirmPassphrase = it },
                        label = { Text("Confirm PIN / Passphrase") },
                        visualTransformation = if (showChars) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_unlock_button")
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isConfigured) stringResource(R.string.vault_unlock_pin) else "Enable Locked Folder")
                }

                if (biometricAvailable) {
                    OutlinedButton(
                        onClick = onBiometricUnlock,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_biometric_button")
                    ) {
                        Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.vault_unlock_biometric))
                    }
                }
            }
        }
    }
}
