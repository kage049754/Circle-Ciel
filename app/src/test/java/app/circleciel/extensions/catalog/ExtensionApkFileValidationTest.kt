package app.circleciel.extensions.catalog

import java.io.File
import java.io.RandomAccessFile
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ExtensionApkFileValidationTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun acceptsNonEmptyApkWithinSizeLimit() {
        val apk = temporaryFolder.newFile("extension.apk")
        apk.writeBytes(byteArrayOf(0x50, 0x4b, 0x03, 0x04))

        ExtensionApkVerifier.validateApkFile(apk)
    }

    @Test
    fun rejectsNonApkFile() {
        val file = temporaryFolder.newFile("extension.zip")

        assertFailure(ExtensionApkFailureCode.INVALID_FILE, file)
    }

    @Test
    fun rejectsEmptyApk() {
        val file = temporaryFolder.newFile("empty.apk")

        assertFailure(ExtensionApkFailureCode.INVALID_FILE, file)
    }

    @Test
    fun rejectsOversizedApkBeforePackageParsing() {
        val file = temporaryFolder.newFile("large.apk")
        RandomAccessFile(file, "rw").use { it.setLength(ExtensionApkVerifier.MAX_APK_BYTES + 1L) }

        assertFailure(ExtensionApkFailureCode.APK_TOO_LARGE, file)
    }

    @Test
    fun explicitContentRatingsMapCorrectlyAndUnknownValuesDefaultToMixed() {
        assertEquals(ExtensionContentWarning.SAFE, ExtensionApkVerifier.contentWarningFromMetadata(0))
        assertEquals(ExtensionContentWarning.MIXED, ExtensionApkVerifier.contentWarningFromMetadata(1))
        assertEquals(ExtensionContentWarning.NSFW, ExtensionApkVerifier.contentWarningFromMetadata(2))
        assertEquals(ExtensionContentWarning.MIXED, ExtensionApkVerifier.contentWarningFromMetadata(3))
        assertEquals(ExtensionContentWarning.MIXED, ExtensionApkVerifier.contentWarningFromMetadata(0.5))
        assertEquals(ExtensionContentWarning.MIXED, ExtensionApkVerifier.contentWarningFromMetadata(null))
        assertEquals(ExtensionContentWarning.MIXED, ExtensionApkVerifier.contentWarningFromMetadata("unknown"))
    }

    private fun assertFailure(expected: ExtensionApkFailureCode, file: File) {
        val failure = org.junit.Assert.assertThrows(ExtensionApkVerificationException::class.java) {
            ExtensionApkVerifier.validateApkFile(file)
        }
        assertEquals(expected, failure.code)
    }
}
