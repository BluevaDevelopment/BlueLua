package net.blueva.lua

import net.blueva.lua.api.entity.MannequinLooks
import java.net.URL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SkinValueTest {
    private val url = URL("http://textures.minecraft.net/texture/abc")

    @Test
    fun `keeps the address and the arms`() {
        for (slim in listOf(true, false)) {
            assertEquals(url to slim, MannequinLooks.decode(MannequinLooks.encode(url, slim)))
        }
    }

    @Test
    fun `rejects anything else`() {
        for (value in listOf("", "abc", "not base64!", "e30=")) assertNull(MannequinLooks.decode(value))
    }
}
