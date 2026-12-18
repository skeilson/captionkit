package io.github.skeilson.captionkit.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.skeilson.captionkit.mobile.ui.CaptionKitTheme
import io.github.skeilson.captionkit.mobile.ui.CaptionScreen
import io.github.skeilson.captionkit.mobile.ui.DiagnosticsScreen
import io.github.skeilson.captionkit.mobile.ui.SettingsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CaptionKitTheme {
                CaptionKitRoot()
            }
        }
    }
}

private enum class Screen { Captions, Settings, Diagnostics }

@Composable
private fun CaptionKitRoot(viewModel: CaptionViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var screen by rememberSaveable { mutableStateOf(Screen.Captions) }

    BackHandler(enabled = screen != Screen.Captions) {
        screen = if (screen == Screen.Diagnostics) Screen.Settings else Screen.Captions
    }

    when (screen) {
        Screen.Captions -> CaptionScreen(
            state = state,
            onStart = viewModel::start,
            onStop = viewModel::stop,
            onClear = viewModel::clear,
            onFontSize = viewModel::changeFontSize,
            onPermissionDenied = { viewModel.onError("Microphone permission is needed to show captions.") },
            onDismissError = viewModel::dismissError,
            onOpenSettings = { screen = Screen.Settings },
        )
        Screen.Settings -> SettingsScreen(
            state = state,
            initialCorrections = viewModel.correctionsText(),
            initialThreads = viewModel.threadsSetting(),
            onFontSize = viewModel::changeFontSize,
            onSaveCorrections = viewModel::saveCorrections,
            onApplyThreads = viewModel::changeThreads,
            onOpenDiagnostics = { screen = Screen.Diagnostics },
            onBack = { screen = Screen.Captions },
        )
        Screen.Diagnostics -> DiagnosticsScreen(
            state = state,
            onBack = { screen = Screen.Settings },
        )
    }
}
