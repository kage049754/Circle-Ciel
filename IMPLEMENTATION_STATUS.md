# Implementation Status

## Current state
- Repository: kage049754/Circle-Ciel
- Latest merged implementation: 30f2aea177b915e4833b5389aebac765440c5173.
- P0: Android scaffold, manifest, CI, and debug APK build verified.
- P1 merged: MangaDex safe-rated search, series details, English chapter feed with scanlation-group credits, at-home page resolver, and vertical Coil reader.
- P2 draft PR #3: Room local library and reading progress; branch cc/p2-library-progress; latest commit b095a3491615dcb726fb0fc4b5fc4bf435643bac.
- Toolchain: AGP 8.13.2, Kotlin 2.2.21, Gradle 8.13, JDK 17, compile/target SDK 36, min SDK 23; Room 2.8.5/KSP2 2.3.16 added in PR #3.
- Gradle wrapper launcher scripts/JAR: not committed; CI installs pinned Gradle 8.13 directly.
- Android CI concurrency cancellation has been removed; active workflows are not cancelled by newer pushes.
- IRISORA, OCR, translation, image text removal: explicitly excluded.

## Verified milestones
| Milestone | State | Evidence |
|---|---|---|
| Project rules and architecture docs | Complete | GODHOOD_MODE.md, CC_MODE.md, ARCHITECTURE.md, ROADMAP.md |
| Android scaffold | Committed | Compose app, manifest, Gradle build |
| Corrected manifest CI | Passed | Run 53028595147, job 164199139168 |
| CI workflow policy update | Passed | Run 53029325657, job 164201594727 |
| Main debug APK artifact | Uploaded | Artifact 18355767990, circle-ciel-debug-apk |
| MangaDex source search | Merged | Main branch |
| MangaDex series details/chapter feed | Merged | Main branch; PR #2 combined validation run 53029289074 |
| Vertical chapter reader | Merged | Main branch; PR #2 CI passed, artifact 18356801067 |
| Merged P1 main CI | Passed | Run 53029633176, job 164202609944; all steps succeeded; artifact 18357056595 |
| Local library and progress persistence | Draft PR; CI active | PR #3, runs 53029852401 / 164203303249 (older head) and 53029947760 / 164203625879 (latest head) |
| Physical-device install/launch | Not tested | Requires connected Android device |

## CI failure and correction
- Run 53028312926 failed Android lint because app/src/main/AndroidManifest.xml contained a literal backslash-n before INTERNET permission.
- Corrected in commit 8b4fb83cbf089d760826f5c31f1693f2ca008ce8.
- Run 53028595147 passed unit tests, lint, APK assembly, package verification, and artifact upload.
- Workflow concurrency cancellation was removed in commit d7595037c44cbf676121b9acd450f73dc02167de.

## MangaDex integration constraints
The adapter uses the public read-only MangaDex API and requests safe-rated search results. Chapter listings default to English and retain scanlation-group credit. MangaDex requires attribution and honoring removal requests. Ads and paid services are prohibited for MangaDex-powered apps. Chapter page resolution uses the at-home server endpoint and returned data/data-saver filenames; at-home URLs are temporary and are requested afresh when opening a chapter. API documentation: https://gitlab.com/mangadex-pub/mangadex-api-docs/-/blob/main/index.md

## Active tasks
1. P1 merged main build verified; APK artifact 18357056595 uploaded.
2. Validate latest P2 PR #3 run 53029947760 / job 164203625879; older run 53029852401 / job 164203303249 is also active on an earlier head.
3. Fix any CI failures using actual logs, rebuild, verify APK.
4. Continue P2 with durable download queue, offline chapter storage/resolver, process-death and network-loss recovery.
5. Continue P3 extension catalog and tested Mihon-style compatibility boundary.

## Exact resume point
Poll run 53029633176 / job 164202609944 and PR run 53029852401 / job 164203303249. If either fails, retrieve full job logs, fix the first actionable issue, commit a coherent patch, and wait for its CI result. P2 acceptance requires saved series and reading progress to survive app restarts; device testing remains separate and unverified.
