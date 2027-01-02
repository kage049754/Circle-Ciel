# Implementation Status

## Current repository state
- Repository: `kage049754/Circle-Ciel`
- Main branch: `e7cc0c0e1dce3b6fb3956b7a95912fea2bae9b33`
- PR #4 (durable downloads/offline reader) was squash-merged into main at `e7cc0c0e1dce3b6fb3956b7a95912fea2bae9b33`.
- P0 and P1 are merged. P2 download queue, offline reader entry point, and storage hardening are merged; P2 runtime acceptance is still open.
- Product scope remains a standalone manga/manhwa/manhua/webtoon reader. IRISORA, OCR, translation, image text removal, and translation APIs are explicitly excluded.

## Verified implementation

### P0 — Android foundation
- Kotlin + Jetpack Compose Android application.
- Application ID: `app.circleciel`.
- Toolchain: AGP 8.13.2, Kotlin 2.2.21, Gradle 8.13, JDK 17, compileSdk/targetSdk 36, minSdk 23.
- CI runs unit tests, Android lint, debug APK assembly, package verification, and artifact upload.
- Standard Gradle wrapper scripts/JAR are still not committed; CI installs pinned Gradle 8.13 directly.
- Physical install/launch is not yet verified.

### P1 — MangaDex reading foundation
- Public read-only MangaDex safe-rated search, series details, English chapter feed, scanlation-group attribution, and at-home page resolver.
- Vertical Coil reader and Room-backed reading progress.
- Paged LTR/RTL reader remains unfinished.
- MangaDex attribution and scanlation-group credit are retained. Apps powered by MangaDex must not use ads or paid services; removal requests must be honored.

### P2 — Library, downloads, and offline reader
- Room-backed saved series, reading progress, chapter download records, and page records.
- Explicit Room v1-to-v2 migration for download tables.
- WorkManager unique jobs, connected-network constraints, exponential retry, and a two-worker concurrency cap.
- Pause/resume/retry/remove controls and persisted download progress.
- Page-at-a-time streaming to app-private storage with a 30 MB per-page cap.
- Temporary MangaDex at-home URLs are refreshed whenever a worker starts/retries; page index changes fail safely.
- SHA-256 chapter directory names prevent ID-sanitization collisions.
- Canonical path checks constrain rendering/deletion to app-private offline storage. Recursive chapter cleanup refuses symlink redirection outside the offline root.
- Pause/remove wait for WorkManager to reach a terminal state before deleting files or finalizing status.
- Worker blocking I/O runs on Dispatchers.IO. WorkManager stop/cancellation conditionally returns a DOWNLOADING record to QUEUED; explicit pause/remove apply their final state after worker exit.
- Completed chapters can be opened directly from Downloads without requesting the source. If local files are missing, the reader reports the incomplete download instead of silently requesting network pages.
- Unit tests cover stable hashed directories, path containment, cleanup, and symlink escape prevention.
- Remaining: real process-death recovery, network-loss retry, offline launch/reading, storage-pressure behavior, and physical-device verification. The P2 exit criteria are not yet complete.

## CI evidence
- PR #4 latest head: `9025a4ba2684be054707798142e37098433387ab`.
- Latest PR CI: run `53134365030`, job `164537789177`, conclusion **success**.
- Passed steps: unit tests, Android lint, assembleDebug, APK existence/package verification, artifact upload.
- Verified package metadata: `app.circleciel`, versionCode 1, versionName 0.1.0, compileSdk 36.
- Artifact: `circle-ciel-debug-apk`, ID `18399792184`, 19,216,835 bytes.
- Artifact ZIP SHA-256: `09600dd9f54890c9dbfa7bf2d51d97db3185333510478f70c6d241ad5fb9cd47`.
- Earlier cancellation/storage hardening run `53134134227` / job `164537063527` also passed; artifact `18400071086`.
- A real compile failure in run `53134347743` exposed an offline-reader click handler attached to the Library card. The incorrect reference was moved to Downloads in commit `9025a4b`; latest-head run `53134365030` passed.
- Main-branch push CI run `53134766330` is queued after merge. It must be checked before the merged state is considered CI-verified.

## Unverified runtime evidence
- No physical Android device or emulator test has been performed in this session.
- Install/launch, browse, download, process kill/restart, network loss, airplane mode, and offline chapter reading are not claimed as tested.
- Debug APK CI verification is not equivalent to physical-device verification.
- No release signing or release AAB has been produced.

## Next unfinished tasks
1. Inspect main-branch CI run `53134766330`, logs, and artifact after PR #4 merge.
2. Validate re-download behavior on device; duplicate active downloads are now rejected, and completed/failed downloads are replaced only after fresh page metadata is fetched and prior managed files are safely removed.
3. Add tests for download status transitions and database migration where an Android test runtime is available.
4. Verify partial-page recovery, WorkManager process-death resumption, and network-loss retry.
5. Complete physical-device airplane-mode and install/launch verification when a device/runtime is available.
6. After P2 is accepted, proceed to P3 extension catalog, supported Mihon-style API/runtime compatibility, real extension tests, permission review, and isolation.

## Continuity checkpoint
- Main branch head at 2027-01-02 inspection: `f77f8f553ba981bc20bd84d06a537895c4cbcc7a`.
- PR #4 is merged.
- Latest PR CI passed: run `53134365030`.
- Main push CI: run `53134766330`, queued at last check.
- Device/runtime checks remain outstanding and must not be marked complete without evidence.

- New P2 follow-up: re-download flow now rejects duplicate QUEUED/DOWNLOADING/PAUSED chapters; it fetches fresh page metadata before removing an older FAILED/COMPLETED download, preserving the existing offline copy if source lookup fails. The old managed directory is removed through the cancellation-safe DownloadScheduler.remove path before new page records are saved.
- Commits: 1cea212b22224d19e8e1dacf9a93e5dc897ca8a3 (duplicate/re-download guard); 63b8d11d50300704e1ddcdd5cf858a3577347a65 (explicit null-safe active-state check).
- Main merge CI run 53134766330 is in progress. Follow-up main run 53134839772 is in progress on the initial re-download guard; latest-head run 53134849728 is in progress/queued for the null-safe correction. Await latest-head result before marking the re-download guard verified.

- P2 storage-management follow-up: Downloads calculates total bytes under the app-private offline directory on Dispatchers.IO and displays a locale-stable storage-used value. The scan refreshes when download IDs/statuses change rather than on every page progress update.

## CC session checkpoint — 2027-01-02
- Inspected complete `GODHOOD_MODE.md`, `CC_MODE.md`, `ROADMAP.md`, `ARCHITECTURE.md`, `README.md`, app manifest, Gradle configuration, and main application source.
- Confirmed repository is writable and default branch is `main`.
- Main push run `53134766330`, job `164539028923`: passed all 11 substantive steps, including tests, lint, assembleDebug, APK verification, and artifact upload.
- Latest available main CI artifact: `circle-ciel-debug-apk`, artifact `18398978822`, 19,220,551 bytes, SHA-256 `3b997f55d6fadfa74d1585ab249c3732eb098addc61b55ef057816398b75358b`; package verification was performed by CI. Artifact expires 2027-01-15.
- Latest commit is documentation-only P3 compatibility refinement `f77f8f553ba981bc20bd84d06a537895c4cbcc7a`; it does not contain a new app build. Latest app-code CI remains run `53135197907` / job `164540392915`, passed.
- P2 device/runtime acceptance remains unverified. No connected Android device or emulator is available through this session.
- P3 work is next. Before implementing the read-only `index.pb` parser, the exact current protobuf schema and supported Tachiyomix metadata mapping must be verified from maintained upstream source; do not guess field numbers or package identity rules. Current app is still a single `:app` module with a large `MainActivity.kt`; package imports show `app.circleciel.source`, `app.circleciel.data`, and `app.circleciel.download` boundaries.
- Exact resume point: verify upstream index protobuf schema and API metadata; implement bounded read-only parser plus unit fixtures; run CI; inspect logs and APK artifact. Do not load or install extension code as part of this parser task.
- Re-download guard commits: 1cea212b22224d19e8e1dacf9a93e5dc897ca8a3 and 63b8d11d50300704e1ddcdd5cf858a3577347a65. Storage display commits: 887a678b52b815e9cc11032f90e73a8f3400f80e and 77b107bee0f487d19fc720df961c9f1ca4398428.
- CI run 53134849728 / job 164539291547 passed the re-download guard and APK verification; artifact 18399813453 (19,218,138 bytes). CI run 53135197907 / job 164540392915 passed storage usage display, tests, lint, APK assembly, package verification, and upload; artifact 18398978822 (19,220,551 bytes), ZIP SHA-256 3b997f55d6fadfa74d1585ab249c3732eb098addc61b55ef057816398b75358b. Package metadata remained app.circleciel 0.1.0, compileSdk 36.


## CC session — P3 parser implementation checkpoint (2027-01-02)
- Implemented a bounded, read-only Tachiyomix index protobuf decoder at `app/src/main/java/app/circleciel/extensions/ExtensionIndexParser.kt`.
- Decoder maps the verified current upstream schema: Index fields 1/2/3/5 and oneof 101/102; ExtensionList field 1; Extension fields 1–8; Resources fields 1/2/501; Source fields 1–5/7; ContentWarning values 0–3. Upstream schema was read from `keiyoushi/extensions-source/.github/scripts/index.proto` at commit `a7c04fc1c551b50f05e8151354ba3cbc7b8e3a0d`, whose header points to Tachiyomix upstream.
- Safety limits: 4 MiB index cap, 20,000 extension cap, 2,000 source cap per extension, 100 mirror URLs per source, bounded string/field sizes, strict UTF-8, protobuf truncation/wire-type checks, HTTPS-only repository/resource/source URLs, package-name validation, positive version code, and known content-warning enum.
- The parser is metadata-only. It does not install, execute, or load extension code and does not assert runtime compatibility or signature validity.
- Added JUnit fixtures for a valid index, source metadata, insecure URL rejection, truncated protobuf, and oversized input at `app/src/test/java/app/circleciel/extensions/ExtensionIndexParserTest.kt`.
- Commits: parser `6ff903a27ff6a5fb387d71da8bdf53bccb1c3b9d`; payload-bound adjustment `3ef8e02698afdaeda500e1b0bd7172ecde232737`; tests `ffeb169b8345831f6fd6108deebfe9d0f09fb68a`; test varint correction `41e50d160681a0c3f80b6746a1bd2ce1f4472fbd`.
- CI run `53269635406` / job `164966976793` was observed in progress at the checkpoint; no conclusion or artifact is claimed yet. It was triggered for parser commit `6ff903a`; because later commits followed, verify that the run includes the final test changes or obtain a CI run for the final main head before accepting this work.
- Next action: wait for the actual workflow result, inspect job logs on failure, fix and rebuild; on success verify APK artifact and package metadata. Then add/update parser docs and continue the next P3 security/catalog task.

- Follow-up hardening: confirmed the live Keiyoushi `index.pb` payload is gzip-compressed (GitHub binary preview begins with the gzip signature). Parser now detects gzip and streams decompression with a hard 4 MiB expanded-size limit; added gzip success and decompression-bomb regression fixtures. Commits: parser gzip support `8f264e407b478e26759fad3c4f7d9267430781c0`; gzip tests `cdc710547f29dab716806cc1f5b9d6b9955cdb95`.
- Latest-head CI for gzip + regression tests: run `53269812561`, job `164967546544`; observed in progress at Gradle setup. Earlier run `53269665298` passed unit tests and Android lint; APK assembly was still in progress and that run predates gzip support. No final APK verification is claimed yet.

- Earlier parser revision CI evidence: runs `53269635406` (head `6ff903a`) and `53269665298` (head `41e50d1`) both completed unit tests, Android lint, debug APK assembly, APK package verification, and artifact upload successfully. Artifacts: `18454750387` (19,233,032 bytes; SHA-256 `b2a64221db5e8cdff39078322f3013983c4bdefcc6c0b073443e2bec522bfd2f`) and `18454765586` (19,233,037 bytes; SHA-256 `680c6d0f7c841abbe91de31bb46e84ea4eb79f86eb26fefbc9ac760361099920`). Both are pre-gzip parser revisions and do not verify the latest gzip code.


## CC resume — latest verified build (2027-01-02)
- Current main head after status/docs updates: `bc147996e1206c1552b7777d967bb7358cfa14c3`.
- Latest gzip-enabled app-code CI: run `53269812561`, job `164967546544`, head `cdc710547f29dab716806cc1f5b9d6b9955cdb95`; **completed successfully**. Unit tests, Android lint, assembleDebug, APK verification, artifact upload, and cleanup steps all passed.
- Verified artifact: `circle-ciel-debug-apk`, ID `18453289253`, size 19,233,777 bytes, SHA-256 `22cb083b6b73ccb4907e775960accdc3a0eab12645ab8a187618808cdf864ce2`; expires 2027-01-16. The build contains the gzip-enabled parser and regression tests. Later commits through `bc147996` update documentation only, so they do not change the verified app binary.
- P3 parser now has green unit tests/lint/build/APK verification. No APK install or physical-device verification is claimed.
- Next task: define and document the exact Tachiyomix 1.6 compatibility/device/API gate and required host capabilities; then implement remote extension-list loading with origin validation and bounded decompression, before considering install/update lifecycle. No third-party extension execution until a real isolation model is designed and verified.


## CC session checkpoint — remote extension-list parser (2027-01-02)
- Latest main app-code commit: `e786d9358cc23214b46a193060108af8e9455fcd`.
- Added bounded parsing for separately hosted Tachiyomix `ExtensionList` protobuf payloads, plain or gzip compressed; 4 MiB compressed/decompressed bounds and 20,000-entry limit reuse the index parser.
- Added HTTPS-only relative/absolute extension-list URL resolution. External HTTPS origins are allowed as declared metadata, but the caller must preserve/display both origins and enforce a redirect policy before fetching. No HTTP fetcher or install flow is implemented.
- Hardened protobuf tag/varint overflow handling and rejected content-warning values that overflow Int; source IDs must be non-negative.
- Added regression tests for plain/gzip remote lists, URL resolution and insecure URLs, varint overflow, and content-warning integer overflow.
- Commits: `126fdc100290f75be7b3dbe61a48deff603846da` remote-list parser; `c000c6c8c5861d662a375891a102823dd0818ef4` remote-list tests; `085f68ac3e42940eff2ab92d2726edfd6b0d6b45` varint hardening; `1ce71d8b7b3179bdd89d4bc94cdaa8817120cd89` varint regression test; `40cc235b53d9680a4800f142ec6c7f96c236241e` URL resolution; `52f36453e55e1e32cb211918c6d606586a398c8b` URL tests; `b0f6bc57765f6a3cf3872bbaefeac195980ead95` content-warning overflow fix; `e786d9358cc23214b46a193060108af8e9455fcd` regression test.
- CI lookup for the latest head returned no associated workflow run yet. Do not treat these changes as built/tested. Previous gzip-only parser build remains green (run `53269812561`, artifact `18453289253`), but predates this batch.
- Next action: obtain actual CI run for `e786d93`, inspect unit-test/lint/build logs, fix any failure and rebuild. After green CI, build the HTTP fetcher with explicit redirect-origin policy and request/response size/time limits.

- CI has now been created for the remote-list/parser-hardening batch: run `53270309723`, job `164969156961`, head `e786d9358cc23214b46a193060108af8e9455fcd`. Latest observed state: in progress, Android SDK setup; unit tests/lint/build/APK steps not yet run. Await this exact run before changing code again.

- Latest poll of run `53270309723` / job `164969156961`: still `in_progress`; SDK setup and package installation completed, unit tests are currently running; lint/build/APK steps remain pending. Artifact list is empty until upload. Log retrieval while the job is active returned BlobNotFound (not a test failure); wait for completion before interpreting logs.


## CC checkpoint — bounded repository fetch client (2027-01-02)
- Run `53270309723`, job `164969156961`, head `e786d9358cc23214b46a193060108af8e9455fcd` completed successfully. Unit tests, Android lint, debug APK assembly, package verification, and artifact upload all passed.
- Verified artifact `circle-ciel-debug-apk`, ID `18454422005`, size 19,235,063 bytes, ZIP SHA-256 `9be18004fa8cd67dfec7e550032b966427d25e1cc97c91991bded433b1afc473`. This artifact contains the remote-list parser and regression tests through `e786d93`; it does not include the new fetch client below.
- Added `ExtensionRepositoryClient`: HTTPS-only bounded index/list fetch (4 MiB), 10-second connect and 15-second read timeouts, no cache, redirects disabled, HTTP status checks, explicit approval for external extension-list origins, and read-only metadata output. It never fetches extension APKs or executes code.
- Fixed index field 102 handling so safe relative list paths are accepted and resolved against the repository URL; absolute HTTPS locations remain supported. Protocol-relative authorities, insecure schemes, credentials and fragments are rejected by URL validation.
- Added tests for relative list paths and external-origin approval. The client uses API-23-compatible content-length access. It is not yet wired into a visible catalog UI.
- Commits: `097319166f6d8a2735070334badfe298b1c0c98f` relative URL parser; `46c294f8115da6ffa9dda2760b961a5f48372bfd` repository fetch client; `b3b19114419bf5da18b90f2439f6f5502838008f` origin policy extraction; `81530167ba503570f82bdb784379acaf2044a740` origin/relative URL tests; `a4e220f5cf900bc407d7fa1ea033790e3f03d319` API 23 content-length compatibility.
- CI for the new fetch-client batch is not yet visible in the commit workflow lookup. Do not claim this latest batch is built/tested. Next action: wait for latest-head CI, inspect logs, fix failures, rebuild and verify APK before integrating catalog UI.
