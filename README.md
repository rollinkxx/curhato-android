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
```

Screenshot bisa diambil dari `Android/data/rollink.curhato/files/`. Atau di Android Studio: klik ikon ▶ pada tes instrumentasi.

Job CI `Emulator smoke + screenshot` butuh runner dengan virtualisasi hardware (`runs-on: [self-hosted, linux, kvm]`). Runner GitHub-hosted tidak bisa: ubuntu tanpa KVM (emulator menolak `-accel off`), macOS gagal `failed to initialize HVF`.

## Baru di 0.7.7 — Security & Reliability

- **Deep link dan intent fail-closed** sampai status app lock ditentukan dan pengguna berhasil unlock; pending intent dibuang pada cancel/fail/logout.
- **Isolasi cache** memakai namespace SHA-256 pengguna/percakapan, batas ukuran, TTL, eviction, dan validasi event.
- **Pembatasan sumber daya dan input** untuk body API, trajectory, image, serta ID conversation dari deep link/notifikasi.
- **Runtime dan notifikasi lebih tangguh**: pembatasan origin, klasifikasi error sandbox, notification tag unik, penghentian service pada status terminal, dan polling backoff.
- Unit test, lint, build debug, serta build rilis bertanda tangan lulus pada workflow GitHub Actions. Emulator smoke tetap perlu dijalankan terpisah pada runner KVM/perangkat.

## Baru di 0.7.6

- **Daftar percakapan**: pratinjau aktivitas terakhir dari cache transkrip, long-press untuk Buka/Ganti nama/Pause sandbox/Bagikan/Hapus, satu status utama per kartu, seksi Aktif/Lainnya, ringkasan biaya saat daftar pendek.
- **Pemulihan koneksi**: tombol Coba lagi, pesan kegagalan yang dibedakan dari kosong, indikator offline.
- **Transkrip hemat resource**: cache TTL 7 hari, maks. 200 file/20 MiB; gambar hanya diunduh saat terlihat.
- **Update aman**: `.sha256` diverifikasi sebelum installer Android dibuka.
- **Widget & shortcut** Plan/Code.
- Build `release` minify + shrink resources.

## Perbaikan 0.7.5 — Navigation & Resilience

- Navigasi adaptif: bottom bar di ponsel, rail + two-pane di tablet.
- Filter Semua/Aktif/Selesai; buka percakapan terakhir.
- Restart service diserialisasi; WebSocket event digabung, duplikat ditekan, polling fallback.
- `LifecycleResume` menyegarkan daftar dan memperbaiki state saat kembali dari background.
- **Draft composer**: teks tersimpan per percakapan ketika berpindah screen; attachment tidak disimpan.
- Log diagnostik lokal, token disamarkan.
- 58 test (57 offline + 1 live opsional), lint bersih.

## Remediasi audit (belum dirilis)

Perubahan pada branch `fix/forensic-findings`, dengan kandidat metadata **0.7.7 / versionCode 20**; belum masuk ke release 0.7.6 dan hasil Gradle belum diverifikasi pada lingkungan ini.

- **Privasi dan keamanan**: app lock biometrik/PIN; token tidak disimpan ke `savedInstanceState`; session key tidak disimpan; runtime URL/WebSocket dibatasi ke origin Base URL dan aksi runtime hanya mengirim session key, bukan Bearer token; perubahan Base URL menghapus sesi.
- **Batas sumber daya**: respons API maks. 8 MiB, unduhan trajectory maks. 64 MiB, gambar remote maks. 25 MiB dan hanya HTTPS; cache per pengguna dihapus setelah 7 hari serta dibatasi 20 MiB/200 file.
- **Input dan runtime**: ID conversation dari deep link/notification divalidasi; pesan error sandbox diklasifikasi lebih ketat; tag notifikasi menghindari collision; service berhenti pada status terminal dan melakukan polling backoff hingga 60 detik.
- **Integritas rilis & pemeliharaan**: pipeline menolak tree kotor dan mismatch versi; dependency Kotlin/OkHttp/WorkManager diperbarui berdasarkan PR dengan Android CI sukses.
- Regression tests ditambahkan untuk batas respons, header autentikasi runtime, cache, validasi ID, klasifikasi sandbox, notification tag dan terminal status. Eksekusi lokal masih menunggu Android SDK/toolchain yang kompatibel.

## Baru di 0.7.0 — Security & Reliability Audit

- **Toolchain audit mandiri**: semgrep, gitleaks, osv-scanner, detekt, `apkanalyzer`, `aapt2`, `apksigner`; script `tools/audit/run-audit.sh`.
- **Keamanan runtime**: token lokal AES-GCM/Android Keystore; validasi URL; tidak ada log credential; error manusiawi.
- **UI observability**: status agent, sandbox, timeline, biaya, token usage.

## Development

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

## Keamanan

- Token disegel **AES-GCM 256** dengan kunci **Android Keystore** (alias `curhato.profile.v1`); tidak pernah masuk log, URL, saved instance state, atau backup (`allowBackup=false`, data extraction rules mengecualikan sharedpref & file).
- Token dan session key hanya dikirim ke origin Base URL (`data/BaseUrl.kt`); respons API yang menunjuk host lain ditolak.
- Hanya HTTPS; `usesCleartextTraffic=false`.
- Backend tidak menyimpan token; tidak ada server Curhato.
- Path file ditolak jika absolut, mengandung `..`, backslash, atau NUL.
- Tidak ada API key OpenHands yang ditanam di APK atau repo.

## Batasan 0.7.0

- WebSocket memakai fallback polling; jika runtime menutup socket, UI tetap mendapat update berkala.
- Streaming teks belum token demi token; timeline memakai refresh/polling.
- Tidak ada raw terminal (aksi melalui agent).
- Upload file selain gambar belum didukung.
- UI utama masih berbahasa Indonesia; localization Inggris lengkap belum selesai.
- Baseline profile/macrobenchmark belum digenerate; R8 full mode dan startup trace sudah aktif.
