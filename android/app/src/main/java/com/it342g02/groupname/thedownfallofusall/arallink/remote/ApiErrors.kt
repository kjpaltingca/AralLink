package com.it342g02.groupname.thedownfallofusall.arallink.remote

import kotlinx.serialization.json.Json

/** Anything that goes wrong while talking to the website. The message is safe to show to a child. */
class ApiException(message: String, val status: Int = 0, val path: String = "") : Exception(message) {
    val isUnauthorized: Boolean get() = status == 401
}

private val errorJson = Json { ignoreUnknownKeys = true }

/** Reads the website's `{"error": "..."}` body, with friendly fallbacks for other failures. */
fun parseErrorMessage(body: String, status: Int): String {
    val message = runCatching { errorJson.decodeFromString(ErrorBody.serializer(), body).error }.getOrNull()
    if (!message.isNullOrBlank()) return message
    // A web page instead of JSON means the address is not the AralLink API (for example Vercel's protection page).
    if (body.trimStart().startsWith("<")) {
        return "This address answered with a web page, not the AralLink API (error $status). Check Server settings."
    }
    return when (status) {
        401 -> "Please sign in again."
        429 -> "Too many tries. Please wait a little and try again."
        in 500..599 -> "The server had a problem. Please try again soon."
        else -> "Something went wrong (error $status)."
    }
}
