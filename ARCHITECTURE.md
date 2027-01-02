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


## 12. Read-only extension index inspection
- The first extension-platform slice decodes the Tachiyomix protobuf index as untrusted metadata only. It enforces a 4 MiB input cap, bounded repeated entries and strings, strict UTF-8, valid protobuf wire encoding, HTTPS URLs without embedded credentials/fragments, package-name syntax, positive version codes, and known content-warning enum values.
- Current schema reference: `keiyoushi/extensions-source/.github/scripts/index.proto` (commit `a7c04fc1c551b50f05e8151354ba3cbc7b8e3a0d`), which identifies Tachiyomix `index/index.proto` as upstream and records repository-specific field additions. Re-check this schema before changing field mappings.
- Index signing-key text is surfaced as metadata only. The parser does not prove that an APK matches that key, verify APK signatures, install packages, execute code, or establish a sandbox. Those remain separate mandatory security steps.
- An index may embed its extension list (field 101) or point to a remote list (field 102). Remote-list fetching and repository-origin pinning are not yet implemented.


## 13. Extension-list loading boundary
- The index parser can decode embedded lists and separately hosted `ExtensionList` protobuf payloads, including bounded gzip decompression. URL resolution accepts relative URLs and absolute HTTPS URLs; HTTP, embedded credentials, and fragments are rejected.
- External extension-list origins are untrusted metadata. The read-only repository client retains both index and list URLs, requires explicit approval for a different HTTPS origin, blocks all redirects, applies 10-second connect / 15-second read timeouts and a 4 MiB response cap. A redirect is surfaced as an error; the user must review and add the new repository URL/origin explicitly. The fetch client does not download APKs or execute extensions.
- Parsing metadata does not establish APK authenticity. Signing-key verification, package/version checks, and explicit install consent remain mandatory before any future installer.
