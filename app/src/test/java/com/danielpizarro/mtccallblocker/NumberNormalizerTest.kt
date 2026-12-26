package com.danielpizarro.mtccallblocker

import com.danielpizarro.mtccallblocker.data.NumberNormalizer
import org.junit.Assert.assertEquals
import org.junit.Test

class NumberNormalizerTest {

    @Test
    fun `strips plus 51 and formatting from mobile numbers`() {
        assertEquals("987654321", NumberNormalizer.normalize("+51 987 654 321"))
        assertEquals("987654321", NumberNormalizer.normalize("+51-987-654-321"))
        assertEquals("987654321", NumberNormalizer.normalize("0051 987654321"))
        assertEquals("987654321", NumberNormalizer.normalize("51987654321"))
    }

    @Test
    fun `strips 51 from Lima fixed number without mutilating local numbers`() {
        assertEquals("14445566", NumberNormalizer.normalize("+51 (1) 444-5566"))
        assertEquals("14445566", NumberNormalizer.normalize("5114445566"))
        // Puno 8-digit landline (51 + 6 digits) must NOT strip 51
        assertEquals("51351234", NumberNormalizer.normalize("51351234"))
    }

    @Test
    fun `preserves emergency and intelligent network numbers`() {
        assertEquals("105", NumberNormalizer.normalize("105"))
        assertEquals("080012345", NumberNormalizer.normalize("0800-12345"))
        assertEquals("", NumberNormalizer.normalize(null))
        assertEquals("", NumberNormalizer.normalize("   "))
    }
}
