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
