package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.firebase.configureAppCheck
import com.example.ui.AmmaConversationRoute
import com.example.ui.theme.AmmaAiTheme
import com.example.viewmodel.AmmaViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1 (REQUIRED): Configure Firebase App Check with launch intent before any UI or ViewModel
        configureAppCheck(this, intent)

        // STEP 2: Full-bleed edge-to-edge rendering with transparent dark status & navigation bars
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        // STEP 3: Render Amma AI Live Talking Mother Avatar UI
        setContent {
            AmmaAiTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val ammaViewModel: AmmaViewModel = viewModel(
                        factory = AmmaViewModel.provideFactory(application)
                    )
                    AmmaConversationRoute(viewModel = ammaViewModel)
                }
            }
        }
    }
}
