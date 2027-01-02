# Circle Ciel — Product and Technical Architecture

## 1. Product definition
Android-first, online-first manga reader with offline chapter downloads. Supports manga, manhwa, manhua, and webtoons through source adapters and a controlled extension system.

**Non-goal:** IRISORA and all translation/OCR/image-editing functionality.

## 2. Main application experience
Primary navigation:
- **Home:** continue reading, recently updated, source recommendations.
- **Browse:** source catalog, search, popular/latest listings, filters, series details.
- **Library:** saved series, categories, unread indicators, sorting, filters.
- **Downloads:** active/completed/failed queues and offline chapters.
- **More:** history, tracking, extension manager, settings, backup/restore, about.

Use bottom navigation on phones and adaptive navigation rail/sidebar on larger screens. Keep the reader distraction-free.

## 3. Main user journey
1. Install or enable a supported source.
2. Browse or search the source.
3. Open a series and choose chapters.
4. Read online or download chapters.
5. Save progress and library state locally.
6. Read downloaded chapters offline.

## 4. Core subsystems
- **App shell:** navigation, theme, lifecycle, deep links, settings.
- **Source domain:** normalized source, series, chapter, page, filters, search models.
- **Source adapters:** HTTP, parsing, authentication where supported, pagination, rate limits, source-specific errors.
- **Extension manager:** catalog, install/update/uninstall, compatibility checks, trust and permission review, versioning, diagnostics.
- **Library:** local metadata, categories, favorites, pinned items, unread state.
- **Reader:** vertical continuous scroll, LTR, RTL, single/double page, gestures, zoom, brightness, orientation, progress.
- **Downloads:** queue, concurrency limits, pause/resume, retry, integrity checks, storage policy, offline resolver.
- **History/progress:** per-series and per-chapter progress with restoration.
- **Tracking/updates:** optional integrations and update checks behind user controls.
- **Backup/restore:** versioned export/import with validation and conflict handling.
- **Settings:** reader, appearance, downloads, network, extensions, privacy, accessibility.

## 5. Extension compatibility strategy
Mihon-style compatibility is staged:
- Define a stable internal Source interface and normalized models.
- Identify exact upstream API, packaging, runtime, and metadata formats before implementing compatibility.
- Prefer a maintained, license-compatible adapter/runtime over undocumented reimplementation.
- Build compatibility tests using legally usable real extensions.
- Label unsupported extension types and versions.
- Isolate extension code from app storage, credentials, and privileged operations; expose narrow capabilities.
- Require user confirmation for installation and sensitive permissions.
- Never claim every Mihon extension works until tested.

## 6. Proposed Android stack
Kotlin, Android Gradle Plugin with compatible pinned versions, Jetpack Compose + Material 3, Room, WorkManager, Ktor, Coil, coroutines/Flow, and Hilt or equivalent DI. Use a Gradle version catalog. Confirm current official compatibility before pinning versions; avoid unnecessary frameworks.

## 7. Suggested module boundaries
Start small and split only when boundaries are real:
- :app
- :core:model
- :core:database
- :core:network
- :core:ui
- :core:source-api
- :feature:browse
- :feature:library
- :feature:reader
- :feature:downloads
- :feature:extensions
- :feature:settings

Do not create empty modules just to match this list. Keep a working build at every milestone.

## 8. Data and privacy
- No account required for core reading.
- Library, history, and progress local by default.
- Explain source requests and extension permissions.
- Store credentials using Android Keystore-backed storage where feasible.
- Never log tokens, credentials, or private headers.
- Provide cache/download deletion and storage visibility.
- Avoid unnecessary analytics and telemetry.

## 9. Performance and reliability
Target low-end Android phones and tablets. Bound image decode size, prefetch distance, memory cache, and concurrent downloads. Do not load an entire long webtoon chapter into memory. Use lazy rendering and disk-backed page cache. Handle process death, connectivity changes, storage exhaustion, expired sessions, and source failures. Support edge-to-edge, predictive back, large fonts, and adaptive layouts.

## 10. Testing layers
- Unit: parsing, pagination, models, progress, download transitions, compatibility checks.
- Integration: database, HTTP adapters, download persistence, backup/restore.
- UI: browse-to-read, library, reader settings, downloads, offline reading.
- Compatibility: each supported extension/API/runtime combination.
- Release: lint, unit tests, assemble, package metadata, install/launch, physical-device smoke tests.


## 11. Mihon-style extension compatibility — researched constraints (2027-01-01)
- Current Mihon stable reference inspected: v0.21.3 (released 2026-10-25). Its release notes state that this is the final major version supporting Tachiyomi 1.4 extensions; the next update is planned to drop that legacy format. Circle Ciel will target the maintained Tachiyomix 1.6 API first, not promise Tachiyomi 1.4 compatibility.
- Tachiyomix 1.6 extension packages declare the `tachiyomi.extension` feature and metadata including `tachiyomix.name`, `tachiyomix.contentWarning`, `tachiyomix.extensionLib`, and `tachiyomi.extension.class`.
- Tachiyomix 1.6 host requirements list minSdk 26, Kotlin 2.4.0, coroutines 1.11.0, kotlinx.serialization 1.11.0, OkHttp 5.5.0, jsoup 1.23.1, and Injekt. The current Circle Ciel base app is minSdk 23 / Kotlin 2.2.21, so it is not currently a Tachiyomix 1.6 runtime host. Preserve API 23 for core reading; gate any 1.6 execution to a verified API 26+ compatibility path or explicitly revise the minSdk only after a product decision. Do not silently advertise 1.6 support before dependency and device tests pass.
- Mihon documents third-party extensions as untrusted software with full access to the app. A same-process classloader is not a sandbox. Circle Ciel must not describe in-process extension loading as isolated. Before executing third-party code, define the threat model, IPC boundary, file/credential capabilities, repository trust binding, signing checks, user consent, and uninstall/update rollback.
- Start P3 with a read-only store-index parser and metadata/compatibility inspector. Treat repository index files and package metadata as untrusted input; enforce HTTPS, size limits, protobuf parse limits, package/signature consistency, source-store binding, version checks, and content-rating policy. Do not install or load extensions until those checks and the runtime boundary are implemented.
- Extension stores are third-party, not Mihon-endorsed. Store attribution and origin must remain visible. Follow the v0.21 change that updates must come from the store that supplied the installed extension.
- Compatibility references:
  - Mihon v0.21.3 release notes: https://mihon.app/changelogs/v0.21.3
  - Mihon extension FAQ/security warning: https://mihon.app/docs/faq/browse/extensions
  - Tachiyomix 1.6 stub/API requirements and manifest metadata: https://github.com/mihonapp/tachiyomix
  - Keiyoushi extension-source API and setup docs: https://github.com/keiyoushi/extensions-source


## 12. P3 implementation boundary
The first P3 slice is a read-only Tachiyomix store-index parser. It accepts protobuf or the protobuf JSON equivalent, with optional gzip compression, applies strict size/field/URL/package validation, and returns metadata only. It does not fetch APKs, install packages, verify APK certificates, or load code. Store-key pinning and APK signature verification are separate required gates before install can be implemented.


### Live catalog compatibility spot-check
A read-only inspection of the current Keiyoushi JSON index found 1,842 extensions and 2,965 sources. The catalog includes source home-page metadata using `smb://127.0.0.1` and up to 17 mirror URLs for a source. The parser therefore permits SMB only for the non-fetching `homeUrl` metadata field and allows up to 32 HTTPS/HTTP mirrors; APK, icon, store, and extension-list fetch URLs remain HTTPS-only. This was a metadata spot-check, not a download/install/runtime test.


### P3 store trust and retrieval
- Extension stores are persisted in Room v3 with a pinned SHA-256 signing-key fingerprint and unique HTTPS index URL.
- Store preview is read-only. The user must explicitly trust the observed fingerprint before a store is saved.
- Refresh compares the current fingerprint with the pinned value and blocks if it changes. No automatic key rotation.
- Index retrieval is HTTPS-only, manually follows at most three HTTPS redirects, applies connect/read timeouts, and caps response bytes before parsing.
- This layer does not download APKs, install packages, verify APK signing certificates, or execute extension code.


### APK preflight verifier
The APK inspection layer reads package metadata with PackageManager and compares package ID, version code/name, the Tachiyomix extension feature, source-class metadata, API version, content warning, and SHA-256 signer fingerprints with a catalog entry and pinned store key. It is a read-only preflight: it does not install, grant permissions to, or execute the APK. API 28+ reads signing certificate history when there is one signer and current content signers for multi-signer packages; API 23–27 uses the legacy signature field. It does not claim to sandbox extensions or provide runtime compatibility.
