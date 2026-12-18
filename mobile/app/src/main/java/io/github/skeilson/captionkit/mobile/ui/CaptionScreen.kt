package io.github.skeilson.captionkit.mobile.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.skeilson.captionkit.mobile.EngineStatus
import io.github.skeilson.captionkit.mobile.UiState

@Composable
fun CaptionScreen(
    state: UiState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onClear: () -> Unit,
    onFontSize: (Int) -> Unit,
    onPermissionDenied: () -> Unit,
    onDismissError: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) onStart() else onPermissionDenied() }

    val startListening = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) onStart() else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    // Keep the screen on while captioning, like Live Transcribe.
    val view = LocalView.current
    DisposableEffect(state.listening) {
        view.keepScreenOn = state.listening
        onDispose { view.keepScreenOn = false }
    }

    // Android cuts off the microphone in the background, so stop cleanly when
    // the app is hidden. (Background captioning is planned for a later phase.)
    // Rotating the screen also stops the activity briefly; keep listening then.
    val activity = context as? Activity
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (state.listening && activity?.isChangingConfigurations != true) onStop()
    }

    Scaffold(
        containerColor = CaptionColors.background,
        topBar = { StatusBar(state, onOpenSettings) },
        bottomBar = {
            Controls(
                state = state,
                onStartStop = { if (state.listening) onStop() else startListening() },
                onClear = onClear,
                onFontSize = onFontSize,
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp)
        ) {
            state.error?.let { ErrorCard(it, onDismissError) }
            Captions(state = state, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatusBar(state: UiState, onOpenSettings: () -> Unit) {
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp, start = 20.dp, end = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val status = when {
                state.engineStatus == EngineStatus.Loading -> "Loading speech model…"
                state.engineStatus == EngineStatus.Failed -> "Speech model unavailable"
                state.listening -> "Listening"
                else -> "Paused"
            }
            Text(
                text = status,
                color = if (state.listening) CaptionColors.accent else CaptionColors.muted,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onOpenSettings) { Text("Settings") }
        }
        // Input level: lets you see at a glance that the mic is hearing the room.
        val level = if (state.listening) ((state.levelDb + 60f) / 60f).coerceIn(0f, 1f) else 0f
        LinearProgressIndicator(
            progress = { level },
            modifier = Modifier.fillMaxWidth().padding(end = 12.dp).height(3.dp),
            color = CaptionColors.accent,
            trackColor = CaptionColors.background,
        )
    }
}

@Composable
private fun ErrorCard(message: String, onDismiss: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CaptionColors.bad.copy(alpha = 0.2f)),
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(message, color = CaptionColors.finalText, modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) { Text("OK") }
        }
    }
}

@Composable
private fun Captions(state: UiState, modifier: Modifier = Modifier) {
    if (state.engineStatus == EngineStatus.Loading) {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    if (state.lines.isEmpty() && state.partial.isEmpty()) {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                text = if (state.listening) "Listening for speech…" else "Tap Start and captions will appear here.",
                color = CaptionColors.muted,
                fontSize = 20.sp,
            )
        }
        return
    }

    // Newest text at the bottom: the list is drawn bottom-up, so item 0 is the
    // line being spoken right now.
    val listState = rememberLazyListState()
    val newest = state.lines.lastOrNull()?.id
    LaunchedEffect(newest, state.partial.isEmpty()) {
        // Follow new text, unless the reader has scrolled back to reread.
        if (listState.firstVisibleItemIndex <= 1) listState.scrollToItem(0)
    }

    val textSize = state.fontSizeSp.sp
    LazyColumn(
        state = listState,
        reverseLayout = true,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        if (state.partial.isNotEmpty()) {
            item(key = "partial") {
                Text(
                    text = state.partial,
                    color = CaptionColors.partialText,
                    fontSize = textSize,
                    lineHeight = textSize * 1.25f,
                )
            }
        }
        items(state.lines.asReversed(), key = { it.id }) { line ->
            Text(
                text = line.text,
                color = CaptionColors.finalText,
                fontSize = textSize,
                lineHeight = textSize * 1.25f,
            )
        }
        item(key = "top-space") { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun Controls(
    state: UiState,
    onStartStop: () -> Unit,
    onClear: () -> Unit,
    onFontSize: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        TextButton(onClick = onClear) { Text("Clear") }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { onFontSize(-FONT_STEP) }) { Text("A−") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { onFontSize(FONT_STEP) }) { Text("A+", fontSize = 18.sp) }
        }
        Button(
            onClick = onStartStop,
            enabled = state.engineStatus == EngineStatus.Ready,
        ) {
            Text(if (state.listening) "Pause" else "Start", fontSize = 18.sp)
        }
    }
}

private const val FONT_STEP = 4
