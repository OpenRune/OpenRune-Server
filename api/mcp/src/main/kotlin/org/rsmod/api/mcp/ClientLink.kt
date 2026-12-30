package org.rsmod.api.mcp

import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/**
 * Passes the dashboard's requests on to the MCP server of a game client on this machine, so one
 * page shows both sides.
 */
internal class ClientLink(private val port: Int) {
    private val http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()

    fun rpc(body: ByteArray): ByteArray? = forward("POST", "/mcp", body)?.body()

    /** The client's answer, null when no client with the plugin is running. */
    fun forward(method: String, path: String, body: ByteArray): HttpResponse<ByteArray>? {
        val request =
            HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path"))
                .timeout(TIMEOUT)
                .header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofByteArray(body))
                .build()
        return try {
            http.send(request, HttpResponse.BodyHandlers.ofByteArray())
        } catch (_: IOException) {
            null
        }
    }

    private companion object {
        /** Longer than any tool of the client waits by itself. */
        private val TIMEOUT = Duration.ofMinutes(10)
    }
}
