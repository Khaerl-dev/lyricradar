package io.github.khaerldev.lyricradar

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.khaerldev.lyricradar.data.ThemeMode
import io.github.khaerldev.lyricradar.engine.Phase
import io.github.khaerldev.lyricradar.ui.MainScreen
import io.github.khaerldev.lyricradar.ui.theme.DefaultAccent
import io.github.khaerldev.lyricradar.ui.theme.LyricRadarTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val micPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.engine.scan()
        } else {
            viewModel.engine.notifyError("Microphone permission denied — enable it in Settings")
        }
    }

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* capture still works when the notification is suppressed */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        requestNotificationPermissionIfNeeded()
        observeKeepScreenOn()

        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            val accent = when (settings.themeMode) {
                ThemeMode.DYNAMIC -> state.albumAccent ?: DefaultAccent
                ThemeMode.DEFAULT -> DefaultAccent
                ThemeMode.CUSTOM -> Color(settings.customAccent)
            }

            LyricRadarTheme(accent = accent) {
                MainScreen(
                    state = state,
                    settings = settings,
                    onScan = ::startScan,
                    onCancelScan = { viewModel.engine.cancelScan() },
                    onAuto = { viewModel.engine.setAutoDetect(it) },
                    onRomanize = { viewModel.engine.setRomanize(it) },
                    onNudge = { viewModel.engine.nudge(it) },
                    onTogglePause = { viewModel.engine.togglePauseClock() },
                    onOpenHistory = { viewModel.engine.openFromHistory(it) },
                    onClearHistory = { viewModel.engine.clearHistory() },
                    onClearCache = { viewModel.engine.clearLyricsCache() },
                    onCaptureSeconds = { viewModel.engine.setCaptureSeconds(it) },
                    onAutoInterval = { viewModel.engine.setAutoInterval(it) },
                    onKeepAwake = { viewModel.engine.setKeepScreenOn(it) },
                    onSecondaryMode = { viewModel.engine.setSecondaryMode(it) },
                    onTranslationTarget = { viewModel.engine.setTranslationTarget(it) },
                    onThemeMode = { viewModel.setThemeMode(it) },
                    onCustomAccent = { viewModel.setCustomAccent(it) },
                )
            }
        }
    }

    private fun startScan() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            viewModel.engine.scan()
        } else {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun observeKeepScreenOn() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    val keepOn = state.keepScreenOn &&
                        (state.song != null || state.phase == Phase.LISTENING)
                    if (keepOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }
            }
        }
    }
}
