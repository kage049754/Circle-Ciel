# Circle Ciel (CC)

Circle Ciel is a lightweight, extensible Android manga reader for manga, manhwa, manhua, and webtoons.

## Product boundary
Standalone reader only. IRISORA, OCR, translation, image text removal, and translation APIs are explicitly excluded.

## Finished-product goal
A polished Android app for discovering content from supported sources, organizing a library, reading smoothly, downloading chapters for offline use, tracking progress, and managing source extensions.

## Core capabilities
- Source discovery, browsing, search, and series details.
- Extensible source system with a documented Mihon-style compatibility boundary.
- Library, categories, favorites, reading progress, and history.
- Vertical webtoon, LTR, RTL, and paged reading modes.
- Download queue with pause/resume, retry, storage controls, and offline access.
- Chapter updates, optional tracking, backup/restore, themes, accessibility, and adaptive phone/tablet layouts.

## Technology direction
Android-first; Kotlin; Jetpack Compose; Room; WorkManager; Ktor; Coil; modular Gradle project. Pin a mutually compatible stable toolchain. CI currently installs pinned Gradle 8.13 directly; standard wrapper launcher files are pending. No mandatory account or cloud service for core reading.

## Development command
Send **CC** to start or resume autonomous Circle Ciel development. Read GODHOOD_MODE.md and follow CC_MODE.md and ROADMAP.md.

## Project documents
- GODHOOD_MODE.md — governing engineering and execution rules.
- CC_MODE.md — the CC command and execution loop.
- ARCHITECTURE.md — product and technical architecture.
- ROADMAP.md — definition of done and milestones.
- IMPLEMENTATION_STATUS.md — verified progress and next action.

## Current state
An initial Jetpack Compose Android shell and GitHub Actions workflow are committed. The first CI attempt exposed an obsolete Android SDK package in setup; the workflow has been corrected, but a successful build and APK artifact are still pending.
