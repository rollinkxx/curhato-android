# Curhato "Wow, Not Fragile" Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Membuat Curhato terasa "wow" karena pengalaman intinya cepat, mulus, dan tepercaya — bukan karena banyak fitur setengah jadi — dimulai dari bug upload gambar yang memblokir.

**Architecture:** Quality-first, bukan feature-first. Fase 0 menghentikan pendarahan (0.2.1). Fase 1 membangun kepercayaan (error, log, real-time, background). Fase 2 menghadirkan "wow" lewat motion, adaptive layout, dan momen signature. Fase 3–4 menambah kedalaman dan jangkauan hanya setelah gate kualitas lulus. Setiap fase menghasilkan APK yang bisa dipakai sendiri.

**Tech Stack:** Kotlin 2.0.21, Jetpack Compose + Material 3, AGP 8.7.3, minSdk 26 / target 35, OkHttp WebSocket, kotlinx.serialization, WorkManager, Android Keystore, JUnit4 + Compose UI Test.

**Spec:** [`ROADMAP.md`](../../../ROADMAP.md) · rilis v0.2.0 · laporan bug "Gambar tidak bisa dibaca" · kondisi kerja 2026-11-29.

---

## Global Constraints

- Bahasa UI **Indonesia**; identifier/kode **Inggris**.
- `minSdk 26`, `compileSdk 35`, `targetSdk 35`; jangan naikkan tanpa alasan.
- Compose Material 3; hindari dependency baru yang tidak dipakai test.
- Token tidak boleh muncul di log, URL, pesan error, atau screenshot.
- Upload gambar: maks **4 gambar**, sumber maks **25 MB**, hasil kompresi maks **3 MB**, sisi terpanjang **1600 px**.
- Batas API OpenHands: **tidak ada raw shell** dan **tidak ada approve/merge PR** sampai endpoint tersedia; jangan pura-pura ada.
- Rilis hanya jika: unit test lulus, lint bersih, APK signed, SHA-256 diverifikasi, dan tidak ada bug P0/P1 terbuka.
- Environment build: `JAVA_HOME=/workspace/toolchain/jdk21`, `ANDROID_HOME=/workspace/toolchain/android-sdk`.
- Versi: `0.2.1` patch bug, `0.3.x` trustworthy core, `0.4.x` wow feel, `0.5.x` depth, `0.6.x` reach.

## Review Focus

Lima kelas input/kegagalan yang paling mungkin membuat pengguna kecewa dan harus punya test di task pemiliknya:

1. **URI galeri dari provider berbeda dan multi-select** (Google Photos, Files, Samsung Gallery, HEIC/AVIF) — gambar valid tidak boleh menghasilkan "Gambar tidak bisa dibaca", dan 2–4 gambar harus bisa dipilih sekaligus.
2. **Gambar besar / EXIF rotation / memori rendah** — harus downscale dan tidak OOM, bukan crash atau gambar terbalik.
3. **App di-background / process death** — percakapan, notifikasi, dan draft composer harus kembali tanpa kehilangan konteks.
4. **WebSocket putus / reconnect / event ganda** — tidak boleh ada event hilang atau duplikat di timeline.
5. **Font scale besar / TalkBack / layar sempit** — tombol dan teks tetap terbaca dan bisa dioperasikan.

---

## Current State (2026-11-29)

- **v0.3.2 sudah rilis** (versionCode 8, SHA `9312781a...`): render gambar di timeline + optimistic preview.
- **v0.3.1** (versionCode 7), **v0.3.0** (6), **v0.2.1** (5) tetap tersedia.
- 44 test (43 offline + 1 live opsional) lulus, lint bersih, CI hijau.
- **H1–H7 selesai.** Sisa: tema System/Light/Dark + typography system di **0.4.0**, motion/adaptive/widget, localization, baseline profile.
- Job emulator CI tetap manual (`workflow_dispatch`).

## Definition of Wow (release gate)

Curhato baru boleh disebut "sangat wow" jika semua ini terpenuhi:

- **Core loop 10/10:** buka percakapan → kirim prompt → kunci HP → notifikasi muncul → tap → timeline sudah terisi. Tidak ada jank, tidak ada layar kosong.
- **Real-time:** event baru terlihat < 500 ms (p95); reconnect < 5 detik; nol event duplikat/hilang.
- **Upload gambar:** JPG/PNG/HEIC/AVIF berhasil di matriks perangkat; preview muncul; payload `image_urls` terkirim.
- **Performa:** cold start < 2 detik di perangkat mid-range; scroll timeline 60 fps; tidak ada ANR.
- **Kepercayaan:** tidak ada token di log; error selalu punya pesan manusiawi; app lock bekerja.
- **Aksesibilitas & bahasa:** ID/EN lengkap; TalkBack bisa menyelesaikan core loop; target sentuh ≥ 48dp; font scale 200% tidak memotong kontrol.
- **Rilis:** APK signed, SHA-256, CI hijau, changelog, dan jalur rollback.

## Phase Map

| Fase | Versi | Hasil | Gate |
|---|---|---|---|
| 0. Stop the bleeding | 0.2.1 | Upload gambar benar-benar bekerja + QA matrix | Tidak ada P0/P1 |
| 0.5 Batch + preview + multiline + notif + readability + runtime | 0.3.1 | Pilih 2–4 gambar, preview, multiline, notifikasi, font/contrast, pause/stop benar | Semua gate + real conversation |
| 1. Trustworthy core | 0.3.x | Error taxonomy, redaction, real-time contract, background reliability | Contract + background lulus |
| 2. Wow feel | 0.4.x | Motion system, signature transition, adaptive inspector, live widget | 60 fps + screenshot |
| 3. Depth | 0.5.x | Attachment non-gambar (jika API), command palette, diff/search/risk | Fitur tidak setengah jadi |
| 4. Reach | 0.6.x | Localization ID/EN, a11y audit, baseline profile | 100% string + startup < 2s |
| 5. Release excellence | berkelanjutan | CI quality gate, release otomatis, changelog, rollback | Rilis tanpa manual error |

---

# Hotfix 0.3.1 — Multi-select + Preview

## Task H1: Pilih beberapa gambar sekaligus

**Kenapa:** `ActivityResultContracts.PickVisualMedia` hanya mengembalikan satu `Uri`. Pengguna ingin melampirkan 2–4 gambar dalam satu kali buka galeri.

**Files:**
- Modify: `app/src/main/java/dev/rollink/curhato/ui/ComposerDraft.kt`
- Modify: `app/src/main/java/dev/rollink/curhato/ui/ConversationScreen.kt` (`ComposerBar`)
- Test: `app/src/test/java/dev/rollink/curhato/ComposerDraftTest.kt`
- Test: `app/src/androidTest/java/dev/rollink/curhato/ImageAttachInstrumentedTest.kt` (tambahan opsional untuk batch)

**Interfaces:**
```kotlin
fun ComposerDraft.withAttachments(attachments: List<AttachmentDraft>): ComposerDraft
```
- `withAttachments` menambahkan sebanyak mungkin sampai maks 4, menolak duplikat `uri`, dan mengisi `error` bila ada yang diabaikan.
- UI memakai `ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4)`; callback menerima `List<Uri>`.

- [x] **Step 1: Tulis test state batch yang gagal**

Tambahkan ke `ComposerDraftTest`:
- `withAttachments(listOf(image(1), image(2)))` menghasilkan 2 attachment.
- mulai dari 3 attachment, `withAttachments(listOf(image(4), image(5)))` menghasilkan 4 attachment dan `error` menyebut 1 gambar diabaikan.
- duplikat `uri` tidak ditambahkan dua kali.
- `canSend()` true setelah batch berhasil.

Run: `./gradlew :app:testDebugUnitTest --tests "dev.rollink.curhato.ComposerDraftTest"`
Expected: FAIL karena `withAttachments` belum ada.

- [x] **Step 2: Implementasikan `withAttachments`**

Aturan: `val remaining = 4 - attachments.size`; ambil `attachments.take(remaining)`; buang `uri` yang sudah ada; gabungkan; jika `attachments.size > remaining`, set `error = "Maksimal 4 gambar; ${attachments.size - remaining} diabaikan."`.

- [x] **Step 3: Ganti launcher di `ComposerBar`**

Ganti:
```kotlin
ActivityResultContracts.PickVisualMedia()
```
dengan:
```kotlin
ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4)
```
Callback menjadi `{ uris: List<Uri> -> addUris(uris) }`.

`addUris`:
- set `processing = true`, `error = null`;
- hitung `remaining = 4 - draft.attachments.size`;
- `uris.take(remaining)` dibaca di `Dispatchers.IO` satu per satu;
- kumpulkan `AttachmentDraft` yang sukses dan pesan error untuk yang gagal;
- `draft = draft.copy(processing = false).withAttachments(loaded)`;
- jika `uris.size > remaining`, sisipkan error "Maksimal 4 gambar; N diabaikan.".

- [x] **Step 4: Test + lint + build**

Run:
```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```
Expected: semua test lulus, lint bersih, build sukses.

- [x] **Step 5: Uji manual batch**

Matrix:
- pilih 2 gambar sekaligus → 2 preview, kirim 2;
- pilih 4 gambar sekaligus → 4 preview, kirim 4;
- sudah ada 2, lalu pilih 3 → hanya 2 ditambahkan, 1 diabaikan dengan pesan;
- pilih 5 (jika picker mengizinkan) → maks 4;
- batalkan picker → state tidak berubah;
- campuran JPG + PNG + HEIC → semua preview muncul.

- [x] **Step 6: Rilis 0.3.1**

Bump `versionCode = 7`, `versionName = "0.3.1"`, build signed APK, verifikasi SHA/sertifikat, update README/ROADMAP, buat release `v0.3.1`, upload APK, pastikan CI hijau.

**Acceptance:** 2–4 gambar bisa dipilih sekali jalan; semua preview muncul; payload berisi semua `image_urls`; gambar ke-5 ditolak dengan pesan; tidak ada crash.

## Task H2: Preview gambar dari data URI (bukan URI galeri)

**Kenapa:** Setelah gambar dipilih, preview bisa kosong karena `ImageAttach.preview()` membaca ulang `content://` dari provider galeri; provider bisa menolak pembacaan kedua atau formatnya tidak didukung. `AttachmentDraft` sudah menyimpan `dataUri` hasil kompresi, jadi preview harus memakai data itu.

**Files:**
- Modify: `app/src/main/java/dev/rollink/curhato/data/ImageAttach.kt`
- Modify: `app/src/main/java/dev/rollink/curhato/ui/ConversationScreen.kt` (`ComposerBar`)
- Test: `app/src/androidTest/java/dev/rollink/curhato/ImageAttachInstrumentedTest.kt`

**Interfaces:**
```kotlin
fun ImageAttach.previewDataUri(dataUri: String): Bitmap?
```

- [x] **Step 1: Tambah instrumented test preview**

Setelah `readDataUri`, panggil `previewDataUri(dataUri)`; assert tidak null dan `max(width, height) <= 1600`.

- [x] **Step 2: Implementasikan `previewDataUri`**

Ambil bagian setelah `,`, decode Base64, lalu `BitmapFactory.decodeByteArray`; jika null dan API ≥ 28, fallback `ImageDecoder`. Jangan membaca `content://` lagi.

- [x] **Step 3: Ganti preview di `ComposerBar`**

Gunakan `remember(attachment.dataUri) { ImageAttach.previewDataUri(attachment.dataUri) }`. Jika null, tampilkan ikon `BrokenImage` + teks kecil "Preview tidak tersedia" (jangan kotak kosong), tetapi tombol kirim tetap aktif karena data URI valid.

- [x] **Step 4: Uji manual**

Screenshot PNG, foto JPG, HEIC/AVIF; preview harus terlihat. Jika preview gagal, pesan harus jelas dan gambar tetap bisa dikirim.

- [x] **Step 5: Test + lint + commit**

Run: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`
Expected: PASS.

**Acceptance:** preview muncul untuk JPG/PNG/HEIC/AVIF; tidak ada kotak kosong tanpa penjelasan; payload tetap terkirim meskipun preview gagal.

## Task H3: Enter = baris baru, bukan kirim

**Kenapa:** `ComposerBar` memakai `KeyboardOptions(imeAction = ImeAction.Send)` + `KeyboardActions(onSend = { submit() })`. Akibatnya Enter mengirim pesan dan pengguna tidak bisa menulis prompt multi-baris. Prompt coding hampir selalu butuh newline.

**Files:**
- Create: `app/src/main/java/dev/rollink/curhato/ui/MessageField.kt`
- Modify: `app/src/main/java/dev/rollink/curhato/ui/ConversationScreen.kt` (`ComposerBar`)
- Test: `app/src/androidTest/java/dev/rollink/curhato/MessageFieldTest.kt`

**Interfaces:**
```kotlin
@Composable
fun MessageField(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    enabled: Boolean,
    placeholder: String,
    modifier: Modifier = Modifier,
)
```
- `MessageField` memakai `OutlinedTextField` dengan `singleLine = false`, `maxLines = 5`, `imeAction = ImeAction.Default`, dan **tanpa** `KeyboardActions(onSend)`.
- Enter biasa = newline. `Ctrl+Enter` (keyboard fisik) = kirim; tombol panah = kirim.

- [x] **Step 1: Tulis instrumented test yang gagal**

`MessageFieldTest` dengan `createComposeRule`:
- `performTextInput("baris 1")`, `pressKey(Key.Enter)`, `performTextInput("baris 2")`;
- assert nilai state mengandung `"baris 1
baris 2"`;
- assert `onSend` belum dipanggil;
- klik tombol kirim di test host → assert `onSend` dipanggil.

Run: `./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=dev.rollink.curhato.MessageFieldTest`
Expected: FAIL karena `MessageField` belum ada.

- [x] **Step 2: Implementasikan `MessageField`**

Gunakan `OutlinedTextField` multi-line, `ImeAction.Default`, `maxLines = 5`, dan `Modifier.onPreviewKeyEvent` untuk `Key.Enter && isCtrlPressed` → `onSend()`. Jangan pasang `KeyboardActions(onSend)`.

- [x] **Step 3: Ganti input di `ComposerBar`**

Ganti `OutlinedTextField` langsung dengan `MessageField`; pertahankan tombol kirim yang sudah ada. Ubah hint menjadi: `"Enter = baris baru · Ctrl+Enter = kirim · maks 4 gambar"`.

- [x] **Step 4: Test + lint + build**

Run:
```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
```
Expected: PASS.

- [x] **Step 5: Uji manual**

- Ketik 3 baris, Enter di tengah, pastikan tidak terkirim.
- Kirim lewat tombol; isi pesan mempertahankan newline.
- Keyboard fisik: Ctrl+Enter mengirim; Enter membuat baris baru.
- Keyboard virtual: tombol Enter membuat baris baru.

**Acceptance:** Enter tidak pernah mengirim; newline tersimpan di pesan; tombol kirim dan Ctrl+Enter mengirim; tidak ada regresi pada attachment.

## Task H4: Ikon dan copy notifikasi foreground

**Kenapa:** `ic_notification.xml` saat ini adalah cincin + titik (terlihat seperti target/radio button), bukan identitas Curhato. Teks “Memantau agent di latar belakang” juga kaku. Notifikasi foreground adalah hal yang paling sering dilihat saat app ditutup, jadi harus terasa disengaja.

**Files:**
- Create: `app/src/main/res/drawable/ic_stat_curhato.xml`
- Modify: `app/src/main/java/dev/rollink/curhato/service/Notifications.kt`
- Modify: `app/src/main/java/dev/rollink/curhato/service/AgentService.kt`
- Optional: `app/src/main/res/values/colors.xml` (`aurora_teal`)

**Desain:**
- Small icon **24dp monochrome** berupa siluet “C orbit”: lingkaran dengan celah dan satu titik orbit; harus terbaca di 24dp, bukan detail rumit.
- Large icon memakai app mark (bukan ikon status bar) untuk tampilan expanded.
- Copy:
  - Title: `Curhato`
  - Text: `Agent sedang bekerja`
  - Subtext: `Ketuk untuk membuka cockpit`
- Channel: `Aktivitas agent` / `Notifikasi senyap saat agent bekerja.`
- Flags: `setColor(AuroraTeal)`, `setSilent(true)`, `setOnlyAlertOnce(true)`, `setOngoing(true)`, `setShowWhen(false)`, `setCategory(CATEGORY_SERVICE)`.
- Privasi: `setVisibility(VISIBILITY_PRIVATE)` + public version `Curhato · agent bekerja` agar judul percakapan tidak tampil di lock screen.

- [x] **Step 1: Buat ikon**

Buat vector 24×24 `ic_stat_curhato.xml`, `fillColor="#FFFFFFFF"`, tanpa background. Uji visual di 24/48/96dp; pastikan siluet tidak “bled” dan tidak terlihat seperti target.

- [x] **Step 2: Ganti referensi small icon**

Ganti `R.drawable.ic_notification` → `R.drawable.ic_stat_curhato` di service notification dan event notification.

- [x] **Step 3: Rapikan copy + flags**

Terapkan title/text/subtext/channel/flags di atas. Jangan menampilkan judul percakapan di public lock-screen version.

- [x] **Step 4: Uji manual**

- Status bar: ikon kecil terlihat jelas.
- Expanded: large icon + copy rapi.
- Lock screen: public version tidak membocorkan judul.
- Agent selesai: notifikasi event tetap muncul; service notification tetap senyap.
- Screenshot status bar + expanded.

- [x] **Step 5: Test + lint + commit**

Run: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`
Expected: PASS.

**Acceptance:** ikon tidak lagi terlihat seperti target generik; copy natural; notifikasi senyap dan tidak membocorkan judul di lock screen; tidak ada regresi notifikasi event.

## Task H5: Readability relief — dark surface & ukuran font

**Kenapa:** `Obsidian = #05060A` hampir hitam, `MistFaint = #6B7590` terlalu redup di atasnya, dan banyak teks memakai 8.5–10sp. Di HP dengan brightness rendah, cockpit terasa berat dan sulit dibaca. Ini bukan redesign; ini relief cepat sebelum tema penuh 0.4.0.

**Files:**
- Modify: `app/src/main/java/dev/rollink/curhato/ui/Theme.kt`
- Modify: `ui/Components.kt`, `ui/HomeScreen.kt`, `ui/ConversationScreen.kt`, `ui/InspectorSheet.kt`, `ui/SettingsSheet.kt`, `ui/AuthScreen.kt`, `ui/ProvisioningScreen.kt`, `ui/CodeViews.kt`
- Test: `app/src/test/java/dev/rollink/curhato/ContrastTest.kt`
- Test: `app/src/test/java/dev/rollink/curhato/TypeScaleTest.kt`

**Nilai yang dipatok:**
- Dark surfaces: `Obsidian = #0E1422`, `Obsidian2 = #151D2E`, `Obsidian3 = #1B2538`.
- Text: `Mist = #F0F4FC`, `MistDim = #C3CCDC`, `MistFaint = #9AA8C0`.
- Ukuran minimum: label **11sp**, body **14sp**, body kecil **12sp**, code/mono **12sp**.
- Ganti semua `fontSize` 8.5/9/9.5/10/10.5 menjadi minimal 11sp (kecuali badge teknis yang benar-benar dekoratif, dan itu pun minimal 10sp).
- Line height dinaikkan 1–2sp agar tidak sesak.
- Tidak ada perubahan layout besar; hanya warna/typography.

- [x] **Step 1: Tulis `ContrastTest`**

Hitung rasio WCAG `Mist/Obsidian`, `MistDim/Obsidian2`, `MistFaint/Obsidian`; assert body text ≥ 4.5:1 dan large text ≥ 3:1.

- [x] **Step 2: Tulis `TypeScaleTest`**

Definisikan `object TypeScale { const val LABEL = 11; const val BODY_SMALL = 12; const val BODY = 14; const val CODE = 12 }` di `Theme.kt`; test semua nilai ≥ 11 dan body ≥ 14.

- [x] **Step 3: Terapkan palette + font**

Ganti nilai warna dan semua `fontSize` di file yang tercantum. Jangan mengubah struktur komponen.

- [x] **Step 4: Uji visual**

Font scale 1.0, 1.3, 2.0; portrait + landscape; cockpit, inspector, settings, auth. Tidak boleh ada teks terpotong/overlap.

- [x] **Step 5: Test + lint + build**

Run: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`
Expected: PASS.

**Acceptance:** layar tidak lagi terasa “hitam pekat”; teks sekunder terbaca; tidak ada teks < 11sp; font scale 200% tidak memotong kontrol; screenshot sebelum/sesudah.

## Task H6: Reliability runtime action (URL ganda)

**Kenapa:** `runtimeAction` memakai `absoluteBase = conversation.conversationUrl` (yang sudah berisi `/api/conversations/{id}`), lalu menambahkan path `/api/conversations/{id}/{action}`. Hasilnya berpotensi:
`https://host/api/conversations/{id}/api/conversations/{id}/pause`.
Artinya tombol **Stop**, **Pause**, dan **Run** bisa 404.

**Files:**
- Modify: `app/src/main/java/dev/rollink/curhato/data/Api.kt`
- Test: `app/src/test/java/dev/rollink/curhato/RuntimeActionUrlTest.kt`
- Optional: `app/src/main/java/dev/rollink/curhato/data/SessionSocket.kt` (komentar konvensi URL)

**Interfaces:**
```kotlin
internal fun runtimeActionUrl(conversationUrl: String, conversationId: String, action: String): String
```
- `runtimeActionUrl("https://host/api/conversations/abc", "abc", "pause")` → `https://host/api/conversations/abc/pause`.
- Prefix runtime dipertahankan: `https://host/prefix/api/conversations/abc` → `https://host/prefix/api/conversations/abc/pause`.
- Trailing slash dinormalisasi.
- URL tanpa `/api/conversations/{id}` ditolak.

- [x] **Step 1: Tulis test URL yang gagal**

`RuntimeActionUrlTest`:
- tanpa prefix → tidak ada `/api/conversations/abc/api/conversations/abc`.
- dengan prefix → prefix tetap.
- trailing slash → satu slash.
- URL invalid → `IllegalArgumentException`.

Run: `./gradlew :app:testDebugUnitTest --tests "dev.rollink.curhato.RuntimeActionUrlTest"`
Expected: FAIL karena helper belum ada.

- [x] **Step 2: Implementasikan helper + gunakan di `runtimeAction`**

Bangun URL final sekali; jangan menggabungkan `conversationUrl` dengan path lengkap. Gunakan `Request.Builder().url(fullUrl)` atau helper request yang menerima URL absolut. Pertahankan header `Authorization` dan `X-Session-API-Key`.

- [x] **Step 3: Test + lint + build**

Run:
```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```
Expected: PASS.

- [x] **Step 4: Uji manual dengan percakapan RUNNING**

- Tekan **Stop** → agent berhenti, tidak ada 404.
- Pause → status paused; Run → status running.
- Periksa log/URL yang dikirim hanya satu `/api/conversations/{id}`.
- Ulangi setelah app background/foreground.

**Acceptance:** Stop/Pause/Run memakai URL tunggal yang benar; tidak ada 404; status runtime berubah; test URL lulus.

---

# Hotfix 0.3.2 — Render Image Messages

## Task H7: Tampilkan gambar di timeline

**Kenapa:** API sudah menerima `image_urls` (diverifikasi `200 success`), tetapi `contentText` mengubah image menjadi literal `[gambar]` dan `MessageItem` tidak punya field gambar. Gambar terkirim, hanya tidak pernah dirender.

**Files:**
- Modify: `data/Timeline.kt` — `MessageItem.images`, `contentImages`, parsing MessageEvent.
- Modify: `CurhatoViewModel.kt` — optimistic message membawa `images`.
- Modify: `ui/ConversationScreen.kt` — `MessageImage` dari data URI/HTTPS.
- Test: `TimelineImageTest.kt`.

- [x] `contentImages` mengekstrak `image_urls`.
- [x] Image-only message tidak dibuang.
- [x] Bubble merender gambar + placeholder jika gagal.
- [x] Optimistic preview dari `dataUri`.
- [x] 44 test, lint, signed APK 0.3.2.

**Acceptance:** pesan gambar tampil sebagai gambar, bukan `[gambar]`; teks + gambar bisa tampil bersama; gambar gagal menampilkan placeholder.

---

# Phase 0 — Stop the Bleeding (0.2.1)

## Task 1: Audit dan commit perbaikan gambar 0.2.1

**Files:**
- Modify: `app/src/main/java/dev/rollink/curhato/data/ImageAttach.kt`
- Test: `app/src/test/java/dev/rollink/curhato/ImageAttachTest.kt`
- Modify: `app/build.gradle.kts` (versionCode 5, versionName 0.2.1)

**Interfaces:**
- Consumes: `Context`, `Uri`.
- Produces: `ImageAttach.readDataUri(context: Context, uri: Uri): Result<String>`, `ImageAttach.preview(context: Context, uri: Uri): Bitmap?`, `ImageAttach.sampleSizeFor(width: Int, height: Int): Int`.

- [ ] **Step 1: Periksa status kerja**

Run: `git status --short`
Expected: hanya 3 file di atas yang berubah/baru.

- [ ] **Step 2: Review diff dan batas**

Run: `git --no-pager diff -- app/src/main/java/dev/rollink/curhato/data/ImageAttach.kt app/build.gradle.kts`
Expected: `inJustDecodeBounds` tidak lagi memakai hasil `decodeStream`; `MAX_SOURCE_BYTES = 25 * 1024 * 1024`; `MAX_BYTES = 3 * 1024 * 1024`; tidak ada izin storage baru di manifest.

- [ ] **Step 3: Jalankan unit test + lint**

Run: `./gradlew :app:testDebugUnitTest :app:lintDebug`
Expected: `tests=20 failures=0`, `BUILD SUCCESSFUL`.

- [ ] **Step 4: Commit perbaikan**

```bash
git add app/src/main/java/dev/rollink/curhato/data/ImageAttach.kt \
        app/src/test/java/dev/rollink/curhato/ImageAttachTest.kt \
        app/build.gradle.kts
git commit -m "fix(images): decode gallery images without false bounds failure"
```

- [ ] **Step 5: Jangan tag atau rilis dulu**

Expected: `git tag --points-at HEAD` kosong.

## Task 2: Instrumented test pembaca gambar

**Files:**
- Create: `app/src/androidTest/java/dev/rollink/curhato/ImageAttachInstrumentedTest.kt`

**Interfaces:**
- Consumes: `ImageAttach.readDataUri`, `ImageAttach.preview`, `ApplicationProvider.getApplicationContext<Context>()`.
- Produces: bukti bahwa file PNG valid menghasilkan data URI JPEG, file rusak menghasilkan pesan "Format gambar", dan gambar besar turun ke ≤ 1600 px.

- [ ] **Step 1: Tulis test yang gagal**

```kotlin
@RunWith(AndroidJUnit4::class)
class ImageAttachInstrumentedTest {
    @Test fun pngFileUriBecomesJpegDataUri()
    @Test fun invalidFileReturnsReadableError()
    @Test fun largeImageIsDownscaled()
}
```

Assertions:
- `pngFileUriBecomesJpegDataUri`: buat `Bitmap.createBitmap(64, 64, ARGB_8888)`, tulis PNG ke `context.cacheDir`, `Uri.fromFile(file)`, `readDataUri(...).getOrThrow()` dimulai `data:image/jpeg;base64,`; decode Base64; `BitmapFactory.decodeByteArray` tidak null.
- `invalidFileReturnsReadableError`: tulis `"bukan gambar"` ke `.png`; `result.isFailure`; pesan mengandung `"Format gambar"`.
- `largeImageIsDownscaled`: buat bitmap 2400×1800, tulis JPEG, baca, decode hasil; `max(width, height) <= 1600`.

- [ ] **Step 2: Jalankan test untuk melihat gagal**

Run: `./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=dev.rollink.curhato.ImageAttachInstrumentedTest`
Expected: FAIL karena test belum ada / implementasi belum lengkap.

- [ ] **Step 3: Lengkapi helper test**

Tambahkan helper `private fun writeBitmap(context: Context, name: String, width: Int, height: Int): Uri` dan `private fun decodeDataUri(dataUri: String): Bitmap` di file test yang sama. Jangan ubah kode produksi kecuali test menemukan bug.

- [ ] **Step 4: Jalankan ulang**

Run: `./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=dev.rollink.curhato.ImageAttachInstrumentedTest`
Expected: 3 tests PASS di perangkat/emulator.

- [ ] **Step 5: Commit**

```bash
git add app/src/androidTest/java/dev/rollink/curhato/ImageAttachInstrumentedTest.kt
git commit -m "test(images): cover file URIs, invalid bytes, and downscaling"
```

## Task 3: Photo Picker + attachment state yang bisa diuji

**Files:**
- Modify: `app/src/main/java/dev/rollink/curhato/ui/ConversationScreen.kt` (`ComposerBar`)
- Create: `app/src/main/java/dev/rollink/curhato/ui/ComposerDraft.kt`
- Test: `app/src/test/java/dev/rollink/curhato/ComposerDraftTest.kt`

**Interfaces:**
- Produces:
```kotlin
data class AttachmentDraft(val uri: String, val dataUri: String)
data class ComposerDraft(
    val text: String = "",
    val attachments: List<AttachmentDraft> = emptyList(),
    val processing: Boolean = false,
    val error: String? = null,
)
fun ComposerDraft.canSend(): Boolean
fun ComposerDraft.withAttachment(draft: AttachmentDraft): ComposerDraft
fun ComposerDraft.withoutAttachment(uri: String): ComposerDraft
fun ComposerDraft.cleared(): ComposerDraft
```
- Consumes: `ImageAttach.readDataUri`.

- [ ] **Step 1: Tulis test state yang gagal**

`ComposerDraftTest`:
- `canSend` false saat kosong, true saat ada teks, true saat ada gambar.
- `withAttachment` menolak gambar ke-5 (`attachments.size == 4`).
- `withoutAttachment` menghapus berdasarkan string `uri`.
- `cleared` mengosongkan teks, gambar, dan error.
- `processing = true` membuat `canSend` false.

- [ ] **Step 2: Jalankan test**

Run: `./gradlew :app:testDebugUnitTest --tests "dev.rollink.curhato.ComposerDraftTest"`
Expected: FAIL karena `ComposerDraft` belum ada.

- [ ] **Step 3: Implementasikan `ComposerDraft`**

Aturan: maks 4 gambar; `canSend = !processing && (text.isNotBlank() || attachments.isNotEmpty())`; `withAttachment` mengabaikan gambar ke-5; `cleared` mempertahankan `processing = false`.

- [ ] **Step 4: Ganti state di `ComposerBar`**

Gunakan `ComposerDraft` sebagai satu-satunya sumber state. Ganti `ActivityResultContracts.GetContent()` dengan `ActivityResultContracts.PickVisualMedia()` + `PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)`; saat URI diterima, set `processing = true`, panggil `ImageAttach.readDataUri`, lalu `withAttachment` atau isi `error`. Tampilkan `processing` di tombol kirim dan `error` di atas input.

- [ ] **Step 5: Jalankan unit test + lint**

Run: `./gradlew :app:testDebugUnitTest :app:lintDebug`
Expected: semua test PASS, lint bersih.

- [ ] **Step 6: Uji manual picker**

Matrix minimum: Android 8/13/15; JPG, PNG, HEIC; 1 gambar, 4 gambar, gambar ke-5 ditolak; batalkan picker; tolak izin; putar layar. Expected: tidak ada "Gambar tidak bisa dibaca" untuk file valid; preview muncul; tombol kirim aktif hanya saat valid.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/dev/rollink/curhato/ui/ComposerDraft.kt \
        app/src/main/java/dev/rollink/curhato/ui/ConversationScreen.kt \
        app/src/test/java/dev/rollink/curhato/ComposerDraftTest.kt
git commit -m "feat(composer): use photo picker and testable attachment state"
```

## Task 4: QA matrix dan rilis 0.2.1

**Files:**
- Create: `docs/qa/0.2.1-image-upload.md`
- Modify: `README.md` (changelog + link APK 0.2.1)
- Modify: `ROADMAP.md` (status 0.2.1)

- [ ] **Step 1: Tulis checklist QA**

Isi minimal: perangkat/OS, provider galeri, format, ukuran, hasil preview, hasil kirim, error yang muncul, screenshot. Kolom sign-off.

- [ ] **Step 2: Jalankan gate**

Run:
```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
./gradlew :app:assembleRelease
```
Expected: semua `BUILD SUCCESSFUL`; 20+ test lulus; lint bersih.

- [ ] **Step 3: Verifikasi APK**

Run:
```bash
sha256sum app/build/outputs/apk/release/app-release.apk
$ANDROID_HOME/build-tools/35.0.0/aapt2 dump badging app/build/outputs/apk/release/app-release.apk | grep package:
$ANDROID_HOME/build-tools/35.0.0/apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```
Expected: `versionCode='5' versionName='0.2.1'`; sertifikat `ce3ae2eb...`; SHA dicatat.

- [ ] **Step 4: Rilis**

Commit changelog, push `main`, buat GitHub release `v0.2.1`, upload APK, verifikasi unduhan SHA. Jangan rilis jika checklist punya P0/P1 terbuka.

- [ ] **Step 5: Umumkan batas**

README harus menyebut: upload gambar didukung; file non-gambar belum; raw terminal/PR approve masih API-blocked.

---

# Phase 1 — Trustworthy Core (0.3.x)

## Task 5: Error taxonomy + pesan manusiawi

**Files:**
- Create: `app/src/main/java/dev/rollink/curhato/data/AppError.kt`
- Test: `app/src/test/java/dev/rollink/curhato/AppErrorTest.kt`
- Modify: `CurhatoViewModel.kt` (`friendly`)

**Interfaces:**
```kotlin
sealed interface AppError {
    data class Network(val detail: String?) : AppError
    data class Auth(val detail: String?) : AppError
    data class RateLimit(val retryAfterSeconds: Int?) : AppError
    data class Validation(val detail: String) : AppError
    data class Server(val status: Int, val detail: String?) : AppError
    data class Unknown(val detail: String?) : AppError
}
fun Throwable.toAppError(): AppError
fun AppError.userMessage(): String
```

- [ ] **Step 1: Tulis test mapping**

Assertions: `ApiException(401)` → `Auth`; `403` → `Auth`; `429` → `RateLimit`; `IOException` → `Network`; `ApiException(500)` → `Server`; `IllegalArgumentException` → `Validation`; `SecurityException` → `Validation` dengan pesan izin.
- [ ] **Step 2: Jalankan test (FAIL)**
- [ ] **Step 3: Implementasikan mapping + pesan Indonesia**
- [ ] **Step 4: Ganti `friendly` agar memakai `toAppError().userMessage()`**
- [ ] **Step 5: Test + lint + commit**

## Task 6: Redaction dan crash log lokal

**Files:**
- Create: `app/src/main/java/dev/rollink/curhato/util/Redact.kt`
- Create: `app/src/main/java/dev/rollink/curhato/util/CrashLogger.kt`
- Test: `app/src/test/java/dev/rollink/curhato/RedactTest.kt`
- Modify: `CurhatoApplication.kt`

**Interfaces:**
```kotlin
fun redactToken(text: String, token: String?): String
fun redactHeaders(headers: Map<String, String>): Map<String, String>
fun installCrashLogger(context: Context)
```

- [ ] **Step 1: Test redaction** — token, `Authorization: Bearer ...`, `api_key`, `X-Session-API-Key` harus menjadi `***`.
- [ ] **Step 2: Test crash logger** — file dibuat di `filesDir/crashes`, isinya tidak memuat token.
- [ ] **Step 3: Implementasi + pasang di `CurhatoApplication.onCreate`**
- [ ] **Step 4: Test + lint + commit**

## Task 7: Real-time contract test + reconnect

**Files:**
- Create: `app/src/test/java/dev/rollink/curhato/LiveSocketTest.kt`
- Modify: `data/SessionSocket.kt` hanya jika test menemukan bug.

- [ ] **Step 1: Test contract (skipped tanpa env)**

Env: `OPENHANDS_API_KEY`, `OPENHANDS_TEST_CONVERSATION_ID`. Kirim pesan "Tes realtime: balas ok" lewat `OpenHandsApi.sendMessage`; buka `SessionSocket`; tunggu `item_started`/`delta`/`sync` maks 30 detik; kumpulkan event id; assert tidak ada duplikat.
- [ ] **Step 2: Jalankan manual** — `./gradlew :app:testDebugUnitTest --tests "dev.rollink.curhato.LiveSocketTest"` dengan env.
- [ ] **Step 3: Uji reconnect** — matikan jaringan 10 detik; socket harus kembali `LIVE`/`POLLING`, tidak ada event hilang.
- [ ] **Step 4: Catat bukti di `docs/qa/realtime.md`; commit**

## Task 8: Background/notification reliability

**Files:**
- Modify: `service/AgentService.kt`, `service/Notifications.kt`, `service/CatchUpWorker.kt`
- Test: `app/src/test/java/dev/rollink/curhato/CatchUpWorkerTest.kt` (WorkManager test harness)
- Modify: `SettingsSheet.kt` (penjelasan izin notifikasi)

- [ ] **Step 1: Test worker** — dengan `WorkManagerTestInitHelper`, worker tanpa token selesai `success`; dengan token palsu tidak crash.
- [ ] **Step 2: Implementasi rationale izin** — tampilkan penjelasan sebelum request; jika ditolak, tampilkan tombol "Buka pengaturan notifikasi".
- [ ] **Step 3: Uji background** — kirim prompt, kunci HP, tunggu agent selesai; notifikasi < 10 detik; tap membuka percakapan; Stop menghentikan agent.
- [ ] **Step 4: Commit**

---

# Phase 2 — Wow Feel (0.4.x)

## Task 9A: Theme modes + typography system (0.4.0)

**Kenapa:** Relief 0.3.1 hanya mengangkat warna dan ukuran font. Untuk benar-benar “wow”, Curhato butuh **System / Light / Dark** dan typography yang konsisten, bukan warna hardcoded per layar.

**Files:**
- Modify: `ui/Theme.kt` — `CurhatoPalette`, `LocalCurhatoPalette`, `DarkPalette`, `LightPalette`, `CurhatoTypography`.
- Modify: `ui/App.kt`, `MainActivity.kt`, `ui/SettingsSheet.kt`, `data/SecurePrefs.kt`.
- Modify: semua layar yang memakai `Obsidian`, `Mist`, `Glass`, `Hairline` langsung.
- Test: `ContrastTest.kt`, `ThemeModeTest.kt`.

**Interfaces:**
```kotlin
enum class ThemeMode { SYSTEM, LIGHT, DARK }
val LocalCurhatoPalette = staticCompositionLocalOf { DarkPalette }
@Composable fun CurhatoTheme(themeMode: ThemeMode, content: @Composable () -> Unit)
```
- Default `SYSTEM`; pilihan disimpan di `SecurePrefs.themeMode`.
- `LightPalette`: background `#F5F7FB`, surface `#FFFFFF`, text `#0B1020`, secondary `#46536B`, accent teal/violet versi lebih gelap untuk kontras.
- `CurhatoTypography`: body 15sp, bodySmall 13sp, label 12sp, code 12.5sp; semua ≥ 11sp.
- Settings: segmented control System/Light/Dark + preview singkat.
- Semua warna layar memakai `LocalCurhatoPalette.current`, bukan konstanta global.

- [ ] Test `ThemeMode` parsing/persistence.
- [ ] Test kontras dark & light.
- [ ] Ganti warna hardcoded di seluruh `ui/`.
- [ ] Screenshot light/dark/system, font scale 1.0/2.0.
- [ ] Commit.

**Acceptance:** pilihan tema bekerja dan tersimpan; light theme tidak sekadar invert; kontras AA; tidak ada warna hardcoded tersisa di layar utama.

## Task 9: Motion system + signature transition

**Files:**
- Create: `app/src/main/java/dev/rollink/curhato/ui/Motion.kt`
- Modify: `ui/Components.kt` (`ThinkingOrb`), `ui/App.kt`, `ui/ConversationScreen.kt`, `ui/ProvisioningScreen.kt`
- Test: `app/src/test/java/dev/rollink/curhato/MotionTest.kt`

**Interfaces:**
```kotlin
object Motion {
    fun duration(reducedMotion: Boolean, normalMs: Int): Int
    fun enterSpec(reducedMotion: Boolean): EnterTransition
    fun exitSpec(reducedMotion: Boolean): ExitTransition
}
```
- [ ] Test: reduced motion → duration 0; normal → nilai tetap.
- [ ] Implementasi token durasi/easing; orb bereaksi pada `item_started`, `delta`, `duplicate`, `error`.
- [ ] Signature: provisioning selesai → cockpit "terbuka" (scale/fade orb), bukan fade biasa.
- [ ] Uji 60 fps di perangkat; screenshot/video.
- [ ] Commit.

## Task 10: Adaptive inspector + empty/loading states

**Files:**
- Create: `ui/InspectorPane.kt`
- Modify: `ui/App.kt`, `ui/InspectorSheet.kt`, `ui/ConversationScreen.kt`
- [ ] Di lebar ≥ 840dp, inspector menjadi panel samping; di ponsel tetap sheet.
- [ ] Skeleton loading untuk daftar, timeline, file; empty state dengan aksi.
- [ ] Screenshot ponsel/tablet; commit.

## Task 11: Live widget + quick actions

**Files:**
- Modify: `widget/CurhatoWidgetProvider.kt`, `MainActivity.kt`, `service/AgentService.kt`
- [ ] Widget menampilkan status `RUNNING/PAUSED/DONE` dan judul aktif; update saat state berubah.
- [ ] Quick action: New Plan, New Code, Buka aktif.
- [ ] Test manual; commit.

---

# Phase 3 — Depth (0.5.x)

## Task 12: Attachment non-gambar (hanya jika API mendukung)

- [ ] Investigasi endpoint upload OpenHands; catat di `docs/api-capabilities.md`.
- [ ] Jika tidak ada: **stop**, jangan buat UI palsu; dokumentasikan sebagai blocked.
- [ ] Jika ada: upload file, tampilkan chip, kirim sebagai content part; test contract.

## Task 13: Terminal/command palette + PR

- [ ] Investigasi endpoint runtime untuk terminal; jika tidak ada, pertahankan "via agent" dan label jelas.
- [ ] PR: buka link; approve/merge hanya jika endpoint ada.
- [ ] Tambah command palette untuk aksi cepat (pause, resume, stop, share, inspector).
- [ ] Test + commit.

## Task 14: Diff/search/cost/risk

- [ ] Diff viewer dengan highlight per baris; search timeline; badge risiko; biaya per langkah.
- [ ] Screenshot + commit.

---

# Phase 4 — Reach (0.6.x)

## Task 15: Localization ID/EN penuh

- [ ] Pindahkan semua string user-facing ke `res/values/strings.xml`; buat `values-en/strings.xml`.
- [ ] Tambahkan pemilih bahasa di Settings (`AppCompatDelegate.setApplicationLocales`; tambah `androidx.appcompat:appcompat` bila belum ada).
- [ ] Script pemeriksa string hardcoded di `ui/`.
- [ ] Uji setiap layar di ID dan EN; commit.

## Task 16: Accessibility audit

- [ ] TalkBack: login, buat percakapan, kirim, buka inspector, stop.
- [ ] Target sentuh ≥ 48dp; kontras; font scale 200%; RTL.
- [ ] Perbaiki temuan; screenshot; commit.

## Task 17: Baseline profile + macrobenchmark

- [ ] Tambah modul `baselineprofile` + `androidx.baselineprofile` + `profileinstaller`.
- [ ] Generator `BaselineProfileGenerator`; macrobenchmark startup < 2s.
- [ ] Commit `baseline-prof.txt`; jalankan di CI manual.

---

# Phase 5 — Release Excellence

## Task 18: Quality gate dan rilis tanpa drama

**Files:**
- Modify: `.github/workflows/android.yml`, `.github/workflows/release.yml`
- Create: `docs/RELEASING.md`

- [ ] Job `quality`: unit test + lint + debug APK di setiap push.
- [ ] Job `instrumented`: manual (`workflow_dispatch`) dengan emulator + screenshot.
- [ ] Job `release`: manual, decode keystore dari secrets, build signed, verifikasi SHA, upload.
- [ ] Checklist rilis: versi, changelog, SHA, rollback, known issues.
- [ ] Commit.

---

## Execution Handoff

Plan ini **belum dieksekusi**. Setelah Anda review:

- Jika setuju, saya mulai dari **Task 1** dan berhenti di gate Phase 0 sebelum rilis 0.2.1.
- Jika ingin lebih agresif, saya bisa gabungkan Phase 0 + 1 dalam satu branch, tetapi tetap dengan gate test/lint/QA.
- Jika ingin fokus "wow" visual dulu, kita bisa pindahkan Task 9–10 ke depan, tetapi bug upload gambar tetap harus diperbaiki lebih dulu.
