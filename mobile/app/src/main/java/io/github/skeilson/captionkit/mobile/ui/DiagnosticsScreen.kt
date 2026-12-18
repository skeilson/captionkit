package io.github.skeilson.captionkit.mobile.ui

import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.skeilson.captionkit.mobile.BuildConfig
import io.github.skeilson.captionkit.mobile.CrashLog
import io.github.skeilson.captionkit.mobile.UiState
import java.util.Locale

/**
 * What desktop CaptionKit's debug mode prints to the terminal, on a screen:
 * enough to tell a quiet mic from a slow model from a crash, away from a computer.
 */
@Composable
fun DiagnosticsScreen(state: UiState, onBack: () -> Unit) {
    val context = LocalContext.current
    var crashLog by remember { mutableStateOf(CrashLog.read(context)) }

    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenHeader("Diagnostics", onBack)
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            SectionTitle("Speech model")
            LabeledValue("Model", BuildConfig.MODEL_LABEL)
            LabeledValue("Status", state.engineStatus.name)
            LabeledValue("Load time", "${state.loadMillis} ms")
            LabeledValue("CPU threads", state.threads.toString())
            LabeledValue("Corrections", "${state.correctionCount} active")
            LabeledValue("App version", "${BuildConfig.VERSION_NAME} (${BuildConfig.BUILD_TYPE})")

            SectionTitle("Live")
            if (!state.listening) Hint("Start captioning to see live values.")
            LabeledValue("Input level", String.format(Locale.US, "%.0f dBFS", state.levelDb))
            LinearProgressIndicator(
                progress = { ((state.levelDb + 60f) / 60f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            )
            Hint("Normal speech near the phone is roughly −40 to −20. Near −60 means the mic hears almost nothing.")
            Spacer(Modifier.height(8.dp))
            val rtfColor = when {
                state.realTimeFactor == 0f -> CaptionColors.muted
                state.realTimeFactor < 0.7f -> CaptionColors.good
                state.realTimeFactor < 1f -> CaptionColors.warn
                else -> CaptionColors.bad
            }
            Row {
                Text("Real-time factor", color = CaptionColors.muted, modifier = Modifier.weight(1f))
                Text(String.format(Locale.US, "%.2f", state.realTimeFactor), color = rtfColor)
            }
            Hint("Processing time ÷ audio time. Below 1.0 keeps up; above 1.0 means captions fall further behind.")
            Spacer(Modifier.height(8.dp))
            Text("Raw model output (before clean-up and corrections):", color = CaptionColors.muted)
            Text(
                text = state.rawPartial.ifEmpty { "—" },
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 4.dp),
            )

            SectionTitle("Crash log")
            if (crashLog.isEmpty()) {
                Hint("No crashes recorded.")
            } else {
                Row {
                    OutlinedButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(Intent.EXTRA_SUBJECT, "CaptionKit Mobile crash log")
                            .putExtra(Intent.EXTRA_TEXT, crashLog.takeLast(MAX_SHARE_CHARS))
                        context.startActivity(Intent.createChooser(send, "Share crash log"))
                    }) { Text("Share") }
                    Spacer(Modifier.width(12.dp))
                    OutlinedButton(onClick = {
                        CrashLog.clear(context)
                        crashLog = ""
                    }) { Text("Clear") }
                }
                SelectionContainer {
                    Text(
                        text = crashLog,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
        }
    }
}

private const val MAX_SHARE_CHARS = 50_000
