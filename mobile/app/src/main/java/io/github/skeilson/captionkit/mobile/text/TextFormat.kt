package io.github.skeilson.captionkit.mobile.text

/**
 * Light clean-up of raw model output so it reads like a caption.
 *
 * Some models (the Zipformer one) output ALL CAPS with no punctuation, and
 * others capitalize only the first word. This makes both look consistent:
 * sentence case, a standalone "i" capitalized, and extra spaces removed.
 * It doesn't add punctuation.
 */
object TextFormat {

    private val whitespace = Regex("\\s+")
    private val loneI = Regex("\\bi\\b")
    private val loneIContraction = Regex("\\bi'(m|ve|ll|d)\\b")

    fun clean(raw: String): String {
        var text = raw.replace(whitespace, " ").trim()
        if (text.isEmpty()) return text

        val letters = text.filter { it.isLetter() }
        if (letters.isNotEmpty() && letters.all { it.isUpperCase() }) {
            text = text.lowercase()
        }

        text = text.replace(loneIContraction) { "I'" + it.groupValues[1] }
        text = text.replace(loneI, "I")
        return text.replaceFirstChar { it.uppercaseChar() }
    }
}
