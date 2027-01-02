package dev.sonara.player.ui.settings

import android.Manifest
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dev.sonara.player.data.classifier.StyleClassifier
import dev.sonara.player.data.prefs.AppPrefs
import dev.sonara.player.ui.components.SettingToggle
import dev.sonara.player.ui.components.SettingsCard
import dev.sonara.player.util.hasNotificationPermission
import dev.sonara.player.work.StyleWorker
import dev.sonara.player.work.enqueueLibraryIndex
import dev.sonara.player.work.persistFolderAccess
import java.util.Locale

@Composable
fun SettingsScreen(
    onMessage: (String) -> Unit,
    onOpenAppearance: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val hiddenSongs by viewModel.hiddenSongs.collectAsStateWithLifecycle()
    val loudnessProgress by viewModel.loudnessProgress.collectAsStateWithLifecycle()
    var notificationGranted by remember { mutableStateOf(hasNotificationPermission(context)) }
    var showHiddenSongs by rememberSaveable { mutableStateOf(false) }
    var showNameDialog by rememberSaveable { mutableStateOf(false) }
    var showTasteDialog by rememberSaveable { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            persistFolderAccess(context, uri)
            viewModel.addTreeUri(uri.toString())
            enqueueLibraryIndex(context)
            onMessage("Folder added, scanning your library\u2026")
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationGranted = granted
        onMessage(if (granted) "Notifications enabled" else "Notifications are still disabled")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Settings", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Library, playback and appearance",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        }

        item {
            SettingsCard(title = "Library") {
                Button(
                    onClick = { folderPicker.launch(null) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Import music folder", fontWeight = FontWeight.Medium)
                }
                OutlinedButton(
                    onClick = {
                        enqueueLibraryIndex(context)
                        onMessage("Rescan started")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onSurface),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Rescan library")
                }
                Text(
                    "Music is indexed in place, never copied",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )

                Text(
                    "Hidden songs",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    if (hiddenSongs.isEmpty()) {
                        "No hidden songs. Hide a song from its menu to keep it out of your library without deleting the file"
                    } else {
                        "${hiddenSongs.size} ${if (hiddenSongs.size == 1) "song is" else "songs are"} hidden from your library, playlists, and queue"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = { showHiddenSongs = true },
                    enabled = hiddenSongs.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onSurface),
                ) {
                    Text("Manage hidden songs")
                }

                Text(
                    "Imported folders",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 4.dp),
                )
                if (prefs.treeUris.isEmpty()) {
                    Text(
                        "No folders imported yet",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                } else {
                    prefs.treeUris.toList().forEach { uriString ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    folderDisplayName(uriString),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    Uri.decode(uriString).substringAfter("tree/", uriString),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = {
                                viewModel.removeTreeUri(uriString)
                                onMessage("Folder removed, rescan to update the library")
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove folder", tint = colors.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        item {
            SettingsCard(title = "Playback") {
                SettingToggle(
                    title = "Equalizer",
                    body = "Gentle bass and treble boost, adjustable to taste",
                    checked = prefs.eqEnabled,
                    onCheckedChange = viewModel::setEqEnabled,
                )
                if (prefs.eqEnabled) {
                    GainSlider(
                        label = "Bass",
                        value = prefs.bassGainDb,
                        onCommit = viewModel::setBassGainDb,
                    )
                    GainSlider(
                        label = "Treble",
                        value = prefs.trebleGainDb,
                        onCommit = viewModel::setTrebleGainDb,
                    )
                }
                SettingToggle(
                    title = "Volume normalization",
                    body = "Keep songs at a similar loudness. Analysis runs while charging",
                    checked = prefs.normalizationEnabled,
                    onCheckedChange = viewModel::setNormalizationEnabled,
                )
                if (prefs.normalizationEnabled) {
                    val status = when {
                        loudnessProgress.total == 0 ->
                            "Loudness analysis runs in the background while charging"
                        loudnessProgress.measured >= loudnessProgress.total -> "All songs measured"
                        else -> "${loudnessProgress.measured} of ${loudnessProgress.total} songs measured \u00B7 continues while charging"
                    }
                    Text(
                        status,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenAppearance),
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Appearance",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.primary,
                        )
                        Text(
                            "${appearance.theme.label} \u00B7 ${appearance.wallpaper.title}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            "Theme and in-app wallpaper",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Open appearance",
                        tint = colors.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            SettingsCard(title = "Recommendations") {
                SettingToggle(
                    title = "On-device recommendations",
                    body = "Learn from your listening history and rank suggestions on this device",
                    checked = prefs.aiEnabled,
                    onCheckedChange = viewModel::setAiEnabled,
                )
                HorizontalDivider(color = colors.outlineVariant)
                ProfileRow(
                    label = "Your name",
                    value = prefs.userName.ifBlank { "Not set" },
                    editDescription = "Edit name",
                    onClick = { showNameDialog = true },
                )
                ProfileRow(
                    label = "Music taste",
                    value = if (prefs.preferredStyles.isEmpty()) {
                        "Not set"
                    } else {
                        prefs.preferredStyles.sorted().joinToString(", ")
                    },
                    editDescription = "Edit music taste",
                    onClick = { showTasteDialog = true },
                )
                HorizontalDivider(color = colors.outlineVariant)
                OutlinedButton(
                    onClick = {
                        enqueueStyleScan(context)
                        onMessage("Style scan started")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onSurface),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Rebuild style tags")
                }
                Text(
                    "Styles fill in missing genre tags. Classification and ranking never use the internet",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                SettingsCard(title = "Permissions") {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Notification permission", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                if (notificationGranted) "Allowed" else "Needed for playback controls",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        if (notificationGranted) {
                            Icon(Icons.Default.Check, contentDescription = "Allowed", tint = colors.secondary)
                        } else {
                            OutlinedButton(
                                onClick = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, colors.outlineVariant),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onSurface),
                            ) { Text("Allow") }
                        }
                    }
                }
            }
        }

        item {
            SettingsCard(title = "About Sonara") {
                Text("Private offline-first music player", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(
                    "Sonara plays music from folders you choose. It works without an account, does not stream, and keeps recommendations on-device. Your library and listening history stay on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }

    if (showNameDialog) {
        EditNameDialog(
            current = prefs.userName,
            onDismiss = { showNameDialog = false },
            onSave = { name ->
                viewModel.setUserName(name)
                showNameDialog = false
            },
        )
    }

    if (showTasteDialog) {
        EditTasteDialog(
            current = prefs.preferredStyles,
            onDismiss = { showTasteDialog = false },
            onSave = { styles ->
                viewModel.setPreferredStyles(styles)
                showTasteDialog = false
            },
        )
    }

    if (showHiddenSongs) {
        AlertDialog(
            onDismissRequest = { showHiddenSongs = false },
            title = { Text("Hidden songs", style = MaterialTheme.typography.titleLarge) },
            text = {
                if (hiddenSongs.isEmpty()) {
                    Text("No hidden songs")
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(hiddenSongs, key = { it.id }) { song ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        song.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        song.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                TextButton(onClick = {
                                    viewModel.unhideSongs(listOf(song.id))
                                    onMessage("Restored ${song.title}")
                                }) {
                                    Text("Unhide")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHiddenSongs = false }) { Text("Done") }
            },
        )
    }
}

@Composable
private fun ProfileRow(
    label: String,
    value: String,
    editDescription: String,
    onClick: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(
                value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onClick) {
            Icon(
                Icons.Default.Edit,
                contentDescription = editDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EditNameDialog(
    current: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var value by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Your name", style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it.take(AppPrefs.MAX_NAME_LENGTH) },
                label = { Text("Name (optional)") },
                supportingText = { Text("Shown in your Home greeting") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(value) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditTasteDialog(
    current: Set<String>,
    onDismiss: () -> Unit,
    onSave: (Set<String>) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var selected by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Music taste", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Pick styles to seed your recommendations.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StyleClassifier.KNOWN_STYLES.forEach { style ->
                        val isSelected = style in selected
                        FilterChip(
                            selected = isSelected,
                            onClick = { selected = if (isSelected) selected - style else selected + style },
                            label = { Text(style) },
                            leadingIcon = if (isSelected) {
                                {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else {
                                null
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.Transparent,
                                labelColor = colors.onSurfaceVariant,
                                selectedContainerColor = colors.primaryContainer,
                                selectedLabelColor = colors.onPrimaryContainer,
                                selectedLeadingIconColor = colors.onPrimaryContainer,
                            ),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(selected) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun GainSlider(
    label: String,
    value: Float,
    onCommit: (Float) -> Unit,
) {
    var current by remember(value) { mutableFloatStateOf(value) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                String.format(Locale.US, "%+.1f dB", current),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = current,
            onValueChange = { current = it },
            onValueChangeFinished = { onCommit(current) },
            valueRange = -6f..6f,
            steps = 23,
        )
    }
}

private fun enqueueStyleScan(context: Context) {
    WorkManager.getInstance(context).enqueueUniqueWork(
        "sonara_style",
        ExistingWorkPolicy.KEEP,
        OneTimeWorkRequestBuilder<StyleWorker>().build(),
    )
}

private fun folderDisplayName(uriString: String): String {
    return runCatching {
        val uri = Uri.parse(uriString)
        uri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/') ?: uriString
    }.getOrDefault(uriString)
}
