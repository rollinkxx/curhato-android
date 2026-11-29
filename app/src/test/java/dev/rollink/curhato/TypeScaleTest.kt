package dev.rollink.curhato

import dev.rollink.curhato.ui.TypeScale
import org.junit.Assert.assertTrue
import org.junit.Test

class TypeScaleTest {
    @Test
    fun `minimum readable sizes`() {
        assertTrue(TypeScale.LABEL >= 11)
        assertTrue(TypeScale.BODY_SMALL >= 12)
        assertTrue(TypeScale.BODY >= 14)
        assertTrue(TypeScale.CODE >= 12)
    }
}
