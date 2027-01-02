package dev.sonara.player.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sonara.player.appearance.WallpaperKind

@Composable
fun AppearanceScreen(
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    var importingKind by remember { mutableStateOf<WallpaperKind?>(null) }

    val staticWallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) {
            importingKind = null
        } else {
            viewModel.importCustomWallpaper(WallpaperKind.STATIC, uri) { message ->
                importingKind = null
                onMessage(message)
            }
        }
    }

    val liveWallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) {
            importingKind = null
        } else {
            viewModel.importCustomWallpaper(WallpaperKind.LIVE, uri) { message ->
                importingKind = null
                onMessage(message)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(4.dp))
                Column {
                    Text("Appearance", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Theme and wallpaper inside Sonara",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AppearanceControls(
                        appearance = appearance,
                        importingKind = importingKind,
                        onSelectTheme = viewModel::selectTheme,
                        onSelectWallpaper = viewModel::selectWallpaper,
                        onImport = { kind ->
                            when (kind) {
                                WallpaperKind.STATIC -> {
                                    importingKind = kind
                                    staticWallpaperPicker.launch(arrayOf("image/*"))
                                }
                                WallpaperKind.LIVE -> {
                                    importingKind = kind
                                    liveWallpaperPicker.launch(arrayOf("video/*"))
                                }
                                WallpaperKind.THREE_D -> onMessage("Custom 3D wallpapers are not supported")
                            }
                        },
                        onRemove = { kind ->
                            viewModel.removeCustomWallpaper(kind) { message -> onMessage(message) }
                        },
                    )
                }
            }
        }

        item {
            Text(
                "Wallpapers appear only inside Sonara and stay on this device. Live and 3D scenes pause when the app is in the background or battery saver is on.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}
