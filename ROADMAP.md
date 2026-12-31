# Circle Ciel — Roadmap and Definition of Done

Deliver working vertical slices. Prioritize a usable reader over broad feature count.

## P0 — Repository and build foundation
- [x] Android scaffold, application ID, versioning, pinned compatible Android/Kotlin/Gradle toolchain. Standard Gradle wrapper launcher is still outstanding.
- [x] Execute CI for debug build, unit tests, lint, APK artifact upload (run 53027476802, job 164195464095; all steps succeeded; artifact 18353999752).
- [x] Initial Compose app shell, dark theme, Home/Browse/Library/Downloads navigation (adaptive refinements remain).
- [x] Architecture decisions and build instructions documented.
**Exit:** CI debug APK builds and is uploaded. Physical install/launch is still unverified.

## P1 — Reading foundation
- [ ] Source API and normalized series/chapter/page models (series model and source interface implemented; chapter/page models remain).
- [x] One legally usable demonstrator source adapter (MangaDex read-only search; comply with attribution, group-credit, takedown, and no-ads/no-paid-service requirements).
- [ ] Browse/search/detail/chapter list (title search UI is implemented; detail and chapter feed remain).
- [ ] Vertical webtoon and paged LTR/RTL reader.
- [ ] Save/restore reading progress.
**Exit:** browse a supported source, open/read a chapter, leave, and resume.

## P2 — Library and offline
- [ ] Add/remove series, categories, sorting, filters, unread state.
- [ ] Durable download queue with pause/resume/retry and bounded concurrency.
- [ ] Offline chapter resolver and storage management.
- [ ] Resilience to process death and network loss.
**Exit:** downloaded chapters work in airplane mode; library/progress survive restart.

## P3 — Extension platform
- [ ] Extension catalog and install/update/uninstall lifecycle.
- [ ] Define supported Mihon-style API/runtime and package compatibility.
- [ ] Compatibility tests against real, permitted extensions.
- [ ] Permission review, trust metadata, isolation, diagnostics, rollback.
- [ ] Unsupported-version messaging.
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
