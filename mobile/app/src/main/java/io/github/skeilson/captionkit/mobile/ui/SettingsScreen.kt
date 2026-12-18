package io.github.skeilson.captionkit.mobile.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.skeilson.captionkit.mobile.BuildConfig
import io.github.skeilson.captionkit.mobile.Settings
import io.github.skeilson.captionkit.mobile.UiState

@Composable
fun SettingsScreen(
    state: UiState,
    initialCorrections: String,
    initialThreads: Int,
    onFontSize: (Int) -> Unit,
    onSaveCorrections: (String) -> Unit,
    onApplyThreads: (Int) -> Unit,
    onOpenDiagnostics: () -> Unit,
    onBack: () -> Unit,
) {
    var corrections by rememberSaveable { mutableStateOf(initialCorrections) }
    var savedCorrections by rememberSaveable { mutableStateOf(initialCorrections) }
    var threads by rememberSaveable { mutableIntStateOf(initialThreads) }

    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .navigationBarsPadding()
    ) {
        ScreenHeader("Settings", onBack)
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            SectionTitle("Text size")
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { onFontSize(-2) }) { Text("Smaller") }
                Text(
                    "${state.fontSizeSp} sp",
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                OutlinedButton(onClick = { onFontSize(2) }) { Text("Larger") }
            }
            Text(
                "Sample caption text",
                fontSize = state.fontSizeSp.sp,
                modifier = Modifier.padding(top = 12.dp),
            )

            SectionTitle("Corrections")
            Hint(
                "Fixes for words the model keeps getting wrong, one per line as " +
                    "\"heard: correct\". Matching ignores case. This is the same format as " +
                    "the corrections block in desktop CaptionKit's config.yaml, so you can " +
                    "paste a list from there."
            )
            OutlinedTextField(
                value = corrections,
                onValueChange = { corrections = it },
                placeholder = { Text("caption kit: CaptionKit\nre-speaker: ReSpeaker") },
                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 15.sp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp)
                    .padding(top = 12.dp),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 8.dp),
            ) {
                Button(
                    onClick = {
                        onSaveCorrections(corrections)
                        savedCorrections = corrections
                    },
                    enabled = corrections != savedCorrections,
                ) { Text("Save") }
                Spacer(Modifier.width(12.dp))
                Hint("${state.correctionCount} active")
            }

            SectionTitle("Speech engine")
            Hint(
                "Model: ${BuildConfig.MODEL_LABEL}. More CPU threads can make captions " +
                    "keep up better but use more battery. Applying reloads the model."
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(top = 12.dp),
            ) {
                OutlinedButton(onClick = { if (threads > 1) threads-- }) { Text("−") }
                Text("$threads threads")
                OutlinedButton(onClick = { if (threads < Settings.MAX_THREADS) threads++ }) { Text("+") }
                Button(
                    onClick = { onApplyThreads(threads) },
                    enabled = threads != state.threads,
                ) { Text("Apply") }
            }

            SectionTitle("Troubleshooting")
            OutlinedButton(onClick = onOpenDiagnostics) { Text("Diagnostics") }

            SectionTitle("About")
            Hint(
                "CaptionKit Mobile ${BuildConfig.VERSION_NAME}. Built for GrapheneOS: " +
                    "speech is recognized on this phone, and the app has no network " +
                    "permission, so audio and captions can't leave the device.\n\n" +
                    "Speech recognition by sherpa-onnx (Apache-2.0). " +
                    "Part of the CaptionKit project: github.com/skeilson/captionkit"
            )
        }
    }
}
