package dev.sonara.player

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.sonara.player.appearance.AppearanceSettings
import dev.sonara.player.playback.PlaybackService
import dev.sonara.player.playback.PlayerController
import dev.sonara.player.ui.SonaraApp
import dev.sonara.player.ui.onboarding.OnboardingScreen
import dev.sonara.player.ui.onboarding.OnboardingViewModel
import dev.sonara.player.ui.theme.SonaraTheme
import dev.sonara.player.ui.wallpaper.WallpaperBackdrop
import dev.sonara.player.work.LoudnessWorker
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var appearanceSettings: AppearanceSettings

    @Inject
    lateinit var playerController: PlayerController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LoudnessWorker.enqueue(this)

        setContent {
            val appearance by appearanceSettings.state.collectAsStateWithLifecycle()
            val onboardingViewModel: OnboardingViewModel = hiltViewModel()
            val onboarding by onboardingViewModel.state.collectAsStateWithLifecycle()
            SonaraTheme(
                themeId = appearance.themeId,
                dynamicColor = appearance.dynamicColor,
            ) {
                when {
                    onboarding.completed -> Box(modifier = Modifier.fillMaxSize()) {
                        WallpaperBackdrop(appearance = appearance)
                        SonaraApp(
                            modifier = Modifier.fillMaxSize(),
                            wallpaperActive = appearance.wallpaperActive,
                        )
                    }
                    onboarding.loaded -> OnboardingScreen(
                        state = onboarding,
                        onAddTreeUri = onboardingViewModel::addTreeUri,
                        onFinish = onboardingViewModel::finish,
                    )
                    else -> Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {}
                }
            }
        }
    }

    /**
     * Backup for OEM skins that do not deliver Service.onTaskRemoved() when the app is swiped
     * away. A finishing activity (swipe from Recent apps, Clear all, Back exit) stops playback;
     * Home/backgrounding, screen off, and configuration changes are not finishing and keep
     * background playback alive.
     */
    override fun onDestroy() {
        if (isFinishing && !isChangingConfigurations) {
            playerController.onAppTaskRemoved()
            stopService(Intent(this, PlaybackService::class.java))
        }
        super.onDestroy()
    }
}
