package com.novabuild.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novabuild.app.i18n.LocalStrings
import com.novabuild.app.i18n.stringsFor
import com.novabuild.app.ui.navigation.NovaNavRoot
import com.novabuild.app.ui.theme.NovaBuildTheme
import com.novabuild.app.viewmodel.NovaViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            val vm: NovaViewModel = viewModel()
            val language by vm.language.collectAsState()
            val themeSettings by vm.themeSettings.collectAsState()

            val strings = stringsFor(language)
            val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

            CompositionLocalProvider(
                LocalStrings provides strings,
                LocalLayoutDirection provides layoutDirection
            ) {
                NovaBuildTheme(themeSettings = themeSettings) {
                    NovaNavRoot(viewModel = vm)
                }
            }
        }
    }

}
