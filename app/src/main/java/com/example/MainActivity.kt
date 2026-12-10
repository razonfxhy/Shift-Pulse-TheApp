package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ThemeMode
import com.example.data.ThemePreferenceStore
import com.example.ui.AppNavigation
import com.example.ui.theme.ShiftPulseTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeStore = remember(applicationContext) { ThemePreferenceStore(applicationContext) }
            val themeMode by themeStore.themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val systemDark = isSystemInDarkTheme()
            val isDarkActive = when (themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val scope = rememberCoroutineScope()

            ShiftPulseTheme(themeMode = themeMode) {
                AppNavigation(
                    themeMode = themeMode,
                    isDarkThemeActive = isDarkActive,
                    onSelectThemeMode = { mode ->
                        scope.launch { themeStore.setThemeMode(mode) }
                    },
                    onToggleTheme = {
                        val next = if (isDarkActive) ThemeMode.LIGHT else ThemeMode.DARK
                        scope.launch { themeStore.setThemeMode(next) }
                    }
                )
            }
        }
    }
}
