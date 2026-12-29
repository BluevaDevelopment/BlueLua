package net.blueva.lua

import net.blueva.lua.api.service.mysqlUrl
import net.blueva.lua.api.ui.formValues
import kotlin.test.Test
import kotlin.test.assertEquals

class ServicesTest {
    @Test
    fun formDropdownsAnswerWithTheirText() {
        val answers = mapOf("reason" to 1, "level" to 1, "name" to "Alex", "skipped" to null)
        assertEquals(
            mapOf<String, Any?>("reason" to "Insults", "level" to 1, "name" to "Alex"),
            formValues(answers, mapOf("reason" to listOf("Cheating", "Insults"))),
        )
    }

    @Test
    fun mariadbUsesTheBundledDriver() {
        assertEquals("jdbc:mysql://localhost:3306/minecraft", mysqlUrl("localhost", 3306, "minecraft"))
    }
}
