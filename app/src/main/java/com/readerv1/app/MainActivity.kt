package com.readerv1.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.readerv1.app.core.designsystem.GlassConfig
import com.readerv1.app.core.designsystem.ReaderV1Theme
import com.readerv1.app.core.designsystem.ThemePreferences
import com.readerv1.app.feature.main.ReaderMainShell
import com.readerv1.app.feature.splash.ReaderSplashScreen
import uy.kohesive.injekt.InjektRegistry

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        InjektRegistry.init(application)
        installSplashScreen()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        val themePrefs = ThemePreferences(this)

        setContent {
            var showSplash by remember { mutableStateOf(true) }
            var glassConfig by remember { mutableStateOf(themePrefs.load()) }

            ReaderV1Theme(glassConfig = glassConfig) {
                if (showSplash) {
                    ReaderSplashScreen(onFinished = { showSplash = false })
                } else {
                    ReaderMainShell(
                        glassConfig = glassConfig,
                        onGlassConfigChange = { updated ->
                            glassConfig = updated
                            themePrefs.save(updated)
                        },
                    )
                }
            }
        }
    }
}
