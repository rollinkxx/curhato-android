package dev.rollink.curhato.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParseTest {
    @Test
    fun `headings lists quotes and dividers are parsed`() {
        val blocks = parseMarkdown(
            """
            ## Judul dua
            - satu
            - dua
            1. pertama
            2. kedua
            > kutipan
            ---
            teks biasa
            """.trimIndent(),
        )

        assertTrue(blocks.any { it is MarkdownBlock.Heading && it.level == 2 && it.text == "Judul dua" })
        assertEquals(2, blocks.count { it is MarkdownBlock.Bullet && it.marker == "•" })
        assertEquals(2, blocks.count { it is MarkdownBlock.Bullet && it.marker.startsWith("1") || it is MarkdownBlock.Bullet && it.marker.startsWith("2") })
        assertTrue(blocks.any { it is MarkdownBlock.Quote && it.text == "kutipan" })
        assertTrue(blocks.any { it is MarkdownBlock.Divider })
        assertTrue(blocks.any { it is MarkdownBlock.TextBlock && it.text == "teks biasa" })
    }

    @Test
    fun `code fences stay intact and are not parsed as headings`() {
        val blocks = parseMarkdown(
            """
            ```kotlin
            # ini komentar, bukan heading
            - bukan list
            ```
            """.trimIndent(),
        )
        val code = blocks.filterIsInstance<MarkdownBlock.CodeBlock>().single()
        assertEquals("kotlin", code.lang)
        assertTrue(code.code.contains("# ini komentar"))
        assertTrue(blocks.none { it is MarkdownBlock.Heading })
    }

    @Test
    fun `hash without space is not a heading`() {
        val blocks = parseMarkdown("#bukanheading")
        assertTrue(blocks.none { it is MarkdownBlock.Heading })
    }
}
