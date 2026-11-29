package dev.rollink.curhato

import androidx.compose.ui.graphics.Color
import dev.rollink.curhato.ui.Mist
import dev.rollink.curhato.ui.MistDim
import dev.rollink.curhato.ui.MistFaint
import dev.rollink.curhato.ui.Obsidian
import dev.rollink.curhato.ui.Obsidian2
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
        assertTrue(ratio(Mist, Obsidian) >= 4.5)
        assertTrue(ratio(MistDim, Obsidian2) >= 4.5)
        assertTrue(ratio(MistFaint, Obsidian) >= 4.5)
    }
}
