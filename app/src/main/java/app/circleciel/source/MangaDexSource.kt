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

    override suspend fun getSeries(seriesId: String): MangaSeries = withContext(Dispatchers.IO) {
        require(seriesId.isNotBlank()) { "Series ID is required." }
        val manga = requestJson("/manga/$seriesId?includes[]=cover_art")
            .optJSONObject("data") ?: throw IOException("MangaDex returned no series.")
        val attributes = manga.optJSONObject("attributes") ?: JSONObject()
        val titleMap = attributes.optJSONObject("title") ?: JSONObject()
        val title = titleMap.optString("en").ifBlank {
            titleMap.keys().asSequence().map { titleMap.optString(it) }.firstOrNull { it.isNotBlank() } ?: "Untitled"
        }
        val descriptionMap = attributes.optJSONObject("description") ?: JSONObject()
        val description = descriptionMap.optString("en").ifBlank {
            descriptionMap.keys().asSequence().map { descriptionMap.optString(it) }.firstOrNull().orEmpty()
        }
        var coverFile: String? = null
        val relationships = manga.optJSONArray("relationships")
        if (relationships != null) {
            for (index in 0 until relationships.length()) {
                val relation = relationships.optJSONObject(index) ?: continue
                if (relation.optString("type") == "cover_art") {
                    coverFile = relation.optJSONObject("attributes")?.optString("fileName")
                        ?.takeIf { it.isNotBlank() }
                    if (coverFile != null) break
                }
            }
        }
        MangaSeries(
            id = manga.optString("id", seriesId),
            title = title,
            description = description,
            coverUrl = coverFile?.let { "https://uploads.mangadex.org/covers/$seriesId/$it.512.jpg" },
            sourceId = id
        )
    }

    override suspend fun getChapters(
        seriesId: String,
        language: String,
        offset: Int,
        limit: Int
    ): SourceChapterResult = withContext(Dispatchers.IO) {
        require(seriesId.isNotBlank()) { "Series ID is required." }
        require(offset >= 0) { "Offset cannot be negative." }
        require(limit in 1..100) { "Limit must be between 1 and 100." }
        val encodedLanguage = URLEncoder.encode(language, Charsets.UTF_8.name())
        val path = "/manga/$seriesId/feed?translatedLanguage[]=$encodedLanguage&limit=$limit&offset=$offset" +
            "&order[volume]=desc&order[chapter]=desc&includes[]=scanlation_group"
        val root = requestJson(path)
        val data = root.optJSONArray("data")
        val chapters = buildList {
            if (data != null) {
                for (index in 0 until data.length()) {
                    val chapter = data.optJSONObject(index) ?: continue
                    val attributes = chapter.optJSONObject("attributes") ?: JSONObject()
                    val chapterRelationships = chapter.optJSONArray("relationships")
                    var groupName: String? = null
                    if (chapterRelationships != null) {
                        for (relationIndex in 0 until chapterRelationships.length()) {
                            val relation = chapterRelationships.optJSONObject(relationIndex) ?: continue
                            if (relation.optString("type") == "scanlation_group") {
                                groupName = relation.optJSONObject("attributes")?.optString("name")
                                    ?.takeIf { it.isNotBlank() }
                                if (groupName != null) break
                            }
                        }
                    }
                    add(
                        MangaChapter(
                            id = chapter.optString("id"),
                            chapterNumber = attributes.optString("chapter").takeIf { it.isNotBlank() && it != "null" },
                            title = attributes.optString("title").takeIf { it.isNotBlank() },
                            language = attributes.optString("translatedLanguage", language),
                            scanlationGroup = groupName,
                            publishAt = attributes.optString("publishAt"),
                            sourceId = id
                        )
                    )
                }
            }
        }
        SourceChapterResult(chapters, root.optInt("total", chapters.size))
    }


    override suspend fun getPages(chapterId: String, dataSaver: Boolean): List<ChapterPage> =
        withContext(Dispatchers.IO) {
            require(chapterId.isNotBlank()) { "Chapter ID is required." }
            val root = requestJson("/at-home/server/$chapterId")
            val baseUrl = root.optString("baseUrl").takeIf { it.startsWith("https://") }
                ?: throw IOException("MangaDex returned an invalid page server.")
            val chapter = root.optJSONObject("chapter") ?: throw IOException("MangaDex returned no chapter page data.")
            val hash = chapter.optString("hash").takeIf { it.isNotBlank() }
                ?: throw IOException("MangaDex returned no chapter hash.")
            val fileNames = chapter.optJSONArray(if (dataSaver) "dataSaver" else "data")
                ?: throw IOException("No pages are available for this chapter.")
            buildList {
                for (index in 0 until fileNames.length()) {
                    val fileName = fileNames.optString(index).takeIf { it.isNotBlank() } ?: continue
                    val encodedName = java.net.URLEncoder.encode(fileName, Charsets.UTF_8.name()).replace("+", "%20")
                    add(
                        ChapterPage(
                            index = index,
                            imageUrl = "$baseUrl/${if (dataSaver) "data-saver" else "data"}/$hash/$encodedName",
                            sourceId = id
                        )
                    )
                }
            }.also { if (it.isEmpty()) throw IOException("MangaDex returned an empty chapter.") }
        }

    private fun requestJson(path: String): JSONObject {
        val connection = (URL("https://api.mangadex.org$path").openConnection() as HttpURLConnection).apply {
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
            if (status !in 200..299) throw IOException("MangaDex returned HTTP $status.")
            return JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }

}
