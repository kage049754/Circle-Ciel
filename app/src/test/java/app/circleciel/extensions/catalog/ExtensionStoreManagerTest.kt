package app.circleciel.extensions.catalog

import app.circleciel.data.ExtensionStoreDao
import app.circleciel.data.ExtensionStoreEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtensionStoreManagerTest {
    @Test
    fun trustRevalidatesTheFingerprintBeforePersisting() = runBlocking {
        val dao = FakeStoreDao()
        val fetcher = MutableFetcher(index("a".repeat(64), "Store A"))
        val manager = ExtensionStoreManager(dao, fetcher)
        val preview = ExtensionStorePreview(
            repositoryUrl = URL,
            resolvedUrl = URL,
            index = index("a".repeat(64), "Store A")
        )

        val saved = manager.trust(preview, now = 100L)

        assertEquals("a".repeat(64), saved.signingKeySha256)
        assertEquals("Store A", saved.name)
        assertEquals(saved, dao.getStoreByUrl(URL))
    }

    @Test
    fun trustRejectsKeyChangeAfterPreview() = runBlocking {
        val dao = FakeStoreDao()
        val fetcher = MutableFetcher(index("b".repeat(64), "Store B"))
        val manager = ExtensionStoreManager(dao, fetcher)
        val preview = ExtensionStorePreview(
            repositoryUrl = URL,
            resolvedUrl = URL,
            index = index("a".repeat(64), "Store A")
        )

        var trustFailure: Throwable? = null
        try {
            manager.trust(preview)
        } catch (failure: StoreSigningKeyChangedException) {
            trustFailure = failure
        }
        assertTrue(trustFailure is StoreSigningKeyChangedException)
        assertNull(dao.getStoreByUrl(URL))
    }

    @Test
    fun refreshBlocksChangedKeyAndDoesNotUpdateSavedMetadata() = runBlocking {
        val dao = FakeStoreDao()
        val original = ExtensionStoreEntity(
            storeId = ExtensionStoreSecurity.storeId(URL),
            name = "Original Store",
            badgeLabel = "OLD",
            repositoryUrl = URL,
            signingKeySha256 = "a".repeat(64),
            addedAt = 1L,
            lastCheckedAt = 2L
        )
        dao.addStore(original)
        val manager = ExtensionStoreManager(dao, MutableFetcher(index("b".repeat(64), "Changed Store")))

        var refreshFailure: Throwable? = null
        try {
            manager.refresh(original)
        } catch (failure: StoreSigningKeyChangedException) {
            refreshFailure = failure
        }
        assertTrue(refreshFailure is StoreSigningKeyChangedException)
        assertEquals(original, dao.getStore(original.storeId))
    }

    @Test
    fun successfulRefreshUpdatesStoreMetadataAndLastCheckedTime() = runBlocking {
        val dao = FakeStoreDao()
        val original = ExtensionStoreEntity(
            storeId = ExtensionStoreSecurity.storeId(URL),
            name = "Old Name",
            badgeLabel = "OLD",
            repositoryUrl = URL,
            signingKeySha256 = "a".repeat(64),
            addedAt = 1L,
            lastCheckedAt = 2L
        )
        dao.addStore(original)
        val manager = ExtensionStoreManager(dao, MutableFetcher(index("a".repeat(64), "Current Name", "NEW")))
        val result = manager.refresh(original)

        val updated = dao.getStore(original.storeId)!!
        assertEquals("Current Name", updated.name)
        assertEquals("NEW", updated.badgeLabel)
        assertEquals("a".repeat(64), updated.signingKeySha256)
        assertEquals(result.name, updated.name)
        assert(updated.lastCheckedAt >= original.lastCheckedAt)
    }

    private class MutableFetcher(var result: ExtensionStoreIndex) : ExtensionStoreFetcher() {
        override suspend fun fetch(indexUrl: String): FetchedExtensionIndex {
            return FetchedExtensionIndex(indexUrl, indexUrl, result)
        }
    }

    private class FakeStoreDao : ExtensionStoreDao {
        private val values = linkedMapOf<String, ExtensionStoreEntity>()

        override fun observeStores(): Flow<List<ExtensionStoreEntity>> = flowOf(values.values.toList())
        override suspend fun getStore(storeId: String): ExtensionStoreEntity? = values[storeId]
        override suspend fun getStoreByUrl(repositoryUrl: String): ExtensionStoreEntity? =
            values.values.firstOrNull { it.repositoryUrl == repositoryUrl }
        override suspend fun addStore(store: ExtensionStoreEntity) {
            require(values.values.none { it.repositoryUrl == store.repositoryUrl }) { "Duplicate store URL" }
            values[store.storeId] = store
        }
        override suspend fun updateStoreMetadata(storeId: String, name: String, badgeLabel: String, checkedAt: Long) {
            val existing = values[storeId] ?: return
            values[storeId] = existing.copy(name = name, badgeLabel = badgeLabel, lastCheckedAt = checkedAt)
        }
        override suspend fun removeStore(storeId: String) {
            values.remove(storeId)
        }
    }

    private fun index(fingerprint: String, name: String, badge: String = "TEST") = ExtensionStoreIndex(
        name = name,
        badgeLabel = badge,
        signingKeySha256 = fingerprint,
        website = "https://example.org",
        discord = null,
        iconUrl = null,
        extensions = emptyList(),
        extensionListUrl = null
    )

    private companion object {
        const val URL = "https://example.org/index.pb"
    }
}
