package app.circleciel.extensions.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ExtensionApkVerifierTest {
    private val pinned = "a".repeat(64)
    private val catalog = ExtensionCatalogEntry(
        name = "Example Extension",
        packageName = "com.example.reader.source",
        apkUrl = "https://example.org/extension.apk",
        iconUrl = null,
        extensionLib = "1.6",
        versionCode = 106002L,
        versionName = "1.6.2",
        contentWarning = ExtensionContentWarning.MIXED,
        sources = emptyList()
    )

    @Test
    fun acceptsExactCatalogMetadataAndPinnedStoreSigner() {
        val verified = ExtensionApkVerifier.verifyMetadata(catalog, pinned, metadata())

        assertEquals(catalog.packageName, verified.packageName)
        assertEquals(catalog.versionCode, verified.versionCode)
        assertEquals(pinned, verified.trustedStoreFingerprint)
        assertEquals(ExtensionContentWarning.MIXED, verified.contentWarning)
    }

    @Test
    fun rejectsPackageNameMismatch() {
        assertFailure(ExtensionApkFailureCode.PACKAGE_MISMATCH) {
            ExtensionApkVerifier.verifyMetadata(catalog, pinned, metadata(packageName = "com.other.reader"))
        }
    }

    @Test
    fun rejectsVersionCodeAndVersionNameMismatch() {
        assertFailure(ExtensionApkFailureCode.VERSION_CODE_MISMATCH) {
            ExtensionApkVerifier.verifyMetadata(catalog, pinned, metadata(versionCode = 106003L))
        }
        assertFailure(ExtensionApkFailureCode.VERSION_NAME_MISMATCH) {
            ExtensionApkVerifier.verifyMetadata(catalog, pinned, metadata(versionName = "1.6.3"))
        }
    }

    @Test
    fun rejectsUnsupportedOrMismatchedExtensionApi() {
        assertFailure(ExtensionApkFailureCode.UNSUPPORTED_API) {
            ExtensionApkVerifier.verifyMetadata(catalog, pinned, metadata(extensionApiVersion = "1.4"))
        }
        val futureCatalog = catalog.copy(extensionLib = "1.7")
        assertFailure(ExtensionApkFailureCode.UNSUPPORTED_API) {
            ExtensionApkVerifier.verifyMetadata(futureCatalog, pinned, metadata(extensionApiVersion = "1.7"))
        }
    }

    @Test
    fun rejectsMissingExtensionFeatureOrSourceClass() {
        assertFailure(ExtensionApkFailureCode.NOT_AN_EXTENSION) {
            ExtensionApkVerifier.verifyMetadata(catalog, pinned, metadata(requiredFeatures = emptySet()))
        }
        assertFailure(ExtensionApkFailureCode.NOT_AN_EXTENSION) {
            ExtensionApkVerifier.verifyMetadata(catalog, pinned, metadata(sourceClassNames = emptyList()))
        }
    }

    @Test
    fun rejectsMissingSigningCertificate() {
        assertFailure(ExtensionApkFailureCode.UNSIGNED) {
            ExtensionApkVerifier.verifyMetadata(catalog, pinned, metadata(signerSha256Fingerprints = emptySet()))
        }
    }

    @Test
    fun rejectsSignerNotPinnedToThisStore() {
        assertFailure(ExtensionApkFailureCode.STORE_SIGNATURE_MISMATCH) {
            ExtensionApkVerifier.verifyMetadata(catalog, pinned, metadata(signerSha256Fingerprints = setOf("b".repeat(64))))
        }
    }

    @Test
    fun acceptsPinnedSignerInVerifiedCertificateHistory() {
        val rotated = metadata(signerSha256Fingerprints = setOf("b".repeat(64), pinned.uppercase()))
        val verified = ExtensionApkVerifier.verifyMetadata(catalog, pinned, rotated)

        assertEquals(pinned, verified.trustedStoreFingerprint)
    }

    @Test
    fun rejectsContentWarningDowngradeOrMismatch() {
        assertFailure(ExtensionApkFailureCode.CONTENT_WARNING_MISMATCH) {
            ExtensionApkVerifier.verifyMetadata(catalog, pinned, metadata(contentWarning = ExtensionContentWarning.SAFE))
        }
        assertFailure(ExtensionApkFailureCode.CONTENT_WARNING_MISMATCH) {
            ExtensionApkVerifier.verifyMetadata(catalog, pinned, metadata(contentWarning = ExtensionContentWarning.NSFW))
        }
    }

    @Test
    fun rejectsChangedDisplayNameWhenMetadataProvidesOne() {
        assertFailure(ExtensionApkFailureCode.DISPLAY_NAME_MISMATCH) {
            ExtensionApkVerifier.verifyMetadata(catalog, pinned, metadata(displayName = "Different Extension"))
        }
    }

    @Test
    fun requiresAValidPinnedFingerprint() {
        assertFailure(ExtensionApkFailureCode.STORE_SIGNATURE_MISMATCH) {
            ExtensionApkVerifier.verifyMetadata(catalog, "not-a-fingerprint", metadata())
        }
    }

    private fun assertFailure(
        expected: ExtensionApkFailureCode,
        action: () -> Unit
    ) {
        val failure = assertThrows(ExtensionApkVerificationException::class.java, action)
        assertEquals(expected, failure.code)
    }

    private fun metadata(
        packageName: String = catalog.packageName,
        versionCode: Long = catalog.versionCode,
        versionName: String = catalog.versionName,
        displayName: String? = catalog.name,
        extensionApiVersion: String = "1.6",
        contentWarning: ExtensionContentWarning = catalog.contentWarning,
        requiredFeatures: Set<String> = setOf(ExtensionApkVerifier.EXTENSION_FEATURE),
        sourceClassNames: List<String> = listOf("com.example.reader.source.Source"),
        signerSha256Fingerprints: Set<String> = setOf(pinned)
    ) = ExtensionApkMetadata(
        packageName = packageName,
        versionCode = versionCode,
        versionName = versionName,
        displayName = displayName,
        extensionApiVersion = extensionApiVersion,
        contentWarning = contentWarning,
        requiredFeatures = requiredFeatures,
        sourceClassNames = sourceClassNames,
        signerSha256Fingerprints = signerSha256Fingerprints
    )
}
