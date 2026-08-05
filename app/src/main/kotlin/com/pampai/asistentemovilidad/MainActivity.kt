package com.pampai.asistentemovilidad

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.pampai.asistentemovilidad.feature.navigation.ObstacleDetectionScreen
import com.pampai.asistentemovilidad.feature.settings.SettingsScreen
import com.pampai.asistentemovilidad.feature.sos.SosScreen

private object Routes {
    const val HOME = "home"
    const val DETECTION = "detection"
    const val SOS = "sos"
    const val SETTINGS = "settings"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AsistenteMovilidadNavHost()
                }
            }
        }
    }
}

@Composable
private fun AsistenteMovilidadNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                onStartDetection = { navController.navigate(Routes.DETECTION) },
                onOpenSos = { navController.navigate(Routes.SOS) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.DETECTION) {
            ObstacleDetectionScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.SOS) {
            SosScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}
