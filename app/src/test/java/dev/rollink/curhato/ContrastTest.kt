package dev.rollink.curhato

import androidx.compose.ui.graphics.Color
import dev.rollink.curhato.ui.DarkPalette
import dev.rollink.curhato.ui.LightPalette
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastTest {
    private fun channel(value: Float): Double {
        val c = value.toDouble()
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(color: Color): Double =
        0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)

    private fun ratio(a: Color, b: Color): Double {
        val x = luminance(a)
        val y = luminance(b)
        return (max(x, y) + 0.05) / (min(x, y) + 0.05)
    }

    private fun Double.pow(exponent: Double): Double = Math.pow(this, exponent)

    @Test
    fun `dark surfaces keep body and secondary text readable`() {
        assertTrue(ratio(DarkPalette.mist, DarkPalette.obsidian) >= 4.5)
        assertTrue(ratio(DarkPalette.mistDim, DarkPalette.obsidian2) >= 4.5)
        assertTrue(ratio(DarkPalette.mistFaint, DarkPalette.obsidian) >= 4.5)
    }

    @Test
    fun `light surfaces keep body and secondary text readable`() {
        assertTrue(ratio(LightPalette.mist, LightPalette.obsidian) >= 4.5)
        assertTrue(ratio(LightPalette.mistDim, LightPalette.obsidian2) >= 4.5)
        assertTrue(ratio(LightPalette.mistFaint, LightPalette.obsidian) >= 4.5)
    }
}
