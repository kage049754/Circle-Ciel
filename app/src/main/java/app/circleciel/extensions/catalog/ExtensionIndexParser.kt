package app.circleciel.extensions.catalog

import app.circleciel.extensions.proto.ContentWarning
import app.circleciel.extensions.proto.Index
import com.google.protobuf.InvalidProtocolBufferException
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URI
import java.util.zip.GZIPInputStream
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class ExtensionIndexException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Read-only parser for the Mihon/Tachiyomix 1.6 store index.
 *
 * This parses metadata only. It does not download, install, verify APK signatures,
 * or execute extension code. The caller must pin the store signing key and verify
 * downloaded APK signatures before offering installation.
 */
object ExtensionIndexParser {
    const val MAX_COMPRESSED_INDEX_BYTES = 4 * 1024 * 1024
    const val MAX_UNCOMPRESSED_INDEX_BYTES = 16 * 1024 * 1024
    private const val MAX_EXTENSIONS = 5_000
    private const val MAX_TOTAL_SOURCES = 20_000
    private const val MAX_SOURCES_PER_EXTENSION = 1_000
    private const val MAX_MIRRORS_PER_SOURCE = 32
    private const val MAX_URL_LENGTH = 2_048
    private val packageNamePattern = Regex("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)+")
    private val signingKeyPattern = Regex("[0-9a-fA-F]{64}")
    private val extensionLibPattern = Regex("[0-9]+\\.[0-9]+([A-Za-z0-9.-]+)?")

    @Throws(ExtensionIndexException::class)
    fun parse(input: ByteArray): ExtensionStoreIndex {
        if (input.isEmpty()) throw ExtensionIndexException("The extension index is empty.")
        val payload = decodePayload(input)
        val index = try {
            val jsonText = String(payload, Charsets.UTF_8).removePrefix("\uFEFF").trimStart()
            if (jsonText.startsWith("{")) parseJsonIndex(jsonText) else Index.parseFrom(payload)
        } catch (failure: ExtensionIndexException) {
            throw failure
        } catch (failure: InvalidProtocolBufferException) {
            throw ExtensionIndexException("The extension index is not valid Tachiyomix protobuf.", failure)
        } catch (failure: JSONException) {
            throw ExtensionIndexException("The extension index is not valid Tachiyomix JSON.", failure)
        }

        val name = requiredText(index.name, "Store name", 128)
        val badge = requiredText(index.badgeLabel, "Store badge", 24)
        val signingKey = requiredText(index.signingKey, "Store signing key", 128)
        if (!signingKeyPattern.matches(signingKey)) {
            throw ExtensionIndexException("The store signing key must be a 64-character SHA-256 fingerprint.")
        }

        val website = optionalUrl(index.contact.website, "Store website", allowHttp = false)
        val discord = if (index.contact.hasDiscord()) optionalUrl(index.contact.discord, "Store community URL", allowHttp = false) else null
        val iconUrl = if (index.hasIconUrl()) optionalUrl(index.iconUrl, "Store icon URL", allowHttp = false) else null

        val extensionListUrl = if (index.hasExtensionListUrl()) {
            requireUrl(index.extensionListUrl, "Extension-list URL", allowHttp = false)
        } else null

        val rawExtensions = if (index.hasExtensionList()) index.extensionList.extensionsList else emptyList()
        if (!index.hasExtensionList() && extensionListUrl == null) {
            throw ExtensionIndexException("The index contains neither an extension list nor an extension-list URL.")
        }
        val entries = validateExtensions(rawExtensions)

        return ExtensionStoreIndex(
            name = name,
            badgeLabel = badge,
            signingKeySha256 = signingKey.lowercase(),
            website = website,
            discord = discord,
            iconUrl = iconUrl,
            extensions = entries,
            extensionListUrl = extensionListUrl
        )
    }

    @Throws(ExtensionIndexException::class)
    fun parseExtensionList(input: ByteArray): List<ExtensionCatalogEntry> {
        if (input.isEmpty()) throw ExtensionIndexException("The extension list is empty.")
        val payload = decodePayload(input)
        val rawExtensions = try {
            val jsonText = String(payload, Charsets.UTF_8).removePrefix("\uFEFF").trimStart()
            if (jsonText.startsWith("{")) {
                val root = JSONObject(jsonText)
                val array = jsonArray(root, "extensions")
                    ?: throw ExtensionIndexException("The extension-list JSON must contain an extensions array.")
                if (array.length() > MAX_EXTENSIONS) {
                    throw ExtensionIndexException("The extension list exceeds the $MAX_EXTENSIONS entry limit.")
                }
                (0 until array.length()).map { position ->
                    val item = array.optJSONObject(position)
                        ?: throw ExtensionIndexException("Extension #${position + 1} must be an object.")
                    parseJsonExtension(item)
                }
            } else {
                app.circleciel.extensions.proto.ExtensionList.parseFrom(payload).extensionsList
            }
        } catch (failure: ExtensionIndexException) {
            throw failure
        } catch (failure: InvalidProtocolBufferException) {
            throw ExtensionIndexException("The extension list is not valid Tachiyomix protobuf.", failure)
        } catch (failure: JSONException) {
            throw ExtensionIndexException("The extension list is not valid Tachiyomix JSON.", failure)
        }
        return validateExtensions(rawExtensions)
    }

    private fun validateExtensions(
        rawExtensions: List<app.circleciel.extensions.proto.Extension>
    ): List<ExtensionCatalogEntry> {
        if (rawExtensions.size > MAX_EXTENSIONS) {
            throw ExtensionIndexException("The extension list exceeds the $MAX_EXTENSIONS entry limit.")
        }
        val entries = rawExtensions.mapIndexed { position, extension -> parseExtension(extension, position) }
        if (entries.sumOf { it.sources.size } > MAX_TOTAL_SOURCES) {
            throw ExtensionIndexException("The extension list exceeds the total source-count limit.")
        }
        val duplicatePackage = entries.groupingBy { it.packageName }.eachCount().entries.firstOrNull { it.value > 1 }
        if (duplicatePackage != null) {
            throw ExtensionIndexException("Duplicate extension package identifier: ${duplicatePackage.key}")
        }
        return entries
    }

    private fun parseJsonIndex(jsonText: String): Index {
        val root = JSONObject(jsonText)
        val builder = Index.newBuilder()
            .setName(jsonString(root, "name"))
            .setBadgeLabel(jsonString(root, "badgeLabel"))
            .setSigningKey(jsonString(root, "signingKey"))

        jsonObject(root, "contact")?.let { contact ->
            val contactBuilder = app.circleciel.extensions.proto.Contact.newBuilder()
                .setWebsite(jsonString(contact, "website"))
            if (contact.has("discord") && !contact.isNull("discord")) {
                contactBuilder.discord = jsonString(contact, "discord")
            }
            builder.contact = contactBuilder.build()
        }
        if (root.has("iconUrl") && !root.isNull("iconUrl")) {
            builder.iconUrl = jsonString(root, "iconUrl")
        }

        val listValue = root.opt("extensionList")
        val listUrlValue = root.opt("extensionListUrl")
        if (listValue != null && listValue !== JSONObject.NULL) {
            if (listUrlValue != null && listUrlValue !== JSONObject.NULL) {
                throw ExtensionIndexException("The JSON index cannot contain both extensionList and extensionListUrl.")
            }
            val listObject = listValue as? JSONObject
                ?: throw ExtensionIndexException("The extensionList field must be an object.")
            val extensionArray = jsonArray(listObject, "extensions")
                ?: throw ExtensionIndexException("The extensionList.extensions field must be an array.")
            if (extensionArray.length() > MAX_EXTENSIONS) {
                throw ExtensionIndexException("The extension index exceeds the $MAX_EXTENSIONS entry limit.")
            }
            val listBuilder = app.circleciel.extensions.proto.ExtensionList.newBuilder()
            for (position in 0 until extensionArray.length()) {
                val extensionObject = extensionArray.optJSONObject(position)
                    ?: throw ExtensionIndexException("Extension #${position + 1} must be an object.")
                listBuilder.addExtensions(parseJsonExtension(extensionObject))
            }
            builder.extensionList = listBuilder.build()
        } else if (listUrlValue != null && listUrlValue !== JSONObject.NULL) {
            builder.extensionListUrl = jsonString(root, "extensionListUrl")
        }
        return builder.build()
    }

    private fun parseJsonExtension(
        value: JSONObject
    ): app.circleciel.extensions.proto.Extension {
        val resources = jsonObject(value, "resources")
            ?: throw ExtensionIndexException("An extension is missing its resources object.")
        val resourceBuilder = app.circleciel.extensions.proto.Resources.newBuilder()
            .setApkUrl(jsonString(resources, "apkUrl"))
        if (resources.has("iconUrl") && !resources.isNull("iconUrl")) {
            resourceBuilder.iconUrl = jsonString(resources, "iconUrl")
        }

        val builder = app.circleciel.extensions.proto.Extension.newBuilder()
            .setName(jsonString(value, "name"))
            .setPackageName(jsonString(value, "packageName"))
            .setResources(resourceBuilder)
            .setExtensionLib(jsonString(value, "extensionLib"))
            .setVersionCode(jsonLong(value, "versionCode"))
            .setVersionName(jsonString(value, "versionName"))
            .setContentWarning(jsonContentWarning(value.opt("contentWarning")))

        val sources = jsonArray(value, "sources") ?: JSONArray()
        for (position in 0 until sources.length()) {
            val source = sources.optJSONObject(position)
                ?: throw ExtensionIndexException("Extension source #${position + 1} must be an object.")
            val sourceBuilder = app.circleciel.extensions.proto.Source.newBuilder()
                .setId(jsonLong(source, "id"))
                .setName(jsonString(source, "name"))
                .setLanguage(jsonString(source, "language"))
                .setHomeUrl(jsonString(source, "homeUrl"))
            val mirrors = jsonArray(source, "mirrorUrls") ?: JSONArray()
            for (mirrorIndex in 0 until mirrors.length()) {
                val mirror = mirrors.opt(mirrorIndex)
                if (mirror !is String) {
                    throw ExtensionIndexException("Extension source mirror #${mirrorIndex + 1} must be a string.")
                }
                sourceBuilder.addMirrorUrls(mirror)
            }
            if (source.has("message") && !source.isNull("message")) {
                sourceBuilder.message = jsonString(source, "message")
            }
            builder.addSources(sourceBuilder)
        }
        return builder.build()
    }

    private fun jsonString(value: JSONObject, key: String): String {
        val raw = value.opt(key)
        if (raw == null || raw === JSONObject.NULL) return ""
        return raw as? String
            ?: throw ExtensionIndexException("The JSON field '$key' must be a string.")
    }

    private fun jsonLong(value: JSONObject, key: String): Long {
        val raw = value.opt(key)
        val parsed = when (raw) {
            is String -> raw.toLongOrNull()
            is Number -> raw.toLong().takeIf { it.toDouble() == raw.toDouble() }
            else -> null
        }
        return parsed ?: throw ExtensionIndexException("The JSON field '$key' must be a signed 64-bit integer.")
    }

    private fun jsonObject(value: JSONObject, key: String): JSONObject? {
        val raw = value.opt(key)
        if (raw == null || raw === JSONObject.NULL) return null
        return raw as? JSONObject
            ?: throw ExtensionIndexException("The JSON field '$key' must be an object.")
    }

    private fun jsonArray(value: JSONObject, key: String): JSONArray? {
        val raw = value.opt(key)
        if (raw == null || raw === JSONObject.NULL) return null
        return raw as? JSONArray
            ?: throw ExtensionIndexException("The JSON field '$key' must be an array.")
    }

    private fun jsonContentWarning(raw: Any?): ContentWarning {
        return when (raw) {
            is String -> try {
                ContentWarning.valueOf(raw)
            } catch (_: IllegalArgumentException) {
                ContentWarning.UNRECOGNIZED
            }
            is Number -> ContentWarning.forNumber(raw.toInt()) ?: ContentWarning.UNRECOGNIZED
            else -> ContentWarning.CONTENT_WARNING_UNSPECIFIED
        }
    }

    private fun parseExtension(
        extension: app.circleciel.extensions.proto.Extension,
        position: Int
    ): ExtensionCatalogEntry {
        val prefix = "Extension #${position + 1}"
        val name = requiredText(extension.name, "$prefix name", 128)
        val packageName = requiredText(extension.packageName, "$prefix package", 255)
        if (!packageNamePattern.matches(packageName)) {
            throw ExtensionIndexException("$prefix has an invalid Android package identifier.")
        }
        val apkUrl = requireUrl(extension.resources.apkUrl, "$prefix APK URL", allowHttp = false)
        val iconUrl = optionalUrl(extension.resources.iconUrl, "$prefix icon URL", allowHttp = false)
        val extensionLib = requiredText(extension.extensionLib, "$prefix API version", 32)
        if (!extensionLibPattern.matches(extensionLib)) {
            throw ExtensionIndexException("$prefix has an invalid extension API version.")
        }
        if (extension.versionCode <= 0) throw ExtensionIndexException("$prefix has an invalid version code.")
        val versionName = requiredText(extension.versionName, "$prefix version name", 64)
        if (extension.sourcesCount > MAX_SOURCES_PER_EXTENSION) {
            throw ExtensionIndexException("$prefix exceeds the source-count limit.")
        }

        val sources = extension.sourcesList.mapIndexed { sourcePosition, source ->
            val sourcePrefix = "$prefix source #${sourcePosition + 1}"
            if (source.id == 0L) throw ExtensionIndexException("$sourcePrefix has an invalid source ID.")
            val sourceName = requiredText(source.name, "$sourcePrefix name", 128)
            val language = requiredText(source.language, "$sourcePrefix language", 32)
            val homeUrl = requireUrl(source.homeUrl, "$sourcePrefix home URL", allowHttp = true, allowSmb = true)
            if (source.mirrorUrlsCount > MAX_MIRRORS_PER_SOURCE) {
                throw ExtensionIndexException("$sourcePrefix has too many mirror URLs.")
            }
            val mirrors = source.mirrorUrlsList.mapIndexed { mirrorIndex, url ->
                requireUrl(url, "$sourcePrefix mirror #${mirrorIndex + 1}", allowHttp = true)
            }
            ExtensionSourceMetadata(
                id = source.id,
                name = sourceName,
                language = language,
                homeUrl = homeUrl,
                mirrorUrls = mirrors,
                message = if (source.hasMessage()) optionalText(source.message, "$sourcePrefix message", 2_048) else null
            )
        }
        val duplicateSourceId = sources.groupingBy { it.id }.eachCount().entries.firstOrNull { it.value > 1 }
        if (duplicateSourceId != null) {
            throw ExtensionIndexException("$prefix contains duplicate source ID ${duplicateSourceId.key}.")
        }

        val warning = when (extension.contentWarning) {
            ContentWarning.CONTENT_WARNING_SAFE -> ExtensionContentWarning.SAFE
            ContentWarning.CONTENT_WARNING_NSFW -> ExtensionContentWarning.NSFW
            ContentWarning.CONTENT_WARNING_MIXED,
            ContentWarning.CONTENT_WARNING_UNSPECIFIED,
            ContentWarning.UNRECOGNIZED -> ExtensionContentWarning.MIXED
        }

        return ExtensionCatalogEntry(
            name = name,
            packageName = packageName,
            apkUrl = apkUrl,
            iconUrl = iconUrl,
            extensionLib = extensionLib,
            versionCode = extension.versionCode,
            versionName = versionName,
            contentWarning = warning,
            sources = sources
        )
    }

    private fun decodePayload(input: ByteArray): ByteArray {
        val isGzip = input.size >= 2 &&
            input[0] == 0x1f.toByte() &&
            input[1] == 0x8b.toByte()
        if (!isGzip) {
            if (input.size > MAX_UNCOMPRESSED_INDEX_BYTES) {
                throw ExtensionIndexException("The extension index exceeds the uncompressed size limit.")
            }
            return input
        }
        if (input.size > MAX_COMPRESSED_INDEX_BYTES) {
            throw ExtensionIndexException("The compressed extension index exceeds the size limit.")
        }
        return try {
            GZIPInputStream(ByteArrayInputStream(input)).use { gzip ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8 * 1024)
                var total = 0
                while (true) {
                    val count = gzip.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > MAX_UNCOMPRESSED_INDEX_BYTES) {
                        throw ExtensionIndexException("The decompressed extension index exceeds the size limit.")
                    }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
        } catch (failure: ExtensionIndexException) {
            throw failure
        } catch (failure: Exception) {
            throw ExtensionIndexException("The compressed extension index could not be decompressed.", failure)
        }
    }

    private fun requiredText(value: String, field: String, maxLength: Int): String {
        val clean = value.trim()
        if (clean.isEmpty() || clean.length > maxLength) {
            throw ExtensionIndexException("$field is missing or exceeds its length limit.")
        }
        return clean
    }

    private fun optionalText(value: String, field: String, maxLength: Int): String? {
        val clean = value.trim()
        if (clean.isEmpty()) return null
        if (clean.length > maxLength) throw ExtensionIndexException("$field exceeds its length limit.")
        return clean
    }

    private fun optionalUrl(value: String, field: String, allowHttp: Boolean): String? {
        val clean = value.trim()
        if (clean.isEmpty()) return null
        return requireUrl(clean, field, allowHttp)
    }

    private fun requireUrl(value: String, field: String, allowHttp: Boolean, allowSmb: Boolean = false): String {
        if (value.isBlank() || value.length > MAX_URL_LENGTH) {
            throw ExtensionIndexException("$field is missing or too long.")
        }
        val uri = try {
            URI(value.trim())
        } catch (failure: Exception) {
            throw ExtensionIndexException("$field is not a valid URL.", failure)
        }
        val scheme = uri.scheme?.lowercase()
        val allowed = buildSet { add("https"); if (allowHttp) add("http"); if (allowSmb) add("smb") }
        if (scheme !in allowed || uri.host.isNullOrBlank() || uri.rawUserInfo != null) {
            throw ExtensionIndexException("$field must be a valid ${when { allowSmb -> "HTTP(S)/SMB"; allowHttp -> "HTTP(S)"; else -> "HTTPS" }} URL without embedded credentials.")
        }
        return uri.toASCIIString()
    }
}
