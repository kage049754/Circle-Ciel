package app.circleciel.extensions.catalog

import app.circleciel.data.ExtensionStoreDao
import app.circleciel.data.ExtensionStoreEntity
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class FetchedExtensionIndex(
    val requestedUrl: String,
    val resolvedUrl: String,
    val index: ExtensionStoreIndex
)

data class ExtensionStorePreview(
    val repositoryUrl: String,
    val resolvedUrl: String,
    val index: ExtensionStoreIndex
)

sealed interface StoreTrustDecision {
    data class FirstUse(val observedFingerprint: String) : StoreTrustDecision
    data object Trusted : StoreTrustDecision
    data class KeyChanged(val pinnedFingerprint: String, val observedFingerprint: String) : StoreTrustDecision
}

class StoreSigningKeyChangedException(
    val pinnedFingerprint: String,
    val observedFingerprint: String
) : IOException("The extension store signing key changed. Refresh was blocked; review the new fingerprint manually.")

object ExtensionStoreSecurity {
    private val fingerprintPattern = Regex("[0-9a-fA-F]{64}")

    fun normalizeFingerprint(raw: String): String {
        val normalized = raw.trim()
        require(fingerprintPattern.matches(normalized)) {
            "Store signing-key fingerprint must be a 64-character SHA-256 value."
        }
        return normalized.lowercase()
    }

    fun normalizeIndexUrl(raw: String): String {
        if (raw.isBlank() || raw.length > 2_048) throw IllegalArgumentException("Store index URL is missing or too long.")
        val uri = try {
            URI(raw.trim()).normalize()
        } catch (failure: Exception) {
            throw IllegalArgumentException("Store index URL is invalid.", failure)
        }
        if (
            uri.scheme?.lowercase() != "https" ||
            uri.host.isNullOrBlank() ||
            uri.rawUserInfo != null ||
            uri.rawFragment != null
        ) {
            throw IllegalArgumentException("Extension stores must use an HTTPS URL without embedded credentials or fragments.")
        }
        return uri.toASCIIString()
    }

    fun storeId(repositoryUrl: String): String {
        val normalized = normalizeIndexUrl(repositoryUrl)
        return MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    fun evaluateTrust(pinnedFingerprint: String?, observedFingerprint: String): StoreTrustDecision {
        val observed = normalizeFingerprint(observedFingerprint)
        if (pinnedFingerprint == null) return StoreTrustDecision.FirstUse(observed)
        val pinned = normalizeFingerprint(pinnedFingerprint)
        return if (pinned == observed) {
            StoreTrustDecision.Trusted
        } else {
            StoreTrustDecision.KeyChanged(pinned, observed)
        }
    }
}

/**
 * HTTPS-only, bounded index downloader. Redirects are followed manually so a
 * secure index URL can never downgrade to HTTP. No APK is downloaded here.
 */
open class ExtensionStoreFetcher(
    private val connectTimeoutMs: Int = 10_000,
    private val readTimeoutMs: Int = 15_000,
    private val maxResponseBytes: Int = 16 * 1024 * 1024
) {
    open suspend fun fetch(indexUrl: String): FetchedExtensionIndex = withContext(Dispatchers.IO) {
        fetchBlocking(indexUrl)
    }

    private fun fetchBlocking(indexUrl: String): FetchedExtensionIndex {
        val requestedUrl = ExtensionStoreSecurity.normalizeIndexUrl(indexUrl)
        val indexDocument = downloadBoundedDocument(requestedUrl)
        var index = ExtensionIndexParser.parse(indexDocument.bytes)
        if (index.extensionListUrl != null) {
            val listUrl = ExtensionStoreSecurity.normalizeIndexUrl(index.extensionListUrl)
            val listDocument = downloadBoundedDocument(listUrl)
            index = index.copy(extensions = ExtensionIndexParser.parseExtensionList(listDocument.bytes))
        }
        return FetchedExtensionIndex(requestedUrl, indexDocument.resolvedUrl, index)
    }

    private fun downloadBoundedDocument(startUrl: String): DownloadedDocument {
        var currentUrl = ExtensionStoreSecurity.normalizeIndexUrl(startUrl)
        val visited = mutableSetOf<String>()

        repeat(MAX_REDIRECTS + 1) { redirectNumber ->
            if (!visited.add(currentUrl)) throw IOException("The extension store redirected in a loop.")
            val connection = try {
                URL(currentUrl).openConnection() as? HttpsURLConnection
                    ?: throw IOException("The extension store did not use HTTPS.")
            } catch (failure: Exception) {
                if (failure is IOException) throw failure
                throw IOException("Unable to open the extension store URL.", failure)
            }

            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = connectTimeoutMs
                connection.readTimeout = readTimeoutMs
                connection.setRequestProperty("Accept", "application/json, application/octet-stream, application/x-protobuf")
                connection.setRequestProperty("Accept-Encoding", "identity")
                connection.setRequestProperty("User-Agent", "CircleCiel/0.1")

                val status = connection.responseCode
                if (status in 300..399) {
                    if (redirectNumber == MAX_REDIRECTS) throw IOException("The extension store exceeded the redirect limit.")
                    val location = connection.getHeaderField("Location")
                        ?: throw IOException("The extension store returned a redirect without a location.")
                    val resolved = try {
                        URI(currentUrl).resolve(location).toString()
                    } catch (failure: Exception) {
                        throw IOException("The extension store returned an invalid redirect URL.", failure)
                    }
                    currentUrl = ExtensionStoreSecurity.normalizeIndexUrl(resolved)
                } else {
                    if (status !in 200..299) throw IOException("Extension store request failed with HTTP $status.")
                    val declaredLength = connection.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
                    if (declaredLength > maxResponseBytes.toLong()) {
                        throw IOException("The extension store response exceeds the size limit.")
                    }
                    val bytes = connection.inputStream.use { readBounded(it, maxResponseBytes) }
                    return DownloadedDocument(currentUrl, bytes)
                }
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("The extension store redirect limit was exceeded.")
    }

    private data class DownloadedDocument(val resolvedUrl: String, val bytes: ByteArray)

    private fun readBounded(input: java.io.InputStream, limit: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > limit) throw IOException("The extension store response exceeds the size limit.")
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private companion object {
        const val MAX_REDIRECTS = 3
    }
}

/**
 * Stores only a user-approved signing-key pin. A changed key blocks refresh;
 * package installation and extension execution are deliberately not included.
 */
class ExtensionStoreManager(
    private val dao: ExtensionStoreDao,
    private val fetcher: ExtensionStoreFetcher = ExtensionStoreFetcher()
) {
    suspend fun preview(repositoryUrl: String): ExtensionStorePreview {
        val normalized = ExtensionStoreSecurity.normalizeIndexUrl(repositoryUrl)
        val fetched = fetcher.fetch(normalized)
        return ExtensionStorePreview(normalized, fetched.resolvedUrl, fetched.index)
    }

    suspend fun trust(preview: ExtensionStorePreview, now: Long = System.currentTimeMillis()): ExtensionStoreEntity {
        val normalized = ExtensionStoreSecurity.normalizeIndexUrl(preview.repositoryUrl)
        if (normalized != preview.repositoryUrl) throw IllegalArgumentException("The preview URL changed; fetch it again.")
        if (dao.getStoreByUrl(normalized) != null) throw IllegalStateException("This extension store is already added.")

        // Re-fetch immediately before saving the pin. A preview left open while the
        // server's self-declared signing key changes must never pin stale metadata.
        val previewFingerprint = ExtensionStoreSecurity.normalizeFingerprint(preview.index.signingKeySha256)
        val latest = fetcher.fetch(normalized)
        when (val trust = ExtensionStoreSecurity.evaluateTrust(previewFingerprint, latest.index.signingKeySha256)) {
            StoreTrustDecision.Trusted -> Unit
            is StoreTrustDecision.KeyChanged -> throw StoreSigningKeyChangedException(
                trust.pinnedFingerprint,
                trust.observedFingerprint
            )
            is StoreTrustDecision.FirstUse -> error("A preview fingerprint must be present.")
        }

        val entity = ExtensionStoreEntity(
            storeId = ExtensionStoreSecurity.storeId(normalized),
            name = latest.index.name,
            badgeLabel = latest.index.badgeLabel,
            repositoryUrl = normalized,
            signingKeySha256 = ExtensionStoreSecurity.normalizeFingerprint(latest.index.signingKeySha256),
            addedAt = now,
            lastCheckedAt = now
        )
        dao.addStore(entity)
        return entity
    }

    suspend fun refresh(store: ExtensionStoreEntity): ExtensionStoreIndex {
        val normalizedUrl = ExtensionStoreSecurity.normalizeIndexUrl(store.repositoryUrl)
        if (normalizedUrl != store.repositoryUrl || store.storeId != ExtensionStoreSecurity.storeId(normalizedUrl)) {
            throw IOException("The saved store identity does not match its repository URL.")
        }
        val pinnedFingerprint = ExtensionStoreSecurity.normalizeFingerprint(store.signingKeySha256)
        val fetched = fetcher.fetch(normalizedUrl)
        when (val trust = ExtensionStoreSecurity.evaluateTrust(pinnedFingerprint, fetched.index.signingKeySha256)) {
            StoreTrustDecision.Trusted -> {
                dao.updateStoreMetadata(
                    store.storeId,
                    fetched.index.name,
                    fetched.index.badgeLabel,
                    System.currentTimeMillis()
                )
                return fetched.index
            }
            is StoreTrustDecision.KeyChanged -> throw StoreSigningKeyChangedException(
                trust.pinnedFingerprint,
                trust.observedFingerprint
            )
            is StoreTrustDecision.FirstUse -> error("A saved store must have a pinned signing key.")
        }
    }

    suspend fun remove(storeId: String) = dao.removeStore(storeId)
}
