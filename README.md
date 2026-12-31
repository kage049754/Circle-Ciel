# Circle Ciel (CC)

Circle Ciel is a standalone Android-first reader for manga, manhwa, manhua, and webtoons.

## Product boundary
Circle Ciel is independent of IRISORA. OCR, translation, image text removal/reconstruction, and translation APIs are explicitly excluded.

## Product goal
Discover series from supported sources, organize a local library, read chapters smoothly, download for offline use, track progress, and manage compatible extensions.

## Current implementation
- Jetpack Compose dark app shell with Home, Browse, Library, and Downloads navigation.
- Browse includes a read-only MangaDex title search adapter.
- Search is restricted to MangaDex's safe content rating.
- MangaDex attribution is shown in Browse. Before enabling chapter reading, the app must credit scanlation groups and support removal requests. MangaDex-powered content cannot be monetized with ads or paid services.
- Library, chapter details, chapter pages, reader, downloads, extension runtime, and persistence are not implemented yet.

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
