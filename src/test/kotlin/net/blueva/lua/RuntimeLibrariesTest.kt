package net.blueva.lua

import kotlin.test.Test
import kotlin.test.assertEquals

class RuntimeLibrariesTest {
    @Test
    fun `everything the build needs at runtime is downloaded`() {
        val needed = System.getProperty("bluelua.runtimeClasspath").split(',')
            .filterNot { it.startsWith("org.bstats:") || it.startsWith("org.jetbrains:annotations:") }
        assertEquals(needed.toSortedSet(), RuntimeLibraries.all().map { it.coordinates }.toSortedSet())
    }
}
