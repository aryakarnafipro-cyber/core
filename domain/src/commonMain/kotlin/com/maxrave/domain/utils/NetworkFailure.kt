package com.maxrave.domain.utils

/**
 * MusiMax: why a request to YouTube/Google failed, for users who reach it through a VPN or proxy
 * (e.g. in Iran). [BLOCKED] means Google answered but refused this exit IP (403/429 — switch the
 * VPN server or proxy); [UNREACHABLE] means the connection never made it (VPN off, DNS, timeout).
 */
enum class NetworkFailure {
    NONE,
    BLOCKED,
    UNREACHABLE,
}

object NetworkFailureClassifier {
    /** From an HTTP status code carried out of the player (HttpDataSource.InvalidResponseCodeException). */
    fun fromHttpStatus(code: Int?): NetworkFailure =
        when (code) {
            403, 429 -> NetworkFailure.BLOCKED
            else -> NetworkFailure.NONE
        }

    private val BLOCKED_STATUS_REGEX = Regex("\\b(403|429)\\b")

    /**
     * From a flattened error message (repositories reduce Ktor exceptions to their message text).
     * Ktor texts look like "Client request ... invalid: 429 Too Many Requests", "Connect timeout",
     * "Unable to resolve host", "Connection refused".
     */
    fun fromMessage(message: String?): NetworkFailure {
        val m = message?.lowercase() ?: return NetworkFailure.NONE
        return when {
            BLOCKED_STATUS_REGEX.containsMatchIn(m) || "too many requests" in m || "unusual traffic" in m -> NetworkFailure.BLOCKED
            "timeout" in m || "timed out" in m ||
                "unable to resolve" in m ||
                "connect" in m ||
                "unreachable" in m ||
                "reset" in m
            -> NetworkFailure.UNREACHABLE
            else -> NetworkFailure.NONE
        }
    }
}