package app.circleciel.source

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Read-only MangaDex demonstrator adapter.
 * MangaDex requires visible attribution and scanlation-group credit, and prohibits ads/paid
 * services on apps using its API. Keep this source free of monetization and honor takedowns.
 */
class MangaDexSource : MangaSource {
    override val id: String = "mangadex"
    override val displayName: String = "MangaDex"

    override suspend fun search(query: String, offset: Int, limit: Int): SourceSearchResult =
        withContext(Dispatchers.IO) {
            require(offset >= 0) { "Offset cannot be negative." }
            require(limit in 1..100) { "Limit must be between 1 and 100." }
            val trimmed = query.trim()
            require(trimmed.isNotEmpty()) { "Enter a title to search." }

            val encoded = URLEncoder.encode(trimmed, Charsets.UTF_8.name())
            val endpoint = URL(
                "https://api.mangadex.org/manga?title=$encoded&limit=$limit&offset=$offset" +
                    "&includes[]=cover_art&contentRating[]=safe&order[relevance]=desc"
            )
            val connection = (endpoint.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "CircleCiel/0.1.0 (Android; https://github.com/kage049754/Circle-Ciel)")
            }

            try {
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (status !in 200..299) {
                    throw IOException("MangaDex returned HTTP $status.")
                }
                val root = JSONObject(body)
                val data = root.optJSONArray("data")
                val items = buildList {
                    if (data != null) {
                        for (index in 0 until data.length()) {
                            val manga = data.optJSONObject(index) ?: continue
                            val attributes = manga.optJSONObject("attributes") ?: JSONObject()
                            val titleMap = attributes.optJSONObject("title") ?: JSONObject()
                            val title = titleMap.optString("en").takeIf { it.isNotBlank() }
                                ?: titleMap.keys().asSequence().map { titleMap.optString(it) }
                                    .firstOrNull { it.isNotBlank() }
                                ?: "Untitled"

                            val relationships = manga.optJSONArray("relationships")
                            var coverFile: String? = null
                            if (relationships != null) {
                                for (relationshipIndex in 0 until relationships.length()) {
                                    val relation = relationships.optJSONObject(relationshipIndex) ?: continue
                                    if (relation.optString("type") == "cover_art") {
                                        coverFile = relation.optJSONObject("attributes")
                                            ?.optString("fileName")
                                            ?.takeIf { it.isNotBlank() }
                                        if (coverFile != null) break
                                    }
                                }
                            }
                            val descriptionMap = attributes.optJSONObject("description") ?: JSONObject()
                            val description = descriptionMap.optString("en")
                                .ifBlank { descriptionMap.keys().asSequence().map { descriptionMap.optString(it) }.firstOrNull().orEmpty() }
                            val mangaId = manga.optString("id")
                            add(
                                MangaSeries(
                                    id = mangaId,
                                    title = title,
                                    description = description,
                                    coverUrl = coverFile?.let {
                                        "https://uploads.mangadex.org/covers/$mangaId/$it.256.jpg"
                                    },
                                    sourceId = id
                                )
                            )
                        }
                    }
                }
                SourceSearchResult(items = items, total = root.optInt("total", items.size))
            } finally {
                connection.disconnect()
            }
        }
}
