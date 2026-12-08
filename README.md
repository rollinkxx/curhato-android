# Curhato Android

Klien **Android native** untuk [OpenHands Cloud](https://app.all-hands.dev) dengan UI **Aurora Observatory**: cockpit sinematik untuk memantau agent coding yang benar-benar berjalan di sandbox.

- **Package:** `rollink.curhato` · versi **0.7.7** (versionCode 20)
- **minSdk 26** (Android 8.0) · **target/compileSdk 35**
- **APK rilis:** [curhato-0.7.7.apk](https://github.com/rollinkxx/curhato-android/releases/download/v0.7.7/curhato-0.7.7.apk) · SHA-256 ada di `curhato-0.7.7.apk.sha256` pada halaman rilis
- **Sertifikat penanda tangan:** rilis 0.7.7 memakai kunci baru; fingerprint sertifikat berbeda dari rilis 0.7.6.
- **Tanpa mock.** Semua percakapan, event, file, biaya, dan status berasal dari OpenHands Cloud.

> **Penting — kunci penandatangan.** Kunci rilis 0.7.7 berbeda dari kunci 0.7.2–0.7.6. Android tidak menerima pembaruan langsung lintas sertifikat (`App not installed`): untuk berpindah ke 0.7.7, uninstall versi lama terlebih dahulu lalu pasang APK baru. Data lokal aplikasi dapat terhapus; percakapan tetap tersimpan di OpenHands Cloud, dan token perlu dimasukkan ulang.

## Pasang

```bash
adb install -r curhato-0.7.7.apk
```

Jika versi 0.7.2–0.7.6 masih terpasang, hapus dulu sebelum memasang 0.7.7 karena sertifikat penandatangannya berbeda: `adb uninstall rollink.curhato`. Ini menghapus data lokal aplikasi.

> **Sebelum uninstall:** pastikan pesan/draft penting sudah dikirim atau salin teks draft yang belum terkirim secara manual ke tempat aman. Simpan/salin laporan crash atau berkas lokal yang masih diperlukan melalui fitur aplikasi/Android sebelum menghapus aplikasi. Curhato menonaktifkan Android Auto Backup (`allowBackup=false`); jangan mengandalkan backup perangkat untuk memulihkan data privat aplikasi. Percakapan yang sudah tersimpan di OpenHands Cloud tetap tersedia setelah masuk kembali, tetapi token harus dimasukkan ulang.

Atau unduh APK dari halaman release, buka di HP, dan izinkan "install unknown apps" untuk file manager.

## Baru di 0.7.5

- **Pembaruan dari dalam aplikasi**: cek rilis GitHub terbaru (sekali per proses), unduh APK, verifikasi SHA-256 terhadap aset `.sha256`, lalu buka pemasang. Bisa juga dipicu manual di Setelan → Pembaruan.
- **Log & crash**: `CrashLogger` kini bisa dibaca. Setelan → Diagnostik → daftar laporan, lihat isi, salin, bagikan, hapus. Tetap lokal.
- **Perubahan (review)**: menu percakapan → Perubahan, menampilkan berkas yang diubah agent beserta status, buka isi berkas, dan tautan "Buka PR di GitHub" bila ada. Merge tetap di GitHub karena API OpenHands belum menyediakan aksi merge.

## Verifikasi di perangkat / emulator

`HomeScreenshotTest` (androidTest) merender Home di perangkat nyata dan menyimpan PNG ke folder eksternal aplikasi. Jalankan dengan HP tersambung:

```bash
./gradlew :app:connectedDebugAndroidTest
adb pull /sdcard/Android/data/rollink.curhato/files/ ./screens/
```

Job CI `Emulator smoke + screenshot` butuh runner dengan virtualisasi hardware (`runs-on: [self-hosted, linux, kvm]`). Runner GitHub-hosted tidak bisa: ubuntu tanpa KVM (emulator menolak `-accel off`), macOS gagal `failed to initialize HVF`.

## Baru di 0.7.7 — Security & Reliability

- **Deep link dan intent fail-closed** sampai status app lock ditentukan dan pengguna berhasil unlock; pending intent dibuang pada cancel/fail/logout.
- **Isolasi cache** memakai namespace SHA-256 pengguna/percakapan, batas ukuran, TTL, eviction, dan validasi event.
- **Pembatasan sumber daya dan input** untuk body API, trajectory, image, serta ID conversation dari deep link/notifikasi.
- **Runtime dan notifikasi lebih tangguh**: pembatasan origin, klasifikasi error sandbox, notification tag unik, penghentian service pada status terminal, dan polling backoff.
- Unit test, lint, build debug, serta build rilis bertanda tangan lulus pada workflow GitHub Actions. Emulator smoke tetap perlu dijalankan terpisah pada runner KVM/perangkat.

## Baru di 0.7.6

- **Daftar percakapan**: pratinjau aktivitas terakhir dari cache transkrip, long-press untuk Buka/Ganti nama/Pause sandbox/Bagikan/Hapus, satu status utama per kartu, seksi Aktif/Lainnya, ringkasan biaya saat daftar pendek.
- **Timeline**: pesan agent tampil sebagai prosa selebar layar, parser markdown kini menangani heading, daftar, blockquote, garis pemisah, dan tautan; baris pill diringkas; fade di batas atas.
- **Gambar**: ketuk untuk membuka viewer layar penuh (pinch/double-tap zoom, pager, bagikan, simpan di Android 10+); loader memakai downsampling, `LruCache`, dan OkHttp.
- **Draf**: teks yang belum terkirim tersimpan per percakapan dan kembali saat dibuka lagi (lampiran tidak disimpan).
- **Kartu**: bayangan tema terang dinaikkan dari 1,5dp ke 4dp.

## Verifikasi UI di JVM

Selain unit test logika, ada test render Compose memakai Robolectric (`app/src/test/java/dev/rollink/curhato/ui/HomeUiTest.kt`):

- merender HomeScreen asli pada tema terang dan gelap;
- meng-assert banner offline berada **di atas** kolom pencarian (cek batas), bukan menimpanya;
- menulis snapshot PNG ke `app/build/reports/ui`, dan CI mengunggahnya sebagai artefak `curhato-ui-snapshots` setiap push.

Jalankan: `./gradlew :app:testDebugUnitTest` lalu buka `app/build/reports/ui/`.

## Perbaikan 0.7.4 — Offline palsu, banner, dan motion

- **Banner "offline" tidak lagi salah muncul**: status offline hanya diset oleh kegagalan jaringan sungguhan (`marksOffline`), dan `CancellationException` tidak lagi dianggap error. Pindah layar saat request berjalan tidak lagi menyalakan banner.
- **Banner tidak menimpa konten**: dipindah ke dalam alur di atas layar; insets status bar dikonsumsi agar header tidak terdorong dua kali.
- **Animasi yang menjelaskan state**:
  - item timeline baru masuk dengan fade + spring placement;
  - pill "Pesan baru" muncul dengan fade + scale;
  - accent bar kartu dan pill status beranimasi saat status berubah (ungu → hijau/merah);
  - progress bar provisioning mengisi dan centang tahap "pop";
  - tombol composer mengecil saat ditekan dan morph antara kirim ↔ stop.
- **Hemat animasi**: `StatusDot` hanya membuat infinite transition untuk baris yang benar-benar berjalan (Home bisa punya puluhan baris).
- 72 test, lint 0 error.

## Perbaikan 0.7.3 — Timeline yang terbaca

- **Penalaran tidak lagi menutupi hasil kerja**: blok pemikiran agent jadi section `PENALARAN` yang ringkas 3 baris + "Selengkapnya", bukan dinding teks di atas perintah.
- **Kartu hanya terbuka saat error**: aksi yang sedang berjalan cukup menampilkan spinner di header.
- **Baris ringkas saat tertutup**: `❯ perintah` (mono) atau path file, jadi tidak ada lagi deretan kartu "Terminal" tanpa konteks.
- **Satu sinyal status**: accent bar 3dp di kiri kartu (ungu = berjalan, hijau = selesai, merah = gagal); centang dan dot rail berlebih dihapus.
- **Label section**: `PERINTAH`, `OUTPUT`, `PERUBAHAN`, `PENALARAN` agar jenis konten langsung terbaca.
- **Tema terang**: kartu putih dengan hairline lebih tegas dan shadow halus; gradient aurora diturunkan.
- **Pill risiko hanya HIGH/MEDIUM** — `LOW` tidak lagi muncul di setiap baris.
- 71 test, lint 0 error.

## Perbaikan 0.7.2 — UI/UX

- **Kirim tidak lagi dobel**: tombol kirim mati selama request berjalan, jadi pesan tidak hilang saat terketuk dua kali.
- **Provisioning bisa di-scroll**: tombol "Coba lagi"/"Kembali" tetap terjangkau di layar kecil dan font besar.
- **Inspector sadar keyboard**: `imePadding()` membuat kolom cari file dan perintah terminal tidak tertutup keyboard.
- **Tema terang benar-benar terbaca**: warna ANSI terminal dipetakan ulang (`adaptAnsiColor`) dengan kontras ≥ 4,5:1, dan garis grid latar mengikuti tema.
- **Target sentuh 48dp**: aksi kecil di bilah status, tombol salin, hapus lampiran, baris file, tab inspector, saran repo/branch, dan header kartu aksi.
- **Semantik TalkBack**: pilihan mode dan tab inspector memakai `selectable` + `Role`, jadi status terpilih diumumkan.
- **Konsistensi bahasa**: "Tulis pesan ke agent…", "dibagikan", "terlindungi", "Default server", "Jalankan agent", "selesai".
- **Empty state workspace** dan **resource widget** (string/warna dipindah ke `strings.xml`/`colors.xml`).
- 70 test (69 offline + 1 live opsional), lint 0 error.
- Laporan: [`docs/audit/2026-12-01-ui-ux-audit.md`](docs/audit/2026-12-01-ui-ux-audit.md)

## Perbaikan 0.7.1 — Kirim tanpa sandbox aktif

- **Composer tidak lagi dikunci status sandbox.** Saat sandbox `PAUSED/STARTING/MISSING/ERROR`, pesan tetap bisa dikirim.
- **Auto-wake**: `ConversationDataRepository.ensureSandboxReady` memanggil `resume`, menunggu sandbox siap (maks 30 detik), lalu mengirim.
- **Retry cerdas**: jika API menolak karena sandbox tidak aktif, app resume sekali lalu kirim ulang.
- **Hint di composer** menunjukkan bahwa pengiriman akan membangunkan sandbox.
- **Guard percakapan berpindah** saat proses wake agar pesan tidak nyasar ke percakapan lain.
- 58 test (57 offline + 1 live opsional), lint bersih.

## Baru di 0.7.0 — Security & Reliability Audit

- **Toolchain audit mandiri**: semgrep, gitleaks, osv-scanner, detekt, `apkanalyzer`, `aapt2`, `apksigner`; script `tools/audit/run-audit.sh`.
- **CI release hardened**: validasi versi, test + lint sebelum build, action dipin ke commit SHA, input tidak lagi diinterpolasi langsung ke shell.
- **HTTPS-only**: base URL `http://` ditolak; nilai lama dimigrasikan ke default.
- **FileProvider dipersempit** ke `cache/curhato-share/`; trajectory tidak lagi membuka seluruh `cacheDir`/`filesDir`.
- **Batas gambar**: stream dibaca dengan cap 25 MB; preview base64 dibatasi dan decode memakai sample size.
- **Intent eksternal dibatasi**: teks share maks 20.000 karakter; conversation ID/shortcut maks 128/32 karakter.
- **Crash log dibatasi** 20 file.
- 56 test (55 offline + 1 live opsional), lint bersih, APK signed.
- Laporan: [`docs/audit/2026-11-30-forensic-audit.md`](docs/audit/2026-11-30-forensic-audit.md)

## Perbaikan 0.6.1

- **Auto-scroll benar-benar aktif**: efek lama masih memakai perhitungan index tanpa `hasOlder`/streaming; sekarang initial jump instan, near-bottom follow, dan pill “Pesan baru” memakai `TimelineWindow`.
- **Reset saat buka ulang**: `initialJumpDone` di-reset ketika percakapan dibuka kembali, jadi tidak lagi mempertahankan posisi lama.
- 54 test (53 offline + 1 live opsional), lint bersih.

## Baru di 0.6.0

- **Repository boundary**: `ConversationDataRepository` menangani daftar, event, cache, kirim pesan, dan start task; ViewModel tidak lagi memanggil API/cache langsung untuk alur itu.
- **Notification coordinator**: `decideNotification` menjadi satu sumber aturan notifikasi untuk `AgentService` dan `CatchUpWorker`; logika duplikat dihapus.
- **Test baru**: `NotificationDeciderTest`; total 54 test (53 offline + 1 live opsional).
- Lint bersih, APK signed.

## Baru di 0.5.0

- **Tema System / Light / Dark** di Pengaturan → Tampilan.
- **Palette token**: surface, teks, glass, hairline, dan aksen berubah mengikuti tema.
- **Typography system**: `TypeScale` + `CurhatoTypography`; body 14sp, label 11sp, code 12sp.
- **Syntax highlight adaptif**: warna kode menyesuaikan tema terang/gelap.
- Tombol aksen memakai `onAccent` agar tetap kontras di kedua tema.
- 50 test (49 offline + 1 live opsional), lint bersih.

## Baru di 0.4.0

- **Buka percakapan langsung di pesan terbaru**, instan tanpa animasi dari atas.
- **Pill “Pesan baru ↓”** saat Anda membaca pesan lama; auto-follow hanya saat near-bottom.
- **Status Home sinkron**: banner Offline tidak lagi basi, pill online/offline mengikuti state.
- **“Running” ganda hilang** di header percakapan dan kartu Home.
- **Notifikasi**: tap service notification tidak lagi membuka percakapan `"none"`; intent tidak diproses dua kali.
- **Provisioning timeout** 5 menit, tidak polling selamanya.
- **Background**: cursor notifikasi mengikuti percakapan aktif; 401 tidak retry tanpa akhir.
- **Cache pencarian** tidak menimpa daftar utama; request lama tidak menimpa hasil baru.
- **Gambar**: preview composer tidak decode di main thread; HTTPS image punya timeout; widget refresh saat event.
- **Banner Offline** tidak lagi menutupi judul.
- 49 test (48 offline + 1 live opsional), lint bersih.

## Perbaikan 0.3.2

- **Gambar kini dirender di timeline.** `MessageItem` menyimpan `image_urls`; bubble menampilkan gambar dari data URI atau HTTPS, bukan teks `[gambar]`.
- **Pesan gambar optimistis** langsung menampilkan preview dari `dataUri` sebelum server mengembalikan event.
- Jika gambar gagal dimuat, muncul placeholder “Gambar tidak bisa dimuat” — bukan kotak kosong.
- 44 test (43 offline + 1 live opsional), lint bersih.

## Baru di 0.3.1

- **Batch gambar 2–4 sekaligus** lewat `PickMultipleVisualMedia`; gambar ke-5 ditolak dengan pesan.
- **Preview dari `dataUri`**, bukan membaca ulang content URI; jika preview gagal muncul ikon + pesan, kirim tetap jalan.
- **Composer multi-baris**: Enter = baris baru; Ctrl+Enter atau tombol = kirim.
- **Notifikasi lebih rapi**: ikon orbit Curhato, copy “Agent sedang bekerja”, channel senyap, public lock-screen version.
- **Readability**: surface tidak lagi hampir hitam (`#0E1422`), teks sekunder lebih kontras, minimum font 11sp/body 14sp/code 12sp.
- **Runtime action fix**: Stop/Pause/Run memakai URL tunggal `/api/conversations/{id}/{action}`.
- 42 test (41 offline + 1 live opsional), lint 0 error.

## Baru di 0.3.0

- **Error taxonomy**: `AppError` memetakan 401/403, 429, 5xx, IOException, validasi, dan error tak dikenal ke pesan Indonesia yang manusiawi.
- **Redaksi token + crash log lokal**: `Authorization`, `api_key`, dan token disamarkan; stack trace ditulis ke `filesDir/crashes` tanpa jaringan.
- **Diff yang bisa diverifikasi**: syntax highlight per baris, nomor baris lama/baru, path file, dan tombol **Salin patch**.
- **Terminal yang bisa ditindaklanjuti**: exit code/status, tombol salin command dan output, pencarian command/output di Inspector.
- 35 test (34 offline + 1 live opsional), lint 0 error.

## Perbaikan 0.2.1

- **Upload gambar benar-benar diperbaiki.** `BitmapFactory` mengembalikan `null` saat `inJustDecodeBounds = true`; kode lama menganggapnya gagal. Sekarang bounds yang dibaca, bukan return value.
- **Photo Picker** sistem (`PickVisualMedia`) dengan fallback bawaan Android; tidak butuh izin storage lebar.
- **State lampiran teruji**: maks 4 gambar, processing, error, hapus, clear; tombol kirim tidak aktif saat gambar masih dibaca.
- **HEIC/AVIF** memakai fallback `ImageDecoder` (API 28+); sumber maks 25 MB, hasil kompresi maks 3 MB.
- **Instrumented test** untuk file URI PNG, byte rusak, dan downscale gambar besar.
- 26 test (25 offline + 1 live opsional), lint bersih.

## Baru di 0.2.0

Batch P0–P2 dalam satu rilis:

- **Real-time WebSocket** + streaming teks, reconnect backoff, fallback polling, status `LIVE / CONNECTING / POLLING / OFFLINE`.
- **Notifikasi background** + foreground service + WorkManager catch-up; aksi Buka dan Stop dari notifikasi.
- **Motion & haptics**: orb reaktif, kartu timeline beranimasi, haptic saat tool selesai/error, transisi provisioning → cockpit, reduced-motion.
- **Offline cache** daftar percakapan + transkrip; buka cepat lalu sync.
- **Syntax highlighting** (Kotlin/Java/JS/TS/Python/JSON/YAML/Markdown), pencarian dalam file, line numbers, wrap toggle.
- **Lampiran gambar** (maks 4, kompres JPEG, data URI) dengan preview.
- **Tablet/foldable**: dua panel daftar + cockpit pada lebar ≥ 840dp.
- **App shortcuts** (New Plan / New Code), **widget** status percakapan, **deep link** `curhato://conversation/{id}`, dan **share target** teks.
- **App lock** PIN/sidik jari, **R8 full mode**, workflow rilis bertanda tangan, Dependabot.
- **Badge mode** Plan/Code di cockpit dan daftar, default mode di Settings.
- **Terminal tab** bisa meminta agent menjalankan perintah (bukan raw shell; lihat batasan).

## Pakai

1. Buat token di [OpenHands → Settings → API Keys](https://app.all-hands.dev/settings/api-keys).
2. Buka Curhato, tempel token, **Masuk**. Token diverifikasi ke `/api/v1/users/me` dan disegel AES-GCM di Android Keystore. Izinkan notifikasi agar agent bisa memberi tahu saat app ditutup.
3. **Percakapan baru** → tulis prompt, pilih **Plan/Code**, repo/branch/model (opsional) → **Launch agent**.
4. Pantau timeline live: pesan, tool call terminal, diff file, rencana tugas, biaya, dan status.
5. Inspector menyediakan **Files** (highlight + cari + wrap), **Terminal** (minta agent menjalankan perintah), **Metrics**, dan **Info** (termasuk tautan PR). Menu ⋮ menyediakan pause/bangunkan sandbox, pause/lanjutkan percakapan, share, rename, unduh trajectory, dan hapus.
6. Di tablet, daftar percakapan dan cockpit tampil berdampingan. Widget/shortcut tersedia dari launcher.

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
- **Timeline live** (WebSocket + fallback polling 10 detik, cursor berbasis timestamp):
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

65 unit test JVM offline + 1 **live contract test** opsional (`LiveApiTest`) yang hanya berjalan bila `OPENHANDS_API_KEY` diekspor. Live test membaca profil, percakapan, event, file, model, repo, dan branch asli dari OpenHands Cloud. Cakupan offline:

- normalisasi `MessageEvent`, `ActionEvent` + `ObservationEvent`, status, error, security risk,
- dedupe/merge timeline berdasarkan `tool_call_id`,
- path traversal guard (`..`, absolut, backslash),
- pembentukan file tree + dedupe,
- parser ANSI dan diff LCS,
- pembaca gambar: sampling, data URI, error format,
- state composer: batas 4 gambar, processing, clear,
- mapping error API/IO/security dan pesan manusiawi,
- redaksi token dan header sensitif,
- patch diff (header, prefix, baris),
- asal-usul URL runtime/socket (`sameOrigin`) dan kebijakan app lock (`LockPolicy`).

```bash
OPENHANDS_API_KEY=... ./gradlew :app:testDebugUnitTest --tests "*LiveApiTest"
```

```bash
./gradlew :app:testDebugUnitTest
```

CI GitHub Actions menjalankan unit test + `assembleDebug` dan mengunggah APK debug sebagai artifact.

## Keamanan

- Token disegel **AES-GCM 256** dengan kunci **Android Keystore** (alias `curhato.profile.v1`); tidak pernah masuk log, URL, saved instance state, atau backup (`allowBackup=false`, data extraction rules mengecualikan sharedpref & file).
- Token dan session key hanya dikirim ke origin Base URL (`data/BaseUrl.kt`); respons API yang menunjuk host lain ditolak.
- Hanya HTTPS; `usesCleartextTraffic=false`.
- Backend tidak menyimpan token; tidak ada server Curhato.
- Path file ditolak jika absolut, mengandung `..`, backslash, atau NUL.
- Tidak ada API key OpenHands yang ditanam di APK atau repo.

## Batasan 0.7.0

- WebSocket memakai fallback polling; jika runtime menutup socket, status berubah ke `POLLING`.
- Notifikasi background memakai polling service + WorkManager 15 menit; OEM battery saver ekstrem masih bisa membunuhnya.
- **Terminal** bukan raw shell: OpenHands runtime tidak mengekspos endpoint bash, jadi perintah dikirim sebagai pesan agar agent menjalankannya.
- **PR** hanya bisa dibuka di GitHub; approve/merge belum diekspos API.
- Lampiran berupa gambar; berkas non-gambar belum diunggah ke workspace.
- Tema System/Light/Dark sudah tersedia; audit visual lanjutan bisa dilakukan di 0.8.0.
- Pemilihan gambar sudah **batch 2–4**, preview dari data URI, dan composer multi-baris.
- Runtime action sudah memakai URL tunggal; tombol Stop/Pause/Run perlu diverifikasi di HP.
- Gambar timeline dirender dari data URI/HTTPS; URL gambar yang memerlukan auth tambahan bisa gagal dan menampilkan placeholder.
- **Localization EN penuh belum selesai**; UI utama masih Indonesia. Infrastruktur resource ada untuk nama aplikasi/shortcut.
- **Baseline profile/macrobenchmark** belum digenerate; R8 full mode dan startup trace sudah aktif.
- Job emulator manual (`workflow_dispatch`) menguji layar login dan menyimpan screenshot; alur cockpit memerlukan token.
- Memerlukan koneksi ke OpenHands Cloud.
- Mode hanya bisa dipilih saat percakapan dibuat; tidak ada switch di tengah percakapan.

## Roadmap

Status batch 0.2.0: **P0 selesai**, **P1 selesai**, **P2 sebagian besar** (localization EN penuh dan baseline profile menyusul). Detail di [ROADMAP.md](ROADMAP.md).

## Lisensi

MIT © 2026 rollinkxx
