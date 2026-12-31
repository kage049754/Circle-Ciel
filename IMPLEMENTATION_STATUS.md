# Implementation Status

## Current state
- Repository: kage049754/Circle-Ciel
- Main branch latest workflow policy commit: d7595037c44cbf676121b9acd450f73dc02167de.
- P0: Android scaffold, manifest, CI, and debug APK build verified.
- P1 main: normalized series model, MangaDex safe-rated search adapter, Browse search UI, internet permission.
- P1 draft PR #1: series details and English chapter feed; CI passed, artifact uploaded.
- P1 draft PR #2: chapter-page resolver and vertical Coil reader; includes PR #1 commits; CI in progress.
- Reader branch: cc/p1-reader-pages; latest commit 9d86c7a9999959f89e8e9cb7df8028b1529b9bef.
- Toolchain: AGP 8.13.2, Kotlin 2.2.21, Gradle 8.13, JDK 17, compile/target SDK 36, min SDK 23.
- Gradle wrapper launcher scripts/JAR: not committed; CI installs pinned Gradle 8.13 directly.
- Android CI no longer uses a concurrency group that cancels active runs; queued and active workflow runs are allowed to complete.
- IRISORA, OCR, translation, image text removal: explicitly excluded.

## Verified milestones
| Milestone | State | Evidence |
|---|---|---|
| Project rules and architecture docs | Complete | GODHOOD_MODE.md, CC_MODE.md, ARCHITECTURE.md, ROADMAP.md |
| Android scaffold | Committed | Compose app, manifest, Gradle build |
| Unit tests and lint on main | Passed | Run 53028595147, job 164199139168 |
| Debug APK assembly and package verification on main | Passed | Run 53028595147, steps 9-10; package app.circleciel |
| Main APK artifact | Uploaded | Artifact 18356625506, circle-ciel-debug-apk, 17,663,799-byte archive |
| MangaDex series details/chapter feed | CI passed | Run 53028877413, job 164200104647; artifact 18355328842 |
| MangaDex page resolver and vertical reader | Validation in progress | PR #2, run 53029289074, job 164201466706 |
| Physical-device install/launch | Not tested | Requires connected Android device |

## CI failure and correction
- Run 53028312926 failed Android lint because app/src/main/AndroidManifest.xml contained a literal backslash-n before INTERNET permission.
- Corrected in commit 8b4fb83cbf089d760826f5c31f1693f2ca008ce8.
- Run 53028595147 passed unit tests, lint, APK assembly, package verification, and artifact upload.
- Workflow concurrency cancellation was removed in commit d7595037c44cbf676121b9acd450f73dc02167de to avoid cancelling active CI builds when newer work is queued.

## MangaDex integration constraints
The adapter uses the public read-only MangaDex API and requests safe-rated search results. Chapter listings default to English and retain scanlation-group credit. MangaDex requires attribution and honoring removal requests. Ads and paid services are prohibited for MangaDex-powered apps. Chapter page resolution uses the at-home server endpoint and retrieves the server-provided data/data-saver filenames. Do not cache at-home base URLs beyond their validity window. API documentation: https://gitlab.com/mangadex-pub/mangadex-api-docs/-/blob/main/index.md

## Active workflows
- Main workflow policy validation: run 53029325657, job 164201594727, status in_progress; unit tests in progress.
- PR #2 reader validation: run 53029289074, job 164201466706, status in_progress; unit tests in progress.
- PR #1 earlier validation: run 53028877413, job 164200104647, completed success; artifact 18355328842.

## Active task
Validate PR #2 reader implementation. Inspect actual logs on any failure, correct it, and rebuild. Then merge the validated source-search, chapter-feed, and reader vertical slice into main; continue P1 with reading progress and robust page loading.

## Acceptance criteria
- Source adapter and Browse search compile and pass tests/lint.
- Series details and English chapter listing compile and preserve group credits.
- At-home chapter page resolver uses returned base URL, hash, and filename arrays.
- Vertical reader loads page images and displays network errors without crashing.
- APK assembles, package app.circleciel is verified, and artifact uploads.
- No OCR, translation, image reconstruction, or IRISORA dependencies.

## Exact resume point
Poll run 53029289074 / job 164201466706 and run 53029325657 / job 164201594727. If either fails, retrieve full job logs, identify the first actionable error, patch the correct branch, commit a coherent fix, and wait for its new CI result. If PR #2 passes, continue with page-loading resilience, reading progress persistence, and library storage. Device testing remains separate and unverified.
