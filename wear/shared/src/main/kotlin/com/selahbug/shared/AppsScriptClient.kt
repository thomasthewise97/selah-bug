package com.selahbug.shared

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * Google Apps Script ContentService always 302s to script.googleusercontent.com.
 * After a POST, the follow-up request must be GET or the one-time URL returns 405.
 */
class AppsScriptClient(
    private val connectTimeoutMs: Int = 15000,
    private val readTimeoutMs: Int = 20000
) {
    fun get(url: String): String {
        val sep = if (url.contains("?")) "&" else "?"
        return request("GET", url + sep + "_t=" + System.currentTimeMillis(), null)
    }

    fun post(url: String, body: String): String {
        return request("POST", url, body)
    }

    internal fun request(method: String, url: String, body: String?): String {
        var currentUrl = url
        var currentMethod = method
        var currentBody = body
        repeat(8) {
            val conn = open(currentUrl, currentMethod)
            try {
                if (currentMethod == "POST" && currentBody != null) {
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "text/plain;charset=utf-8")
                    conn.outputStream.use { out ->
                        out.write(currentBody!!.toByteArray(StandardCharsets.UTF_8))
                    }
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                        ?: throw SyncException("Redirect without Location header")
                    currentUrl = resolve(currentUrl, location)
                    // Apps Script expects GET after the POST 302; GET 302s also follow as GET.
                    currentMethod = "GET"
                    currentBody = null
                    return@repeat
                }
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val text = stream?.let { readAll(it) }.orEmpty()
                if (code !in 200..299) {
                    throw SyncException("HTTP $code: ${text.take(180)}")
                }
                return text
            } finally {
                conn.disconnect()
            }
        }
        throw SyncException("Too many redirects")
    }

    private fun open(url: String, method: String): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = false
        conn.requestMethod = method
        conn.connectTimeout = connectTimeoutMs
        conn.readTimeout = readTimeoutMs
        conn.useCaches = false
        conn.setRequestProperty("Accept", "application/json,text/plain,*/*")
        return conn
    }

    private fun resolve(base: String, location: String): String {
        return URI(base).resolve(location).toString()
    }

    private fun readAll(stream: java.io.InputStream): String {
        return BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
    }
}

class SyncException(message: String) : Exception(message)
