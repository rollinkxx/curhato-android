package dev.rollink.curhato.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import okio.Buffer
import java.util.concurrent.TimeUnit

internal fun runtimeActionUrl(conversationUrl: String, conversationId: String, action: String): String {
    val base = conversationUrl.trim().trimEnd('/')
    val marker = "/api/conversations/$conversationId"
    require(base.endsWith(marker)) { "URL runtime tidak valid." }
    val cleanAction = action.trim().trim('/')
    require(cleanAction.matches(Regex("[A-Za-z0-9_-]+"))) { "Aksi runtime tidak valid." }
    return "$base/$cleanAction"
}

internal fun apiRequestHeaders(
    token: String,
    extraHeaders: Map<String, String>,
    includeBearer: Boolean,
): Map<String, String> = buildMap {
    put("Accept", "application/json")
    extraHeaders
        .filterKeys { !it.equals("Authorization", ignoreCase = true) && !it.equals("Accept", ignoreCase = true) }
        .forEach { (name, value) -> put(name, value) }
    if (includeBearer) put("Authorization", "Bearer $token")
}

class OpenHandsApi(
    var baseUrl: String = "https://app.all-hands.dev",
    private val client: OkHttpClient = defaultClient(),
) {
    internal val runtimeClient: OkHttpClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()
    private val json = defaultJson()
    var onUnauthorized: (() -> Unit)? = null

    suspend fun me(token: String): UserMe =
        json.decodeFromString(execute(request("/api/v1/users/me", token)))

    suspend fun listConversations(token: String, query: String? = null): ConversationPage {
        val params = mutableMapOf("limit" to "50")
        if (!query.isNullOrBlank()) params["title__contains"] = query
        return json.decodeFromString(execute(request("/api/v1/app-conversations/search", token, params = params)))
    }

    suspend fun conversation(token: String, id: String): Conversation? {
        val list = json.decodeFromString<List<Conversation>>(
            execute(request("/api/v1/app-conversations", token, params = mapOf("ids" to id))),
        )
        return list.firstOrNull()
    }

    suspend fun startConversation(
        token: String,
        prompt: String,
        title: String?,
        repository: String?,
        branch: String?,
        model: String?,
        agentType: String = "default",
    ): StartTask {
        val body = StartConversationBody(
            initialMessage = InitialMessage(content = listOf(TextPart(prompt))),
            title = title?.takeIf { it.isNotBlank() },
            selectedRepository = repository?.takeIf { it.isNotBlank() },
            selectedBranch = branch?.takeIf { it.isNotBlank() },
            gitProvider = repository?.takeIf { it.isNotBlank() }?.let { "github" },
            llmModel = model?.takeIf { it.isNotBlank() },
            agentType = agentType,
        )
        return json.decodeFromString(
            execute(
                request(
                    "/api/v1/app-conversations",
                    token,
                    method = "POST",
                    body = json.encodeToString(body),
                ),
            ),
        )
    }

    suspend fun startTask(token: String, id: String): StartTask? {
        val list = json.decodeFromString<List<StartTask>>(
            execute(request("/api/v1/app-conversations/start-tasks", token, params = mapOf("ids" to id))),
        )
        return list.firstOrNull()
    }

    suspend fun events(token: String, id: String, before: String? = null): EventPage {
        val params = mutableMapOf(
            "limit" to "100",
            "sort_order" to "TIMESTAMP_DESC",
        )
        if (!before.isNullOrBlank()) params["timestamp__lt"] = before
        return json.decodeFromString(
            execute(request("/api/v1/conversation/$id/events/search", token, params = params)),
        )
    }

    suspend fun sendMessage(
        token: String,
        id: String,
        text: String,
        idempotencyKey: String? = null,
        images: List<String> = emptyList(),
    ): SendMessageResponse =
        json.decodeFromString(
            execute(
                request(
                    "/api/v1/app-conversations/$id/send-message",
                    token,
                    method = "POST",
                    body = json.encodeToString(
                        SendMessageBody(
                            content = buildList {
                                if (text.isNotBlank()) add(TextPart(text))
                                if (images.isNotEmpty()) add(ImagePart(images))
                            },
                        ),
                    ),
                    extraHeaders = idempotencyKey?.takeIf { it.isNotBlank() }
                        ?.let { mapOf("Idempotency-Key" to it) }
                        .orEmpty(),
                ),
            ),
        )

    suspend fun runtimeAction(token: String, conversation: Conversation, action: String) {
        val url = conversation.conversationUrl?.trimEnd('/')
            ?: throw ApiException(400, "Runtime URL belum tersedia untuk percakapan ini.")
        val key = conversation.sessionApiKey
            ?: throw ApiException(400, "Session key runtime belum tersedia.")
        val target = runtimeActionUrl(url, conversation.id, action)
        if (!sameOrigin(baseUrl, target)) {
            throw ApiException(400, "Runtime URL berada di luar host tepercaya.")
        }
        execute(
            request(
                path = "",
                token = token,
                method = "POST",
                absoluteUrl = target,
                extraHeaders = mapOf("X-Session-API-Key" to key),
                includeBearer = false,
            ),
            requestClient = runtimeClient,
        )
    }

    suspend fun sandboxAction(token: String, sandboxId: String, action: String) {
        execute(request("/api/v1/sandboxes/$sandboxId/$action", token, method = "POST"))
    }

    suspend fun files(token: String, id: String): List<String> =
        json.decodeFromString(execute(request("/api/v1/app-conversations/$id/files", token)))

    suspend fun gitChanges(token: String, id: String): List<GitChange> =
        json.decodeFromString(execute(request("/api/v1/app-conversations/$id/git/changes", token)))

    suspend fun file(token: String, id: String, path: String): String {
        val safe = assertSafePath(path)
        return execute(
            request(
                "/api/v1/app-conversations/$id/file",
                token,
                params = mapOf("file_path" to safe),
            ),
        )
    }

    suspend fun models(token: String): List<LlmModel> {
        val page = json.decodeFromString<LlmModelPage>(
            execute(
                request(
                    "/api/v1/config/models/search",
                    token,
                    params = mapOf("limit" to "100", "verified__eq" to "true"),
                ),
            ),
        )
        return page.items.filter { !it.hidden }
    }

    suspend fun repositories(token: String, query: String): List<Repository> =
        json.decodeFromString<RepositoryPage>(
            execute(
                request(
                    "/api/v1/git/repositories/search",
                    token,
                    params = mapOf("provider" to "github", "query" to query, "limit" to "20"),
                ),
            ),
        ).items

    suspend fun branches(token: String, repository: String, query: String): List<Branch> =
        json.decodeFromString<BranchPage>(
            execute(
                request(
                    "/api/v1/git/branches/search",
                    token,
                    params = mapOf(
                        "provider" to "github",
                        "repository" to repository,
                        "query" to query,
                        "limit" to "50",
                    ),
                ),
            ),
        ).items

    suspend fun updateConversation(token: String, id: String, title: String? = null, isPublic: Boolean? = null): Conversation =
        json.decodeFromString(
            execute(
                request(
                    "/api/v1/app-conversations/$id",
                    token,
                    method = "PATCH",
                    body = json.encodeToString(UpdateConversationBody(title = title, isPublic = isPublic)),
                ),
            ),
        )

    suspend fun deleteConversation(token: String, id: String) {
        execute(request("/api/v1/app-conversations/$id", token, method = "DELETE"))
    }

    suspend fun downloadTrajectory(token: String, id: String): ByteArray =
        withContext(Dispatchers.IO) {
            val req = request("/api/v1/app-conversations/$id/download", token)
            client.newCall(req).execute().use { response ->
                if (!response.isSuccessful) {
                    if (response.code == 401) onUnauthorized?.invoke()
                    throw ApiException(response.code, errorDetail(readResponseBody(response.body, MAX_JSON_RESPONSE_BYTES, response.code)))
                }
                readResponseBytes(response.body, MAX_TRAJECTORY_BYTES, response.code)
            }
        }

    private suspend fun execute(
        req: Request,
        requestClient: OkHttpClient = client,
    ): String = withContext(Dispatchers.IO) {
        requestClient.newCall(req).execute().use { response ->
            if (!response.isSuccessful) {
                if (response.code == 401) onUnauthorized?.invoke()
                val body = readResponseBody(response.body, MAX_JSON_RESPONSE_BYTES, response.code)
                throw ApiException(response.code, errorDetail(body))
            }
            readResponseBody(response.body, MAX_JSON_RESPONSE_BYTES, response.code)
        }
    }

    private fun request(
        path: String,
        token: String,
        method: String = "GET",
        body: String? = null,
        params: Map<String, String?> = emptyMap(),
        extraHeaders: Map<String, String> = emptyMap(),
        absoluteBase: String? = null,
        absoluteUrl: String? = null,
        includeBearer: Boolean = true,
    ): Request {
        val base = (absoluteBase ?: baseUrl).trimEnd('/')
        val builder = (absoluteUrl ?: (base + path)).toHttpUrl().newBuilder()
        for ((key, value) in params) {
            if (value != null) builder.addQueryParameter(key, value)
        }
        val url: HttpUrl = builder.build()
        val requestBody = body?.toRequestBody(JSON_MEDIA)
        return Request.Builder()
            .url(url)
            .apply {
                apiRequestHeaders(token, extraHeaders, includeBearer).forEach { (name, value) ->
                    header(name, value)
                }
                if (requestBody != null) {
                    method(method, requestBody)
                } else {
                    method(method, if (method == "GET") null else EMPTY_BODY)
                }
            }
            .build()
    }

    private fun errorDetail(raw: String): String {
        if (raw.isBlank()) return "Permintaan gagal."
        return runCatching {
            val obj = json.parseToJsonElement(raw).jsonObject
            val element = obj["detail"] ?: obj["error"] ?: obj["message"]
            when {
                element == null -> null
                element is JsonPrimitive -> element.contentOrNull ?: element.toString()
                else -> element.toString()
            }
        }.getOrNull()?.take(400) ?: raw.take(400)
    }

    companion object {
        /** Maximum accepted JSON/API response body; keeps accidental or hostile payloads bounded. */
        internal const val MAX_JSON_RESPONSE_BYTES = 8L * 1024 * 1024
        /** Trajectory downloads can be larger than JSON, but are still capped at 64 MiB. */
        internal const val MAX_TRAJECTORY_BYTES = 64L * 1024 * 1024
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        private val EMPTY_BODY = ByteArray(0).toRequestBody(null)

        fun defaultJson(): Json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            explicitNulls = false
            coerceInputValues = true
            encodeDefaults = true
        }

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .callTimeout(120, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}

/** Reads at most limit + 1 bytes so an oversized streamed body is detected without buffering it all. */
internal fun readBoundedBody(body: ResponseBody?, limitBytes: Long, statusCode: Int): ByteArray {
    require(limitBytes >= 0) { "Batas body tidak valid." }
    if (body == null) return ByteArray(0)
    val source = body.source()
    val result = Buffer()
    val chunk = Buffer()
    var total = 0L
    while (total <= limitBytes) {
        val count = source.read(chunk, minOf(8_192L, limitBytes - total + 1))
        if (count == -1L) break
        total += count
        result.write(chunk, count)
    }
    if (total > limitBytes) {
        throw ApiException(statusCode, "Respons server melebihi batas ukuran yang diizinkan.")
    }
    return result.readByteArray()
}

private fun readResponseBytes(body: ResponseBody?, limitBytes: Long, statusCode: Int): ByteArray =
    readBoundedBody(body, limitBytes, statusCode)

private fun readResponseBody(body: ResponseBody?, limitBytes: Long, statusCode: Int): String =
    readBoundedBody(body, limitBytes, statusCode).toString(Charsets.UTF_8)

/** Rejects traversal and absolute paths before asking the server for a file. */
fun assertSafePath(raw: String): String {
    val path = raw.trim()
    require(path.isNotEmpty()) { "Path file kosong." }
    require(!path.contains('\u0000')) { "Path file tidak valid." }
    require(!path.contains('\\')) { "Path file tidak valid." }
    require(!path.startsWith("/")) { "Path absolut ditolak." }
    require(!Regex("^[A-Za-z]:").containsMatchIn(path)) { "Path absolut ditolak." }
    val parts = path.split('/').filter { it.isNotEmpty() && it != "." }
    require(parts.none { it == ".." }) { "Path di luar workspace ditolak." }
    require(parts.isNotEmpty()) { "Path file kosong." }
    return parts.joinToString("/")
}
