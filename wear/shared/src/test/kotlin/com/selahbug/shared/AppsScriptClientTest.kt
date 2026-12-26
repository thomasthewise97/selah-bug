package com.selahbug.shared

import com.sun.net.httpserver.HttpServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicReference

class AppsScriptClientTest {
    @Test
    fun postFollows302WithGetAndKeepsBodyOnFirstRequest() {
        val seenPostBody = AtomicReference("")
        val seenRedirectMethod = AtomicReference("")
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/exec") { exchange ->
            val body = exchange.requestBody.readBytes().toString(StandardCharsets.UTF_8)
            seenPostBody.set(body)
            exchange.responseHeaders.add("Location", "/usercontent")
            exchange.sendResponseHeaders(302, -1)
            exchange.close()
        }
        server.createContext("/usercontent") { exchange ->
            seenRedirectMethod.set(exchange.requestMethod)
            val bytes = """{"success":true,"updated":42}""".toByteArray(StandardCharsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val port = server.address.port
            val client = AppsScriptClient()
            val response = client.post(
                "http://127.0.0.1:$port/exec",
                """{"action":"sync","data":{"name":"Selah"}}"""
            )
            assertTrue(response.contains("\"success\":true"))
            assertEquals("""{"action":"sync","data":{"name":"Selah"}}""", seenPostBody.get())
            assertEquals("GET", seenRedirectMethod.get())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun getFollows302AndReadsJson() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/exec") { exchange ->
            exchange.responseHeaders.add("Location", "/usercontent")
            exchange.sendResponseHeaders(302, -1)
            exchange.close()
        }
        server.createContext("/usercontent") { exchange ->
            val bytes = """{"success":true,"updated":7,"data":{"name":"Selah","sleeps":[]}}"""
                .toByteArray(StandardCharsets.UTF_8)
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val port = server.address.port
            val text = AppsScriptClient().get("http://127.0.0.1:$port/exec")
            val parsed = StateJson.parsePullResponse(text)
            assertTrue(parsed.success)
            assertEquals(7L, parsed.updated)
            assertEquals("Selah", parsed.data!!.name)
        } finally {
            server.stop(0)
        }
    }
}
