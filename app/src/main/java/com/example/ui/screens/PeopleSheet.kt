package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.media.FaceScanResult
import com.example.data.media.PeopleFaceScanner
import com.example.data.media.PersonCluster
import com.example.data.media.PersonMediaRef
import com.example.ui.viewmodel.DisplayFile

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeopleSheet(
    allFiles: List<DisplayFile>,
    onOpenPreview: (DisplayFile, List<DisplayFile>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var scanning by remember { mutableStateOf(true) }
    var progressDone by remember { mutableIntStateOf(0) }
    var progressTotal by remember { mutableIntStateOf(0) }
    var scanNonce by remember { mutableIntStateOf(0) }
    var scanResult by remember {
        mutableStateOf(
            FaceScanResult(emptyList(), emptyList(), emptyList(), 0, 0)
        )
    }
    var customNames by remember { mutableStateOf(PeopleFaceScanner.loadCustomNames(context)) }
    var selectedClusterId by remember { mutableStateOf<String?>(null) }
    var modeFilter by remember { mutableStateOf("FACES") } // FACES, SOLO, GROUP
    var renameTarget by remember { mutableStateOf<PersonCluster?>(null) }
    var renameText by remember { mutableStateOf("") }

    LaunchedEffect(allFiles, scanNonce) {
        scanning = true
        progressDone = 0
        progressTotal = 0
        scanResult = PeopleFaceScanner.scanFacesAndGroup(context, allFiles) { done, total ->
            progressDone = done
            progressTotal = total
        }
        scanning = false
    }

    val selectedCluster = remember(selectedClusterId, scanResult.clusters) {
        scanResult.clusters.firstOrNull { it.id == selectedClusterId }
    }

    val openMediaRef: (PersonMediaRef, List<PersonMediaRef>) -> Unit = { ref, pool ->
        val libFile = ref.libraryFile
        if (libFile != null) {
            val siblings = pool.mapNotNull { it.libraryFile }.ifEmpty { listOf(libFile) }
            onDismiss()
            onOpenPreview(libFile, siblings)
        } else if (ref.deviceMedia != null) {
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(ref.deviceMedia.uri, ref.deviceMedia.mimeType.ifBlank { "image/*" })
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "View photo"))
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(620.dp)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (selectedCluster != null) {
                        IconButton(
                            onClick = { selectedClusterId = null },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to people")
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (selectedCluster != null) {
                                customNames[selectedCluster.id] ?: selectedCluster.defaultLabel
                            } else {
                                "People & Faces"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                selectedCluster != null -> "${selectedCluster.items.size} photo(s) · Tap edit to rename"
                                scanning -> "Scanning photos on device…"
                                else -> "${scanResult.clusters.size} person group(s) · ${scanResult.totalFacesDetected} faces in ${scanResult.scannedCount} photos"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (selectedCluster != null) {
                    IconButton(
                        onClick = {
                            renameTarget = selectedCluster
                            renameText = customNames[selectedCluster.id] ?: selectedCluster.defaultLabel
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("rename_person_button")
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Rename person")
                    }
                } else {
                    IconButton(
                        enabled = !scanning,
                        onClick = { scanNonce++ },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("rescan_faces_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Rescan faces")
                    }
                }
            }

            if (scanning) {
                LinearProgressIndicator(
                    progress = {
                        if (progressTotal > 0) (progressDone.toFloat() / progressTotal.toFloat()).coerceIn(0f, 1f) else 0f
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = if (progressTotal > 0) {
                        "Grouping faces offline ($progressDone/$progressTotal)..."
                    } else {
                        "Loading photos for on-device face scan..."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (selectedCluster != null) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(selectedCluster.items, key = { it.id }) { ref ->
                        FaceMediaTile(
                            ref = ref,
                            onClick = { openMediaRef(ref, selectedCluster.items) }
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = modeFilter == "FACES",
                        onClick = { modeFilter = "FACES" },
                        label = { Text("People (${scanResult.clusters.size})") }
                    )
                    FilterChip(
                        selected = modeFilter == "SOLO",
                        onClick = { modeFilter = "SOLO" },
                        label = { Text("Solo (${scanResult.soloItems.size})") }
                    )
                    FilterChip(
                        selected = modeFilter == "GROUP",
                        onClick = { modeFilter = "GROUP" },
                        label = { Text("Groups (${scanResult.groupItems.size})") }
                    )
                }

                when (modeFilter) {
                    "FACES" -> {
                        if (scanResult.clusters.isEmpty()) {
                            EmptyFacesNotice()
                        } else {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                contentPadding = PaddingValues(vertical = 4.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(scanResult.clusters, key = { it.id }) { cluster ->
                                    val label = customNames[cluster.id] ?: cluster.defaultLabel
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(82.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { selectedClusterId = cluster.id }
                                            .padding(vertical = 4.dp)
                                            .testTag("person_cluster_${cluster.id}")
                                    ) {
                                        Box {
                                            AsyncImage(
                                                model = cluster.avatarFile,
                                                contentDescription = label,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(68.dp)
                                                    .clip(CircleShape)
                                                    .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), CircleShape)
                                            )
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                            ) {
                                                Text(
                                                    text = "${cluster.items.size}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "All recognized faces",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val allRefs = remember(scanResult.clusters) {
                                scanResult.clusters.flatMap { it.items }.distinctBy { it.id }
                            }
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 24.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                items(allRefs, key = { it.id }) { ref ->
                                    FaceMediaTile(ref = ref, onClick = { openMediaRef(ref, allRefs) })
                                }
                            }
                        }
                    }

                    "SOLO" -> {
                        if (scanResult.soloItems.isEmpty()) {
                            EmptyFacesNotice("No solo portraits detected yet.")
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 24.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                items(scanResult.soloItems, key = { it.id }) { ref ->
                                    FaceMediaTile(ref = ref, onClick = { openMediaRef(ref, scanResult.soloItems) })
                                }
                            }
                        }
                    }

                    else -> {
                        if (scanResult.groupItems.isEmpty()) {
                            EmptyFacesNotice("No group photos (2+ faces) detected yet.")
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 24.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                items(scanResult.groupItems, key = { it.id }) { ref ->
                                    FaceMediaTile(ref = ref, onClick = { openMediaRef(ref, scanResult.groupItems) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { cluster ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename person") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        PeopleFaceScanner.saveCustomName(context, cluster.id, renameText)
                        customNames = PeopleFaceScanner.loadCustomNames(context)
                        renameTarget = null
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun FaceMediaTile(
    ref: PersonMediaRef,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = ref.thumbnailUri,
            contentDescription = ref.label,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (ref.faceCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "${ref.faceCount} ${if (ref.faceCount == 1) "face" else "faces"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun EmptyFacesNotice(
    message: String = "No faces detected yet. Add photos or grant Photos access, then tap Rescan."
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Face,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Text(
                text = "100% on-device clustering — photos are never sent to any face server.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                textAlign = TextAlign.Center
            )
        }
    }
}
