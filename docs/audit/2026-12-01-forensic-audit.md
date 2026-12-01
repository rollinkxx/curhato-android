# Forensic Audit — 2026-12-01

Repo: `rollinkxx/curhato-android` (public), HEAD `f048404`, tag `v0.7.1`, 42 commit, 14 tag, 96 file, 8.542 LOC Kotlin.
Audit ini independen dari `docs/audit/2026-11-30-forensic-audit.md`; setiap klaim di bawah disertai bukti yang dapat direproduksi.

## Metode & batas

| Dijalankan | Tidak dijalankan |
|---|---|
| Baca kode penuh (semua file `app/src`), manifest, Gradle, workflow, dokumen | `./gradlew test/assemble/lint` — JDK, Android SDK, dan cache Gradle tidak ada di lingkungan audit |
| Regex secret scan pada tree + seluruh riwayat git (`git log -p --all`) | semgrep, detekt, gitleaks, osv-scanner, `apkanalyzer`, `apksigner` (tidak terpasang) |
| Unduh artefak rilis dari GitHub, verifikasi SHA-256, sertifikat v2, parsing biner `AndroidManifest.xml`, inspeksi `classes.dex` | Uji on-device / emulator |
| GitHub API (rilis, aset, riwayat Actions) | Setelan proteksi branch & alert keamanan (403: token tanpa izin admin) |

Konsekuensi: temuan bersifat statis + verifikasi artefak. Klaim "lint bersih" dan "56/58 test hijau" **belum diverifikasi** di audit ini.

## Ringkasan

| ID | Severity | Temuan | Bukti |
|---|---|---|---|
| A1 | **High** | "App lock PIN/sidik jari" tidak ada implementasinya, tetapi toggle aktif dan diklaim selesai | `ui/SettingsSheet.kt:136-147`, `ui/App.kt:31-41`, `MainActivity.kt:30-35`, `README.md:124`, `ROADMAP.md:89` |
| A2 | **High** | Pipeline rilis tidak pernah menghasilkan artefak; APK dibangun lokal dari working tree kotor, provenance VCS salah | Actions workflow 434593863: total 1 run, `cancelled`; `META-INF/version-control-info.textproto` di APK |
| A3 | Medium | Bearer token + `X-Session-API-Key` dikirim ke host dari data server tanpa validasi origin | `data/Api.kt:128-142`, `data/SessionSocket.kt:72-85` |
| A4 | Medium | Token mentah disimpan di `savedInstanceState` lewat `rememberSaveable` | `ui/AuthScreen.kt:32` |
| A5 | Medium | Ganti Base URL tidak menghapus token; token lama dipakai ke host baru | `CurhatoViewModel.kt:1053-1062` |
| A6 | Medium | `session_api_key` disimpan plaintext dan tidak pernah dibaca | `data/SecurePrefs.kt:141-147`; tulis `CurhatoViewModel.kt:302-303, 489-490` |
| A7 | Medium | Tidak ada batas ukuran respons/tembol; 3 jalur OOM (REST, trajectory, gambar remote) | `data/Api.kt:230-239`, `data/Api.kt:218-228`, `ui/ConversationScreen.kt:588-600` |
| A8 | Medium | Cache transkrip plaintext di `filesDir`, tanpa batas total dan tanpa retensi | `data/CacheStore.kt:7-41` |
| A9 | Medium | Id percakapan dari server dipakai mentah sebagai nama file share (path traversal lokal) | `CurhatoViewModel.kt:776` |
| A10 | Medium | Dependensi tertinggal ~2 tahun; 1 PR Dependabot CI gagal dan tidak ditindak | `gradle/libs.versions.toml`, Actions run `7e9772a` |
| A11 | Low | Id dari deep link/shortcut masuk ke path API tanpa validasi bentuk | `MainActivity.kt:45-56`, `data/Api.kt:89-98` |
| A12 | Low | Deteksi error sandbox terlalu luas (substring `sandbox`) | `data/SendGate.kt:8-12` |
| A13 | Low | Guard "Plan read-only" hanya di klien; teks user masuk ke prompt terminal | `CurhatoViewModel.kt:627-635` |
| A14 | Low | Id notifikasi dari `hashCode()` percakapan → bisa saling menimpa | `service/Notifications.kt:107` |
| A15 | Low | Foreground service polling 5 detik terus-menerus tanpa kondisi berhenti | `service/AgentService.kt:68-96` |
| A16 | Low | Kode/konfigurasi mati: `BuildConfig.API_BASE_URL`, `locked`/`LockScreen`, import tak terpakai | `app/build.gradle.kts:28`, `ui/App.kt:171-196`, `service/AgentService.kt:13-19` |
| A17 | Low | Dokumentasi usang/berlebih (jumlah test, interval polling, "Dark only") | `README.md:248`, `README.md:155`, `AGENTS.md` |

Terverifikasi baik (tidak perlu tindakan): secret scan bersih; APK rilis cocok dengan SHA-256 dan sertifikat yang dipublikasikan; manifest rilis keras (`allowBackup=0`, `usesCleartextTraffic=0`, tidak debuggable); FileProvider sempit; `assertSafePath`; redaksi token; tanpa HTTP logging; tanpa mock.

## Detail temuan

### A1 — App lock tidak ada (High)

`CurhatoApp` menerima parameter `locked`/`onUnlock`, dan `LockScreen` + `BiometricPrompt` **tidak pernah** dipanggil:

```kotlin
// ui/App.kt:31-41
fun CurhatoApp(vm: CurhatoViewModel, locked: Boolean = false, onUnlock: () -> Unit = {}) {
    if (locked && state.token != null) { LockScreen(onUnlock); return }
```

`MainActivity` memanggil `CurhatoApp(vm)` tanpa argumen (`MainActivity.kt:30-35`). Pencarian `biometric` di `app/src` hanya menemukan pref, state, dan Switch — tidak ada `androidx.biometric` di `gradle/libs.versions.toml` dan tidak ada `BiometricPrompt`/`KeyguardManager.createConfirmDeviceCredentialIntent`.

Dampak: pengguna menyalakan "Kunci aplikasi — Minta PIN/sidik jari saat app dibuka kembali" (`SettingsSheet.kt:138-139`) dan mendapat rasa aman palsu; siapa pun yang memegang perangkat terbuka langsung melihat transkrip dan dapat mengirim pesan sebagai pengguna. Ini juga temuan **integritas dokumentasi**: `README.md:124` dan `ROADMAP.md:89` (P2.6 "Selesai") menyatakan fitur ini ada.

Rekomendasi: implementasikan (`BiometricPrompt` + `setUserAuthenticationRequired` atau gerbang kunci di `MainActivity.onStart`), atau hapus toggle + klaim dokumen. Jangan biarkan UI menjanjikan proteksi yang tidak ada.

### A2 — Artefak rilis tidak berasal dari pipeline rilis (High)

Bukti dari GitHub Actions (API):

```
workflow "Release APK" (id 434593863): total_count = 1
  push 2026-11-29T12:23:06Z  d57b793  rollinkxx  -> cancelled
```

Tidak ada satu pun run `success`. Namun ada 10 rilis (v0.2.1 … v0.7.1) dan seluruhnya ber-author `rollinkxx` (bukan `github-actions[bot]`).

Bukti provenance dari dalam APK yang diunduh:

| Aset | SHA-256 | `versionName` di manifest | `revision` di `META-INF/version-control-info.textproto` | Commit itu sebenarnya |
|---|---|---|---|---|
| `curhato-0.7.1.apk` | `80a5403a…b4ce` (cocok `README.md:9`) | 0.7.1 (versionCode 14) | `47570f4af3e61de35f7bfe89a45a388be24245ab` | tag `v0.7.0`, `versionName = "0.7.0"`, versionCode 13 |
| `curhato-0.7.0.apk` | `6e6c9996…58a3` | 0.7.0 | `bdff869894df1c5e843168af8bb19675c48df129` | tag `v0.6.1` |

APK 0.7.1 memang memuat kode 0.7.1 (string fix `"Sandbox dijeda; kirim pesan akan membangunkan sandbox."` ada; string lama 0.7.0 tidak ada) dan `versionName 0.7.1`. Artinya build dilakukan dari working tree yang belum di-commit — commit `2a46286` belum ada saat build — sehingga metadata provenance menunjuk commit yang salah. Workflow CI akan checkout `f048404` (main saat rilis), bukan `47570f4`; jadi artefak tidak mungkin lahir dari workflow.

Faktor yang memperlemah rantai integritas:
- `release.yml:29-38` hanya memvalidasi **format** input `version`; tidak ada cek bahwa `versionName`/`versionCode` di `build.gradle.kts` sama dengan versi rilis. `release.yml:63-65` hanya me-rename file, jadi `curhato-9.9.9.apk` berisi 0.7.1 akan lolos tanpa peringatan.
- Tag ringan (lightweight) menunjuk commit dokumen (`v0.7.1 -> f048404`), bukan artefak.
- Semua 42 commit unsigned (`%G? = N`), author tunggal `openhands <openhands@all-hands.dev>`; tidak ada atribusi manusia.

Dampak: pengguna tidak dapat memverifikasi bahwa APK publik dibangun dari sumber yang dipublikasikan (tidak reproducible), dan gerbang "test + lint sebelum build" di `release.yml:39-42` tidak pernah menggerbangi artefak apa pun.

Rekomendasi: publikasikan hanya dari workflow (butuh `github-actions[bot]`/attestation), tambah langkah yang gagal bila `versionName != VERSION` dan `versionCode` tidak naik, pakai tag beranotasi, dan (opsional) `actions/attest-build-provenance`. Untuk rilis yang sudah terbit: catat di release notes bahwa 0.7.0/0.7.1 dibangun lokal.

### A3 — Kredensial dikirim ke host dari data server (Medium)

```kotlin
// data/Api.kt:128-142
val url = conversation.conversationUrl...                         // host dari respons API
execute(request(path = "", token = token, method = "POST",
    absoluteUrl = runtimeActionUrl(url, conversation.id, action),  // hanya cek akhiran path
    extraHeaders = mapOf("X-Session-API-Key" to key)))
```

`runtimeActionUrl` (`Api.kt:20-27`) hanya memeriksa `base.endsWith("/api/conversations/$id")`; tidak ada cek bahwa host/port/skema sama dengan `baseUrl`. Hal yang sama berlaku untuk `SessionSocket.socketUrl` (`SessionSocket.kt:72-85`) yang membangun URL socket dari `conversationUrl`, lalu mengirim `session_api_key` pada frame pertama (`SessionSocket.kt:33-40`).

Dampak: bila `baseUrl` self-hosted dikompromikan, atau respons API dimanipulasi (MITM tanpa pinning, akun/tenant jahat), token Bearer pengguna dan session key runtime dikirim ke host penyerang. Untuk token bernilai tinggi ini layak dikeraskan.

Rekomendasi: tolak `conversationUrl` yang origin-nya (`scheme://host:port`) berbeda dari `baseUrl`; kirim `X-Session-API-Key` saja (tanpa Bearer) untuk aksi runtime; pertimbangkan `CertificatePinner` untuk host default.

### A4 — Token di `savedInstanceState` (Medium)

```kotlin
// ui/AuthScreen.kt:32
var token by rememberSaveable { mutableStateOf("") }
```

`rememberSaveable` menaruh nilai ke `Bundle` state aktivitas yang dipersistensi proses sistem. Token mentah (belum masuk Keystore) jadi tersimpan di luar sandbox aplikasi dan di luar cakupan `allowBackup=false`, bertentangan dengan klaim "Token disegel AES-GCM di Android Keystore" (`AuthScreen.kt:94`, `README.md:273`).

Rekomendasi: `remember { mutableStateOf("") }` (draf boleh hilang saat rotasi), atau simpan draf di memori ViewModel.

### A5 — Ganti Base URL mempertahankan token (Medium)

```kotlin
// CurhatoViewModel.kt:1053-1062
prefs.baseUrl = trimmed
api.baseUrl = trimmed      // token di SecurePrefs tidak disentuh
```

Setelah berpindah host, request berikutnya mengirim Bearer token dari host lama ke host baru. `SettingsSheet.kt:179` hanya menampilkan "Hanya HTTPS yang disarankan."

Rekomendasi: saat origin berubah, hapus `prefs.token` + `activeSessionKey` + cache, lalu wajibkan login ulang; tampilkan konfirmasi.

### A6 — Session key plaintext dan mati (Medium)

```kotlin
// data/SecurePrefs.kt:145-147
var activeSessionKey: String?
    get() = prefs.getString(KEY_ACTIVE_KEY, null)
    set(value) = prefs.edit().putString(KEY_ACTIVE_KEY, value).apply()
```

Ditulis di `CurhatoViewModel.kt:302-303` dan `489-490`; **tidak ada satu pun pembaca** (`agentService`/`catchUp` tidak memakainya). Nilai ini adalah kredensial runtime yang memberi kontrol sandbox, disimpan plaintext, dan tidak pernah dipakai.

Rekomendasi: hapus kedua field (`activeConversationUrl`, `activeSessionKey`); bila nanti dibutuhkan, bungkus dengan `SecretBox`.

### A7 — Tanpa batas ukuran respons (Medium)

| Jalur | Bukti | Risiko |
|---|---|---|
| REST generik | `data/Api.kt:230-239` `response.body?.string()` | event page/file besar → OOM, ANR saat highlight |
| Unduh trajectory | `data/Api.kt:218-228` `response.body?.bytes()` | arsip besar → OOM |
| Gambar remote | `ui/ConversationScreen.kt:596-600` `decodeStream` tanpa sampling | gambar besar → OOM; URL apa pun dari output agent dibuka |

Kontras: `ImageAttach` sudah benar (cap 25 MB + `inSampleSize`), tetapi pembatasan itu tidak dipakai di jalur tampilan.

Rekomendasi: batas byte eksplisit + `maxLines`/preview untuk file; `BitmapFactory.Options.inSampleSize` dua tahap untuk gambar remote; batasi skema/host gambar ke https.

### A8 — Cache plaintext tanpa retensi (Medium)

`CacheStore` menulis `conversations.json` dan `events-<id>.json` (isi pesan, path file, output tool) ke `filesDir/curhato-cache`, `writeText` biasa, hanya dibatasi 1,5 juta karakter per file event (`CacheStore.kt:26`). Tidak ada batas jumlah file, TTL, atau pembersihan selain `logout()`.

Dampak: data percakapan menumpuk plaintext; perangkat dengan cipher FBE tetap membuka data bila kunci sistem tersedia; bertentangan dengan narasi "token dan percakapan Anda dilindungi" (`ui/App.kt:184`).

Rekomendasi: TTL (mis. 7 hari) + LRU per jumlah file, atau enkripsi cache dengan kunci Keystore yang sama.

### A9 — Nama file share dari id server (Medium)

```kotlin
// CurhatoViewModel.kt:776
val file = File(dir, "curhato-${active.id}.json")
```

`active.id` berasal dari respons API dan tidak disanitasi (bandingkan `CacheStore.safe()` yang menyaring). Id berisi `../` akan menulis di luar `cacheDir/curhato-share`. Eksploitasi butuh server yang jahat/terkompromi, tetapi perbaikannya sepele.

Rekomendasi: `active.id.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80)`.

### A10 — Dependensi tertinggal (Medium, CVE belum diverifikasi)

`gradle/libs.versions.toml`: AGP 8.7.3, Kotlin 2.0.21, Compose BOM 2024.12.01, OkHttp 4.12.0, coroutines 1.9.0, serialization 1.7.3, WorkManager 2.10.0, lifecycle 2.8.7 — stagnan sejak Des 2024, sementara tanggal audit 2026-12.

Bukti Dependabot berjalan tetapi tidak ditindak:
- branch terbuka: `androidx.work 2.12.0`, `AGP 8.13.2`, `okhttp 4.12.1`, `kotlin 2.4.21`, `serialization 1.13.0`;
- run `Android CI` untuk PR AGP 8.13.2 (`7e9772a`) **failure** (2026-11-29T22:39:15Z), PR lain success tetapi tidak di-merge;
- `dependabot.yml` mengabaikan semua `semver-major`, sehingga lompatan major tidak pernah ditawarkan.

Status CVE tidak diverifikasi: `osv-scanner`/`grype` tidak tersedia di lingkungan ini, dan alert keamanan repo tidak dapat dibaca dengan token saat ini (403).

Rekomendasi: jalankan `osv-scanner -r .` di CI mingguan, perbaiki PR AGP yang gagal, dan tetapkan target upgrade per kuartal.

### A11-A15 — Low

- **A11**: `MainActivity.kt:47-51` mengambil `EXTRA_CONVERSATION_ID`/`lastPathSegment` apa adanya (hanya `take(128)`) lalu `Api.kt:96` menyisipkan ke path `/api/v1/conversation/$id/events/search`. `Uri` mencegah `/`, tetapi id tetap sebaiknya divalidasi regex/UUID.
- **A12**: `SendGate.kt:8-12` mengembalikan true untuk pesan error apa pun yang memuat kata "sandbox", sehingga error tak terkait memicu satu resume + retry.
- **A13**: `CurhatoViewModel.kt:627-635` menyisipkan perintah user ke prompt; batas "Plan read-only" hanya dicek di klien (server tetap sumber kebenaran).
- **A14**: `Notifications.kt:107` `EVENT_ID_BASE + conversationId.hashCode()` → dua percakapan bisa berbagi id notifikasi.
- **A15**: `AgentService.kt:68-96` polling 5 detik dengan `delay`, tanpa berhenti ketika agent selesai (hanya berhenti bila percakapan aktif dikosongkan). Konsumsi baterai/kuota; pertimbangkan backoff atau berhenti setelah status `finished`.

### A16-A17 — Kebersihan & dokumentasi

- `BuildConfig.API_BASE_URL` (`app/build.gradle.kts:28`) tidak dipakai di mana pun → dua sumber kebenaran untuk base URL.
- `LockScreen` + parameter `locked`/`onUnlock` tidak terpakai (lihat A1).
- Import tak terpakai di `service/AgentService.kt:13-19` (`ErrorItem`, `MessageItem`, `Role`, `StatusItem`).
- `README.md:248` menyebut "53 unit test"; aktual **58** `@Test` di `app/src/test` (plus 5 instrumented). `README.md:154` menyebut "polling 2 detik"; kode: WebSocket + `catchUp` 10 detik (`CurhatoViewModel.kt:455-458`) + 5 detik di service. `AGENTS.md` menyatakan "Dark only", padahal tema Light sudah ada sejak 0.5.0 (`ui/Theme.kt:70-89`).

## Verifikasi artefak rilis (bukti kuat)

Semua di bawah dihitung dari `curhato-0.7.1.apk` yang diunduh dari halaman rilis:

| Item | Hasil | Klaim repo |
|---|---|---|
| SHA-256 | `80a5403ac046bde782fe323ff06eaf347227d897f8cfb63fe289f5f1d2aab4ce` | `README.md:9` — **cocok** |
| Ukuran | 1.645.940 byte (~1,57 MiB) | `README.md` — **cocok** |
| Sertifikat v2 SHA-256 | `CE3AE2EB4CCC209B4D437D27A0ED690DA59FCF1A91CE79373D79B7CB359490EF` | `README.md:10` — **cocok** |
| Skema tanda tangan | v2 ada; v1 tidak ada; v3 tidak ada | audit sebelumnya F11 — konsisten; cukup untuk minSdk 26 |
| `versionName` / `versionCode` | 0.7.1 / 14 | `app/build.gradle.kts:25-26` — cocok |
| Manifest | `allowBackup=0`, `fullBackupContent=0`, `usesCleartextTraffic=0`, `debuggable` tidak diset | sesuai `AndroidManifest.xml` |
| Komponen exported | hanya `MainActivity` + komponen pustaka (WorkManager/profileinstaller); service, receiver, provider aplikasi `exported=0` | sesuai |
| Izin efektif | INTERNET, ACCESS_NETWORK_STATE, POST_NOTIFICATIONS, FOREGROUND_SERVICE, FOREGROUND_SERVICE_SPECIAL_USE, WAKE_LOCK + RECEIVE_BOOT_COMPLETED (dari WorkManager) | 2 izin terakhir berasal dari merge manifest pustaka |
| `classes.dex` | 1 dex, 3.096.332 byte; URL yang muncul hanya `app.all-hands.dev`, `/settings/api-keys`, dan URL dokumentasi pustaka | tidak ada endpoint pihak ketiga atau kunci tertanam |

Catatan: APK signing block berisi satu blok v2 (`0x7109871a`) plus dua blok tambahan (`0x504b4453`, `0x42726577`); tidak ada v3 (`0xf05368c0`) maupun v3.1. Arti kedua blok tambahan itu belum diverifikasi di audit ini (diduga artefak standar AGP 8.7.3), dan tidak memengaruhi validitas v2.

## Kontrol yang sudah benar

1. **Rahasia**: regex scan pada tree dan seluruh riwayat (`git log -p --all`) tidak menemukan token, private key, atau kredensial; tidak ada `keystore.properties`/`.jks`/`.env` ter-track; `.gitignore` sudah menutup `keystore/`, `keystore.properties`, `*.apk`, `.env*`.
2. **Token at rest**: AES-GCM 256 dengan kunci Android Keystore, IV acak per enkripsi (`data/SecurePrefs.kt:27-57`); kegagalan dekripsi → null (fail closed).
3. **Backup**: `allowBackup=false` + `data_extraction_rules` mengecualikan `sharedpref` dan `file`.
4. **Transport**: `usesCleartextTraffic=false` dan `normalizeBaseUrl` menolak non-HTTPS (`data/BaseUrl.kt:5-11`); socket memakai skema https (`SessionSocket.kt:72-85`).
5. **Path**: `assertSafePath` menolak absolut, `\`, NUL, dan `..` (`data/Api.kt:309-320`).
6. **Log**: tidak ada `HttpLoggingInterceptor`, tidak ada panggilan `Log.*` di kode produksi selain `CrashLogger`; stack trace diredaksi (`util/Redact.kt`), path traversal/heuristik token diuji (`RedactTest`).
7. **Privasi data turunan**: `ImageAttach` men-decode ulang ke JPEG (metadata EXIF/GPS ikut hilang), cap 25 MB + sampling.
8. **FileProvider**: hanya `cache/curhato-share/` (`res/xml/file_paths.xml`), `exported=false`.
9. **CI PR**: action dipin ke commit SHA, `permissions: contents: read` untuk CI, `contents: write` hanya untuk rilis.
10. **Tanpa mock**: seluruh jalur produksi memakai `OpenHandsApi` nyata; `LiveApiTest` di-skip via `assumeTrue` bila `OPENHANDS_API_KEY` tidak ada.

## Rekomendasi berurutan

1. **Selesaikan A1 + A2** (kebenaran janji keamanan & integritas rilis). Keduanya murah: implementasi/hapus toggle, dan kembalikan rilis ke pipeline + cek versi.
2. **Kunci kredensial**: A3 (validasi origin), A4 (`remember`), A5 (logout saat ganti host), A6 (hapus field mati).
3. **Ketahanan input**: A7 (cap respons), A8 (TTL cache), A9 (sanitasi nama file).
4. **Pemeliharaan**: jalankan `./gradlew :app:testDebugUnitTest :app:lintDebug`, `osv-scanner`, detekt; perbaiki PR Dependabot yang gagal; sinkronkan README/ROADMAP/AGENTS.

## Belum diverifikasi

- ~~Hasil `testDebugUnitTest` dan `lintDebug` di HEAD.~~ Sudah dijalankan pada remediasi 2026-12-01: lihat bagian "Tindak lanjut".
- Klaim detekt "431 style warning" dan semgrep/OSV di laporan 2026-11-30.
- Status CVE pada versi dependensi saat ini (scanner tidak tersedia; alert repo tidak dapat diakses).
- Proteksi branch `main`, status secret scanning/code scanning, dan default `GITHUB_TOKEN` permission (403 dengan kredensial audit).
- Perilaku runtime di perangkat (app lock, notifikasi, WebSocket, sandbox wake).

## Tindak lanjut 2026-12-01 — implementasi

Toolchain dipasang di `/workspace/toolchain` (Temurin JDK 21.0.13.1, Android SDK platform 35 + build-tools 35.0.0, 804 MB). Toolchain ini tidak di-commit.

| ID | Perubahan | Bukti |
|---|---|---|
| A1 | App lock nyata: `ui/LockPolicy.kt` + `BiometricPrompt` di `MainActivity` (biometrik/PIN, fallback `KeyguardManager`), layar kunci menampilkan error dan tombol keluar | `MainActivity.kt:39-161`, `ui/LockPolicy.kt`, `ui/App.kt:31-43,172-206` |
| A1 | Test kebijakan kunci | `app/src/test/.../LockPolicyTest.kt` (6 test) |
| A2 | `release.yml` menolak tree kotor, mewajibkan `versionName` = input, `versionCode` naik vs tag sebelumnya, dan memverifikasi `versionName`/`versionCode` APK hasil build | `.github/workflows/release.yml:29-63,66-82` |
| A3 | `sameOrigin` untuk URL runtime dan WebSocket; URL host lain ditolak | `data/BaseUrl.kt:13-28`, `data/Api.kt:133-136`, `data/SessionSocket.kt:72-73` |
| A3 | Test origin | `BaseUrlTest` (3 test), `SessionSocketTest` (+1 test) |
| A4 | Token input tidak lagi di `rememberSaveable` | `ui/AuthScreen.kt:32-33` |
| A5 | Base URL dengan origin berbeda menghapus sesi dan memaksa login ulang | `CurhatoViewModel.kt:1053-1077` |
| A6 | `active_session_key`/`active_conversation_url` dihapus; `SecurePrefs.clearSession()` menggantikan `clear()` | `data/SecurePrefs.kt:133-174` |
| A9 | Id percakapan disanitasi sebelum jadi nama file share | `CurhatoViewModel.kt:775-777` |
| A17 | README/ROADMAP/AGENTS disinkronkan (jumlah test, interval polling, tema, aturan rilis) | `README.md`, `ROADMAP.md:89`, `AGENTS.md` |

Verifikasi pada 2026-12-01 (setelah perubahan):

| Perintah | Hasil |
|---|---|
| `./gradlew :app:testDebugUnitTest` | **BUILD SUCCESSFUL**, 66 test, 0 gagal/error. Lingkungan audit mengekspor `OPENHANDS_API_KEY`, jadi `LiveApiTest` benar-benar memanggil OpenHands Cloud (read-only: profil, percakapan, event, file, model, repo, branch) dan lulus; tanpa key, test itu di-skip seperti desainnya. |
| `./gradlew :app:lintDebug` | **BUILD SUCCESSFUL**, 0 error, 47 warning (GradleDependency, HardcodedText widget, UnusedAttribute, Overdraw, SmallSp, ObsoleteSdkInt, UseTomlInstead) |
| `./gradlew :app:assembleDebug` | **BUILD SUCCESSFUL** |
| `./gradlew :app:assembleRelease` | **BUILD SUCCESSFUL** (unsigned; `keystore.properties` tidak ada) |

Perbaikan lint yang diperlukan: dependensi `androidx.fragment:fragment-ktx:1.8.5` ditambahkan karena `androidx.biometric:1.1.0` menarik fragment 1.2.5 dan memicu `InvalidFragmentVersionForActivityResult`.

Masih terbuka (tidak termasuk lingkup persetujuan): A7 (batas ukuran respons), A8 (retensi cache), A10 (upgrade dependensi + pemindaian CVE), A11-A16. Biometric prompt belum diuji on-device; perilaku nyata butuh emulator/perangkat dengan kredensial perangkat aktif.
