package dev.rollink.curhato

import androidx.compose.ui.graphics.Color
import dev.rollink.curhato.data.ANSI_BRIGHT
import dev.rollink.curhato.data.ANSI_NORMAL
import dev.rollink.curhato.data.adaptAnsiColor
import dev.rollink.curhato.ui.LightPalette
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnsiThemeTest {
    private fun channel(value: Float): Double {
        val c = value.toDouble()
        return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
    }

    private fun luminance(color: Color): Double =
        0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)

    private fun ratio(a: Color, b: Color): Double {
        val x = luminance(a)
        val y = luminance(b)
        return (max(x, y) + 0.05) / (min(x, y) + 0.05)
    }

    @Test
    fun `dark theme keeps the tuned ansi palette`() {
        (ANSI_NORMAL + ANSI_BRIGHT).forEach { assertEquals(it, adaptAnsiColor(it, isDark = true)) }
    }

    @Test
    fun `light theme maps every ansi colour to a readable twin`() {
        val surface = LightPalette.obsidian2
        (ANSI_NORMAL + ANSI_BRIGHT).distinct().forEach { argb ->
            val mapped = adaptAnsiColor(argb, isDark = false)
            assertNotEquals("ansi $argb must change for light theme", argb, mapped)
            val contrast = ratio(Color(mapped), surface)
            assertTrue("ansi $argb contrast $contrast", contrast >= 4.5)
        }
    }

    @Test
    fun `unknown colours are passed through`() {
        assertEquals(0x123456, adaptAnsiColor(0x123456, isDark = false))
    }
}
