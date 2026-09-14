package com.filipfrlic.alias

import android.os.Bundle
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
        enableEdgeToEdge()
        setContent {
            AliasTheme {
                AliasNavHost()
            }
        }
    }
}
