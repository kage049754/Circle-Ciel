package app.circleciel.extensions.catalog

import app.circleciel.extensions.proto.ContentWarning
import app.circleciel.extensions.proto.Extension as ProtoExtension
import app.circleciel.extensions.proto.ExtensionList
import app.circleciel.extensions.proto.Index
import app.circleciel.extensions.proto.Resources
import app.circleciel.extensions.proto.Source
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtensionIndexParserTest {
    @Test
    fun parsesTachiyomixIndexAndMapsMetadata() {
        val result = ExtensionIndexParser.parse(validIndex().toByteArray())

        assertEquals("Circle Test Store", result.name)
        assertEquals("TEST", result.badgeLabel)
        assertEquals("a".repeat(64), result.signingKeySha256)
        assertEquals("https://example.org", result.website)
        assertEquals(1, result.extensions.size)
        assertEquals("com.example.reader.source", result.extensions.single().packageName)
        assertEquals("1.6", result.extensions.single().extensionLib)
        assertEquals(ExtensionContentWarning.SAFE, result.extensions.single().contentWarning)
        assertEquals(42L, result.extensions.single().sources.single().id)
    }

    @Test
    fun parsesProtobufJsonEquivalentIndex() {
        val result = ExtensionIndexParser.parse(jsonIndex().toByteArray())

        assertEquals("JSON Test Store", result.name)
        assertEquals("com.example.json.source", result.extensions.single().packageName)
        assertEquals(-42L, result.extensions.single().sources.single().id)
        assertEquals(ExtensionContentWarning.MIXED, result.extensions.single().contentWarning)
    }

    @Test
    fun acceptsGzipCompressedJsonIndex() {
        val raw = jsonIndex().toByteArray()
        val compressed = ByteArrayOutputStream().also { output ->
            GZIPOutputStream(output).use { it.write(raw) }
        }.toByteArray()

        assertEquals("JSON Test Store", ExtensionIndexParser.parse(compressed).name)
    }

    @Test
    fun rejectsMalformedJsonIndex() {
        assertThrows(ExtensionIndexException::class.java) {
            ExtensionIndexParser.parse("{not-json".toByteArray())
        }
    }

    @Test
    fun parsesProtobufExtensionListPayload() {
        val list = validIndex().extensionList
        val result = ExtensionIndexParser.parseExtensionList(list.toByteArray())

        assertEquals("com.example.reader.source", result.single().packageName)
    }

    @Test
    fun parsesJsonExtensionListPayload() {
        val json = org.json.JSONObject(jsonIndex()).getJSONObject("extensionList").toString()
        val result = ExtensionIndexParser.parseExtensionList(json.toByteArray())

        assertEquals("com.example.json.source", result.single().packageName)
    }

    @Test
    fun acceptsGzipCompressedExtensionListPayload() {
        val list = validIndex().extensionList.toByteArray()
        val compressed = ByteArrayOutputStream().also { output ->
            GZIPOutputStream(output).use { it.write(list) }
        }.toByteArray()

        assertEquals("com.example.reader.source", ExtensionIndexParser.parseExtensionList(compressed).single().packageName)
    }

    @Test
    fun acceptsGzipCompressedIndex() {
        val raw = validIndex().toByteArray()
        val compressed = ByteArrayOutputStream().also { output ->
            GZIPOutputStream(output).use { it.write(raw) }
        }.toByteArray()

        assertEquals("Circle Test Store", ExtensionIndexParser.parse(compressed).name)
    }

    @Test
    fun acceptsExtensionListUrlIndex() {
        val index = Index.newBuilder()
            .setName("Remote List")
            .setBadgeLabel("REMOTE")
            .setSigningKey("b".repeat(64))
            .setExtensionListUrl("https://example.org/extensions.pb")
            .build()

        val result = ExtensionIndexParser.parse(index.toByteArray())

        assertTrue(result.extensions.isEmpty())
        assertEquals("https://example.org/extensions.pb", result.extensionListUrl)
    }

    @Test
    fun acceptsSignedLongSourceIds() {
        val result = ExtensionIndexParser.parse(validIndex(sourceId = -42L).toByteArray())

        assertEquals(-42L, result.extensions.single().sources.single().id)
    }

    @Test
    fun acceptsSmbSourceHomepageAndSeventeenMirrorsFromRealStoreMetadata() {
        val result = ExtensionIndexParser.parse(
            validIndex(homeUrl = "smb://127.0.0.1", mirrorCount = 17).toByteArray()
        )

        assertEquals("smb://127.0.0.1", result.extensions.single().sources.single().homeUrl)
        assertEquals(17, result.extensions.single().sources.single().mirrorUrls.size)
    }

    @Test
    fun rejectsMoreThanThirtyTwoMirrors() {
        assertThrows(ExtensionIndexException::class.java) {
            ExtensionIndexParser.parse(validIndex(mirrorCount = 33).toByteArray())
        }
    }

    @Test
    fun rejectsZeroSourceId() {
        assertThrows(ExtensionIndexException::class.java) {
            ExtensionIndexParser.parse(validIndex(sourceId = 0L).toByteArray())
        }
    }

    @Test
    fun rejectsOversizedRawIndex() {
        assertThrows(ExtensionIndexException::class.java) {
            ExtensionIndexParser.parse(ByteArray(ExtensionIndexParser.MAX_UNCOMPRESSED_INDEX_BYTES + 1))
        }
    }

    @Test
    fun rejectsGzipExpansionPastLimit() {
        val expanded = ByteArray(ExtensionIndexParser.MAX_UNCOMPRESSED_INDEX_BYTES + 1)
        val compressed = ByteArrayOutputStream().also { output ->
            GZIPOutputStream(output).use { it.write(expanded) }
        }.toByteArray()

        assertThrows(ExtensionIndexException::class.java) {
            ExtensionIndexParser.parse(compressed)
        }
    }

    @Test
    fun defaultsUnknownContentWarningToMixed() {
        val result = ExtensionIndexParser.parse(validIndex(ContentWarning.CONTENT_WARNING_UNSPECIFIED).toByteArray())

        assertEquals(ExtensionContentWarning.MIXED, result.extensions.single().contentWarning)
    }

    @Test
    fun preservesUnknownApiVersionAsCatalogMetadata() {
        val result = ExtensionIndexParser.parse(validIndex(extensionLib = "2.0").toByteArray())

        assertEquals("2.0", result.extensions.single().extensionLib)
    }

    @Test
    fun rejectsMalformedProtobuf() {
        assertThrows(ExtensionIndexException::class.java) {
            ExtensionIndexParser.parse(byteArrayOf(0x0f, 0x7f))
        }
    }

    @Test
    fun rejectsInvalidSigningKeyFingerprint() {
        val invalid = validIndex().toBuilder().setSigningKey("not-a-fingerprint").build()

        assertThrows(ExtensionIndexException::class.java) {
            ExtensionIndexParser.parse(invalid.toByteArray())
        }
    }

    @Test
    fun rejectsNonHttpsApkUrl() {
        val invalid = validIndex(apkUrl = "http://example.org/source.apk")

        assertThrows(ExtensionIndexException::class.java) {
            ExtensionIndexParser.parse(invalid.toByteArray())
        }
    }

    @Test
    fun rejectsPackageNameTraversalAndInvalidCharacters() {
        val invalid = validIndex(packageName = "com.example/../../evil")

        assertThrows(ExtensionIndexException::class.java) {
            ExtensionIndexParser.parse(invalid.toByteArray())
        }
    }

    @Test
    fun rejectsEmbeddedUrlCredentials() {
        val invalid = validIndex(apkUrl = "https://user:pass@example.org/source.apk")

        assertThrows(ExtensionIndexException::class.java) {
            ExtensionIndexParser.parse(invalid.toByteArray())
        }
    }

    @Test
    fun rejectsDuplicatePackageNames() {
        val base = validIndex().extensionList.extensionsList.single()
        val duplicate = base.toBuilder().setName("Another Name").build()
        val invalid = validIndex().toBuilder()
            .setExtensionList(ExtensionList.newBuilder().addExtensions(base).addExtensions(duplicate))
            .build()

        assertThrows(ExtensionIndexException::class.java) {
            ExtensionIndexParser.parse(invalid.toByteArray())
        }
    }

    private fun jsonIndex(): String = """
        {
          "name": "JSON Test Store",
          "badgeLabel": "JSON",
          "signingKey": "${"b".repeat(64)}",
          "contact": { "website": "https://example.org" },
          "extensionList": {
            "extensions": [
              {
                "name": "JSON Extension",
                "packageName": "com.example.json.source",
                "resources": { "apkUrl": "https://example.org/source.apk" },
                "extensionLib": "1.6",
                "versionCode": "106001",
                "versionName": "1.6.1",
                "contentWarning": "CONTENT_WARNING_MIXED",
                "sources": [
                  {
                    "id": "-42",
                    "name": "JSON Source",
                    "language": "en",
                    "homeUrl": "https://example.org"
                  }
                ]
              }
            ]
          }
        }
    """.trimIndent()

    private fun validIndex(
        warning: ContentWarning = ContentWarning.CONTENT_WARNING_SAFE,
        extensionLib: String = "1.6",
        packageName: String = "com.example.reader.source",
        apkUrl: String = "https://example.org/source.apk",
        sourceId: Long = 42L,
        homeUrl: String = "https://example.org",
        mirrorCount: Int = 1
    ): Index {
        val source = Source.newBuilder()
            .setId(sourceId)
            .setName("Example Source")
            .setLanguage("en")
            .setHomeUrl(homeUrl)
            .apply { repeat(mirrorCount) { addMirrorUrls("https://mirror$it.example.org") } }
            .build()
        val extension = ProtoExtension.newBuilder()
            .setName("Example Extension")
            .setPackageName(packageName)
            .setResources(
                Resources.newBuilder()
                    .setApkUrl(apkUrl)
                    .setIconUrl("https://example.org/icon.png")
            )
            .setExtensionLib(extensionLib)
            .setVersionCode(106000L)
            .setVersionName("1.6.0")
            .setContentWarning(warning)
            .addSources(source)
            .build()
        return Index.newBuilder()
            .setName("Circle Test Store")
            .setBadgeLabel("TEST")
            .setSigningKey("a".repeat(64))
            .setContact(
                app.circleciel.extensions.proto.Contact.newBuilder()
                    .setWebsite("https://example.org")
            )
            .setExtensionList(ExtensionList.newBuilder().addExtensions(extension))
            .build()
    }
}
