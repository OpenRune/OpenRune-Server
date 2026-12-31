package org.rsmod.api.mcp

import com.github.michaelbull.logging.InlineLogger
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URI
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Serves MCP on `/mcp`, the calls made so far on `/log`, the same two of a game client below
 * `/client/` and the dashboard everywhere else.
 */
internal class McpHttpServer(
    port: Int,
    private val protocol: McpProtocol,
    private val dashboard: DashboardFiles,
    private val client: ClientLink,
) {
    private val logger = InlineLogger()
    private val address = InetSocketAddress(InetAddress.getLoopbackAddress(), port)
    private var server: HttpServer? = null
    private var executor: ExecutorService? = null

    /** The port in use, which differs from the configured one if that was 0. */
    val port: Int
        get() = checkNotNull(server).address.port

    fun start() {
        val server = HttpServer.create(address, 0)
        val executor = Executors.newVirtualThreadPerTaskExecutor()
        server.executor = executor
        server.createContext("/") { exchange -> exchange.use(::answerSafely) }
        server.start()
        this.server = server
        this.executor = executor
    }

    fun stop() {
        server?.stop(0)
        executor?.shutdownNow()
    }

    private fun answerSafely(exchange: HttpExchange) {
        try {
            answer(exchange)
        } catch (e: Exception) {
            logger.warn(e) { "Could not answer ${exchange.requestURI}." }
        }
    }

    private fun answer(exchange: HttpExchange) {
        val path = exchange.requestURI.path
        val expectedMethod = if (path.endsWith("/mcp")) "POST" else "GET"
        when {
            !isLocal(exchange) -> exchange.respond(403, "Only pages of this server may ask.")
            exchange.requestMethod != expectedMethod ->
                exchange.respond(405, "Use $expectedMethod.")
            path == "/mcp" -> answerMcp(exchange)
            path == "/log" -> answerLog(exchange)
            path.startsWith(CLIENT_PATH) -> answerForClient(exchange)
            else -> answerFile(exchange, path)
        }
    }

    /**
     * Any web page can send requests to 127.0.0.1, and one that points its own domain there can
     * even read the answers. Browsers name both in these headers, so neither gets through.
     */
    private fun isLocal(exchange: HttpExchange): Boolean {
        val origin = exchange.requestHeaders.getFirst("Origin")
        val host = exchange.requestHeaders.getFirst("Host")
        return (origin == null || isLocal(origin)) && host != null && isLocal("http://$host")
    }

    private fun isLocal(url: String): Boolean =
        runCatching { URI(url).host }.getOrNull()?.lowercase() in LOCAL_HOSTS

    private fun answerMcp(exchange: HttpExchange) {
        val body = readBody(exchange) ?: return
        val answer = protocol.handle(body)
        if (answer == null) {
            exchange.sendResponseHeaders(202, NO_BODY)
        } else {
            exchange.respond(200, "application/json", answer.toString().toByteArray())
        }
    }

    private fun readBody(exchange: HttpExchange): ByteArray? {
        val body = exchange.requestBody.readNBytes(MAX_REQUEST_BYTES + 1)
        if (body.size <= MAX_REQUEST_BYTES) {
            return body
        }
        exchange.respond(413, "The request is too large.")
        return null
    }

    /** No client running is the normal state of a server and answered with 204, not an error. */
    private fun answerForClient(exchange: HttpExchange) {
        val body = readBody(exchange) ?: return
        val path = exchange.requestURI.toString().removePrefix(CLIENT_PATH)
        val answer = client.forward(exchange.requestMethod, "/$path", body)
        if (answer == null) {
            exchange.sendResponseHeaders(204, NO_BODY)
            return
        }
        val contentType = answer.headers().firstValue("Content-Type").orElse("application/json")
        exchange.respond(answer.statusCode(), contentType, answer.body())
    }

    private fun answerLog(exchange: HttpExchange) {
        val lastId = exchange.requestURI.query?.removePrefix("after=")?.toLongOrNull() ?: 0
        val activity = protocol.activitySince(lastId).toString()
        exchange.respond(200, "application/json", activity.toByteArray())
    }

    private fun answerFile(exchange: HttpExchange, path: String) {
        val file = dashboard.find(path)
        if (file == null) {
            exchange.respond(404, "There is nothing at $path.")
            return
        }
        // An updated server must never meet an older script from the browser's cache.
        exchange.responseHeaders["Cache-Control"] = "no-store"
        exchange.respond(200, file.contentType, file.content)
    }

    private fun HttpExchange.respond(status: Int, message: String) {
        respond(status, "text/plain; charset=utf-8", message.toByteArray())
    }

    private fun HttpExchange.respond(status: Int, contentType: String, content: ByteArray) {
        responseHeaders["Content-Type"] = contentType
        responseHeaders["X-Content-Type-Options"] = "nosniff"
        sendResponseHeaders(status, if (content.isEmpty()) NO_BODY else content.size.toLong())
        responseBody.write(content)
    }

    private companion object {
        private const val MAX_REQUEST_BYTES = 2 * 1024 * 1024
        private const val NO_BODY = -1L
        private const val CLIENT_PATH = "/client/"
        private val LOCAL_HOSTS = setOf("localhost", "127.0.0.1", "[::1]")
    }
}
