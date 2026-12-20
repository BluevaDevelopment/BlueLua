package net.blueva.lua

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class ExamplesTest {
    @Test
    fun `every bundled example file is listed and compiles`() {
        val root = File("src/main/resources/projects")
        val harness = Harness()
        for ((name, files) in Examples.files) {
            val source = File(root, name)
            val present = source.walkTopDown().filter { it.isFile }.map { it.relativeTo(source).invariantSeparatorsPath }.toSet()
            assertEquals(files.toSet(), present)
            source.copyRecursively(File(harness.runtime.host.projectsFolder, name))
        }
        assertEquals(emptyMap(), harness.runtime.check(null))
    }
}
