package com.it342g02.groupname.thedownfallofusall.arallink.remote

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

/**
 * The website keeps a student signed in with an HttpOnly cookie. This jar stores that cookie on the phone,
 * so a student stays signed in when the app is closed (until the website's session expires).
 */
class PersistentCookieJar(context: Context) : CookieJar {
    private val prefs = context.getSharedPreferences("session_cookies", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(StoredCookie.serializer())
    private val cookies = mutableListOf<Cookie>()

    init {
        val stored = prefs.getString(KEY_COOKIES, null)
        if (stored != null) {
            val restored = runCatching { json.decodeFromString(serializer, stored) }.getOrDefault(emptyList())
            restored.forEach { item -> runCatching { item.toCookie() }.getOrNull()?.let { cookies.add(it) } }
        }
    }

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        for (cookie in cookies) {
            this.cookies.removeAll { it.name == cookie.name && it.domain == cookie.domain && it.path == cookie.path }
            // A cookie that is already expired is the website's way of saying "delete it" (sign out).
            if (cookie.expiresAt > System.currentTimeMillis()) this.cookies.add(cookie)
        }
        persist()
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        val before = cookies.size
        cookies.removeAll { it.expiresAt <= now }
        if (cookies.size != before) persist()
        return cookies.filter { it.matches(url) }
    }

    @Synchronized
    fun clear() {
        cookies.clear()
        persist()
    }

    private fun persist() {
        val data = cookies.map { it.toStored() }
        prefs.edit().putString(KEY_COOKIES, json.encodeToString(serializer, data)).apply()
    }

    private companion object {
        const val KEY_COOKIES = "cookies"
    }
}

@Serializable
private data class StoredCookie(
    val name: String,
    val value: String,
    val expiresAt: Long,
    val domain: String,
    val path: String,
    val secure: Boolean,
    val httpOnly: Boolean,
    val hostOnly: Boolean,
)

private fun Cookie.toStored() = StoredCookie(name, value, expiresAt, domain, path, secure, httpOnly, hostOnly)

private fun StoredCookie.toCookie(): Cookie {
    val builder = Cookie.Builder().name(name).value(value).expiresAt(expiresAt).path(path)
    if (hostOnly) builder.hostOnlyDomain(domain) else builder.domain(domain)
    if (secure) builder.secure()
    if (httpOnly) builder.httpOnly()
    return builder.build()
}
