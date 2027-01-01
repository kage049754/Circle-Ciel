# Implementation Status

## Current state
- Repository: kage049754/Circle-Ciel
- Main branch baseline: P0 and P1 are merged; P2 local library and reading progress are merged in PR #3 at 5a19d939af0daef283a4482358bef4bbcd182231.
- Active branch: cc/p2-download-queue, PR #4: https://github.com/kage049754/Circle-Ciel/pull/4.
- Latest PR head: 16cccae8df8e27d9e102b6612965bf7eb8a285c9.
- P0: Android scaffold and CI verified. Gradle wrapper launcher scripts/JAR remain outstanding; CI currently installs pinned Gradle 8.13 directly.
- P1: MangaDex safe-rated search, series details, English chapter feed with scanlation-group credits, page resolver, vertical reader, and Room reading progress are merged.
- P2 implementation: Room-backed download/page records and v1-to-v2 migration; WorkManager unique jobs, connected-network constraint and exponential retry; pause/resume/retry/remove UI; one-page-at-a-time streaming to app-private storage; completed-download reader resolution.
- P2 storage and reliability hardening in commits 5e1d3b7, 5269e8d, b8da4db, dac1779, 3fee5ee, c2731ea, and a6ebc5d: SHA-256 chapter directories prevent sanitized-ID collisions; stored paths are canonicalized and constrained to the app-private offline directory before rendering or deletion; non-HTTP(S) page URLs are rejected; unit tests cover stable unique directories and safe cleanup; worker concurrency is capped at two; MangaDex at-home URLs are refreshed at every worker start/retry.
- CI run 53127845827 / job 164517414596 passed on prior PR head 98812cc66f55174aa520580c86b59ae0a47998f7. Unit tests, Android lint, debug APK assembly, package verification, and artifact upload all passed. Artifact 18397391594, 19,202,600 bytes, SHA-256 zip digest 15af93dbf60c1d0dd8a950b63b38979e3f24f0fc749df71ac6153ebd58c3.
- CI failure found and fixed from run 53133470381 / job 164534974682: Kotlin compilation reported unresolved DownloadStorage and missing context in MainActivity.kt:382. Commit beb739b imports DownloadStorage and obtains LocalContext in ChapterReaderScreen. The run on head a6ebc5d and newer run on docs head ea62b07 are still being checked; the fix requires a fresh latest-head CI result.
- Earlier failures were real and fixed: run 53126738509 / job 164513935000 failed because DownloadsScreen and Compose context were missing; commit 78677c0 fixed them. Run 53127442465 / job 164516149313 failed because a ChapterPage test constructor omitted sourceId; commit 85c2f94 fixed it.
- Toolchain: AGP 8.13.2, Kotlin 2.2.21, Gradle 8.13, JDK 17, compile/target SDK 36, min SDK 23; Room 2.8.5/KSP 2.3.16.
- WorkManager 2.11.2 is pinned to retain minSdk 23 compatibility.
- Android CI concurrency cancellation is disabled.
- IRISORA, OCR, translation, image text removal, and translation services are explicitly excluded.

## Verified milestones
| Milestone | State | Evidence |
|---|---|---|
| Android scaffold, unit tests, lint, debug APK | Passed | Main CI run 53028595147 |
| MangaDex browse, details, chapter feed, page resolver, vertical reader | Merged and CI passed | Main CI run 53029633176; artifact 18357056595 |
| Local library and reading progress | Merged and CI passed | PR #3 run 53029947760 / job 164203625879; artifact 18356182823 |
| Download queue and offline reader initial implementation | CI passed on earlier PR head | Run 53127845827 / job 164517414596; artifact 18397391594 |
| Download storage hardening and safety tests | Awaiting latest-head CI | Runs 53133414680 (in progress at last check) and 53133424434 (queued at last check) |
| Physical-device install/launch, restart, and airplane-mode tests | Not tested | Requires Android device/runtime evidence |

## MangaDex integration constraints
Use the public read-only MangaDex API with safe-rated search. Chapter listings default to English and retain scanlation-group credit. Honor attribution and removal requests. MangaDex-powered apps cannot use ads or paid services. At-home page URLs are temporary and are fetched when a chapter is opened or queued.

## Active task
Complete P2 download/offline reliability:
- Validate latest-head CI after storage hardening.
- Verify the two-worker concurrency cap.
- Verify pause/resume/retry/remove transitions and recovery after process death/network loss.
- Validate refreshed MangaDex at-home URLs and behavior if the page list changes while queued.
- Verify fully downloaded chapters resolve without network access.
- Preserve existing Room v1 data through migration.
- Test airplane mode and app restart on a physical Android device when available.

## Exact resume point
Poll the new CI run for head beb739b10007239e2589b3a3dcb02f606752cce1. Inspect job logs; the previous unresolved DownloadStorage/context compile failure is fixed in that commit. If latest CI passes, inspect its APK artifact and continue P2 runtime tests and storage management. Physical-device verification remains outstanding and must not be claimed.


## Latest CC session — 2027-01-01
- Re-inspected the complete GODHOOD_MODE.md, CC_MODE.md, ARCHITECTURE.md, ROADMAP.md, IMPLEMENTATION_STATUS.md, and Android CI workflow before editing.
- Confirmed run 53133611739 / job 164535417372 passed unit tests, lint, assembleDebug, APK package verification, and artifact upload on prior head efa7ab93eae520aa143c21ef45d4fe1ff85f6355. Artifact 18399836306 is 19,208,366 bytes; archive SHA-256 is 912b08cd73cdc8ba206043d79417913e148c832fd3503f5b32e9bb695df8ee30. CI package metadata: app.circleciel, versionCode 1, versionName 0.1.0, compileSdk 36.
- Further code review found a cancellation/cleanup race: WorkManager cancel operation completion does not itself prove a running worker has exited. DownloadScheduler now waits for all unique-work records to reach a terminal state before marking pause or deleting download records/files.
- DownloadStorage now canonicalizes the offline root and hashed chapter directory before recursive cleanup; it refuses to delete a directory whose canonical parent is not exactly the offline root.
- Added tests for chapter directory cleanup and symlink escape prevention.
- Commits: ba345612b1e02668a0f0ca760c74297bd96e3bee (worker termination wait); c82bb3f8fb681c084dbd152853a2e9e8015feb95 (canonical directory cleanup); 0a27b6fc23ec00c3105b26bfbd8f648df2c5c498 (cleanup tests).
- Latest-head CI run 53134134227 is queued for head 0a27b6fc23ec00c3105b26bfbd8f648df2c5c498. Its result has not yet been observed; do not count the new cancellation/storage changes as verified until this run passes.
- Device install/launch, process-kill recovery, and airplane-mode tests remain unverified because no physical Android runtime is connected to this session.
- Next after latest-head CI: inspect logs/artifact, fix any failures, then continue P2 tests for worker lifecycle, persisted partial pages, stale/missing local files, network-loss retry, and offline resolver integrity.

- Follow-up lifecycle review found that network-constraint stops could leave the Room status stuck at DOWNLOADING. ChapterDownloadWorker now runs blocking HTTP/file work on Dispatchers.IO and conditionally returns DOWNLOADING to QUEUED when WorkManager stops it, including during a page stream. Explicit pause/remove still apply their final state after the worker reaches a terminal state.
- Follow-up commits: 32e77a1ac6b133ff507101674f08d6e957dbdbb8 (IO dispatcher and cancellation recovery); 8a8b5efd692c3c04e99f116979154732bec4e7d5 (conditional DAO transition); 16cccae8df8e27d9e102b6612965bf7eb8a285c9 (stopped-stream state correction).
- CI runs 53134134227 and 53134165881 were still in progress at the last check; run 53134252692 was in progress on the DAO update. A run for latest head 16cccae8df8e27d9e102b6612965bf7eb8a285c9 has not yet been observed. Do not treat these changes as validated until a latest-head run passes.
