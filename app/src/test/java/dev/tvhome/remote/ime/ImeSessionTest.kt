package dev.tvhome.remote.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImeSessionTest {
    @Test
    fun tracksTvCountersAndBuildsReplacementEdits() {
        val ime = ImeSession()
        ime.onImeKeyInject(
            imeCounter = 4,
            fieldCounter = 9,
            value = "Hell",
            selectionStart = 4,
            selectionEnd = 4,
            label = "Search",
            appPackage = "com.google.android.youtube.tv",
            hasTextField = true,
        )
        val insert = ime.insert("o")
        assertEquals(4, insert.start)
        assertEquals(4, insert.end)
        assertEquals("o", insert.text)
        assertEquals("Hello", ime.state.value)
        val delete = ime.backspace()!!
        assertEquals(4, delete.start)
        assertEquals(5, delete.end)
        assertEquals("", delete.text)
        assertFalse(ime.customKeyboardLikely())
    }

    @Test
    fun flagsCustomKeyboardWhenAppHasNoSystemField() {
        val ime = ImeSession()
        ime.onImeKeyInject(
            imeCounter = 1,
            fieldCounter = null,
            value = null,
            selectionStart = null,
            selectionEnd = null,
            label = null,
            appPackage = "com.netflix.ninja",
            hasTextField = false,
        )
        assertTrue(ime.customKeyboardLikely())
    }
}
