package com.anurag.crest.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException
import java.security.MessageDigest
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

const val KEY_REJECTED = "The key was not accepted."

class HttpError(val code: Int, message: String) : IOException(message)

/** HTTP GET with a disk cache. A failed refresh falls back to the last good copy. */
class Net(private val dir: File) {
    private class Host(val max: Int, val windowMs: Long) {
        val lock = Mutex()
        val sent = ArrayDeque<Long>()
        var blockedUntil = 0L
    }

    // Each kept under the provider's published limit. One lock per host means one request at a
    // time, which Lichess asks for.
    private val hosts = ConcurrentHashMap(
        mapOf(
            "api.football-data.org" to Host(9, 61_000),
            "api.jolpi.ca" to Host(3, 1_100),
        )
    )

    suspend fun text(url: String, ttl: Duration, headers: Map<String, String> = emptyMap(), cacheKey: String = url) =
        String(bytes(url, ttl, headers, cacheKey))

    suspend fun bytes(
        url: String, ttl: Duration, headers: Map<String, String> = emptyMap(), cacheKey: String = url,
    ): ByteArray = withContext(Dispatchers.IO) {
        val file = File(dir, sha(cacheKey))
        fun fresh() = file.exists() && System.currentTimeMillis() - file.lastModified() in 0 until ttl.toMillis()
        if (fresh()) return@withContext file.readBytes()
        val host = hosts.getOrPut(URL(url).host) { Host(30, 60_000) }
        host.lock.withLock {
            if (fresh()) return@withLock file.readBytes()
            try {
                host.waitForSlot()
                val body = fetch(url, headers, host)
                dir.mkdirs()
                val tmp = File(dir, file.name + ".tmp")
                tmp.writeBytes(body)
                tmp.renameTo(file)
                body
            } catch (e: IOException) {
                val rejectedKey = e is HttpError && e.code in listOf(400, 401, 403)
                if (file.exists() && !rejectedKey) file.readBytes() else throw e
            }
        }
    }

    fun age(cacheKey: String): Duration? =
        File(dir, sha(cacheKey)).takeIf { it.exists() }
            ?.let { Duration.ofMillis(System.currentTimeMillis() - it.lastModified()) }

    fun forget(cacheKey: String) { File(dir, sha(cacheKey)).delete() }

    private suspend fun Host.waitForSlot() {
        val now = System.currentTimeMillis()
        if (now < blockedUntil) throw HttpError(429, "Too many requests. Try again in a minute.")
        while (sent.isNotEmpty() && now - sent.first() > windowMs) sent.removeFirst()
        if (sent.size >= max) {
            delay(windowMs - (now - sent.first()))
            sent.removeFirst()
        }
        sent.addLast(System.currentTimeMillis())
    }

    private fun fetch(url: String, headers: Map<String, String>, host: Host): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000
            c.readTimeout = 20_000
            c.setRequestProperty("User-Agent", "Crest for Android")
            headers.forEach(c::setRequestProperty)
            val code = c.responseCode
            if (code == 429) {
                val wait = c.getHeaderField("Retry-After")?.toLongOrNull() ?: 60
                host.blockedUntil = System.currentTimeMillis() + wait * 1000
                throw HttpError(429, "Too many requests. Try again in a minute.")
            }
            // football-data.org answers 400, not 401, to a bad key.
            val badKey = code == 401 || code == 403 ||
                (code == 400 && "token is invalid" in c.errorStream?.use { String(it.readBytes()) }.orEmpty())
            if (badKey) throw HttpError(code, KEY_REJECTED)
            if (code !in 200..299) throw HttpError(code, "The server answered with error $code.")
            return c.inputStream.use { it.readBytes() }
        } catch (e: UnknownHostException) {
            throw IOException("You are offline.")
        } finally {
            c.disconnect()
        }
    }

    private fun sha(s: String) =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }.take(40)
}
