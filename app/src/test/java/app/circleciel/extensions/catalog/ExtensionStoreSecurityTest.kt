package app.circleciel.extensions.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class ExtensionStoreSecurityTest {
    private val fingerprint = "a".repeat(64)

    @Test
    fun acceptsAndNormalizesHttpsIndexUrl() {
        assertEquals(
            "https://example.org/index.pb",
            ExtensionStoreSecurity.normalizeIndexUrl("https://example.org/index.pb")
        )
    }

    @Test
    fun rejectsHttpStoreUrl() {
        assertThrows(IllegalArgumentException::class.java) {
            ExtensionStoreSecurity.normalizeIndexUrl("http://example.org/index.pb")
        }
    }

    @Test
    fun rejectsEmbeddedCredentialsAndFragments() {
        assertThrows(IllegalArgumentException::class.java) {
            ExtensionStoreSecurity.normalizeIndexUrl("https://user:pass@example.org/index.pb")
        }
        assertThrows(IllegalArgumentException::class.java) {
            ExtensionStoreSecurity.normalizeIndexUrl("https://example.org/index.pb#fragment")
        }
    }

    @Test
    fun requiresExplicitTrustOnFirstUse() {
        val decision = ExtensionStoreSecurity.evaluateTrust(null, fingerprint)

        assertTrue(decision is StoreTrustDecision.FirstUse)
    }

    @Test
    fun acceptsPinnedFingerprintOnlyWhenUnchanged() {
        assertTrue(ExtensionStoreSecurity.evaluateTrust(fingerprint, fingerprint.uppercase()) is StoreTrustDecision.Trusted)
        assertFalse(ExtensionStoreSecurity.evaluateTrust(fingerprint, "b".repeat(64)) is StoreTrustDecision.Trusted)
    }

    @Test
    fun changedFingerprintIsExplicitlyReported() {
        val decision = ExtensionStoreSecurity.evaluateTrust(fingerprint, "b".repeat(64))

        assertTrue(decision is StoreTrustDecision.KeyChanged)
        decision as StoreTrustDecision.KeyChanged
        assertEquals(fingerprint, decision.pinnedFingerprint)
        assertEquals("b".repeat(64), decision.observedFingerprint)
    }

    @Test
    fun storeIdentityIsDeterministicForTheSameIndexUrl() {
        assertEquals(
            ExtensionStoreSecurity.storeId("https://example.org/index.pb"),
            ExtensionStoreSecurity.storeId("https://example.org/index.pb")
        )
    }
}
