# Implementation Status

## Current state
- Repository: kage049754/Circle-Ciel
- Latest merged P2 library/progress implementation: 5a19d939af0daef283a4482358bef4bbcd182231 (PR #3).
- P0: Android scaffold and CI verified; Gradle wrapper launcher scripts/JAR remain outstanding.
- P1: MangaDex safe-rated search, series details, English chapter feed with group credits, at-home page resolver, and vertical reader are merged.
- P2 merged: Room local library and reading progress; CI run 53029947760 / job 164203625879 passed all steps; artifact 18356182823 uploaded (18,872,049 bytes).
- P2 active: durable WorkManager download queue, pause/resume/retry, persisted page metadata, private app-internal chapter files, and completed-download offline reader resolution. Branch: cc/p2-download-queue. PR #4 CI run 53126738509 / job 164513935000 failed at Kotlin compilation. Logs identified missing DownloadsScreen and missing Compose context in SeriesDetailsScreen. Fixed both in commit 78677c05858452104fd3e0ac3cc210aadb179f16. Follow-up run 53127442465 / job 164516149313 failed in unit-test compilation: cached ChapterPage construction omitted sourceId. Corrected in commit 85c2f9432bc526db083fc2eed3af9aa075d43682; rerun not yet visible.
- Toolchain: AGP 8.13.2, Kotlin 2.2.21, Gradle 8.13, JDK 17, compile/target SDK 36, min SDK 23; Room 2.8.5/KSP2 2.3.16.
- WorkManager pinned to 2.11.2 to retain minSdk 23 compatibility; WorkManager 2.12.0 raises minSdk to 24.
- Android CI concurrency cancellation is disabled so active runs are not cancelled by newer pushes.
- IRISORA, OCR, translation, image text removal: explicitly excluded.

## Verified milestones
| Milestone | State | Evidence |
|---|---|---|
| Android scaffold, unit tests, lint, debug APK | Passed | Main CI run 53028595147 |
| MangaDex browse, details, chapter feed, page resolver, vertical reader | Merged and CI passed | Main CI run 53029633176; artifact 18357056595 |
| Local library and reading progress | Merged and CI passed | PR #3 run 53029947760 / job 164203625879; artifact 18356182823 |
| Physical-device install/launch and restart test | Not tested | Requires Android device |
| Durable download queue and offline reader | Implementation in progress | Runs 53126738509 and 53127442465 failed on compile errors; fixes committed as 78677c0 and 85c2f94; next CI run pending |

## MangaDex integration constraints
Use the public read-only MangaDex API with safe-rated search. Chapter listings default to English and retain scanlation-group credit. Honor attribution and removal requests. MangaDex-powered apps cannot use ads or paid services. At-home URLs are temporary and are requested afresh when a chapter is opened or queued.

## Active task
Finish and validate durable chapter downloads:
- Queue metadata and page URLs survive process death.
- WorkManager uses connected-network constraints, unique work, exponential retry, and bounded one-page-at-a-time memory use.
- Pause, resume, retry, remove, and progress are visible in Downloads.
- Completed pages are stored inside app-private files; a fully downloaded chapter resolves from local files without network access.
- Preserve existing Room v1 data through the 1-to-2 migration.
- CI must pass tests, lint, APK assembly, package verification, and artifact upload.

## Exact resume point
Branch cc/p2-download-queue. Latest implementation commits include 4e491abfea4842ffc2032f6372d7cf044b7681c1, c9a164068fe58ecc61e1fa140e4f704de31904b8, 063218a7fbd588282e13fa65e197ad890a05d0bb, 8c8d1d3394a9ac233faf58fba5d7e7e6bb4a11fe, and 8492ca4a363606cb2645ec4f13f43b63ee65772e. PR #4 is open at https://github.com/kage049754/Circle-Ciel/pull/4. Poll for the workflow run on commit 85c2f9432bc526db083fc2eed3af9aa075d43682. If no run appears, inspect workflow triggers and dispatch/retrigger through a documented route. Previous failure log: unresolved DownloadsScreen and missing context in MainActivity.kt; both corrected. A second compile error (ChapterPage sourceId omitted) was fixed in 85c2f94. Physical-device offline-mode verification remains outstanding. Physical-device offline-mode verification remains outstanding.
