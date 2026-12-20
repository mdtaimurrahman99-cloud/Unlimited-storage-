package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.PhotosBlue
import com.example.ui.theme.PhotosGreen
import com.example.ui.theme.PhotosPurple
import com.example.ui.theme.PhotosYellow
import com.example.ui.utils.Formatters
import com.example.ui.viewmodel.TelefyUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageUsageSheet(
    state: TelefyUiState,
    onFreeUpConfirmed: () -> Unit,
    onDismiss: () -> Unit
) {
    var showConfirmDialog by remember { mutableStateOf(false) }

    val totalUsed = (state.totalDriveBytes + state.thumbnailsBytes).coerceAtLeast(1L)
    val photosFrac = (state.photosBytes.toFloat() / totalUsed).coerceIn(0f, 1f)
    val videosFrac = (state.videosBytes.toFloat() / totalUsed).coerceIn(0f, 1f)
    val docsFrac = (state.docsBytes.toFloat() / totalUsed).coerceIn(0f, 1f)
    val vaultFrac = (state.vaultBytes.toFloat() / totalUsed).coerceIn(0f, 1f)
    val thumbsFrac = (state.thumbnailsBytes.toFloat() / totalUsed).coerceIn(0f, 1f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("storage_usage_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(PhotosBlue.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Storage, contentDescription = null, tint = PhotosBlue)
                }
                Column {
                    Text(stringResource(R.string.storage_overview), style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${Formatters.formatBytes(state.totalDriveBytes + state.thumbnailsBytes)} total • ${state.totalChunksCount} chunk(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (photosFrac > 0.01f) Box(Modifier.weight(photosFrac).fillMaxHeight().background(PhotosBlue))
                if (videosFrac > 0.01f) Box(Modifier.weight(videosFrac).fillMaxHeight().background(PhotosPurple))
                if (docsFrac > 0.01f) Box(Modifier.weight(docsFrac).fillMaxHeight().background(PhotosYellow))
                if (vaultFrac > 0.01f) Box(Modifier.weight(vaultFrac).fillMaxHeight().background(PhotosGreen))
                if (thumbsFrac > 0.01f) Box(Modifier.weight(thumbsFrac).fillMaxHeight().background(Color.Gray))
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StorageBreakdownRow(Icons.Rounded.PhotoLibrary, PhotosBlue, "Photos", "${state.photosCount} items", Formatters.formatBytes(state.photosBytes))
                StorageBreakdownRow(Icons.Rounded.Videocam, PhotosPurple, "Videos", "${state.videosCount} items", Formatters.formatBytes(state.videosBytes))
                StorageBreakdownRow(Icons.Rounded.Description, PhotosYellow, "Documents & Files", "${state.docsCount} items", Formatters.formatBytes(state.docsBytes))
                StorageBreakdownRow(Icons.Rounded.Lock, PhotosGreen, "Locked Folder (AES-256)", "${state.vaultCount} items", Formatters.formatBytes(state.vaultBytes))
                StorageBreakdownRow(Icons.Rounded.Image, Color.Gray, "Thumbnails Cache", "Quick previews", Formatters.formatBytes(state.thumbnailsBytes))
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(stringResource(R.string.free_up_space), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (state.freeSpaceSummary.fileCount > 0) {
                            "${state.freeSpaceSummary.fileCount} verified cloud file(s) using ${Formatters.formatBytes(state.freeSpaceSummary.reclaimableBytes)} locally."
                        } else {
                            stringResource(R.string.free_up_space_desc)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { showConfirmDialog = true },
                        enabled = state.freeSpaceSummary.fileCount > 0 && state.freeSpaceSummary.reclaimableBytes > 0L,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().testTag("free_up_space_button")
                    ) {
                        Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (state.freeSpaceSummary.reclaimableBytes > 0L) {
                                "${stringResource(R.string.free_up_space)} (${Formatters.formatBytes(state.freeSpaceSummary.reclaimableBytes)})"
                            } else {
                                stringResource(R.string.free_up_space)
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text(stringResource(R.string.free_up_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.free_up_confirm_body,
                        state.freeSpaceSummary.fileCount,
                        Formatters.formatBytes(state.freeSpaceSummary.reclaimableBytes)
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        onFreeUpConfirmed()
                    },
                    modifier = Modifier.testTag("confirm_free_up_button")
                ) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun StorageBreakdownRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    sizeLabel: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(sizeLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}
