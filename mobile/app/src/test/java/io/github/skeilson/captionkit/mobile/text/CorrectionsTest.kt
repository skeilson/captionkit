package io.github.skeilson.captionkit.mobile.text

import org.junit.Assert.assertEquals
import org.junit.Test

class CorrectionsTest {

    @Test
    fun parsesTheDesktopConfigBlock() {
        val corrections = Corrections.parse(
            """
            corrections:
              # a comment
              caption kit: CaptionKit
              "re-speaker": 'ReSpeaker'
            """.trimIndent()
        )
        assertEquals(2, corrections.size)
        assertEquals(
            "CaptionKit with a ReSpeaker",
            corrections.apply("caption kit with a re-speaker"),
        )
    }

    @Test
    fun matchingIgnoresCase() {
        val corrections = Corrections.parse("moon shining: Moonshine")
        assertEquals("Moonshine is fast", corrections.apply("MOON SHINING is fast"))
    }

    @Test
    fun appliesRulesInOrder() {
        val corrections = Corrections.parse("new york city: NYC\nnew york: NY")
        assertEquals("NYC and NY", corrections.apply("new york city and new york"))
    }

    @Test
    fun ignoresLinesWithoutAColonAndSpecialCharactersAreLiteral() {
        val corrections = Corrections.parse("not a rule\nc++: C++ \$1")
        assertEquals(1, corrections.size)
        assertEquals("I like C++ \$1", corrections.apply("I like c++"))
    }

    @Test
    fun emptyInputMeansNoRules() {
        assertEquals(0, Corrections.parse("").size)
        assertEquals("unchanged", Corrections.NONE.apply("unchanged"))
    }
}
