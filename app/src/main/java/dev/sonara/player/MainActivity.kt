package dev.sonara.player

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import dev.sonara.player.data.prefs.AppPreferences
import dev.sonara.player.playback.PlaybackService
import dev.sonara.player.playback.PlayerController
import dev.sonara.player.ui.SonaraApp
import dev.sonara.player.ui.theme.SonaraTheme
import dev.sonara.player.work.LoudnessWorker
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var preferences: AppPreferences

    @Inject
    lateinit var playerController: PlayerController

    private val requestPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { /* Permissions are re-checked at the point of use. */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LoudnessWorker.enqueue(this)

        var dynamicColor by mutableStateOf(false)
        lifecycleScope.launch {
            preferences.prefs.collect { dynamicColor = it.dynamicColor }
        }

        setContent {
            SonaraTheme(dynamicColor = dynamicColor) {
                SonaraApp()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val permissions = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                permissions += Manifest.permission.POST_NOTIFICATIONS
            }
            if (checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                permissions += Manifest.permission.READ_MEDIA_AUDIO
            }
        } else if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            permissions += Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (permissions.isNotEmpty()) requestPermissions.launch(permissions.toTypedArray())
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
