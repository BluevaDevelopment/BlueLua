package net.blueva.lua

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UpdateCheckerTest {
    @Test
    fun `reads the release tag`() {
        assertEquals("26.2", UpdateChecker.latestTag("""{"name":"x","tag": "26.2","body":"\"tag\":\"1\""}"""))
        assertNull(UpdateChecker.latestTag("""{"error":"not found"}"""))
    }

    @Test
    fun `compares versions by number`() {
        assertTrue(UpdateChecker.isNewer("26.10", "26.9"))
        assertTrue(UpdateChecker.isNewer("26.1.1", "26.1"))
        assertFalse(UpdateChecker.isNewer("26.1.0", "26.1"))
        assertFalse(UpdateChecker.isNewer("25.9", "26.1"))
    }
}
