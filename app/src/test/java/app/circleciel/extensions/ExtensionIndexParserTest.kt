package app.circleciel.extensions

import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ExtensionIndexParserTest {
    @Test
    fun parsesReadOnlyTachiyomixIndexAndSourceMetadata() {
        val source = message(
            stringField(2, "Manga Source"),
            stringField(3, "en"),
            stringField(4, "https://source.example")
        )
        val resources = message(stringField(1, "https://repo.example/app.apk"))
        val extension = message(
            stringField(1, "Reader Extension"),
            stringField(2, "org.example.reader"),
            bytesField(3, resources),
            stringField(4, "1.6.0"),
            varintField(5, 12),
            stringField(6, "1.2.3"),
            varintField(7, 1),
            bytesField(8, source)
        )
        val list = message(bytesField(1, extension))
        val index = message(
            stringField(1, "Example Store"),
            stringField(3, "sha256/example-fingerprint"),
            bytesField(101, list)
        )

        val parsed = ExtensionIndexParser.parse(index, "https://repo.example/index.pb")

        assertEquals("Example Store", parsed.name)
        assertEquals("sha256/example-fingerprint", parsed.signingKey)
        assertEquals(1, parsed.extensions.size)
        assertEquals("org.example.reader", parsed.extensions.single().packageName)
        assertEquals("https://repo.example/app.apk", parsed.extensions.single().apkUrl)
        assertEquals("Manga Source", parsed.extensions.single().sources.single().name)
        assertEquals("en", parsed.extensions.single().sources.single().language)
    }

    @Test
    fun parsesGzipCompressedIndexAndBoundsExpandedPayload() {
        val index = message(
            stringField(1, "Compressed Store"),
            stringField(3, "fingerprint"),
            bytesField(101, message())
        )
        val compressed = ByteArrayOutputStream().also { output ->
            GZIPOutputStream(output).use { it.write(index) }
        }.toByteArray()
        assertEquals("Compressed Store", ExtensionIndexParser.parse(compressed, "https://repo.example/index.pb").name)

        val bomb = ByteArrayOutputStream().also { output ->
            GZIPOutputStream(output).use { it.write(ByteArray(ExtensionIndexParser.MAX_INDEX_BYTES + 1)) }
        }.toByteArray()
        assertThrows(IllegalArgumentException::class.java) {
            ExtensionIndexParser.parse(bomb, "https://repo.example/index.pb")
        }
    }

    @Test
    fun resolvesExtensionListUrlsWithoutAllowingInsecureSchemes() {
        assertEquals(
            "https://repo.example/catalog/extensions.pb",
            ExtensionIndexParser.resolveExtensionListUrl(
                "https://repo.example/index.pb",
                "catalog/extensions.pb"
            )
        )
        assertEquals(
            "https://cdn.example/extensions.pb",
            ExtensionIndexParser.resolveExtensionListUrl(
                "https://repo.example/index.pb",
                "https://cdn.example/extensions.pb"
            )
        )
        assertThrows(IllegalArgumentException::class.java) {
            ExtensionIndexParser.resolveExtensionListUrl(
                "https://repo.example/index.pb",
                "http://cdn.example/extensions.pb"
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            ExtensionIndexParser.resolveExtensionListUrl(
                "https://repo.example/index.pb",
                "https://user:password@cdn.example/extensions.pb"
            )
        }
    }

    @Test
    fun acceptsRelativeExtensionListLocationsInRepositoryIndex() {
        val index = message(
            stringField(1, "Relative Store"),
            stringField(3, "fingerprint"),
            stringField(102, "catalog/extensions.pb")
        )
        val parsed = ExtensionIndexParser.parse(index, "https://repo.example/index.pb")
        assertEquals(
            "https://repo.example/catalog/extensions.pb",
            ExtensionIndexParser.resolveExtensionListUrl(
                "https://repo.example/index.pb",
                parsed.extensionListUrl!!
            )
        )
    }

    @Test
    fun requiresExplicitApprovalForExternalExtensionListOrigin() {
        val client = ExtensionRepositoryClient()
        val indexUrl = "https://repo.example/index.pb"
        val externalUrl = "https://cdn.example/extensions.pb"
        assertThrows(IllegalArgumentException::class.java) {
            client.requireApprovedListOrigin(indexUrl, externalUrl, emptySet())
        }
        client.requireApprovedListOrigin(indexUrl, externalUrl, setOf("https://cdn.example"))
        client.requireApprovedListOrigin(
            indexUrl,
            "https://repo.example/catalog/extensions.pb",
            emptySet()
        )
        assertEquals("https://repo.example:443", client.originOf(indexUrl))
    }

    @Test
    fun parsesSeparatelyHostedExtensionListAsPlainAndGzipPayload() {
        val resources = message(stringField(1, "https://cdn.example/reader.apk"))
        val extension = message(
            stringField(1, "Reader"),
            stringField(2, "org.example.reader"),
            bytesField(3, resources),
            stringField(4, "1.6"),
            varintField(5, 7),
            stringField(6, "7.0"),
            varintField(7, 1)
        )
        val list = message(bytesField(1, extension))
        assertEquals("org.example.reader", ExtensionIndexParser.parseRemoteExtensionList(list).single().packageName)

        val compressed = ByteArrayOutputStream().also { output ->
            GZIPOutputStream(output).use { it.write(list) }
        }.toByteArray()
        assertEquals("Reader", ExtensionIndexParser.parseRemoteExtensionList(compressed).single().name)
    }

    @Test
    fun rejectsNonHttpsRepositoryAndResourceUrls() {
        val emptyList = message()
        val validIndex = message(
            stringField(1, "Example"),
            stringField(3, "fingerprint"),
            bytesField(101, emptyList)
        )
        assertThrows(IllegalArgumentException::class.java) {
            ExtensionIndexParser.parse(validIndex, "http://repo.example/index.pb")
        }

        val resources = message(stringField(1, "http://repo.example/app.apk"))
        val extension = message(
            stringField(1, "Extension"),
            stringField(2, "org.example.extension"),
            bytesField(3, resources),
            varintField(5, 1),
            stringField(6, "1")
        )
        val index = message(
            stringField(1, "Example"),
            stringField(3, "fingerprint"),
            bytesField(101, message(bytesField(1, extension)))
        )
        assertThrows(IllegalArgumentException::class.java) {
            ExtensionIndexParser.parse(index, "https://repo.example/index.pb")
        }
    }

    @Test
    fun rejectsContentWarningValuesThatOverflowInt() {
        val extension = message(
            stringField(1, "Bad warning"),
            stringField(2, "org.example.badwarning"),
            bytesField(3, message(stringField(1, "https://cdn.example/bad.apk"))),
            varintField(5, 1),
            stringField(6, "1"),
            varintField(7, 4_294_967_297L)
        )
        assertThrows(IllegalArgumentException::class.java) {
            ExtensionIndexParser.parseRemoteExtensionList(message(bytesField(1, extension)))
        }
    }

    @Test
    fun rejectsOverflowingProtobufVarints() {
        val malformedTag = ByteArray(10) { 0xff.toByte() }.also { it[9] = 0x02 }
        assertThrows(IllegalArgumentException::class.java) {
            ExtensionIndexParser.parse(malformedTag, "https://repo.example/index.pb")
        }
    }

    @Test
    fun rejectsTruncatedAndOversizedInput() {
        assertThrows(IllegalArgumentException::class.java) {
            ExtensionIndexParser.parse(byteArrayOf(0x0A, 0x05, 0x41), "https://repo.example/index.pb")
        }
        assertThrows(IllegalArgumentException::class.java) {
            ExtensionIndexParser.parse(ByteArray(ExtensionIndexParser.MAX_INDEX_BYTES + 1), "https://repo.example/index.pb")
        }
    }

    private fun message(vararg fields: ByteArray): ByteArray =
        fields.fold(ByteArrayOutputStream()) { out, field -> out.apply { write(field) } }.toByteArray()

    private fun stringField(number: Int, value: String): ByteArray =
        bytesField(number, value.toByteArray(Charsets.UTF_8))

    private fun bytesField(number: Int, value: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        writeVarint(out, (number shl 3 or 2).toLong())
        writeVarint(out, value.size.toLong())
        out.write(value)
        return out.toByteArray()
    }

    private fun varintField(number: Int, value: Long): ByteArray {
        val out = ByteArrayOutputStream()
        writeVarint(out, (number shl 3).toLong())
        writeVarint(out, value)
        return out.toByteArray()
    }

    private fun writeVarint(out: ByteArrayOutputStream, input: Long) {
        var value = input
        while ((value and 0x7f.inv().toLong()) != 0L) {
            out.write(((value and 0x7f) or 0x80).toInt())
            value = value ushr 7
        }
        out.write(value.toInt())
    }
}
