# Curhato Android

Klien **Android native** untuk [OpenHands Cloud](https://app.all-hands.dev) dengan UI **Aurora Observatory**: cockpit sinematik untuk memantau agent coding yang benar-benar berjalan di sandbox.

- **Package:** `rollink.curhato` · versi **0.1.2** (versionCode 3)
- **minSdk 26** (Android 8.0) · **target/compileSdk 35**
- **Ukuran APK:** ~1,4 MiB
- **APK rilis:** [curhato-0.1.2.apk](https://github.com/rollinkxx/curhato-android/releases/download/v0.1.2/curhato-0.1.2.apk)
- **SHA-256 APK:** `461a1519ce1de80a0dab05378827964043ef4b5f055f051c2d748350c8721012`
- **Sertifikat penanda tangan (SHA-256):** `CE:3A:E2:EB:4C:CC:20:9B:4D:43:7D:27:A0:ED:69:0D:A5:9F:CF:1A:91:CE:79:37:3D:79:B7:CB:35:94:90:EF`
- **Tanpa mock.** Semua percakapan, event, file, biaya, dan status berasal dari OpenHands Cloud.

## Pasang

```bash
adb install -r curhato-0.1.0.apk
```

Atau unduh APK dari halaman release, buka di HP, dan izinkan "install unknown apps" untuk file manager.

## Pakai

1. Buat token di [OpenHands → Settings → API Keys](https://app.all-hands.dev/settings/api-keys).
2. Buka Curhato, tempel token, **Masuk**. Token diverifikasi ke `/api/v1/users/me` dan disegel AES-GCM di Android Keystore.
3. **Percakapan baru** → tulis prompt, pilih **Plan/Code**, repo/branch/model (opsional) → **Launch agent**.
4. Pantau timeline live: pesan, tool call terminal, diff file, rencana tugas, biaya, dan status.
5. Inspector menyediakan **Files**, **Terminal**, **Metrics**, dan **Info**. Menu ⋮ menyediakan pause/bangunkan sandbox, pause/lanjutkan percakapan, share, rename, unduh trajectory, dan hapus.

## Mode agent: Code vs Plan

Selector **Mode** ada di Launch pad dan **default-nya Plan**:

| Mode | Nilai API | Yang bisa dilakukan |
|---|---|---|
| **Plan** | `agent_type: "plan"` | Hanya **Glob**, **Grep**, dan editor **`PLAN.md`**. Source code tidak diubah dan terminal tidak dijalankan — aman untuk menelusuri bagian yang perlu disesuaikan. |
| **Code** | `agent_type: "default"` | Agent penuh: terminal, edit file, test, git, dan eksekusi lainnya. |

Mode dipilih **saat percakapan dibuat**. OpenHands tidak menyediakan endpoint untuk mengubah `agent_type` pada percakapan yang sudah berjalan, jadi untuk pindah mode mulai percakapan baru.

## Fitur

- **Auth token** OpenHands dengan verifikasi nyata + penyimpanan terenkripsi di perangkat.
- **Daftar & cari percakapan**, status sandbox/execution, biaya, waktu relatif.
- **Launch pad**: prompt, judul, **mode Code/Plan (default Plan)**, pencarian repo GitHub, branch (default dari repo), dan model OpenHands.
- **Provisioning nyata**: tahap `WAITING_FOR_SANDBOX` → `PREPARING_REPOSITORY` → … → `READY`, dengan polling start-task.
- **Timeline live** (polling 2 detik, cursor berbasis timestamp):
  - bubble user/agent dengan markdown ringan + code fence,
  - kartu **Terminal** dengan ANSI → span berwarna,
  - **diff** file (LCS, hijau/merah),
  - **rencana tugas**, think, finish, browser, error,
  - dedupe event dan penggabungan observation ke action lewat `tool_call_id`.
- **Composer** dengan kirim optimistis + rollback saat gagal, tombol **Stop** (interrupt).
- **Kontrol runtime**: pause/resume sandbox, pause/run percakapan, share/public, rename, delete, unduh trajectory (share sheet).
- **Inspector** full-height: file tree + viewer, agregat terminal, metrik biaya/token/context, info percakapan.
- **Aurora UI**: latar radial gradient, glass cards, thinking orb, status dot berdenyut, serif display, edge-to-edge, responsif.

## Arsitektur

```
app/src/main/java/dev/rollink/curhato/
  MainActivity.kt              Compose entry point
  CurhatoViewModel.kt          state, polling, aksi runtime
  data/
    Api.kt                     OkHttp + App API + runtime actions + path guard
    Models.kt                  DTO kotlinx.serialization
    Timeline.kt                normalizer event → TimelineItem
    FileTree.kt                tree + flatten
    SecurePrefs.kt             AES-GCM Android Keystore
    Format.kt                  waktu, biaya, ANSI, diff
  ui/
    Theme.kt / Components.kt   Aurora Observatory
    AuthScreen.kt
    HomeScreen.kt              daftar + LaunchSheet
    ProvisioningScreen.kt
    ConversationScreen.kt      timeline, kartu tool, composer
    InspectorSheet.kt          Files / Terminal / Metrics / Info
    SettingsSheet.kt
    CodeViews.kt               markdown, ANSI, diff, file viewer
    App.kt                     navigasi + sheet + snackbar
```

App memanggil **OpenHands App API langsung** dengan Bearer token pengguna. Tidak ada server perantara dan tidak ada API key yang ditanam di APK. Aksi runtime (`interrupt`, `pause`, `run`) memakai `conversation_url` + `X-Session-API-Key` dari detail percakapan.

### Endpoint utama

| Tujuan | Endpoint |
|---|---|
| Validasi token | `GET /api/v1/users/me` |
| Daftar/cari percakapan | `GET /api/v1/app-conversations/search` |
| Detail | `GET /api/v1/app-conversations?ids=` |
| Mulai percakapan | `POST /api/v1/app-conversations` |
| Status provisioning | `GET /api/v1/app-conversations/start-tasks?ids=` |
| Event | `GET /api/v1/conversation/{id}/events/search` |
| Kirim pesan | `POST /api/v1/app-conversations/{id}/send-message` |
| Interrupt/pause/run | `POST {conversation_url}/api/conversations/{id}/…` |
| Sandbox pause/resume | `POST /api/v1/sandboxes/{id}/…` |
| File | `GET /api/v1/app-conversations/{id}/files` dan `/file` |
| Model | `GET /api/v1/config/models/search` |
| Repo/branch | `GET /api/v1/git/repositories/search`, `/git/branches/search` |
| Rename/share/delete | `PATCH`/`DELETE /api/v1/app-conversations/{id}` |
| Unduh trajectory | `GET /api/v1/app-conversations/{id}/download` |

## Build

Prasyarat: **JDK 21**, **Android SDK 35**, Gradle wrapper sudah disertakan.

```bash
export JAVA_HOME=/path/to/jdk21
export ANDROID_HOME=/path/to/android-sdk
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"

./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease   # butuh keystore.properties
```

`local.properties` berisi `sdk.dir=...` dan tidak di-commit.

### Tanda tangan rilis

`keystore/curhato-release.jks` dan `keystore.properties` **tidak masuk git**. Buat sekali dan backup keduanya; update APK harus memakai kunci yang sama.

```bash
keytool -genkeypair -keystore keystore/curhato-release.jks -alias curhato \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -dname "CN=Curhato, OU=Rollink, O=Rollink, L=Jakarta, ST=DKI, C=ID"
```

Lalu isi `keystore.properties`:

```properties
storeFile=keystore/curhato-release.jks
storePassword=...
keyAlias=curhato
keyPassword=...
```

## Test

13 unit test JVM offline + 1 **live contract test** opsional (`LiveApiTest`) yang hanya berjalan bila `OPENHANDS_API_KEY` diekspor. Live test membaca profil, percakapan, event, file, model, repo, dan branch asli dari OpenHands Cloud. Cakupan offline:

- normalisasi `MessageEvent`, `ActionEvent` + `ObservationEvent`, status, error, security risk,
- dedupe/merge timeline berdasarkan `tool_call_id`,
- path traversal guard (`..`, absolut, backslash),
- pembentukan file tree + dedupe,
- parser ANSI dan diff LCS.

```bash
OPENHANDS_API_KEY=... ./gradlew :app:testDebugUnitTest --tests "*LiveApiTest"
```

```bash
./gradlew :app:testDebugUnitTest
```

CI GitHub Actions menjalankan unit test + `assembleDebug` dan mengunggah APK debug sebagai artifact.

## Keamanan

- Token disegel **AES-GCM 256** dengan kunci **Android Keystore** (alias `curhato.profile.v1`); tidak pernah masuk log, URL, atau backup (`allowBackup=false`, data extraction rules mengecualikan sharedpref & file).
- Hanya HTTPS; `usesCleartextTraffic=false`.
- Backend tidak menyimpan token; tidak ada server Curhato.
- Path file ditolak jika absolut, mengandung `..`, backslash, atau NUL.
- Tidak ada API key OpenHands yang ditanam di APK atau repo.

## Batasan 0.1.2

- Live timeline memakai polling 2 detik (belum WebSocket); tetap dedupe dan merge dengan benar.
- Belum ada notifikasi latar/foreground service.
- Belum ada lampiran gambar/voice.
- Syntax highlighting file masih monospace polos; diff dan ANSI sudah berwarna.
- Memerlukan koneksi ke OpenHands Cloud.
- Mode hanya bisa dipilih saat percakapan dibuat; tidak ada switch di tengah percakapan.

## Roadmap

Rencana P0–P2 ada di [ROADMAP.md](ROADMAP.md). P0 fokus pada real-time stream, notifikasi background, motion/haptics, on-device QA, badge mode, dan reliability — sebelum menambah fitur P1/P2.

## Lisensi

MIT © 2026 rollinkxx
