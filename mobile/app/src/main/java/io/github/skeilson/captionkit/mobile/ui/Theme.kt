package io.github.skeilson.captionkit.mobile.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Captions read best as light text on black, so the app is always dark. */
object CaptionColors {
    val background = Color.Black
    val finalText = Color.White
    val partialText = Color(0xFFB0B0B0)
    val muted = Color(0xFF9E9E9E)
    val accent = Color(0xFF7FD1FF)
    val good = Color(0xFF81C784)
    val warn = Color(0xFFFFD54F)
    val bad = Color(0xFFE57373)
}

@Composable
fun CaptionKitTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = CaptionColors.accent,
            background = CaptionColors.background,
            surface = CaptionColors.background,
            onBackground = CaptionColors.finalText,
            onSurface = CaptionColors.finalText,
        ),
        content = content,
    )
}
