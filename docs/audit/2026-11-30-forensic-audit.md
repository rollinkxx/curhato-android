# Forensic Audit — 2026-11-30

## Toolchain
- semgrep 1.187.0
- gitleaks 8.30.1
- osv-scanner 2.7.1
- detekt 1.23.8
- Android `apkanalyzer`, `aapt2`, `apksigner`
- Script: `tools/audit/run-audit.sh`

## Findings

| ID | Severity | Finding | Action |
|---|---|---|---|
| F1 | High | `release.yml` interpolates `github.event.inputs.version` directly in `run:`; potential shell injection. | Sanitize via env + regex; validate before use. |
| F2 | Medium | Release workflow publishes without running tests/lint. | Run unit tests + lint before assemble. |
| F3 | Medium | Release uses mutable action tags (`@v4`, `@v2`). | Pin actions to commit SHAs. |
| F4 | Medium | Base URL accepts `http://`; token could be sent over cleartext if platform allowed it. | Enforce `https://`; migrate stored non-HTTPS values to default. |
| F5 | Medium | `FileProvider` exposes all of `cacheDir` and `filesDir`. | Narrow to `cache/curhato-share/`; write trajectory there. |
| F6 | Medium | `ImageAttach.readSource` reads the entire stream before the 25 MB check. | Stream with a hard byte cap. |
| F7 | Medium | `ImageAttach.previewDataUri` decodes unbounded base64. | Cap payload and use sampled decode. |
| F8 | Low | `ACTION_SEND` text and deep-link IDs are unbounded. | Truncate external text/IDs. |
| F9 | Low | Crash reports accumulate without limit. | Keep at most 20 reports. |
| F10 | Low | Local `keystore.properties` contains signing secrets (ignored, not tracked). | Keep ignored; `keystore/` already ignored; document. |
| F11 | Info | Release APK: v2 signed, v1/v3 absent; minSdk 26 makes v2 sufficient. | No change. |
| F12 | Info | APK: `allowBackup=false`, `usesCleartextTraffic=false`, no media/camera permissions, `exported=false` for service/provider/receiver. | No change. |
| F13 | Info | OSV found only a stale requested `kotlin-stdlib:1.3.71`; Gradle resolves 2.0.21. No vulnerable resolved package. | Keep dependency refresh separate. |
| F14 | Low | Detekt: 431 style warnings; `CurhatoViewModel` 66 functions, `handleFrame` complexity 19. | Architecture batch; not release-blocking. |
| F15 | High | Composer disabled when sandbox is PAUSED/STARTING/MISSING/ERROR; sending is coupled to sandbox UI state. | Auto-resume + wait + retry; composer always enabled. |

## Batch 0.7.1 — Send without active sandbox
**Status: implemented and released.**
- F15: `ConversationDataRepository.ensureSandboxReady`, retry on sandbox-inactive error, stale conversation guard.
- Added `SendGateTest`; 58 tests total.

## Batch 0.7.0 — Security & Reliability
**Status: implemented and released.**
- F1, F2, F3, F4, F5, F6, F7, F8, F9.
- Added `BaseUrlTest`; 56 tests total.
- Re-ran unit tests, lint, semgrep, release APK, SHA/CI.

## Deferred
- F14 architecture split (`CurhatoViewModel`) → next architecture batch.
- Dependency refresh → separate upgrade batch.
- 0.8.0 reach (localization/a11y/baseline/motion/adaptive/widget live).
- API-blocked: raw terminal, PR approve/merge, non-image upload.
