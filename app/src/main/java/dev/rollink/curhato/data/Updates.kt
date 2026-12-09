package dev.rollink.curhato.data

import android.content.Context
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

data class UpdateInfo(
    val version: String,
    val apkUrl: String,
    val sha256Url: String?,
    val pageUrl: String,
    val notes: String?,
)

/**
 * Reads the public GitHub release feed. Never sends the OpenHands token: the
 * request is unauthenticated on purpose.
 */
object Updates {
    private const val RELEASE_API = "https://api.github.com/repos/rollinkxx/curhato-android/releases/latest"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** Dotted numeric compare, so 0.7.10 beats 0.7.9. */
    fun isNewer(candidate: String, current: String): Boolean {
        val a = numbers(candidate)
        val b = numbers(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    fun parseSha256(text: String): String? =
        text.lineSequence()
            .firstOrNull()
            ?.trim()
            ?.split(Regex("\\s+"))
            ?.firstOrNull()
            ?.takeIf { it.matches(Regex("[0-9a-fA-F]{64}")) }
            ?.lowercase()

    suspend fun latest(currentVersion: String): UpdateInfo? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(RELEASE_API)
            .header("Accept", "application/vnd.github+json")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext null
            val root = json.parseToJsonElement(response.body?.string().orEmpty()).jsonObject
            val tag = root["tag_name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val version = tag.removePrefix("v")
            if (version.isBlank() || !isNewer(version, currentVersion)) return@withContext null

            val assets = (root["assets"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
            fun urlOf(suffix: String): String? = assets
                .firstOrNull { it["name"]?.jsonPrimitive?.contentOrNull?.endsWith(suffix) == true }
                ?.get("browser_download_url")
                ?.jsonPrimitive
                ?.contentOrNull

            val apkUrl = urlOf(".apk") ?: return@withContext null
            UpdateInfo(
                version = version,
                apkUrl = apkUrl,
                sha256Url = urlOf(".apk.sha256"),
                pageUrl = root["html_url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                notes = root["body"]?.jsonPrimitive?.contentOrNull,
            )
        }
    }

    /** Downloads to cache/updates and refuses the file when the checksum does not match. */
    suspend fun download(context: Context, info: UpdateInfo, onProgress: (Int) -> Unit = {}): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val target = File(dir, "curhato-${info.version}.apk")
            val request = Request.Builder().url(info.apkUrl).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw ApiException(response.code, "Unduhan gagal (${response.code}).")
                val body = response.body ?: throw ApiException(0, "Unduhan kosong.")
                val total = body.contentLength()
                body.byteStream().use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var read = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            read += count
                            if (total > 0) onProgress(((read * 100) / total).toInt())
                        }
                    }
                }
            }
            val expected = info.sha256Url?.let { url ->
                runCatching { fetchText(url) }.getOrNull()?.let(::parseSha256)
            }
            // A published release always ships a .sha256 asset: refuse to hand over an
            // unverified APK when it is missing or cannot be fetched.
            val required = requireChecksum(expected)
            if (!sha256(target).equals(required, ignoreCase = true)) {
                target.delete()
                throw ApiException(0, "Checksum APK tidak cocok. Unduhan dibatalkan.")
            }
            target
        }

    /** Fails closed: an absent or malformed checksum aborts the download. */
    fun requireChecksum(expected: String?): String =
        expected ?: throw ApiException(0, "Checksum APK tidak tersedia. Unduhan dibatalkan.")

    private fun numbers(version: String): List<Int> =
        version.trim().removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }

    private fun fetchText(url: String): String {
        val request = Request.Builder().url(url).build()
        return client.newCall(request).execute().use { it.body?.string().orEmpty() }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
