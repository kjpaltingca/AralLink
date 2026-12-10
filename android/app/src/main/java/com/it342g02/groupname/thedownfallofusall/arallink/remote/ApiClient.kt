package com.it342g02.groupname.thedownfallofusall.arallink.remote

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Talks to the AralLink website's student API. Because this is the same server the website uses,
 * lessons, practice results, stars and badges are stored in the website's database.
 */
class ApiClient(
    private val settings: SettingsStore,
    private val cookieJar: PersistentCookieJar,
) {
    private val json = Json { ignoreUnknownKeys = true }
    // Safeguard: remember the session cookie ourselves too and always send it, in case the cookie jar misses it.
    @Volatile private var sessionToken: String? = null

    private val http = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .addInterceptor { chain ->
            val token = sessionToken
            val outgoing = if (token != null && chain.request().header("Cookie") == null) {
                chain.request().newBuilder().header("Cookie", "$SESSION_COOKIE=$token").build()
            } else chain.request()
            val response = chain.proceed(outgoing)
            for (line in response.headers("Set-Cookie")) {
                if (line.startsWith("$SESSION_COOKIE=")) {
                    val value = line.substringAfter('=').substringBefore(';')
                    sessionToken = if (value.isBlank() || line.contains("Max-Age=0", ignoreCase = true)) null else value
                }
            }
            response
        }
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    val baseUrl: String get() = settings.baseUrl

    /** Points the app at another server. Sign-in cookies belong to the old server, so they are cleared. */
    fun changeServer(address: String) {
        settings.baseUrl = address
        sessionToken = null
        cookieJar.clear()
    }

    fun clearSession() {
        sessionToken = null
        cookieJar.clear()
    }

    suspend fun login(joinCode: String, name: String, pin: String): SessionDto {
        val body = json.encodeToString(LoginRequest.serializer(), LoginRequest(joinCode.trim().uppercase(), name.trim(), pin))
        return request("POST", "/api/student/login", body) { json.decodeFromString(SessionDto.serializer(), it) }
    }

    suspend fun me(): SessionDto =
        request("GET", "/api/student/me", null) { json.decodeFromString(SessionDto.serializer(), it) }

    suspend fun logout() {
        request("POST", "/api/student/logout", "{}") { }
    }

    suspend fun lessons(): List<LessonDto> =
        request("GET", "/api/student/lessons", null) { json.decodeFromString(LessonsResponse.serializer(), it) }.lessons

    suspend fun progress(): ProgressDto =
        request("GET", "/api/student/progress", null) { json.decodeFromString(ProgressDto.serializer(), it) }

    /** Sends one answer for a lesson. The server checks it and saves the result for the teacher. */
    suspend fun practice(lessonId: String, answer: Int): ExplanationDto {
        val body = json.encodeToString(PracticeRequest.serializer(), PracticeRequest(lessonId, listOf(answer)))
        val response = request("POST", "/api/student/practice", body) {
            json.decodeFromString(PracticeResponse.serializer(), it)
        }
        return response.explanations.firstOrNull() ?: throw ApiException("The server did not send an explanation.")
    }

    private suspend fun <T> request(method: String, path: String, body: String?, parse: (String) -> T): T =
        withContext(Dispatchers.IO) {
            val url = try {
                (settings.baseUrl.trimEnd('/') + path).toHttpUrl()
            } catch (e: IllegalArgumentException) {
                throw ApiException("The server address is not valid. Check it in Server settings.")
            }
            val requestBody = body?.toRequestBody(JSON_TYPE)
            val httpRequest = Request.Builder().url(url).method(method, requestBody).build()
            try {
                http.newCall(httpRequest).execute().use { response ->
                    val text = response.body?.string().orEmpty()
                    if (!response.isSuccessful) throw ApiException(parseErrorMessage(text, response.code), response.code, path)
                    try {
                        parse(text)
                    } catch (e: IllegalArgumentException) {
                        // kotlinx.serialization's SerializationException is an IllegalArgumentException
                        throw ApiException("The server sent an answer the app did not understand.")
                    }
                }
            } catch (e: ApiException) {
                throw e
            } catch (e: IOException) {
                throw ApiException("Cannot reach the server. Check the address and your connection.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throw ApiException("Something went wrong. Please try again.")
            }
        }

    private companion object {
        const val SESSION_COOKIE = "aral_student_session"
        val JSON_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
