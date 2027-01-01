package app.circleciel.extensions.catalog

enum class ExtensionContentWarning {
    SAFE,
    MIXED,
    NSFW
}

data class ExtensionStoreIndex(
    val name: String,
    val badgeLabel: String,
    val signingKeySha256: String,
    val website: String?,
    val discord: String?,
    val iconUrl: String?,
    val extensions: List<ExtensionCatalogEntry>,
    val extensionListUrl: String?
)

data class ExtensionCatalogEntry(
    val name: String,
    val packageName: String,
    val apkUrl: String,
    val iconUrl: String?,
    val extensionLib: String,
    val versionCode: Long,
    val versionName: String,
    val contentWarning: ExtensionContentWarning,
    val sources: List<ExtensionSourceMetadata>
)

data class ExtensionSourceMetadata(
    val id: Long,
    val name: String,
    val language: String,
    val homeUrl: String,
    val mirrorUrls: List<String>,
    val message: String?
)
