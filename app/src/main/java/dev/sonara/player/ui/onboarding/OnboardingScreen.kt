package dev.sonara.player.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.sonara.player.data.classifier.StyleClassifier
import dev.sonara.player.data.prefs.AppPrefs
import dev.sonara.player.ui.components.SettingToggle
import dev.sonara.player.util.hasNotificationPermission
import dev.sonara.player.work.enqueueLibraryIndex
import dev.sonara.player.work.persistFolderAccess

private val stepLabels = listOf("Welcome", "Your music", "Your taste", "Sound")

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun OnboardingScreen(
    state: OnboardingState,
    onAddTreeUri: (String) -> Unit,
    onFinish: (String, Set<String>, Boolean, Boolean, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var step by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf(state.userName) }
    var selectedStyles by rememberSaveable { mutableStateOf(ArrayList(state.preferredStyles)) }
    var eqEnabled by rememberSaveable { mutableStateOf(state.eqEnabled) }
    var normalizationEnabled by rememberSaveable { mutableStateOf(state.normalizationEnabled) }
    var recommendationsEnabled by rememberSaveable { mutableStateOf(state.aiEnabled) }

    val finish = {
        onFinish(name, selectedStyles.toSet(), eqEnabled, normalizationEnabled, recommendationsEnabled)
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* The Settings permissions row re-checks the current state at the point of use. */ }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            persistFolderAccess(context, uri)
            onAddTreeUri(uri.toString())
            enqueueLibraryIndex(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission(context)) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val inLibrary = remember(state.libraryStyles) {
        StyleClassifier.KNOWN_STYLES.filter { known ->
            state.libraryStyles.any { it.equals(known, ignoreCase = true) }
        }
    }

    Surface(modifier = modifier.fillMaxSize(), color = colors.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Sonara", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.weight(1f))
                if (step < 3) {
                    TextButton(onClick = finish) { Text("Skip setup") }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stepLabels[step],
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary,
                )
                Text(
                    "${step + 1} of 4",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repeat(4) { index ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(if (index <= step) colors.primary else colors.outlineVariant),
                    )
                }
            }

            AnimatedContent(
                targetState = step,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                transitionSpec = {
                    val direction = if (targetState > initialState) 1 else -1
                    (fadeIn(tween(180)) + slideInHorizontally(tween(180)) { it / 10 * direction }) togetherWith
                        (fadeOut(tween(120)) + slideOutHorizontally(tween(120)) { -it / 12 * direction })
                },
                label = "onboarding-step",
            ) { current ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 24.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (current) {
                        0 -> WelcomePage(
                            name = name,
                            onNameChange = { name = it.take(AppPrefs.MAX_NAME_LENGTH) },
                        )
                        1 -> MusicPage(hasFolder = state.treeUris.isNotEmpty())
                        2 -> TastePage(
                            selected = selectedStyles,
                            inLibrary = inLibrary,
                            onToggle = { style ->
                                val updated = ArrayList(selectedStyles)
                                if (!updated.remove(style)) updated.add(style)
                                selectedStyles = updated
                            },
                        )
                        else -> SoundPage(
                            eqEnabled = eqEnabled,
                            normalizationEnabled = normalizationEnabled,
                            recommendationsEnabled = recommendationsEnabled,
                            onEqChange = { eqEnabled = it },
                            onNormalizationChange = { normalizationEnabled = it },
                            onRecommendationsChange = { recommendationsEnabled = it },
                        )
                    }
                }
            }

            if (step == 0) {
                Button(
                    onClick = { step = 1 },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("Continue", fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.height(16.dp))
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(onClick = { step -= 1 }) { Text("Back") }
                    Spacer(Modifier.weight(1f))
                    if (step == 1 && state.treeUris.isEmpty()) {
                        TextButton(onClick = { step = 2 }) { Text("Later") }
                    }
                    Button(
                        onClick = {
                            when (step) {
                                1 -> if (state.treeUris.isEmpty()) folderPicker.launch(null) else step = 2
                                2 -> step = 3
                                else -> finish()
                            }
                        },
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            when (step) {
                                1 -> if (state.treeUris.isEmpty()) "Import folder" else "Continue"
                                2 -> "Continue"
                                else -> "Start listening"
                            },
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomePage(name: String, onNameChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Your music,\nright at home.", style = MaterialTheme.typography.headlineLarge)
        Text(
            "Sonara plays songs from folders on this phone. No account, no feed, nothing uploaded.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Name (optional)") },
            placeholder = { Text("Your name") },
            supportingText = { Text("Only used for the greeting on Home") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
        )
    }
}

@Composable
private fun MusicPage(hasFolder: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Bring in your music.", style = MaterialTheme.typography.headlineLarge)
        Text(
            "Choose a folder of songs. Sonara indexes files in place, never copies them, and never uploads anything.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        if (hasFolder) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Default.FolderOpen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Folder added",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            "Indexing runs in the background. You can keep going.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Text(
            "You can import more folders later in Settings.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun TastePage(
    selected: List<String>,
    inLibrary: List<String>,
    onToggle: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("What do you reach for?", style = MaterialTheme.typography.headlineLarge)
        Text(
            "Pick a few styles to shape your first recommendations. This stays on your phone and you can change it later.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurfaceVariant,
        )
        if (inLibrary.isNotEmpty()) {
            Text(
                "Already in your library: ${inLibrary.joinToString(", ")}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = colors.secondary,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StyleClassifier.KNOWN_STYLES.forEach { style ->
                val isSelected = style in selected
                FilterChip(
                    selected = isSelected,
                    onClick = { onToggle(style) },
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
}

@Composable
private fun SoundPage(
    eqEnabled: Boolean,
    normalizationEnabled: Boolean,
    recommendationsEnabled: Boolean,
    onEqChange: (Boolean) -> Unit,
    onNormalizationChange: (Boolean) -> Unit,
    onRecommendationsChange: (Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("How should it sound?", style = MaterialTheme.typography.headlineLarge)
        Text(
            "These defaults suit most libraries. Change anything now or later in Settings.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SettingToggle(
                    title = "Equalizer",
                    body = "Gentle bass and treble lift",
                    checked = eqEnabled,
                    onCheckedChange = onEqChange,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingToggle(
                    title = "Volume normalization",
                    body = "Keep songs at a similar loudness. Analysis runs while charging",
                    checked = normalizationEnabled,
                    onCheckedChange = onNormalizationChange,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingToggle(
                    title = "On-device recommendations",
                    body = "Learn from your listening and rank picks on this phone",
                    checked = recommendationsEnabled,
                    onCheckedChange = onRecommendationsChange,
                )
            }
        }
        Text(
            "Everything stays on this phone.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
