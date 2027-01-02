package app.circleciel.extensions.catalog

import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import java.io.IOException
import java.security.MessageDigest

data class ExtensionApkMetadata(
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
    val displayName: String?,
    val extensionApiVersion: String,
    val contentWarning: ExtensionContentWarning,
    val requiredFeatures: Set<String>,
    val sourceClassNames: List<String>,
    val signerSha256Fingerprints: Set<String>
)

data class VerifiedExtensionApk(
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
    val displayName: String,
    val extensionApiVersion: String,
    val contentWarning: ExtensionContentWarning,
    val signerSha256Fingerprints: Set<String>,
    val trustedStoreFingerprint: String
)

enum class ExtensionApkFailureCode {
    INVALID_FILE,
    APK_TOO_LARGE,
    PACKAGE_UNREADABLE,
    NOT_AN_EXTENSION,
    UNSIGNED,
    PACKAGE_MISMATCH,
    VERSION_CODE_MISMATCH,
    VERSION_NAME_MISMATCH,
    UNSUPPORTED_API,
    DISPLAY_NAME_MISMATCH,
    CONTENT_WARNING_MISMATCH,
    STORE_SIGNATURE_MISMATCH
}

class ExtensionApkVerificationException(
    val code: ExtensionApkFailureCode,
    message: String,
    cause: Throwable? = null
) : IOException(message, cause)

/**
 * Inspects APK metadata and verifies it against a trusted store listing.
 *
 * This does not install the APK, request package-installer permissions, create
 * a classloader, or execute extension code. An inspected file is not an
 * installed or supported extension.
 */
object ExtensionApkVerifier {
    const val MAX_APK_BYTES = 100L * 1024L * 1024L
    const val EXTENSION_FEATURE = "tachiyomi.extension"
    const val METADATA_NAME = "tachiyomix.name"
    const val METADATA_EXTENSION_LIB = "tachiyomix.extensionLib"
    const val METADATA_CONTENT_WARNING = "tachiyomix.contentWarning"
    const val METADATA_SOURCE_CLASS = "tachiyomi.extension.class"

    private val supportedApiVersions = setOf("1.6")
    private const val BASE_PACKAGE_FLAGS =
        PackageManager.GET_META_DATA or PackageManager.GET_CONFIGURATIONS

    @Throws(ExtensionApkVerificationException::class)
    fun inspectAndVerify(
        apkFile: File,
        packageManager: PackageManager,
        expected: ExtensionCatalogEntry,
        pinnedStoreFingerprint: String
    ): VerifiedExtensionApk {
        validateApkFile(apkFile)

        val packageInfo = try {
            getArchivePackageInfo(packageManager, apkFile)
        } catch (failure: Exception) {
            throw ExtensionApkVerificationException(
                ExtensionApkFailureCode.PACKAGE_UNREADABLE,
                "Android could not read this APK's package metadata.",
                failure
            )
        } ?: fail(ExtensionApkFailureCode.PACKAGE_UNREADABLE, "Android could not read this APK's package metadata.")

        val applicationInfo = packageInfo.applicationInfo
            ?: fail(ExtensionApkFailureCode.PACKAGE_UNREADABLE, "The APK has no application metadata.")
        val metadata = applicationInfo.metaData
            ?: fail(ExtensionApkFailureCode.PACKAGE_UNREADABLE, "The APK has no extension metadata.")

        val requiredFeatures = packageInfo.reqFeatures.orEmpty()
            .mapNotNull { it.name }
            .toSet()
        val sourceClasses = metadata.getString(METADATA_SOURCE_CLASS)
            .orEmpty()
            .split(';')
            .map(String::trim)
            .filter(String::isNotEmpty)
        val apiVersion = metadata.get(METADATA_EXTENSION_LIB)
            .toMetadataString()
        val displayName = metadata.getString(METADATA_NAME)?.trim()?.takeIf(String::isNotEmpty)
        val contentWarning = contentWarningFromMetadata(metadata.get(METADATA_CONTENT_WARNING))
        val signerFingerprints = signingCertificates(packageInfo)
            .map(::sha256Fingerprint)
            .toSet()

        val inspected = ExtensionApkMetadata(
            packageName = packageInfo.packageName.orEmpty(),
            versionCode = PackageInfoCompat.getLongVersionCode(packageInfo),
            versionName = packageInfo.versionName.orEmpty(),
            displayName = displayName,
            extensionApiVersion = apiVersion,
            contentWarning = contentWarning,
            requiredFeatures = requiredFeatures,
            sourceClassNames = sourceClasses,
            signerSha256Fingerprints = signerFingerprints
        )
        return verifyMetadata(expected, pinnedStoreFingerprint, inspected)
    }

    internal fun validateApkFile(apkFile: File) {
        if (!apkFile.isFile || !apkFile.name.endsWith(".apk", ignoreCase = true)) {
            fail(ExtensionApkFailureCode.INVALID_FILE, "The selected file is not an APK.")
        }
        val fileBytes = try {
            apkFile.length()
        } catch (failure: SecurityException) {
            throw ExtensionApkVerificationException(
                ExtensionApkFailureCode.INVALID_FILE,
                "The APK file cannot be accessed.",
                failure
            )
        }
        if (fileBytes <= 0L) fail(ExtensionApkFailureCode.INVALID_FILE, "The APK file is empty.")
        if (fileBytes > MAX_APK_BYTES) {
            fail(ExtensionApkFailureCode.APK_TOO_LARGE, "The APK exceeds the 100 MB inspection limit.")
        }
    }

    /**
     * Pure metadata gate. Safe to unit-test without Android PackageManager or a
     * device. Every mismatch blocks approval; no compatibility is inferred.
     */
    @Throws(ExtensionApkVerificationException::class)
    fun verifyMetadata(
        expected: ExtensionCatalogEntry,
        pinnedStoreFingerprint: String,
        actual: ExtensionApkMetadata
    ): VerifiedExtensionApk {
        if (EXTENSION_FEATURE !in actual.requiredFeatures || actual.sourceClassNames.isEmpty()) {
            fail(
                ExtensionApkFailureCode.NOT_AN_EXTENSION,
                "The APK does not declare the required Tachiyomix extension feature and source class."
            )
        }
        if (actual.signerSha256Fingerprints.isEmpty()) {
            fail(ExtensionApkFailureCode.UNSIGNED, "The APK has no readable signing certificates.")
        }
        if (actual.packageName != expected.packageName) {
            fail(ExtensionApkFailureCode.PACKAGE_MISMATCH, "The APK package identifier does not match the store listing.")
        }
        if (actual.versionCode != expected.versionCode) {
            fail(ExtensionApkFailureCode.VERSION_CODE_MISMATCH, "The APK version code does not match the store listing.")
        }
        if (actual.versionName != expected.versionName) {
            fail(ExtensionApkFailureCode.VERSION_NAME_MISMATCH, "The APK version name does not match the store listing.")
        }
        if (expected.extensionLib !in supportedApiVersions ||
            actual.extensionApiVersion != expected.extensionLib
        ) {
            fail(
                ExtensionApkFailureCode.UNSUPPORTED_API,
                "Only the declared Tachiyomix 1.6 metadata API is accepted by this preflight verifier."
            )
        }
        if (actual.displayName != null && !actual.displayName.equals(expected.name, ignoreCase = true)) {
            fail(ExtensionApkFailureCode.DISPLAY_NAME_MISMATCH, "The APK display name does not match the store listing.")
        }
        if (actual.contentWarning != expected.contentWarning) {
            fail(
                ExtensionApkFailureCode.CONTENT_WARNING_MISMATCH,
                "The APK content warning does not match the store listing."
            )
        }

        val pinned = try {
            ExtensionStoreSecurity.normalizeFingerprint(pinnedStoreFingerprint)
        } catch (failure: IllegalArgumentException) {
            throw ExtensionApkVerificationException(
                ExtensionApkFailureCode.STORE_SIGNATURE_MISMATCH,
                "The trusted store fingerprint is invalid.",
                failure
            )
        }
        val normalizedSigners = actual.signerSha256Fingerprints.map { fingerprint ->
            try {
                ExtensionStoreSecurity.normalizeFingerprint(fingerprint)
            } catch (failure: IllegalArgumentException) {
                throw ExtensionApkVerificationException(
                    ExtensionApkFailureCode.UNSIGNED,
                    "The APK contains an invalid signing-certificate fingerprint.",
                    failure
                )
            }
        }.toSet()
        if (pinned !in normalizedSigners) {
            fail(
                ExtensionApkFailureCode.STORE_SIGNATURE_MISMATCH,
                "The APK is not signed by the pinned signing key for this extension store."
            )
        }

        return VerifiedExtensionApk(
            packageName = actual.packageName,
            versionCode = actual.versionCode,
            versionName = actual.versionName,
            displayName = actual.displayName ?: expected.name,
            extensionApiVersion = actual.extensionApiVersion,
            contentWarning = actual.contentWarning,
            signerSha256Fingerprints = normalizedSigners,
            trustedStoreFingerprint = pinned
        )
    }

    @Suppress("DEPRECATION")
    private fun getArchivePackageInfo(packageManager: PackageManager, file: File): PackageInfo? {
        val flags = BASE_PACKAGE_FLAGS or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageArchiveInfo(
                file.absolutePath,
                PackageManager.PackageInfoFlags.of(flags.toLong())
            )
        } else {
            packageManager.getPackageArchiveInfo(file.absolutePath, flags)
        }
    }

    @Suppress("DEPRECATION")
    private fun signingCertificates(packageInfo: PackageInfo): List<Signature> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = packageInfo.signingInfo ?: return emptyList()
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners?.toList().orEmpty()
            } else {
                signingInfo.signingCertificateHistory?.toList().orEmpty()
            }
        } else {
            packageInfo.signatures?.toList().orEmpty()
        }
    }

    private fun sha256Fingerprint(signature: Signature): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(signature.toByteArray())
        return digest.joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
    }

    private fun Any?.toMetadataString(): String = when (this) {
        is Number -> toString()
        is String -> trim()
        else -> ""
    }

    internal fun contentWarningFromMetadata(value: Any?): ExtensionContentWarning = when (value) {
        is Number -> when (value.toDouble()) {
            0.0 -> ExtensionContentWarning.SAFE
            1.0 -> ExtensionContentWarning.MIXED
            2.0 -> ExtensionContentWarning.NSFW
            else -> ExtensionContentWarning.MIXED
        }
        else -> ExtensionContentWarning.MIXED
    }

    private fun fail(code: ExtensionApkFailureCode, message: String): Nothing {
        throw ExtensionApkVerificationException(code, message)
    }
}
