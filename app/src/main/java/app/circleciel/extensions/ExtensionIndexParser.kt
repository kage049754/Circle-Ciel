package app.circleciel.extensions

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URI
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.zip.GZIPInputStream

/**
 * Bounded, read-only decoder for the Tachiyomix extension-store index protobuf.
 * This deliberately does not install, load, or execute extension code.
 */
object ExtensionIndexParser {
    const val MAX_INDEX_BYTES = 4 * 1024 * 1024
    const val MAX_EXTENSIONS = 20_000
    private const val MAX_FIELD_BYTES = MAX_INDEX_BYTES
    private const val MAX_STRING_BYTES = 16 * 1024

    data class Index(
        val name: String,
        val badgeLabel: String,
        val signingKey: String,
        val iconUrl: String?,
        val extensionListUrl: String?,
        val extensions: List<Extension>
    )

    data class Extension(
        val name: String,
        val packageName: String,
        val apkUrl: String,
        val iconUrl: String?,
        val jarUrl: String?,
        val extensionLib: String,
        val versionCode: Long,
        val versionName: String,
        val contentWarning: Int,
        val sources: List<Source>
    )

    data class Source(
        val id: Long,
        val name: String,
        val language: String,
        val homeUrl: String,
        val mirrorUrls: List<String>,
        val message: String?
    )

    fun parse(bytes: ByteArray, repositoryUrl: String): Index {
        require(bytes.isNotEmpty()) { "The extension index is empty." }
        require(bytes.size <= MAX_INDEX_BYTES) { "The extension index exceeds the 4 MiB limit." }
        requireHttps(repositoryUrl, "Repository URL")

        val payload = decompressIfGzip(bytes)
        val reader = ProtoReader(payload)
        var name = ""
        var badge = ""
        var signingKey = ""
        var icon: String? = null
        var listUrl: String? = null
        var extensions: List<Extension> = emptyList()
        var sawList = false

        while (reader.hasRemaining()) {
            val (field, wire) = reader.tag()
            when (field) {
                1 -> name = reader.string(wire)
                2 -> badge = reader.string(wire)
                3 -> signingKey = reader.string(wire)
                5 -> icon = reader.string(wire).also { requireHttps(it, "Index icon URL") }
                101 -> {
                    require(!sawList) { "The index contains multiple extension lists." }
                    extensions = parseExtensionListPayload(reader.bytes(wire))
                    sawList = true
                    listUrl = null
                }
                102 -> {
                    require(!sawList && extensions.isEmpty()) { "The index declares conflicting extension-list sources." }
                    listUrl = reader.string(wire).also(::validateDeclaredListLocation)
                }
                else -> reader.skip(wire)
            }
        }

        require(name.isNotBlank()) { "The repository index has no name." }
        require(signingKey.isNotBlank()) { "The repository index has no signing-key fingerprint." }
        require(sawList || !listUrl.isNullOrBlank()) { "The repository index has no extension list." }
        return Index(name, badge, signingKey, icon, listUrl, extensions)
    }

    private fun decompressIfGzip(bytes: ByteArray): ByteArray {
        val isGzip = bytes.size >= 2 &&
            (bytes[0].toInt() and 0xff) == 0x1f &&
            (bytes[1].toInt() and 0xff) == 0x8b
        if (!isGzip) return bytes

        val output = ByteArrayOutputStream()
        GZIPInputStream(ByteArrayInputStream(bytes)).use { gzip ->
            val buffer = ByteArray(8 * 1024)
            while (true) {
                val count = gzip.read(buffer)
                if (count < 0) break
                require(output.size() + count <= MAX_INDEX_BYTES) {
                    "The decompressed extension index exceeds the 4 MiB limit."
                }
                output.write(buffer, 0, count)
            }
        }
        return output.toByteArray().also {
            require(it.isNotEmpty()) { "The decompressed extension index is empty." }
        }
    }

    /** Parse a separately hosted ExtensionList protobuf; the caller must enforce repository-origin policy before fetching it. */
    fun parseRemoteExtensionList(bytes: ByteArray): List<Extension> {
        require(bytes.isNotEmpty()) { "The extension list is empty." }
        require(bytes.size <= MAX_INDEX_BYTES) { "The extension list exceeds the 4 MiB limit." }
        return parseExtensionListPayload(decompressIfGzip(bytes))
    }

    private fun parseExtensionListPayload(bytes: ByteArray): List<Extension> {
        require(bytes.size <= MAX_INDEX_BYTES) { "The decompressed extension list exceeds the 4 MiB limit." }
        val reader = ProtoReader(bytes)
        val result = ArrayList<Extension>()
        while (reader.hasRemaining()) {
            val (field, wire) = reader.tag()
            if (field == 1) {
                require(result.size < MAX_EXTENSIONS) { "The extension index contains too many entries." }
                result += parseExtension(reader.bytes(wire))
            } else reader.skip(wire)
        }
        return result
    }

    private fun parseExtension(bytes: ByteArray): Extension {
        val reader = ProtoReader(bytes)
        var name = ""
        var packageName = ""
        var apkUrl = ""
        var iconUrl: String? = null
        var jarUrl: String? = null
        var extensionLib = ""
        var versionCode = 0L
        var versionName = ""
        var warning = 0
        val sources = ArrayList<Source>()
        while (reader.hasRemaining()) {
            val (field, wire) = reader.tag()
            when (field) {
                1 -> name = reader.string(wire)
                2 -> packageName = reader.string(wire)
                3 -> {
                    val resources = parseResources(reader.bytes(wire))
                    apkUrl = resources.first
                    iconUrl = resources.second
                    jarUrl = resources.third
                }
                4 -> extensionLib = reader.string(wire)
                5 -> versionCode = reader.varint(wire)
                6 -> versionName = reader.string(wire)
                7 -> {
                    val rawWarning = reader.varint(wire)
                    require(rawWarning in 0L..3L) { "An extension entry has an unknown content-warning value." }
                    warning = rawWarning.toInt()
                }
                8 -> {
                    require(sources.size < 2_000) { "An extension declares too many sources." }
                    sources += parseSource(reader.bytes(wire))
                }
                else -> reader.skip(wire)
            }
        }
        require(name.isNotBlank()) { "An extension entry has no name." }
        require(packageName.matches(Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+"))) {
            "An extension entry has an invalid package name."
        }
        requireHttps(apkUrl, "Extension APK URL")
        iconUrl?.let { requireHttps(it, "Extension icon URL") }
        jarUrl?.let { requireHttps(it, "Extension JAR URL") }
        require(versionCode > 0) { "An extension entry has an invalid version code." }
        require(versionName.isNotBlank()) { "An extension entry has no version name." }
        require(warning in 0..3) { "An extension entry has an unknown content-warning value." }
        return Extension(name, packageName, apkUrl, iconUrl, jarUrl, extensionLib, versionCode, versionName, warning, sources)
    }

    private fun parseResources(bytes: ByteArray): Triple<String, String?, String?> {
        val reader = ProtoReader(bytes)
        var apk = ""
        var icon: String? = null
        var jar: String? = null
        while (reader.hasRemaining()) {
            val (field, wire) = reader.tag()
            when (field) {
                1 -> apk = reader.string(wire)
                2 -> icon = reader.string(wire)
                501 -> jar = reader.string(wire)
                else -> reader.skip(wire)
            }
        }
        return Triple(apk, icon, jar)
    }

    private fun parseSource(bytes: ByteArray): Source {
        val reader = ProtoReader(bytes)
        var id = 0L
        var name = ""
        var language = ""
        var home = ""
        var message: String? = null
        val mirrors = ArrayList<String>()
        while (reader.hasRemaining()) {
            val (field, wire) = reader.tag()
            when (field) {
                1 -> id = reader.varint(wire)
                2 -> name = reader.string(wire)
                3 -> language = reader.string(wire)
                4 -> home = reader.string(wire)
                5 -> {
                    require(mirrors.size < 100) { "A source declares too many mirror URLs." }
                    mirrors += reader.string(wire)
                }
                7 -> message = reader.string(wire)
                else -> reader.skip(wire)
            }
        }
        require(id >= 0) { "A source entry has an invalid ID." }
        require(name.isNotBlank()) { "A source entry has no name." }
        require(language.isNotBlank()) { "A source entry has no language." }
        requireHttps(home, "Source home URL")
        mirrors.forEach { requireHttps(it, "Source mirror URL") }
        return Source(id, name, language, home, mirrors, message)
    }

    /**
     * Resolve an index's declared extension-list URL against the index location.
     * Absolute external HTTPS URLs are allowed, but callers must retain and display
     * both origins and enforce an explicit redirect policy when fetching.
     */
    fun resolveExtensionListUrl(repositoryIndexUrl: String, declaredUrl: String): String {
        requireHttps(repositoryIndexUrl, "Repository index URL")
        require(declaredUrl.isNotBlank()) { "The extension-list URL is empty." }
        val base = URI(repositoryIndexUrl)
        val declared = runCatching { URI(declaredUrl) }.getOrNull()
            ?: throw IllegalArgumentException("The extension-list URL is invalid.")
        val resolved = base.resolve(declared).normalize().toString()
        requireHttps(resolved, "Resolved extension-list URL")
        return resolved
    }

    private fun validateDeclaredListLocation(value: String) {
        require(value.isNotBlank()) { "The extension-list URL is empty." }
        val uri = runCatching { URI(value) }.getOrNull()
            ?: throw IllegalArgumentException("The extension-list URL is invalid.")
        if (uri.isAbsolute) {
            requireHttps(value, "Extension-list URL")
        } else {
            require(uri.rawAuthority == null && uri.userInfo == null && uri.fragment == null) {
                "A relative extension-list URL cannot contain an authority or fragment."
            }
        }
    }

    private fun requireHttps(value: String, label: String) {
        val uri = runCatching { URI(value) }.getOrNull()
        require(uri != null && uri.isAbsolute && uri.scheme.equals("https", true) &&
            !uri.host.isNullOrBlank() && uri.userInfo == null && uri.fragment == null) {
            "$label must be an absolute HTTPS URL without credentials or a fragment."
        }
    }

    private class ProtoReader(private val data: ByteArray) {
        private var position = 0
        fun hasRemaining() = position < data.size

        fun tag(): Pair<Int, Int> {
            val raw = readVarint()
            require(raw in 1L..0xffff_ffffL) { "Invalid protobuf tag value." }
            val field = (raw ushr 3).toInt()
            val wire = (raw and 7).toInt()
            require(field in 1..0x1fff_ffff) { "Invalid protobuf field number." }
            require(wire in setOf(0, 1, 2, 5)) { "Unsupported protobuf wire type." }
            return field to wire
        }

        fun string(wire: Int): String {
            val bytes = bytes(wire)
            require(bytes.size <= MAX_STRING_BYTES) { "A protobuf string exceeds the size limit." }
            return StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString()
        }

        fun bytes(wire: Int): ByteArray {
            require(wire == 2) { "Unexpected protobuf wire type; expected length-delimited data." }
            val length = readVarint()
            require(length <= MAX_FIELD_BYTES && length <= (data.size - position).toLong()) {
                "Invalid or oversized protobuf field."
            }
            val end = position + length.toInt()
            return data.copyOfRange(position, end).also { position = end }
        }

        fun varint(wire: Int): Long {
            require(wire == 0) { "Unexpected protobuf wire type; expected varint." }
            return readVarint()
        }

        fun skip(wire: Int) {
            when (wire) {
                0 -> readVarint()
                1 -> advance(8)
                2 -> {
                    val length = readVarint()
                    require(length <= (data.size - position).toLong()) { "Truncated protobuf field." }
                    advance(length.toInt())
                }
                5 -> advance(4)
                else -> error("Unsupported protobuf wire type.")
            }
        }

        private fun advance(count: Int) {
            require(count >= 0 && count <= data.size - position) { "Truncated protobuf field." }
            position += count
        }

        private fun readVarint(): Long {
            var result = 0L
            for (index in 0 until 10) {
                require(position < data.size) { "Truncated protobuf varint." }
                val value = data[position++].toInt() and 0xff
                if (index == 9) {
                    require((value and 0xfe) == 0) { "Protobuf varint overflows 64 bits." }
                }
                result = result or ((value and 0x7f).toLong() shl (index * 7))
                if ((value and 0x80) == 0) return result
            }
            throw IllegalArgumentException("Protobuf varint is too long.")
        }
    }
}
