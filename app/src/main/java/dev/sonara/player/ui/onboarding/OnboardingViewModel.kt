package dev.sonara.player.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sonara.player.data.prefs.AppPreferences
import dev.sonara.player.data.repository.MusicRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingState(
    val loaded: Boolean = false,
    val completed: Boolean = false,
    val userName: String = "",
    val preferredStyles: Set<String> = emptySet(),
    val eqEnabled: Boolean = true,
    val normalizationEnabled: Boolean = true,
    val aiEnabled: Boolean = false,
    val treeUris: Set<String> = emptySet(),
    val libraryStyles: List<String> = emptyList(),
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val preferences: AppPreferences,
    repository: MusicRepository,
) : ViewModel() {
    val state: StateFlow<OnboardingState> = combine(
        preferences.prefs,
        repository.observeStyles(),
    ) { prefs, styles ->
        OnboardingState(
            loaded = true,
            completed = prefs.onboardingCompleted,
            userName = prefs.userName,
            preferredStyles = prefs.preferredStyles,
            eqEnabled = prefs.eqEnabled,
            normalizationEnabled = prefs.normalizationEnabled,
            aiEnabled = prefs.aiEnabled,
            treeUris = prefs.treeUris,
            libraryStyles = styles.map { it.displayName }.distinct(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OnboardingState())

    fun addTreeUri(uri: String) {
        viewModelScope.launch { preferences.addTreeUri(uri) }
    }

    fun finish(
        userName: String,
        preferredStyles: Set<String>,
        eqEnabled: Boolean,
        normalizationEnabled: Boolean,
        aiEnabled: Boolean,
    ) {
        viewModelScope.launch {
            preferences.completeOnboarding(
                userName = userName,
                preferredStyles = preferredStyles,
                eqEnabled = eqEnabled,
                normalizationEnabled = normalizationEnabled,
                aiEnabled = aiEnabled,
            )
        }
    }
}
