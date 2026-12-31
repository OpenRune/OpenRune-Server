package org.rsmod.tools.mcp.wiki

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import org.jsoup.Jsoup

data class WikiSearchHit(
    val title: String,
    val snippet: String,
)

data class WikiPage(
    val title: String,
    val text: String,
    val url: String,
    val lastEdited: String? = null,
    val revisionId: String? = null,
)

data class WikiRevision(
    val id: String,
    val timestamp: String,
    val user: String,
    val comment: String,
)

class WikiClient(
    private val client: HttpClient,
    private val mapper: ObjectMapper,
    private val apiBaseUrl: String = "https://oldschool.runescape.wiki/api.php",
) {
    private val cache = ConcurrentHashMap<String, Cached>()

    suspend fun search(query: String, limit: Int): List<WikiSearchHit> {
        cached<List<WikiSearchHit>>("s:$query:$limit")?.let { return it }
        val body =
            client
                .get(apiBaseUrl) {
                    parameter("action", "query")
                    parameter("list", "search")
                    parameter("srsearch", query)
                    parameter("srlimit", limit)
                    parameter("format", "json")
                    parameter("formatversion", "2")
                    parameter("utf8", "1")
                }
                .bodyAsText()

        val root = mapper.readTree(body)
        val error = root.path("error")
        if (!error.isMissingNode && !error.isNull) {
            throw IllegalStateException(error.path("info").asText("Wiki search error"))
        }

        return root
            .path("query")
            .path("search")
            .map {
                WikiSearchHit(
                    title = it.path("title").asText(""),
                    snippet = htmlToText(it.path("snippet").asText("")),
                )
            }
            .filter { it.title.isNotBlank() }
            .also { store("s:$query:$limit", it) }
    }

    suspend fun page(title: String, maxChars: Int): WikiPage {
        cached<WikiPage>("p:$title:$maxChars")?.let { return it }
        val body =
            client
                .get(apiBaseUrl) {
                    parameter("action", "parse")
                    parameter("page", title)
                    parameter("prop", "text|displaytitle|revid")
                    parameter("format", "json")
                    parameter("formatversion", "2")
                    parameter("utf8", "1")
                }
                .bodyAsText()

        val root = mapper.readTree(body)
        val error = root.path("error")
        if (!error.isMissingNode && !error.isNull) {
            throw IllegalStateException(error.path("info").asText("Wiki page lookup error"))
        }

        val parse = root.path("parse")
        val resolvedTitle = parse.path("title").asText(title)
        val html = parseTextField(parse.path("text"))
        val cleaned = htmlToText(html, preserveBreaks = true)
        val clipped =
            when {
                cleaned.length <= maxChars -> cleaned
                maxChars > 3 -> cleaned.take(maxChars - 3) + "..."
                else -> cleaned.take(maxChars)
            }

        val revisionId = parse.path("revid").asText("").ifBlank { null }
        return WikiPage(
            title = resolvedTitle,
            text = clipped,
            url = wikiUrlForTitle(resolvedTitle),
            revisionId = revisionId,
        ).also { store("p:$title:$maxChars", it) }
    }

    suspend fun history(title: String, limit: Int): List<WikiRevision> {
        val body =
            client
                .get(apiBaseUrl) {
                    parameter("action", "query")
                    parameter("prop", "revisions")
                    parameter("rvprop", "ids|timestamp|user|comment")
                    parameter("rvlimit", limit.coerceIn(1, 20))
                    parameter("titles", title)
                    parameter("format", "json")
                    parameter("formatversion", "2")
                    parameter("utf8", "1")
                }
                .bodyAsText()
        val page = mapper.readTree(body).path("query").path("pages").firstOrNull()
        if (page == null || page.path("missing").asBoolean(false)) {
            throw IllegalStateException("The page '$title' does not exist.")
        }
        return page.path("revisions").map { revision ->
            WikiRevision(
                id = revision.path("revid").asText(""),
                timestamp = revision.path("timestamp").asText(""),
                user = revision.path("user").asText(""),
                comment = revision.path("comment").asText(""),
            )
        }
    }

    suspend fun transcript(title: String): WikiPage {
        val resolved = WikiTranscript.titleFor(title)
        cached<WikiPage>("t:$resolved")?.let { return it }
        val source = rawPageSource(resolved)
        return WikiPage(
            title = resolved,
            text = source,
            url = wikiUrlForTitle(resolved),
        ).also { store("t:$resolved", it) }
    }

    suspend fun rawPageSource(title: String): String {
        cached<String>("r:$title")?.let { return it }
        val body =
            client
                .get(apiBaseUrl) {
                    parameter("action", "query")
                    parameter("prop", "revisions")
                    parameter("rvprop", "content")
                    parameter("rvslots", "main")
                    parameter("titles", title)
                    parameter("format", "json")
                    parameter("formatversion", "2")
                    parameter("utf8", "1")
                }
                .bodyAsText()

        val root = mapper.readTree(body)
        val error = root.path("error")
        if (!error.isMissingNode && !error.isNull) {
            throw IllegalStateException(error.path("info").asText("Wiki source lookup error"))
        }

        val page = root.path("query").path("pages").firstOrNull()
        val missing = page?.path("missing")?.asBoolean(false) ?: true
        if (missing) {
            throw IllegalStateException("The page '$title' does not exist.")
        }

        val revision = page.path("revisions").firstOrNull()
        val fromMainSlot = revision?.path("slots")?.path("main")?.path("content")?.asText("").orEmpty()
        val fallback = revision?.path("content")?.asText("").orEmpty()
        val content = if (fromMainSlot.isNotBlank()) fromMainSlot else fallback
        if (content.isBlank()) {
            throw IllegalStateException("No wikitext source available for '$title'.")
        }
        store("r:$title", content)
        return content
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> cached(key: String): T? {
        val hit = cache[key] ?: return null
        if (System.currentTimeMillis() - hit.atMs > CACHE_MS) {
            cache.remove(key)
            return null
        }
        return hit.value as T
    }

    private fun store(key: String, value: Any) {
        cache[key] = Cached(System.currentTimeMillis(), value)
    }

    private data class Cached(val atMs: Long, val value: Any)

    private fun parseTextField(node: JsonNode): String {
        if (node.isTextual) {
            return node.asText()
        }
        if (node.isObject) {
            return node.path("*").asText("")
        }
        return ""
    }

    internal fun wikiUrlForTitle(title: String): String {
        val slug = title.replace(' ', '_')
        val encoded = URLEncoder.encode(slug, StandardCharsets.UTF_8).replace("+", "%20")
        return "https://oldschool.runescape.wiki/w/$encoded"
    }

    private fun htmlToText(html: String, preserveBreaks: Boolean = false): String {
        val doc = Jsoup.parse(html)
        if (!preserveBreaks) {
            return doc.text().replace(Regex("\\s+"), " ").trim()
        }
        doc.select("br").append("\\n")
        doc.select("p, li, h1, h2, h3, h4, tr, div").prepend("\\n")
        return doc.text().replace("\\n", "\n").replace(Regex("[ \\t]+"), " ").trim()
    }

    private companion object {
        private const val CACHE_MS = 10 * 60 * 1000L
    }
}
