package dev.rollink.curhato.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

/** Reads a gallery image, downscales it, and returns a data URI OpenHands accepts. */
object ImageAttach {
    private const val MAX_BYTES = 3 * 1024 * 1024
    private const val MAX_SOURCE_BYTES = 25 * 1024 * 1024
    private const val MAX_DIMENSION = 1600
    private const val MAX_PREVIEW_BASE64 = 6_000_000

    fun readDataUri(context: Context, uri: Uri): Result<String> = runCatching {
        val source = readSource(context, uri)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(source, 0, source.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            error("Format gambar tidak didukung. Coba JPG atau PNG.")
        }
        val decoded = decode(source, sampleSizeFor(bounds.outWidth, bounds.outHeight))
            ?: error("Gambar tidak bisa didekode. Coba JPG atau PNG.")
        val scaled = scaleDown(decoded)
        val output = ByteArrayOutputStream()
        try {
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, output)
        } finally {
            scaled.recycle()
        }
        val bytes = output.toByteArray()
        if (bytes.size > MAX_BYTES) error("Gambar melebihi 3 MB setelah dikompres.")
        "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun previewDataUri(dataUri: String): Bitmap? = runCatching {
        val payload = dataUri.substringAfter(',', "")
        if (payload.isBlank() || payload.length > MAX_PREVIEW_BASE64) return null
        val bytes = Base64.decode(payload, Base64.DEFAULT)
        if (bytes.size > MAX_BYTES) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        decode(bytes, sampleSizeFor(bounds.outWidth, bounds.outHeight))
    }.getOrNull()

    fun preview(context: Context, uri: Uri): Bitmap? = runCatching {
        val source = readSource(context, uri)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(source, 0, source.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        decode(source, sampleSizeFor(bounds.outWidth, bounds.outHeight))
    }.getOrNull()

    internal fun sampleSizeFor(width: Int, height: Int): Int {
        var sample = 1
        while (width / sample > MAX_DIMENSION * 2 || height / sample > MAX_DIMENSION * 2) sample *= 2
        return sample
    }

    private fun readSource(context: Context, uri: Uri): ByteArray {
        val stream = try {
            context.contentResolver.openInputStream(uri)
        } catch (e: SecurityException) {
            error("Izin baca gambar ditolak. Pilih ulang dari galeri.")
        } ?: error("Gambar tidak bisa dibaca. Coba pilih ulang.")
        return stream.use { readLimited(it, MAX_SOURCE_BYTES) }
    }

    private fun readLimited(stream: java.io.InputStream, maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) error("Gambar terlalu besar (maks 25 MB).")
            output.write(buffer, 0, read)
        }
        if (total == 0) error("File gambar kosong.")
        return output.toByteArray()
    }

    private fun decode(source: ByteArray, sample: Int): Bitmap? {
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeByteArray(source, 0, source.size, options)?.let { return it }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        return runCatching {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(source))) { decoder, _, _ ->
                decoder.setTargetSampleSize(sample)
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }.getOrNull()
    }

    private fun scaleDown(bitmap: Bitmap): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= MAX_DIMENSION) return bitmap
        val ratio = MAX_DIMENSION.toFloat() / longest
        val scaled = Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true,
        )
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }
}
