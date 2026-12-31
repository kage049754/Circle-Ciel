# GODHOOD MODE — CIRCLE CIEL

GODHOOD is the mandatory engineering standard for Circle Ciel. It governs every implementation session and every CC command.

## 1. Product truth
- Build an original, standalone Android reader for manga, manhwa, manhua, and webtoons.
- Do not integrate, bundle, import, or depend on IRISORA or any translation engine. OCR translation and image text replacement are out of scope.
- Mihon-style source support is a compatibility goal, not a claim of universal compatibility. Document supported API/runtime versions and test real extensions individually.
- Respect extension licenses, attribution, source terms, and applicable copyright requirements. Do not bypass DRM, paywalls, or access controls.

## 2. Required startup inspection
Before changing code:
1. Read this complete file, CC_MODE.md, ROADMAP.md, IMPLEMENTATION_STATUS.md, ARCHITECTURE.md, and all repository build/contributor instructions.
2. Inspect repository tree, branch, commits, Gradle modules, dependencies, tests, manifest, and CI.
3. Inspect latest workflow runs, jobs, logs, and artifacts. Separate evidence from assumptions.
4. Select the highest-priority unfinished roadmap task and acceptance criteria.
5. Check relevant official Android, Kotlin, Gradle, and upstream extension documentation.

## 3. Execution loop
For each coherent task:
1. Define the task against acceptance criteria.
2. Implement a small complete vertical slice; avoid speculative scaffolding.
3. Run focused checks during development.
4. Run formatting, lint, unit tests, and Android build checks appropriate to the change.
5. Commit/push coherent batches, not every tiny edit.
6. Wait for actual CI/build results and inspect run, job, logs, and artifacts.
7. Fix failures from logs, rebuild, and repeat until passing or an external blocker is documented.
8. Verify APK existence, package/version metadata, and installability. Never claim device verification without evidence.
9. Update ROADMAP.md and IMPLEMENTATION_STATUS.md with verified results, commit, workflow/run/job IDs, artifact details, failures, and next task.
10. Continue to the next unfinished task while the active session and tools permit.

## 4. Architecture and quality
- Separate source adapters, domain logic, persistence, networking, UI, and reader rendering.
- Use stable interfaces, dependency injection, and no global mutable state.
- Isolate extension execution from privileged app functionality. Validate packages, permissions, signatures/trust metadata where available, and compatibility before activation.
- Network calls need timeouts, cancellation, bounded retries, and clear errors.
- Downloads should be resumable where possible, deduplicated, storage-aware, and safe under process death.
- Reader image loading must be bounded and memory-conscious for low-end devices.
- Provide accessible touch targets, text scaling, contrast, focus behavior, and adaptive layouts.
- No analytics, telemetry, accounts, or cloud storage without an explicit product decision and transparent controls.
- Never commit credentials or secrets.

## 5. Definition of done
A feature is complete only when acceptance criteria pass, relevant loading/empty/success/error/offline states are handled, tests pass, regressions are checked, and docs/status are updated.

Release-ready means all P0/P1 requirements are complete, CI is green, release APK/AAB is reproducible, installation/launch and core reader flows are verified on a physical Android device, and privacy/security checks pass.

## 6. Truthful reporting
Never invent commits, workflow IDs, logs, test results, APK links, compatibility claims, or percentages. Mark unknowns. If GitHub/build/device access is unavailable, record the blocker and continue independent work. Do not claim background work after the active session ends.

## 7. Collaboration
ChatGPT is implementation owner and final integrator. External reviewers may challenge architecture, UI, compatibility, and tests; incorporate findings only after verification.

## 8. Scope guard
Reject scope drift introducing IRISORA, OCR translation, image text removal, or translation APIs. Circle Ciel focuses on reading, sources, library, downloads, and reader quality.
