package io.github.michael09011.dalseru.ui
import org.junit.Test
import org.junit.Assert.*
class LicensePanelTest {
    @Test fun noticesReassembleWithoutOmission() {
        val text = ("라이선스 𝄞 🚀\nApache-2.0\n").repeat(1900)
        val parts=paginateNotice(text,73)
        assertEquals(text,parts.joinToString(""))
        assertTrue(parts.all { it.length<=73 && it.isNotEmpty() && !Character.isHighSurrogate(it.last()) })
    }
    @Test fun preservesEmptyAndShortNotices() {
        assertEquals(listOf(""),paginateNotice(""))
        assertEquals(listOf("abc"),paginateNotice("abc"))
    }
}
