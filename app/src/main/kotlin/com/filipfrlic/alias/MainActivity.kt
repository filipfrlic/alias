package com.filipfrlic.alias

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.filipfrlic.alias.ui.navigation.AliasNavHost
import com.filipfrlic.alias.ui.theme.AliasTheme

/** The only activity; every screen is a Compose destination inside [AliasNavHost]. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        // The app is always dark, so the system bars always get light icons. The default (auto)
        // follows the system theme and drew dark, near-invisible icons when the phone was in light mode.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            AliasTheme {
                AliasNavHost()
            }
        }
    }
}
