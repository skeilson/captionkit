package io.github.skeilson.captionkit.mobile.text

import org.junit.Assert.assertEquals
import org.junit.Test

class TextFormatTest {

    @Test
    fun allCapsBecomesSentenceCase() {
        assertEquals("Hello there how are you", TextFormat.clean("HELLO THERE HOW ARE YOU"))
    }

    @Test
    fun standaloneIIsCapitalized() {
        assertEquals("So I think I'm ready", TextFormat.clean("SO I THINK I'M READY"))
        assertEquals("Yes I did", TextFormat.clean("yes i did"))
    }

    @Test
    fun mixedCaseIsKept() {
        assertEquals("Meet Shane at GrapheneOS", TextFormat.clean("meet Shane at GrapheneOS"))
    }

    @Test
    fun extraSpacesAreRemoved() {
        assertEquals("A b c", TextFormat.clean("  a   b c "))
        assertEquals("", TextFormat.clean("   "))
    }
}
