package io.github.skeilson.captionkit.mobile.text

/**
 * Find/replace fixes for words the speech model consistently mis-hears.
 *
 * Uses the same rules and format as the `corrections:` block in desktop
 * CaptionKit's config.yaml, so a list can be pasted from one to the other:
 *
 * ```
 * corrections:
 *   caption kit: CaptionKit
 *   re-speaker: ReSpeaker
 * ```
 *
 * - One `find: replace` pair per line. The `corrections:` header is optional.
 * - Matching is case-insensitive; the replacement is used exactly as written.
 * - Pairs are applied top to bottom, so list longer phrases first.
 * - Blank lines and lines starting with `#` are ignored.
 */
class Corrections private constructor(private val rules: List<Pair<Regex, String>>) {

    val size: Int get() = rules.size

    fun apply(text: String): String =
        rules.fold(text) { current, (pattern, replacement) ->
            pattern.replace(current, Regex.escapeReplacement(replacement))
        }

    companion object {
        val NONE = Corrections(emptyList())

        fun parse(source: String): Corrections {
            val rules = source.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .filterNot { it.equals("corrections:", ignoreCase = true) }
                .mapNotNull { line ->
                    val colon = line.indexOf(':')
                    if (colon <= 0) return@mapNotNull null
                    val find = unquote(line.substring(0, colon).trim())
                    val replace = unquote(line.substring(colon + 1).trim())
                    if (find.isEmpty()) null
                    else Regex(Regex.escape(find), RegexOption.IGNORE_CASE) to replace
                }
                .toList()
            return Corrections(rules)
        }

        private fun unquote(value: String): String {
            if (value.length >= 2) {
                val first = value.first()
                if ((first == '"' || first == '\'') && value.last() == first) {
                    return value.substring(1, value.length - 1)
                }
            }
            return value
        }
    }
}
