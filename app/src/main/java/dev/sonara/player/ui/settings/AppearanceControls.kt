package dev.sonara.player.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sonara.player.appearance.AppearanceState
import dev.sonara.player.appearance.ThemeCatalog
import dev.sonara.player.appearance.ThemeSpec
import dev.sonara.player.appearance.WallpaperCatalog
import dev.sonara.player.appearance.WallpaperKind
import dev.sonara.player.appearance.WallpaperOption

@Composable
fun AppearanceControls(
    appearance: AppearanceState,
    importingKind: WallpaperKind?,
    onSelectTheme: (String) -> Unit,
    onSelectWallpaper: (String) -> Unit,
    onImport: (WallpaperKind) -> Unit,
    onRemove: (WallpaperKind) -> Unit,
) {
    Text("Theme", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
    ThemePicker(selectedThemeId = appearance.themeId, onSelect = onSelectTheme)

    Spacer(Modifier.size(4.dp))

    Text("Wallpaper", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
    Text(
        "Shown inside Sonara only. ${appearance.wallpaper.title}: ${appearance.wallpaper.description}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    WallpaperPicker(
        appearance = appearance,
        importingKind = importingKind,
        onSelect = onSelectWallpaper,
        onImport = onImport,
        onRemove = onRemove,
    )
}

@Composable
private fun ThemePicker(
    selectedThemeId: String,
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ThemeCatalog.all.forEach { theme ->
            ThemeTile(
                theme = theme,
                selected = theme.id == selectedThemeId,
                onClick = { onSelect(theme.id) },
            )
        }
    }
}

@Composable
private fun ThemeTile(
    theme: ThemeSpec,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val palette = if (dark) theme.dark else theme.light
    val previewSurface = Color(palette.surface).copy(alpha = ThemeCatalog.surfaceAlpha(theme))
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    val shape = RoundedCornerShape(14.dp)
    Surface(
        modifier = Modifier
            .width(144.dp)
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = previewSurface,
        contentColor = Color(palette.onSurface),
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Swatch(Color(palette.primary))
                Swatch(Color(palette.secondary))
                Swatch(Color(palette.tertiary))
                Spacer(Modifier.weight(1f))
                if (selected) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                theme.label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (theme.glass) "Glass · ${theme.description}" else theme.description,
                style = MaterialTheme.typography.bodySmall,
                color = Color(palette.onSurfaceVariant),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Swatch(color: Color) {
    Box(
        modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
    )
}

@Composable
private fun WallpaperPicker(
    appearance: AppearanceState,
    importingKind: WallpaperKind?,
    onSelect: (String) -> Unit,
    onImport: (WallpaperKind) -> Unit,
    onRemove: (WallpaperKind) -> Unit,
) {
    var selectedKind by rememberSaveable { mutableStateOf(appearance.wallpaper.kind) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WallpaperKind.entries.forEach { kind ->
                FilterChip(
                    selected = selectedKind == kind,
                    onClick = { selectedKind = kind },
                    label = { Text(kind.label()) },
                    shape = RoundedCornerShape(8.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.Transparent,
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            }
        }

        val options = WallpaperCatalog.preinstalledFor(selectedKind) +
            listOfNotNull(WallpaperCatalog.customFor(selectedKind))
        options.forEach { option ->
            WallpaperOptionRow(
                option = option,
                appearance = appearance,
                importing = importingKind == option.kind && !option.preinstalled,
                anyImporting = importingKind != null,
                onSelect = onSelect,
                onImport = onImport,
                onRemove = onRemove,
            )
        }
        if (selectedKind == WallpaperKind.THREE_D) {
            Text(
                "3D scenes are preinstalled and run only while Sonara is open",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WallpaperOptionRow(
    option: WallpaperOption,
    appearance: AppearanceState,
    importing: Boolean,
    anyImporting: Boolean,
    onSelect: (String) -> Unit,
    onImport: (WallpaperKind) -> Unit,
    onRemove: (WallpaperKind) -> Unit,
) {
    val isCustom = !option.preinstalled
    val available = when (option.id) {
        WallpaperCatalog.CUSTOM_STATIC_ID -> appearance.hasCustomStatic
        WallpaperCatalog.CUSTOM_LIVE_ID -> appearance.hasCustomLive
        else -> true
    }
    val selected = appearance.effectiveWallpaperId == option.id
    val shape = RoundedCornerShape(12.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(enabled = available, onClick = { onSelect(option.id) }),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    option.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (isCustom && !available) {
                        if (option.kind == WallpaperKind.STATIC) "No custom image chosen yet" else "No custom video chosen yet"
                    } else {
                        option.description
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selected) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }

    if (isCustom) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = { onImport(option.kind) },
                enabled = !anyImporting,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                if (importing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Importing…")
                } else {
                    val noun = if (option.kind == WallpaperKind.STATIC) "image" else "video"
                    Text(if (available) "Replace $noun" else "Choose $noun")
                }
            }
            if (available) {
                TextButton(
                    onClick = { onRemove(option.kind) },
                    enabled = !anyImporting,
                ) {
                    Text("Remove")
                }
            }
        }
    }
}

private fun WallpaperKind.label(): String = when (this) {
    WallpaperKind.STATIC -> "Static"
    WallpaperKind.LIVE -> "Live"
    WallpaperKind.THREE_D -> "3D"
}
