package dev.rollink.curhato.data

import java.io.IOException

sealed interface AppError {
    data class Network(val detail: String? = null) : AppError
    data class Auth(val detail: String? = null) : AppError
    data class RateLimit(val retryAfterSeconds: Int? = null) : AppError
    data class Validation(val detail: String) : AppError
    data class Server(val status: Int, val detail: String? = null) : AppError
    data class Unknown(val detail: String? = null) : AppError
}

fun Throwable.toAppError(): AppError = when (this) {
    is ApiException -> when (status) {
        401, 403 -> AppError.Auth(detail)
        429 -> AppError.RateLimit()
        in 400..499 -> AppError.Validation(detail.ifBlank { "Permintaan tidak valid." })
        else -> AppError.Server(status, detail)
    }
    is SecurityException -> AppError.Validation("Izin ditolak. Periksa akses aplikasi.")
    is IOException -> AppError.Network(message)
    is IllegalArgumentException -> AppError.Validation(message ?: "Input tidak valid.")
    else -> AppError.Unknown(message)
}

/** Only a real connectivity failure justifies the global offline banner. */
fun Throwable.marksOffline(): Boolean = toAppError() is AppError.Network

fun AppError.userMessage(): String = when (this) {
    is AppError.Network -> "Tidak bisa menghubungi OpenHands. Periksa koneksi."
    is AppError.Auth -> "Sesi atau token tidak valid. Masuk ulang."
    is AppError.RateLimit -> "Terlalu banyak permintaan. Coba lagi sebentar."
    is AppError.Validation -> detail.ifBlank { "Permintaan tidak valid." }
    is AppError.Server -> "Server OpenHands bermasalah (HTTP $status). Coba lagi."
    is AppError.Unknown -> detail?.takeIf { it.isNotBlank() } ?: "Terjadi kesalahan."
}
