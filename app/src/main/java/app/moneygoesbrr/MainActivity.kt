package app.moneygoesbrr

import android.app.UiModeManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneygoesbrr.data.ThemeChoice
import app.moneygoesbrr.ui.AppRoot
import app.moneygoesbrr.ui.isDark

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as MoneyApp
        val graph = app.graph
        app.widgetUpdates.start()
        setContent {
            val choice by graph.theme.choice.collectAsStateWithLifecycle()
            val dark = isDark(choice)
            LaunchedEffect(dark) {
                val style = SystemBarStyle.auto(0, 0) { dark }
                enableEdgeToEdge(style, style)
            }
            LaunchedEffect(choice) { rememberForNextStart(choice) }
            AppRoot(graph)
        }
    }

    /** Lets Android draw its start screen in the chosen theme too. Older phones follow the phone's theme. */
    private fun rememberForNextStart(choice: ThemeChoice) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        getSystemService(UiModeManager::class.java).setApplicationNightMode(when (choice) {
            ThemeChoice.AUTO -> UiModeManager.MODE_NIGHT_AUTO
            ThemeChoice.LIGHT -> UiModeManager.MODE_NIGHT_NO
            ThemeChoice.DARK -> UiModeManager.MODE_NIGHT_YES
        })
    }
}
