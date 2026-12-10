# AGENTS.md — Curhato Android

## Build & test

```bash
export JAVA_HOME=/workspace/toolchain/jdk21
export ANDROID_HOME=/workspace/toolchain/android-sdk
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"

./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

`keystore.properties` + `keystore/` are gitignored and required for a signed release. Back them up; do not rotate the key again.

Release certificates in use:

| Tag | Signer certificate SHA-256 |
|---|---|
| v0.7.2 – v0.7.6 | `62301d88…431b` |
| v0.7.7 and later | `7172273b…a5f7` (CI secret `KEYSTORE_BASE64`) |

The 0.7.7 rotation was deliberate and is documented in `README.md`; it forces a one-time uninstall for anyone on 0.7.6 or older. Verify a new APK with `apksigner verify --print-certs` before publishing, and never publish a build signed with a key that differs from the previous release.

## Baseline profile

`app/src/release/generated/baselineProfiles/baseline-prof.txt` is generated, not hand-written. Regenerate with the **Baseline profile** workflow (`.github/workflows/baseline-profile.yml`), then commit the file it uploads. `:app:assembleRelease` embeds it as `assets/dexopt/baseline.prof`; `:baselineprofile:StartupBenchmark` measures cold start but its numbers only mean something on a physical device.

## Instrumented tests

`./gradlew :app:connectedDebugAndroidTest` runs 9 tests on an emulator. CI uses a GitHub-hosted runner: `/dev/kvm` is present there, so no self-hosted label is needed. The job fails loudly if `/dev/kvm` is missing instead of queueing forever.

`LoginE2ETest` signs in against the real API. It reads `/data/local/tmp/oh-token`, which `.github/workflows/android.yml` writes from `secrets.OH_TEST_TOKEN` in the emulator step only (xtrace off, deleted after the run). Never pass the token as an instrumentation argument: it would land in the UTP log artifact.

- No secret: the test skips via `assumeTrue`, so fork PRs stay green.
- Rotate at https://app.all-hands.dev/settings/api-keys and update the secret. A revoked token looks like a 120 s timeout in `LoginE2ETest` while the other 8 tests still pass.

## Architecture rules

- `data/` is pure Kotlin except `SecurePrefs` (Android Keystore). Keep it testable on the JVM.
- All network calls go through `OpenHandsApi`; never call OpenHands from Composables.
- `Timeline.kt` is the single source of event normalization. Add new event kinds there, not in UI.
- `CurhatoViewModel` owns polling and runtime actions. Launch defaults to `agentType = "plan"`; Plan has only Glob/Grep/PLAN.md, Code uses `"default"`. `agent_type` is create-only, never PATCH it. Polling merges by `tool_call_id`; preserve dedupe.
- UI never sees `session_api_key` or the raw token. Show only public conversation fields.
- Use `assertSafePath` before any file read.
- No mocks in production paths. Unit tests may use fixtures, but the app must talk to real OpenHands.
- Release update path: `data/Updates.kt` reads GitHub Releases (unauthenticated, never sends the OpenHands token), verifies the `.sha256` asset, and installs via FileProvider. Keep `REQUEST_INSTALL_PACKAGES` + `cache-path updates` in place.
- Crash reports are written by `util/CrashLogger.kt` and surfaced in `ui/LogsSheet.kt`; keep them local and token-redacted.
- `ui/ImageLoader.kt` owns image decode (downsample + LruCache); never decode full-size in a composable.
- `data/DraftStore.kt` keeps unsent composer text per conversation; attachments are intentionally not persisted.
- UI changes need a Robolectric render test in `app/src/test/java/dev/rollink/curhato/ui/` (see `HomeUiTest`). It renders the real composables, asserts bounds/state and writes PNG snapshots to `app/build/reports/ui`; CI uploads them as `curhato-ui-snapshots`. Look at the PNG before releasing — logic tests cannot see layout.

## Release
- Publish only through `.github/workflows/release.yml`; it rejects a dirty tree, a `versionName` that differs from the dispatch input, a non-increasing `versionCode`, and an APK whose manifest metadata disagrees.
- Never upload a locally built APK. `META-INF/version-control-info.textproto` must point at the released commit.

## Roadmap

Follow `ROADMAP.md`. Do P0 before P1/P2; each item needs tests and on-device evidence.

## UI conventions

- Colors/type: `ui/Theme.kt`. Do not hardcode new palette values outside it.
- Reuse `GlassCard`, `GradientButton`, `Pill`, `StatusDot`, `SectionLabel`, `ThinkingOrb`.
- Theme modes System/Light/Dark via `ThemeMode` + `LocalCurhatoPalette`; edge-to-edge, status bars handled per screen. Keep 48dp touch targets.
- Indonesian copy for user-facing strings.

## Security

- Token: AES-GCM + Android Keystore, `allowBackup=false`, no logging, never in `rememberSaveable`.
- Credentials only go to the Base URL origin: validate `conversationUrl` with `sameOrigin` before any runtime/WebSocket call.
- Plan-mode tool restrictions are a client request/guard, not an authorization boundary; backend policy is authoritative.
- App lock: `LockPolicy` + `BiometricPrompt`; fresh process starts locked, >30s background relocks.
- HTTPS only (`usesCleartextTraffic=false`).
- Never put `OPENHANDS_API_KEY` or a Vercel token in source, Gradle files, or committed env files.
- Release signing credentials live only in gitignored `keystore.properties`.

## Known limits (0.7.6 baseline)

WebSocket with polling fallback; background notifications via foreground service + WorkManager; images, syntax highlighting, offline cache, tablet two-pane, widget/shortcuts. Still partial: full EN localization, baseline profile, raw terminal (agent-mediated), PR approve/merge, non-image uploads. Emulator smoke is manual (`workflow_dispatch`).
