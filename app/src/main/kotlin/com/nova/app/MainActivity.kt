package com.nova.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.nova.app.navigation.CalendarDest
import com.nova.app.navigation.ListsDest
import com.nova.app.navigation.NovaNavHost
import com.nova.app.navigation.TodayDest
import com.nova.core.datastore.LaunchView
import com.nova.core.designsystem.theme.AccentPalette
import com.nova.core.designsystem.theme.Canvas
import com.nova.core.designsystem.theme.NovaTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            val preferences by viewModel.preferences.collectAsState()
            val prefs = preferences

            NovaTheme(
                reduceMotion = prefs?.reduceMotion ?: false,
                compactDensity = prefs?.compactDensity ?: false,
                accentPalette = AccentPalette.fromId(prefs?.accentPaletteId ?: AccentPalette.AURORA.id),
                dynamicColor = prefs?.dynamicColorEnabled ?: false,
            ) {
                if (prefs != null) {
                    NovaNavHost(
                        startDestination = when (prefs.defaultLaunchView) {
                            LaunchView.TODAY -> TodayDest
                            LaunchView.CALENDAR -> CalendarDest
                            LaunchView.LISTS -> ListsDest
                        },
                    )
                } else {
                    // One frame of canvas rather than a themed flash of the wrong palette.
                    androidx.compose.foundation.layout.Box(
                        Modifier.fillMaxSize().background(Canvas),
                    )
                }
            }
        }
    }
}
