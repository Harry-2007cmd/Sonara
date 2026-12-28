package dev.sonara.player.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dev.sonara.player.work.IndexWorker
import dev.sonara.player.work.StyleWorker
import java.util.Locale

@Composable
fun SettingsScreen(
    onMessage: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val hiddenSongs by viewModel.hiddenSongs.collectAsStateWithLifecycle()
    val loudnessProgress by viewModel.loudnessProgress.collectAsStateWithLifecycle()
    var notificationGranted by remember { mutableStateOf(hasNotificationPermission(context)) }
    var showHiddenSongs by rememberSaveable { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            } catch (_: SecurityException) {
                try {
                    // Some providers only offer read access; playback still works, but deletion will ask to re-import.
                    context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: SecurityException) {
                    // Indexing may still work for this session.
                }
            }
            viewModel.addTreeUri(uri.toString())
            enqueueIndex(context)
            onMessage("Folder added, scanning your library…")
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationGranted = granted
        onMessage(if (granted) "Notifications enabled" else "Notifications are still disabled")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = colors.outlineVariant)
        }

        item {
            SettingsSection(title = "Library") {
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
                        enqueueIndex(context)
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
            }
        }

        item {
            SettingsSection(title = "Hidden songs") {
                Text(
                    if (hiddenSongs.isEmpty()) {
                        "No hidden songs. Hide a song from its menu to keep it out of your library without deleting the file"
                    } else {
                        "${hiddenSongs.size} ${if (hiddenSongs.size == 1) "song is" else "songs are"} hidden from your library, playlists, and queue"
                    },
                    style = MaterialTheme.typography.bodyMedium,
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
            }
        }

        item {
            SettingsSection(title = "Imported folders") {
                if (prefs.treeUris.isEmpty()) {
                    Text(
                        "No folders imported yet",
                        style = MaterialTheme.typography.bodyMedium,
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

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                SettingsSection(title = "Permissions") {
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
            SettingsSection(title = "Appearance") {
                SettingToggle(
                    title = "Dynamic color",
                    body = "Use wallpaper colors on Android 12+. Off keeps the warm terracotta look",
                    checked = prefs.dynamicColor,
                    onCheckedChange = viewModel::setDynamicColor,
                )
            }
        }

        item {
            SettingsSection(title = "Sound") {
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
                        else -> "${loudnessProgress.measured} of ${loudnessProgress.total} songs measured · continues while charging"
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
            SettingsSection(title = "Recommendations") {
                SettingToggle(
                    title = "On-device recommendations",
                    body = "Learn from your listening history and rank suggestions on this device",
                    checked = prefs.aiEnabled,
                    onCheckedChange = viewModel::setAiEnabled,
                )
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

        item {
            SettingsSection(title = "About Sonara", showDivider = false) {
                Text("Private offline-first music player", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(
                    "Sonara plays music from folders you choose. It works without an account, does not stream, and keeps recommendations on-device. Your library and listening history stay on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        }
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
private fun SettingsSection(
    title: String,
    showDivider: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
        content()
        Spacer(Modifier.height(4.dp))
        if (showDivider) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun SettingToggle(
    title: String,
    body: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = MaterialTheme.colorScheme.secondary,
                checkedThumbColor = MaterialTheme.colorScheme.onSecondary,
            ),
        )
    }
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

private fun enqueueIndex(context: Context) {
    WorkManager.getInstance(context).beginUniqueWork(
        "sonara_index",
        ExistingWorkPolicy.KEEP,
        OneTimeWorkRequestBuilder<IndexWorker>().build(),
    ).then(OneTimeWorkRequestBuilder<StyleWorker>().build())
        .enqueue()
}

private fun enqueueStyleScan(context: Context) {
    WorkManager.getInstance(context).enqueueUniqueWork(
        "sonara_style",
        ExistingWorkPolicy.KEEP,
        OneTimeWorkRequestBuilder<StyleWorker>().build(),
    )
}

private fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}

private fun folderDisplayName(uriString: String): String {
    return runCatching {
        val uri = Uri.parse(uriString)
        uri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/') ?: uriString
    }.getOrDefault(uriString)
}
