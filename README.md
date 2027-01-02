# Circle Ciel (CC)

Circle Ciel is a standalone Android-first reader for manga, manhwa, manhua, and webtoons.

## Product boundary
Circle Ciel is independent of IRISORA. OCR, translation, image text removal/reconstruction, and translation APIs are explicitly excluded.

## Product goal
Discover series from supported sources, organize a local library, read chapters smoothly, download for offline use, track progress, and manage compatible extensions.

## Current implementation
- Jetpack Compose dark app shell with Home, Browse, Library, and Downloads navigation.
- Browse supports safe-rated MangaDex search, series details, and English chapter listings.
- Library, reading progress, chapter download records, and offline page records are persisted locally with Room.
- Vertical chapter reader streams pages and restores saved reading position.
- WorkManager download queue supports bounded concurrency, pause/resume/retry/remove, persistent progress, and offline chapter entry.
- Downloads displays app-private storage usage; offline page paths are checked against the managed storage root before reading or deletion.
- P3 extension work has a bounded Tachiyomix protobuf index/list parser and an HTTPS-only repository metadata fetch client with explicit external-origin approval. It does not download, install, or execute extensions.
- MangaDex attribution and scanlation-group credit are retained. MangaDex-powered content cannot be monetized with ads or paid services.

## Verification status
- Main-branch CI has passed unit tests, Android lint, debug APK assembly, package metadata verification, and artifact upload for the P2 implementation.
- Physical-device verification of install/launch, downloads, process-death recovery, network-loss recovery, and airplane-mode reading remains outstanding.
- Parser-only revision through commit `e786d93` passed CI and produced artifact `18454422005` (19.24 MB). The newer repository fetch-client batch is awaiting its own CI result. No extension runtime compatibility is claimed.

## Technology
Kotlin, Jetpack Compose, Android Gradle Plugin 8.13.2, Kotlin 2.2.21, Gradle 8.13, JDK 17, compile/target SDK 36, min SDK 23. CI installs pinned Gradle 8.13 directly; the standard wrapper launcher/JAR remains outstanding.

## Build
From a clean checkout with JDK 17, Android SDK platform 36, and build-tools 36.0.0 installed:
```bash
gradle testDebugUnitTest
gradle lintDebug
gradle assembleDebug
```
The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Development
Send **CC** to resume implementation. Follow GODHOOD_MODE.md, CC_MODE.md, ROADMAP.md, and IMPLEMENTATION_STATUS.md.

## Project documents
- GODHOOD_MODE.md — engineering and execution rules.
- CC_MODE.md — CC command contract.
- ARCHITECTURE.md — product and technical architecture.
- ROADMAP.md — milestones and acceptance criteria.
- IMPLEMENTATION_STATUS.md — verified progress and resume point.
- EXTENSION_COMPATIBILITY.md — API target, host requirements, and runtime security gate.
