package dev.rollink.curhato

import dev.rollink.curhato.data.DiffKind
import dev.rollink.curhato.data.DiffLine
import dev.rollink.curhato.data.diffPatch
import org.junit.Assert.assertTrue
import org.junit.Test

class DiffPatchTest {
    @Test
    fun `patch has headers and line prefixes`() {
        val patch = diffPatch(
            "src/App.kt",
            listOf(
                DiffLine(DiffKind.SAME, "keep"),
                DiffLine(DiffKind.REMOVED, "old"),
                DiffLine(DiffKind.ADDED, "new"),
            ),
        )
        assertTrue(patch.startsWith("--- a/src/App.kt\n+++ b/src/App.kt\n"))
        assertTrue(patch.contains(" keep\n-old\n+new\n"))
    }
}
