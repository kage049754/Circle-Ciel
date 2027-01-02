# Circle Ciel — Roadmap and Definition of Done

Deliver working vertical slices. Prioritize a usable reader over broad feature count.

## P0 — Repository and build foundation
- [x] Android scaffold, application ID, versioning, pinned compatible Android/Kotlin/Gradle toolchain. Standard Gradle wrapper launcher is still outstanding.
- [x] Execute CI for debug build, unit tests, lint, APK artifact upload (run 53027476802 and corrective run 53028595147; artifact 18356625506).
- [x] Initial Compose app shell, dark theme, Home/Browse/Library/Downloads navigation (adaptive refinements remain).
- [x] Architecture decisions and build instructions documented.
**Exit:** CI debug APK builds and is uploaded. Physical install/launch is still unverified.

## P1 — Reading foundation
- [x] Source API and normalized series model.
- [x] One legally usable demonstrator source adapter (MangaDex safe-rated search).
- [x] Browse/search/detail/chapter list.
- [x] Normalized chapter/page models and page resolver.
- [x] Vertical webtoon reader. Paged LTR/RTL remains.
- [x] Save/restore reading progress (local Room persistence).
**Exit:** browse a supported source, open/read a chapter, leave, and resume.

## P2 — Library and offline
- [x] Add/remove series and local library persistence. Categories, sorting, filters, unread state remain.
- [x] Durable WorkManager download queue with pause/resume/retry, exponential retry, and bounded concurrency (two-worker cap; cancellation/cleanup ordering; CI run 53134365030 passed).
- [x] Offline chapter resolver and direct reading from Downloads; canonical-path cleanup guard, symlink-safe deletion, and storage-used summary implemented (CI passed; airplane-mode/runtime verification remains open).
- [ ] Validate process-death and network-loss recovery on Android runtime; WorkManager persistence, temporary URL refresh, partial-page resume, stopped-worker QUEUED-state recovery, duplicate-download prevention, and safe re-download cleanup are implemented, but runtime behavior is not yet verified.
**Exit:** downloaded chapters work in airplane mode; library/progress survive restart.

## P3 — Extension platform
- [x] Read-only Tachiyomix store-index parser for protobuf and protobuf-JSON indexes, including gzip, field/URL/package validation, and bounded input/entry limits. Schema checked against upstream `index/index.proto`.
- [x] Define the initial compatibility target as Tachiyomix 1.6.0; keep Tachiyomi 1.4 and Tachiyomix 1.7 prerelease outside the initial support claim. Document the differing 1.6.0 and 1.7.0-pr1 host requirements.
- [x] HTTPS store preview/retrieval, user-managed trusted stores, visible advertised SHA-256 fingerprints, explicit TOFU approval, and refresh rejection on key changes. First-use trust is not proof of store-owner identity; verify the key through an independent channel.
- [x] Read-only local APK preflight: inspect Android package metadata, declared extension feature/source class, package/version/API/content warning, and APK signer certificate fingerprints against the selected catalog entry and pinned store key. Do not install or execute.
- [x] Search the stored catalog by extension name, package, source name, and language; expose preflight only on entries from a saved trusted store.
- [ ] Build a compatible Tachiyomix 1.6 host dependency set while preserving core minSdk 23; establish runtime eligibility without silently raising the app minimum.
- [ ] Extension install/update/uninstall lifecycle with repository-origin binding, signature checks, explicit user consent, rollback, and clear unsupported-version messaging.
- [ ] Design and test a real security boundary before loading third-party code. Same-process extension loading is not sandboxed; do not claim isolation without an enforced IPC/process capability model.
- [ ] Compatibility tests against real, permitted extensions and an explicit version/device matrix.
- [ ] Permission review, independent TOFU/key-verification guidance, diagnostics, content-rating policy, and safe failure handling.
**Exit:** documented compatibility matrix and verified supported extensions. Universal compatibility is not a release claim.

## P4 — Complete reader product
- [ ] Gestures, zoom, brightness, orientation, fit modes, page spacing, preload.
- [ ] History, chapter/series updates, notifications with controls.
- [ ] Optional tracking integrations.
- [ ] Versioned backup/restore and conflict handling.
- [ ] Accessibility, localization foundations, polished empty/loading/error states.
**Exit:** core daily reading workflows complete and stable.

## P5 — Release hardening
- [ ] Security/privacy and extension threat review; dependency audit.
- [ ] Performance/memory profiling on low-end hardware.
- [ ] Tablet/foldable layout verification.
- [ ] Android compatibility, edge-to-edge, predictive-back checks.
- [ ] Physical-device install, launch, browse, read, download, offline, restore tests.
- [ ] Reproducible signed release process and release notes.
**Exit:** CI green, release artifact verified, device smoke tests recorded, no release-blocking defects.

## Explicit exclusions
- IRISORA integration or dependency.
- OCR, translation, text removal, image reconstruction, translation provider APIs.
- Mandatory account/cloud backend.
- Unsupported claims of universal Mihon extension compatibility.

## Prioritization
Work on the earliest incomplete milestone unless a verified blocker requires a dependency task. A milestone is complete only when its exit criteria are evidenced in IMPLEMENTATION_STATUS.md.
