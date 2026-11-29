package com.example

import android.graphics.Color
import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.firebase.configureAppCheck
import com.example.ui.AmmaConversationRoute
import com.example.ui.theme.AmmaAiTheme
import com.example.viewmodel.AmmaViewModel
import com.example.viewmodel.AvatarViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = AudioManager.STREAM_MUSIC

        // STEP 1 (REQUIRED): Configure Firebase App Check with launch intent before any UI or ViewModel
        configureAppCheck(this, intent)

        // STEP 2: Full-bleed edge-to-edge rendering with transparent dark status & navigation bars
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        // STEP 3: Render Amma AI with live persistent theme, font size, font colour, UI language & 3D AvatarViewModel
        setContent {
            val ammaViewModel: AmmaViewModel = viewModel(
                factory = AmmaViewModel.provideFactory(application)
            )
            val avatarViewModel: AvatarViewModel = viewModel(
                factory = AvatarViewModel.provideFactory(
                    animationController = ammaViewModel.avatar3DAnimationController,
                    application = application
                )
            )
            val uiState by ammaViewModel.uiState.collectAsStateWithLifecycle()
            val settings = uiState.settings

            AmmaAiTheme(
                themePreset = settings.themePreset,
                fontSize = settings.fontSize,
                fontColorPreset = settings.fontColorPreset,
                customFontColorArgb = settings.customFontColorArgb,
                appUiLanguage = settings.appUiLanguage
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AmmaConversationRoute(
                        viewModel = ammaViewModel,
                        avatarViewModel = avatarViewModel
                    )
                }
            }
        }
    }
}
