# Extension Compatibility Contract

Status: researched target; runtime support is **not implemented**.

## Supported claims by layer

| Layer | Current commitment | Evidence required before promotion |
|---|---|---|
| Repository index | Parse the current Tachiyomix protobuf index, including gzip payloads | Unit tests against current upstream fixtures and malformed-input cases |
| Catalog metadata | Display extension name, package, version, sources, language and content rating | Schema-versioned fixtures and origin attribution |
| Extension API | Tachiyomix 1.6 is the intended compatibility target | Host dependency alignment, manifest validation, and real extension tests |
| Runtime execution | Not supported yet | Explicit Android-version gate, API contract tests, signature/trust validation, and an enforced isolation boundary |
| Legacy Tachiyomi 1.4 | Not a current target | Separate product decision and independent compatibility suite |

## Tachiyomix 1.6 host requirements

The upstream TachiyomiX README currently specifies:
- Android minSdk 26.
- Kotlin stdlib 2.4.0.
- kotlinx.coroutines 1.11.0.
- kotlinx.serialization JSON, JSON-Okio and Protobuf 1.11.0.
- OkHttp and related Brotli/Zstandard artifacts 5.5.0.
- jsoup 1.23.1.
- Mihon Injekt at commit `91edab2317`.

Extension APK metadata includes the `tachiyomi.extension` feature and application metadata `tachiyomix.name`, `tachiyomix.contentWarning`, `tachiyomix.extensionLib`, and `tachiyomi.extension.class`.

References checked 2027-01-02:
- TachiyomiX README: https://github.com/mihonapp/tachiyomix
- Mihon extension loader: https://github.com/mihonapp/mihon/blob/main/app/src/main/java/eu/kanade/tachiyomi/extension/util/ExtensionLoader.kt
- TachiyomiX changelog: https://github.com/mihonapp/tachiyomix/blob/main/CHANGELOG.md

## Circle Ciel compatibility decision

The current app uses minSdk 23, Kotlin 2.2.21, and AGP 8.13.2. It therefore does **not** satisfy the published Tachiyomix 1.6 host requirements.

1. Keep the core reader at minSdk 23 unless a deliberate product decision changes it.
2. The index/catalog layer may inspect 1.6 repository metadata without claiming that any listed APK is runnable.
3. Do not load, install, or execute 1.6 extensions in the current app.
4. A runtime proposal must show how the API-26+ boundary is enforced, how dependencies are isolated from the API-23 core, and how extension code is prevented from accessing privileged app data. A runtime check alone does not make same-process code sandboxed.
5. Before implementation, compare a dedicated API-26+ process/module against a minSdk 26 app-wide bump. Record binary compatibility and dependency constraints, APK impact, test matrix, and migration consequences.
6. Support only discrete API versions proven by tests. Never use a numeric version range that silently admits an untested intermediate version.
7. Every extension listing must preserve repository origin, declared API version, content rating, package identity, and an explicit unsupported reason when not runnable.

## Runtime security gate

Third-party extension code is untrusted. Do not execute it until all of the following are implemented and tested:
- Repository origin and signing-key binding; no trust inferred from a display name or URL alone.
- APK signature verification and package/version consistency checks.
- Explicit install/update consent and downgrade/rollback rules.
- An enforced process/IPC capability boundary with no direct access to app-private files, credentials, or privileged operations.
- Permission and content-rating review.
- Safe uninstall, update rollback, crash containment, and diagnostic redaction.
- Compatibility tests using permitted real extensions on each supported Android/API combination.

A same-process classloader is not an isolation boundary. If the above cannot be enforced, keep extension support metadata-only and continue using first-party source adapters.
