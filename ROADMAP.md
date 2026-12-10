# Curhato Android — Roadmap & Plan (P0–P2)

Baseline release publik: **v0.7.6** (versionCode 19). Aplikasi native memakai data OpenHands asli, dengan Plan/Code, timeline, composer, inspector, dan kontrol runtime. Perubahan audit lokal yang belum dirilis dicatat terpisah di README; jangan menyatakan tes branch lulus sebelum CI atau toolchain yang kompatibel membuktikannya.

Dokumen ini adalah **plan kerja**, bukan janji rilis. Setiap item punya alasan, cakupan, file yang disentuh, kriteria selesai, dan risiko. Urutan P0 → P1 → P2 sengaja dibuat agar “wow” datang dari pengalaman inti lebih dulu, bukan dari menambah tab.

## Status 0.7.6 (released) — daftar dan timeline yang lebih mudah dibaca
- Pratinjau aktivitas conversation, aksi long-press, serta seksi Aktif/Lainnya.
- Timeline prosa + markdown, viewer gambar layar penuh, dan draf pesan per conversation.
- Catatan rilis publik: [v0.7.6](https://github.com/rollinkxx/curhato-android/releases/tag/v0.7.6).
- **Kandidat perbaikan berikutnya 0.7.7** masih lokal di branch `fix/forensic-findings`; tes/build belum lulus di sandbox ini.


## Status 0.7.1 (released) — Kirim tanpa sandbox aktif
- Composer tidak dikunci status sandbox; auto-resume + poll + retry.
- Guard saat pengguna berpindah percakapan selama wake.
- 58 test (57 offline + 1 live), lint bersih, APK signed, CI hijau.
- **0.8.0 berikutnya**: reach + split `CurhatoViewModel`.

## Status 0.7.0 (released) — Security & Reliability Audit
- **CI**: validasi versi, test + lint, action pinned, shell interpolation dihapus.
- **Base URL HTTPS-only**; FileProvider dipersempit; image stream/preview dibatasi; intent eksternal dan crash log dibatasi.
- 56 test (55 offline + 1 live), lint bersih, APK signed, CI hijau.
- **0.8.0 berikutnya**: reach (localization, a11y, baseline, motion/adaptive/widget live) + split `CurhatoViewModel`.

## Status 0.6.1 (released)
- **Scroll fix**: efek scroll memakai `TimelineWindow`; reset `initialJumpDone` saat buka ulang.
- 54 test (53 offline + 1 live), lint bersih, APK signed, CI hijau.
- **0.7.0**: security & reliability audit (released).

## Status 0.6.0 (released)
- **Repository**: `ConversationDataRepository` untuk daftar/event/cache/send/start.
- **Notification coordinator**: satu `decideNotification` untuk service + worker.
- 54 test (53 offline + 1 live), lint bersih, APK signed, CI hijau.
- **0.7.0**: security & reliability audit (released).

## Status 0.5.0 (released)
- **Theme modes**: System/Light/Dark + palette token; aksen terang/gelap.
- **Typography**: `TypeScale` + `CurhatoTypography`; syntax highlight adaptif.
- 50 test (49 offline + 1 live), lint bersih, APK signed, CI hijau.
- **0.6.0 berikutnya**: architecture hardening (repository/state holder/notification coordinator).

## Status 0.4.0 (released)
- **Scroll**: initial jump instan, near-bottom auto-follow, pill “Pesan baru ↓”, pagination aman.
- **Home/status**: flag offline dibersihkan saat sukses; pill online/offline mengikuti state; “Running” ganda dihapus.
- **P0/P1 reliability**: notifikasi `"none"`, intent dobel, provisioning timeout, cursor background, 401 loop, cache pencarian/race.
- **Performa/UX**: preview gambar off-main-thread, timeout HTTPS, banner tidak menutupi judul, widget refresh.
- 49 test (48 offline + 1 live), lint bersih, APK signed, CI hijau.
- **0.5.0 berikutnya**: tema System/Light/Dark + typography system.

## Status 0.3.2 (released)
- **Image timeline**: `MessageItem.images` + `contentImages`; render data URI/HTTPS; optimistic preview.
- 44 test (43 offline + 1 live), lint bersih, APK signed, CI hijau.

## Status 0.3.1 (released)
- **Batch photo picker**: `PickMultipleVisualMedia(maxItems = 4)` + `ComposerDraft.withAttachments`; 2–4 gambar.
- **Preview gambar**: `ImageAttach.previewDataUri` dari data URI; fallback ikon/pesan.
- **Composer multi-baris**: `MessageField` dengan `ImeAction.Default`; Enter = newline, Ctrl+Enter/tombol = kirim.
- **Notifikasi**: ikon `ic_stat_curhato`, copy “Agent sedang bekerja”, channel senyap, public lock-screen version.
- **Readability relief**: surface `#0E1422`, teks sekunder lebih kontras, minimum font 11sp/body 14sp/code 12sp.
- **Runtime action reliability**: URL tunggal `/api/conversations/{id}/{action}`; test URL.
- 42 test (41 offline + 1 live), lint bersih, APK signed, CI hijau.
- **0.4.0 berikutnya**: tema System/Light/Dark + typography system.

## Status 0.3.0
- **Quality core**: AppError + pesan Indonesia, redaksi token, crash log lokal.
- **Proof of work**: diff dengan syntax/line numbers/copy patch; terminal dengan exit code/copy/search.
- 35 test, lint bersih, APK signed.
## Status 0.2.1

- **Upload gambar**: fixed false `BitmapFactory` bounds failure; Photo Picker; ComposerDraft; HEIC/AVIF fallback; 26 test.
- **Belum**: localization EN penuh, baseline profile, raw terminal, PR approve/merge.

## Status batch 0.2.0

| Item | Status | Catatan |
|---|---|---|
| P0.1 WebSocket + fallback | Selesai | Streaming delta, reconnect backoff, catch-up REST, status koneksi. |
| P0.2 Notifikasi background | Selesai | Foreground service polling + WorkManager 15 menit; aksi Buka/Stop. |
| P0.3 Motion & haptics | Selesai | Orb reaktif, animateItem, haptic, reduced-motion, transisi layar. |
| P0.4 On-device QA | Selesai | Emulator API 35 x86_64 dengan KVM di runner GitHub-hosted; 9 test instrumented + E2E login ke API asli; artefak screenshot, logcat, dan APK. |
| P0.5 Mode badge | Selesai | Mode disimpan per percakapan, tampil di daftar/cockpit, default di Settings. |
| P0.6 Reliability | Selesai | Offline banner, Idempotency-Key, 401 logout, 429, pull-to-refresh. |
| P1.1 Highlight + file search | Selesai | Highlighter ringan, line numbers, cari dalam file, wrap. |
| P1.2 Terminal | Sebagian | Bukan raw shell; perintah dikirim agar agent menjalankannya. |
| P1.3 Lampiran gambar | Selesai | Maks 4 gambar, kompresi JPEG, data URI, preview. |
| P1.4 Cache offline | Selesai | Cache daftar + event per pengguna di filesDir. |
| P1.5 Tablet/foldable | Selesai | Dua panel ≥ 840dp; inspector masih bottom sheet. |
| P1.6 Setelan model/repo/mode | Selesai | Repo/branch/model terakhir, default mode. |
| P2.1 Widget/shortcut | Selesai | Widget status + shortcut New Plan/New Code. |
| P2.2 PR/review | Sebagian | Buka PR di GitHub; approve/merge belum ada endpoint. |
| P2.3 Localization/a11y | Sebagian | Target sentuh 48dp, RTL, content description; EN penuh belum. |
| P2.4 Deep link/share | Selesai | `curhato://conversation/{id}` + share teks ke Launch pad. |
| P2.5 Performance/release | Sebagian | R8 full mode, rilis bertanda tangan, baseline profile 16.683 aturan tertanam di APK (`assets/dexopt/baseline.prof` 4.586 B); harness macrobenchmark ada, angka perangkat fisik belum diukur. |
| P2.7 UI/UX 0.7.2 | Selesai | Target sentuh 48dp, semantik TalkBack, tema terang ANSI, keyboard di Inspector, anti kirim dobel. |
| P2.6 Security | Sebagian | App lock (`BiometricPrompt` + `LockPolicy`), token di Keystore, dan validasi origin sudah ada. Sisa hardening audit ditangani di branch `fix/forensic-findings`; pemindaian CVE serta verifikasi runtime/perangkat masih diperlukan sebelum ditutup. |

**Belum selesai / ditunda:** localization EN penuh, baseline profile + macrobenchmark, raw terminal (API tidak tersedia), approve/merge PR (API tidak tersedia), upload berkas non-gambar.

## Prinsip

1. **Satu momen signature** lebih berharga daripada sepuluh fitur kecil. Fokus: orb + timeline + transisi provisioning → cockpit.
2. **Data nyata, tanpa mock.** Semua fitur harus divalidasi ke OpenHands Cloud.
3. **Hormati batas platform.** Notifikasi, foreground service, dan WebSocket harus tahan app background/OEM battery saver.
4. **Aman secara default.** Token tidak pernah ke log/URL/backup; path file tetap dijaga.
5. **Test sebelum rilis.** Unit + contract + screenshot/emulator; APK signed dan SHA diverifikasi.
6. **Tidak mengubah percakapan yang sedang berjalan.** Mode, model, dan repo adalah keputusan saat create.

---

# P0 — “Terasa hidup” (target v0.2)

Tujuan: aplikasi terasa real-time, tidak “jeda 2 detik”, dan Anda tahu saat agent selesai meskipun app ditutup.

## P0.1 Real-time stream (WebSocket + fallback)

**Kenapa:** polling 2 detik adalah gap terbesar. Agent terasa lambat padahal server cepat.

**Cakupan**
- WebSocket `wss://{runtime-host}/sockets/session/{conversation_id}`; frame pertama berisi `session_api_key` (pola yang sudah terbukti di `rollink-chat`).
- Reconnect exponential backoff + jitter; heartbeat; resume dari cursor terakhir.
- Fallback polling 5 detik saat socket putus; kembali ke socket saat tersambung.
- Tetap memakai `normalizeEvents` + `mergeTimeline` (dedupe `tool_call_id`) agar tidak ada duplikat.
- Indikator status koneksi: `LIVE` / `RECONNECTING` / `POLLING`.

**File**
- `data/SessionSocket.kt` (port dari `rollink-chat/data/SessionSocket.kt`)
- `data/EventStream.kt` (interface socket/poll)
- `CurhatoViewModel.kt` (ganti `startPolling`)
- `ui/ConversationScreen.kt` (indikator live)

**Kriteria selesai**
- Event baru muncul < 500 ms di perangkat.
- Putus jaringan 10 detik → reconnect otomatis, tidak ada event hilang/duplikat.
- Tidak ada crash saat app background; baterai tidak naik signifikan.

**Risiko:** protokol socket bisa berubah; auth frame harus tepat; TLS dan proxy.

## P0.2 Notifikasi + foreground service

**Kenapa:** agent bisa selesai saat app ditutup. Tanpa notifikasi, cockpit kehilangan setengah nilainya.

**Cakupan**
- `AgentService` foreground (`specialUse` seperti `rollink-chat`) dengan channel senyap `agent_activity`.
- Channel `agent_done` untuk hasil akhir/error yang butuh perhatian.
- Notifikasi: “Agent selesai”, “Butuh konfirmasi”, “Error”; aksi **Buka** dan **Stop**.
- `POST_NOTIFICATIONS` (Android 13+) dengan penjelasan sebelum request.
- WorkManager catch-up 15 menit sebagai jaring pengaman.
- Notifikasi hanya saat app background; coalesce per conversation.

**File**
- `AndroidManifest.xml` (service, permission)
- `service/AgentService.kt`, `service/Notifications.kt`
- `MainActivity.kt` (deep link ke conversation)
- `SecurePrefs.kt` (preferensi background)

**Kriteria selesai**
- Selesaikan task saat app ditutup → notifikasi muncul < 10 detik.
- Tap notifikasi membuka cockpit yang benar.
- Aksi Stop benar-benar mengirim interrupt.
- Tidak ada notifikasi ganda untuk event yang sama.

**Risiko:** kebijakan foreground service Android 14, OEM battery saver, izin notifikasi ditolak.

## P0.3 Motion & haptics signature

**Kenapa:** “wow” adalah feel, bukan jumlah fitur. UI sekarang benar tetapi masih terasa statis.

**Cakupan**
- Orb bereaksi terhadap status/event (idle, thinking, tool running, error, done).
- Kartu timeline masuk dengan `AnimatedContent`/`animateItem`; terminal/diff muncul bertahap.
- Haptic tipis saat tool selesai, error, dan saat interrupt berhasil.
- Transisi “warp” provisioning → cockpit (fade/scale + orb).
- Hormati reduced motion (`ValueAnimator.areAnimatorsEnabled()` / setelan sistem).

**File**
- `ui/Components.kt` (`ThinkingOrb`, `StatusDot`)
- `ui/ConversationScreen.kt`
- `ui/ProvisioningScreen.kt`
- `ui/App.kt`

**Kriteria selesai**
- 60 fps di perangkat mid-range; tidak ada jank saat 100+ item.
- Reduced motion mematikan animasi non-esensial.
- Haptic tidak mengganggu saat scroll.

**Risiko:** animasi berlebihan, aksesibilitas, biaya render.

## P0.4 On-device QA, screenshot, performance

**Kenapa:** emulator lokal tidak bisa jalan tanpa KVM; feel sebenarnya belum terbukti.

**Cakupan**
- GitHub Actions `android-emulator-runner` (KVM) untuk smoke test instrumented + screenshot.
- Screenshot JVM (Roborazzi/Paparazzi) untuk login, home, launch, cockpit, inspector.
- Matriks: 360dp, 390dp, 412dp, tablet 800dp; font scale 1.0/1.3; API 34/35.
- Ukur startup, jank (Macrobenchmark), dan ukuran APK.

**File**
- `.github/workflows/android.yml` (job emulator)
- `app/src/androidTest/**`
- `app/src/test/**` (screenshot)
- `docs/screenshots/**`

**Kriteria selesai**
- Screenshot asli dari APK, bukan mock.
- Tidak ada crash/ANR di smoke test.
- Startup < 2 detik di perangkat target; tidak ada frame drop saat stream.

**Risiko:** emulator CI lambat/flaky; butuh waktu dan biaya.

## P0.5 Mode badge & persistensi

**Kenapa:** setelah app dibuka ulang, mode Plan/Code tidak terlihat karena API tidak mengembalikan `agent_type`.

**Cakupan**
- Simpan `agentType` per conversation saat launch (DataStore/Room).
- Tampilkan pill **PLAN/CODE** di cockpit dan daftar.
- Percakapan lama tanpa metadata → label “mode tidak diketahui”.
- Setelan default mode (Plan/Code) di Settings.

**File**
- `SecurePrefs.kt`/DataStore baru
- `CurhatoViewModel.kt`
- `ui/ConversationScreen.kt`, `ui/HomeScreen.kt`, `ui/SettingsSheet.kt`

**Kriteria selesai**
- Relaunch app tetap menampilkan mode yang dipakai.
- Default mode dihormati saat Launch pad dibuka.
- Tidak ada klaim mode untuk percakapan yang tidak diketahui.

## P0.6 Reliability & error UX

**Kenapa:** aplikasi agent harus tetap bisa dipakai saat jaringan buruk.

**Cakupan**
- Banner offline + retry manual/otomatis.
- Kirim pesan idempotent (client id) agar retry tidak menggandakan.
- 401 → logout otomatis; 429 → tampilkan waktu reset.
- Timeout/retry untuk file, model, repo, branch.
- Pull-to-refresh di home dan timeline.
- Jangan biarkan spinner abadi.

**Kriteria selesai**
- Airplane mode → banner jelas, tidak crash.
- Retry kirim tidak menghasilkan pesan ganda.
- 401 mengarah ke login tanpa loop.

---

# P1 — “Kedalaman kerja” (target v0.3)

Tujuan: aplikasi tidak hanya memantau, tetapi nyaman untuk kerja nyata.

## P1.1 Syntax highlighting + file search

- Highlight Kotlin/Java/JS/TS/JSON/YAML/Python/Markdown di file viewer.
- Cari dalam file + lompat ke baris; toggle wrap; copy path.
- Batas ukuran file tetap ada; fallback monospace.
- **Kriteria:** file 2.000 baris tetap scroll mulus; warna benar untuk tema gelap.

## P1.2 Terminal input & aksi file

- **Spike dulu:** validasi endpoint runtime untuk mengirim perintah bash. Jika tidak ada, jangan pura-pura ada.
- Jika didukung: input perintah, riwayat, copy output, share output.
- Aksi file: copy path, download, buka di share sheet.
- **Kriteria:** perintah nyata berjalan di sandbox dan output muncul di timeline.

## P1.3 Lampiran gambar

- Ambil dari galeri/kamera, kompres, kirim sebagai `image_urls` (validasi API upload).
- Preview sebelum kirim; progress; retry.
- **Kriteria:** screenshot error bisa dikirim dan agent melihatnya.

## P1.4 Cache offline

- Room/DataStore untuk daftar percakapan, event terakhir, file tree, dan mode.
- Stale-while-revalidate; buka app langsung menampilkan cache lalu sync.
- Eviction berdasarkan ukuran/umur.
- **Kriteria:** app dibuka tanpa jaringan tetap menampilkan percakapan terakhir (read-only).

## P1.5 Adaptive tablet/foldable

- `WindowSizeClass`; dua panel (daftar + cockpit) pada ≥ 840dp.
- Inspector menjadi side panel, bukan bottom sheet.
- Dukungan foldable hinge dan mode landscape.
- **Kriteria:** tidak ada UI terentang; target sentuh tetap 48dp.

## P1.6 Setelan model/repo/mode yang lebih baik

- Simpan repo/branch/model terakhir per repo.
- Default mode di Settings.
- Validasi branch sebelum launch; tampilkan error API dengan jelas.
- **Kriteria:** launch kedua lebih cepat dan tidak mengulang input.

---

# P2 — “Ekosistem” (target v0.4)

Tujuan: aplikasi terasa seperti produk, bukan demo.

## P2.1 Widget, quick actions, app shortcuts

- Widget status agent terakhir (running/done/error).
- Shortcut “New Plan”, “New Code”, “Open last conversation”.
- **Kriteria:** widget update tanpa membuka app; shortcut membuka layar yang benar.

## P2.2 PR/review actions (validasi API dulu)

- Buka PR, lihat diff, copy link; approve/merge hanya jika API mendukung dan aman.
- Jangan menambahkan tombol yang tidak punya endpoint nyata.
- **Kriteria:** aksi PR benar-benar mengubah state di GitHub/OpenHands.

## P2.3 Localization & accessibility

- Pindahkan string ke `strings.xml`; EN + ID.
- Audit TalkBack, content descriptions, font scale, contrast, fokus.
- **Kriteria:** TalkBack bisa menyelesaikan alur login → launch → kirim → inspector.

## P2.4 Deep link & share target

- `curhato://c/{id}` dan `https://...` link ke conversation.
- Terima share teks/gambar dari app lain.
- **Kriteria:** link dari notifikasi/browser membuka cockpit yang tepat.

## P2.5 Performance & release engineering

- Baseline profile, Macrobenchmark, startup tracing.
- R8 full mode, resource shrink, APK size budget.
- Release otomatis bertanda tangan dari CI (secret keystore) + checksum.
- **Kriteria:** startup dan jank terukur; APK < 3 MB; rilis bisa direproduksi.

## P2.6 Security hardening

- Opsional biometric app lock.
- Panduan rotasi token; audit dependency (CVE).
- Pertimbangkan certificate pinning hanya jika tidak menyulitkan operasi.
- **Kriteria:** tidak ada token di log/crash report; audit dependency bersih.

---

# Test & CI strategy

| Lapisan | Isi | Kapan |
|---|---|---|
| Unit JVM | normalizer, merge, path guard, tree, ANSI, diff, mode serialization | setiap commit |
| Contract live | profil, conversation, event, file, model, repo, branch | manual / nightly dengan `OPENHANDS_API_KEY` |
| Compose UI | login → launch → cockpit → inspector | setiap PR (emulator) |
| Screenshot | login, home, launch, cockpit, inspector, tablet | setiap PR |
| Performance | startup, jank, memory | nightly |

CI minimal:
1. `lintDebug` + `testDebugUnitTest` + `assembleDebug`.
2. Emulator job: instrumented smoke + screenshot artifact.
3. Release job (tag): signed APK + SHA + GitHub release.

# Milestone & exit criteria

| Milestone | Isi | Definition of done |
|---|---|---|
| **v0.2 — Alive** | P0.1–P0.6 | Stream < 500 ms, notifikasi saat app ditutup, motion/haptic, screenshot on-device, mode badge, offline banner |
| **v0.3 — Deep work** | P1.1–P1.6 | Highlight, attachment, cache, tablet, terminal (jika API mendukung) |
| **v0.4 — Product** | P2.1–P2.6 | Widget/shortcut, localization, deep link, performance/release, security audit |

# Risiko & dependensi

- **WebSocket protocol** bisa berbeda dari asumsi; validasi dengan `rollink-chat` dan runtime nyata.
- **Foreground service** dibatasi Android 14+; perlu tipe `specialUse` dan justifikasi.
- **Emulator KVM** tidak tersedia di environment lokal; gunakan GitHub Actions atau perangkat fisik.
- **API OpenHands** bisa berubah; kontrak live test harus dijaga.
- **Plan mode** read-only (`Glob/Grep/PLAN.md`); jangan menjanjikan eksekusi di mode Plan.
- **Mode** hanya bisa dipilih saat create; tidak ada PATCH `agent_type`.

# Di luar cakupan

- Multi-user/team, billing, web parity penuh, iOS, voice call, dan fitur yang tidak punya endpoint OpenHands nyata.

---

## Cara memakai dokumen ini

- Pilih satu item P0, buat branch `feat/p0-x`, tambahkan test, lalu rilis.
- Jangan mengerjakan P1/P2 sebelum P0.1–P0.4 selesai; itu yang paling menentukan “wow”.
- Setiap item harus punya bukti: test, screenshot/video, dan catatan risiko.
