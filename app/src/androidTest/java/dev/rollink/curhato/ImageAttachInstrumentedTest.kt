package dev.rollink.curhato

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.rollink.curhato.data.ImageAttach
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImageAttachInstrumentedTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun pngFileUriBecomesJpegDataUri() {
        val uri = writeBitmap("small.png", 64, 64)
        val dataUri = ImageAttach.readDataUri(context, uri).getOrThrow()
        assertTrue(dataUri.startsWith("data:image/jpeg;base64,"))
        val bitmap = decodeDataUri(dataUri)
        assertEquals(64, bitmap.width)
        assertEquals(64, bitmap.height)
        bitmap.recycle()
        assertNotNull(ImageAttach.previewDataUri(dataUri))
    }

    @Test
    fun invalidFileReturnsReadableError() {
        val file = File(context.cacheDir, "not-an-image.png").apply { writeText("bukan gambar") }
        val result = ImageAttach.readDataUri(context, Uri.fromFile(file))
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("Format gambar"))
    }

    @Test
    fun largeImageIsDownscaled() {
        val uri = writeBitmap("large.jpg", 2400, 1800)
        val bitmap = decodeDataUri(ImageAttach.readDataUri(context, uri).getOrThrow())
        assertTrue(maxOf(bitmap.width, bitmap.height) <= 1600)
        bitmap.recycle()
    }

    private fun writeBitmap(name: String, width: Int, height: Int): Uri {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val file = File(context.cacheDir, name)
        FileOutputStream(file).use { output ->
            bitmap.compress(
                if (name.endsWith(".png")) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG,
                92,
                output,
            )
        }
        bitmap.recycle()
        return Uri.fromFile(file)
    }

    private fun decodeDataUri(dataUri: String): Bitmap {
        val bytes = Base64.decode(dataUri.substringAfter(','), Base64.DEFAULT)
        return requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
    }
}
