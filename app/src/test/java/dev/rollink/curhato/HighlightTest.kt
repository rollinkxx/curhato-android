package dev.rollink.curhato

import androidx.compose.ui.graphics.Color
import dev.rollink.curhato.ui.AuroraTeal
import dev.rollink.curhato.ui.AuroraViolet
import dev.rollink.curhato.ui.MistFaint
import dev.rollink.curhato.ui.highlightLine
import dev.rollink.curhato.ui.languageFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HighlightTest {
    @Test
    fun `language is detected from the path`() {
        assertEquals("kotlin", languageFor("src/main/App.kt"))
        assertEquals("python", languageFor("scripts/run.py"))
        assertEquals("json", languageFor("data.json"))
        assertEquals("text", languageFor("README"))
    }

    @Test
    fun `keywords strings and comments get distinct colors`() {
        val annotated = highlightLine("val x = \"hello\" // note", "kotlin")
        val colors = annotated.spanStyles.map { it.item.color }
        assertTrue("keyword color", AuroraViolet in colors)
        assertTrue("string color", AuroraTeal in colors)
        assertTrue("comment color", MistFaint in colors)
        assertTrue("default color", Color.Unspecified !in colors)
    }
}
