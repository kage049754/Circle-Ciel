package app.circleciel.extensions

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

/**
 * Read-only repository client. It never downloads or installs extension APKs.
 *
 * External extension-list origins require explicit approval. HTTP redirects are
 * deliberately disabled so a repository cannot silently redirect to another host.
 * Call from Dispatchers.IO; this class does blocking network I/O.
 */
class ExtensionRepositoryClient {
    data class Snapshot(
        val repositoryUrl: String,
        val index: ExtensionIndexParser.Index,
        val extensionListUrl: String,
        val extensions: List<ExtensionIndexParser.Extension>
    )

    @Throws(IOException::class, IllegalArgumentException::class)
    fun load(
        repositoryIndexUrl: String,
        approvedExternalOrigins: Set<String> = emptySet()
    ): Snapshot {
        val indexBytes = fetchBounded(repositoryIndexUrl)
        val parsed = ExtensionIndexParser.parse(indexBytes, repositoryIndexUrl)
        val declaredListUrl = parsed.extensionListUrl
        if (declaredListUrl == null) {
            return Snapshot(repositoryIndexUrl, parsed, repositoryIndexUrl, parsed.extensions)
        }

        val resolvedListUrl = ExtensionIndexParser.resolveExtensionListUrl(
            repositoryIndexUrl,
            declaredListUrl
        )
        requireApprovedListOrigin(repositoryIndexUrl, resolvedListUrl, approvedExternalOrigins)

        val extensions = ExtensionIndexParser.parseRemoteExtensionList(fetchBounded(resolvedListUrl))
        return Snapshot(repositoryIndexUrl, parsed, resolvedListUrl, extensions)
    }

    private fun fetchBounded(url: String): ByteArray {
        require(url.length <= 8 * 1024) { "The repository URL is too long." }
        val uri = URI(url)
        require(uri.isAbsolute && uri.scheme.equals("https", true) &&
            !uri.host.isNullOrBlank() && uri.userInfo == null && uri.fragment == null) {
            "Repository resources must use absolute HTTPS URLs without credentials or fragments."
        }

        val connection = (URL(url).openConnection() as? HttpsURLConnection)
            ?: throw IllegalArgumentException("Only HTTPS repository resources are supported.")
        connection.instanceFollowRedirects = false
        connection.connectTimeout = CONNECT_TIMEOUT_MS
        connection.readTimeout = READ_TIMEOUT_MS
        connection.useCaches = false
        connection.requestMethod = "GET"
        connection.setRequestProperty("Accept", "application/octet-stream")
        connection.setRequestProperty("Accept-Encoding", "identity")

        try {
            val status = connection.responseCode
            if (status in 300..399) {
                throw IOException("Repository redirects are blocked. Review the repository URL and approve its new origin explicitly.")
            }
            if (status != HttpURLConnection.HTTP_OK) {
                throw IOException("Repository request failed with HTTP $status.")
            }
            val length = connection.contentLength.toLong()
            if (length > ExtensionIndexParser.MAX_INDEX_BYTES) {
                throw IOException("Repository response exceeds the 4 MiB limit.")
            }
            val output = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(8 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (output.size().toLong() + count > ExtensionIndexParser.MAX_INDEX_BYTES) {
                        throw IOException("Repository response exceeds the 4 MiB limit.")
                    }
                    output.write(buffer, 0, count)
                }
            }
            if (output.size() == 0) throw IOException("Repository response is empty.")
            return output.toByteArray()
        } finally {
            connection.disconnect()
        }
    }

    internal fun requireApprovedListOrigin(
        repositoryIndexUrl: String,
        resolvedListUrl: String,
        approvedExternalOrigins: Set<String>
    ) {
        val indexOrigin = originOf(repositoryIndexUrl)
        val listOrigin = originOf(resolvedListUrl)
        if (listOrigin != indexOrigin) {
            val approved = approvedExternalOrigins.mapTo(mutableSetOf(), ::originOf)
            require(listOrigin in approved) {
                "The extension list is hosted on a different origin. Approve $listOrigin before loading it."
            }
        }
    }

    internal fun originOf(value: String): String {
        val uri = URI(value)
        require(uri.isAbsolute && uri.scheme.equals("https", true) &&
            !uri.host.isNullOrBlank() && uri.userInfo == null && uri.fragment == null) {
            "An approved repository origin must be a valid HTTPS URL."
        }
        val port = if (uri.port == -1) 443 else uri.port
        return "https://${uri.host.lowercase(Locale.ROOT)}:$port"
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 10_000
        const val READ_TIMEOUT_MS = 15_000
    }
}
