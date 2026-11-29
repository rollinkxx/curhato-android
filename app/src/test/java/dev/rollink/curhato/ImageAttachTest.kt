package dev.rollink.curhato

import dev.rollink.curhato.data.ImageAttach
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageAttachTest {
    @Test
    fun `large images are sampled before decoding`() {
        assertEquals(1, ImageAttach.sampleSizeFor(800, 600))
        assertEquals(2, ImageAttach.sampleSizeFor(4_000, 3_000))
        assertEquals(4, ImageAttach.sampleSizeFor(8_000, 6_000))
    }
}
