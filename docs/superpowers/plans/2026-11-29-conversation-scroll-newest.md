# Conversation Scroll to Newest Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Saat percakapan dibuka, timeline langsung berada di pesan paling baru; saat pengguna membaca pesan lama, event baru tidak menggeser layar dan muncul tombol “Pesan baru ↓”.

**Architecture:** Pisahkan kebijakan scroll ke fungsi murni yang bisa diuji (`TimelineWindow`, `isNearBottom`), lalu hubungkan ke `LazyListState` di `ConversationScreen`. Initial open memakai `scrollToItem` instan; auto-follow hanya saat near-bottom; selain itu tampilkan pill.

**Tech Stack:** Kotlin, Jetpack Compose, `LazyListState`, `snapshotFlow`/`derivedStateOf`, JUnit4.

**Spec:** Pilihan pengguna **A** (2026-11-29) · kode `ConversationScreen.kt` saat ini · bug “Running” ganda di header/kartu · banner Offline palsu di Home.

## Global Constraints

- `minSdk 26`, `compileSdk/targetSdk 35`; tidak menambah dependency baru.
- Timeline tetap ascending: item terakhir = pesan paling baru.
- Initial open **instan**, tanpa animasi dari atas.
- Saat pengguna jauh dari bawah: **jangan** auto-scroll; tampilkan pill “Pesan baru ↓”.
- Saat pengguna near-bottom atau mengirim pesan sendiri: ikut ke bawah.
- `loadOlder()` (prepend) tidak boleh memicu pill atau lompatan.
- Scroll state di-reset per `conversation.id`, tetapi bertahan saat rotasi.
- Tidak mengubah format event, API, atau urutan timeline.
- Test offline harus lulus; build signed; rilis patch **0.3.3** (versionCode 9).

## Review Focus

1. **Buka percakapan dengan cache + network merge** — harus langsung di bawah, tidak beranimasi dari atas dua kali.
2. **Pengguna membaca pesan lama saat event baru masuk** — posisi tidak boleh bergeser; pill muncul.
3. **`hasOlder` + streaming + spacer** — index item terakhir harus benar; jangan berhenti satu item sebelum bawah.
4. **Rotasi / process death / ganti percakapan** — posisi per percakapan benar; tidak memakai state percakapan lama.
5. **Empty / satu pesan / loading** — tidak crash, tidak scroll ke index invalid.

---

## Task 0: Sinkronkan status online/offline di Home

**Kenapa:** `UiState.offline` bisa tetap `true` setelah percakapan berhasil dimuat, karena `loadConversations()` sukses tidak pernah mengubahnya. Sementara pill Home selalu `Pill("online", ...)` hardcoded. Hasilnya banner “Offline” dan pill “online” tampil bersamaan.

**Files:**
- Modify: `app/src/main/java/dev/rollink/curhato/CurhatoViewModel.kt` (`loadConversations`)
- Modify: `app/src/main/java/dev/rollink/curhato/ui/HomeScreen.kt` (pill status)
- Test: `app/src/test/java/dev/rollink/curhato/HomeStatusTest.kt`

**Interfaces:**
```kotlin
internal fun homeConnectionLabel(offline: Boolean): String
```
- `true` → `"offline"`, `false` → `"online"`.

- [ ] **Step 1: Tulis test label**

`HomeStatusTest`: `homeConnectionLabel(true) == "offline"`; `homeConnectionLabel(false) == "online"`.

Run: `./gradlew :app:testDebugUnitTest --tests "dev.rollink.curhato.HomeStatusTest"`
Expected: FAIL karena helper belum ada.

- [ ] **Step 2: Bersihkan flag saat sukses**

Di `loadConversations()` sukses, tambahkan `offline = false` pada `_state.update`.

Di catch:
```kotlin
val mapped = e.toAppError()
_state.update {
    it.copy(
        conversationsLoading = false,
        offline = mapped is AppError.Network,
        error = mapped.userMessage(),
    )
}
```
Jangan set `offline = true` untuk 401/429/5xx; itu bukan “offline”.

- [ ] **Step 3: Pakai label di Home**

Ganti:
```kotlin
Pill("online", AuroraTeal, dot = true)
```
dengan:
```kotlin
Pill(
    homeConnectionLabel(state.offline),
    if (state.offline) AuroraRose else AuroraTeal,
    dot = true,
)
```

- [ ] **Step 4: Test + commit**

Run: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`
Expected: PASS.

```bash
git add app/src/main/java/dev/rollink/curhato/CurhatoViewModel.kt         app/src/main/java/dev/rollink/curhato/ui/HomeScreen.kt         app/src/test/java/dev/rollink/curhato/HomeStatusTest.kt
git commit -m "fix(home): clear stale offline flag and reflect connection state"
```

## Task 1: Hilangkan “Running” ganda di header dan kartu Home

**Files:**
- Modify: `app/src/main/java/dev/rollink/curhato/ui/ConversationScreen.kt` (header status row)
- Modify: `app/src/main/java/dev/rollink/curhato/ui/HomeScreen.kt` (`ConversationRow`)
- Test: `app/src/test/java/dev/rollink/curhato/StatusPillTest.kt`

**Interfaces:**
```kotlin
internal fun shouldShowSandboxPill(sandbox: String?, execution: String?): Boolean
```
- `true` hanya jika label sandbox tidak kosong dan berbeda dari label execution.
- `Running` + `Running` → `false`.
- `PAUSED` + `RUNNING` → `true`.
- `RUNNING` + `FINISHED` → `true`.

- [ ] **Step 1: Tulis test yang gagal**

`StatusPillTest`:
- `shouldShowSandboxPill("RUNNING", "RUNNING")` false.
- `shouldShowSandboxPill("PAUSED", "RUNNING")` true.
- `shouldShowSandboxPill("RUNNING", "FINISHED")` true.
- `shouldShowSandboxPill(null, "RUNNING")` false.

- [ ] **Step 2: Jalankan test**

Run: `./gradlew :app:testDebugUnitTest --tests "dev.rollink.curhato.StatusPillTest"`
Expected: FAIL karena helper belum ada.

- [ ] **Step 3: Implementasikan helper + pakai di header dan kartu**

Tambahkan helper di `ConversationScreen.kt` (atau `ui/StatusPills.kt`). Di header:
```kotlin
if (shouldShowSandboxPill(state.sandbox, state.execution)) {
    Pill(humanStatus(state.sandbox), statusColor(state.sandbox), dot = true)
    Spacer(Modifier.width(5.dp))
}
Pill(humanStatus(state.execution), statusColor(state.execution))
```
Di `HomeScreen.ConversationRow`, lakukan hal yang sama dengan `conversation.sandboxStatus` dan `status`:
```kotlin
if (shouldShowSandboxPill(conversation.sandboxStatus, status)) {
    Pill(humanStatus(conversation.sandboxStatus), statusColor(conversation.sandboxStatus), dot = true)
    Spacer(Modifier.width(5.dp))
}
Pill(humanStatus(status), statusColor(status))
```
Jangan mengubah urutan pill lain (`langkah`, mode, biaya, live).

- [ ] **Step 4: Test + commit**

Run: `./gradlew :app:testDebugUnitTest --tests "dev.rollink.curhato.StatusPillTest"`
Expected: PASS.

```bash
git add app/src/main/java/dev/rollink/curhato/ui/ConversationScreen.kt \
        app/src/test/java/dev/rollink/curhato/StatusPillTest.kt
git commit -m "fix(header): hide duplicate sandbox status pill"
```

---

## Task 2: Kebijakan index & near-bottom yang bisa diuji

**Files:**
- Create: `app/src/main/java/dev/rollink/curhato/ui/ConversationScroll.kt`
- Test: `app/src/test/java/dev/rollink/curhato/ConversationScrollTest.kt`

**Interfaces:**
```kotlin
data class TimelineWindow(
    val hasOlder: Boolean,
    val itemCount: Int,
    val streaming: Boolean,
) {
    val lastItemIndex: Int
}

fun isNearBottom(
    lastVisibleIndex: Int,
    totalItems: Int,
    threshold: Int = 2,
): Boolean
```

**Aturan index** (LazyColumn):
- item `Muat event lebih awal` = 1 jika `hasOlder`.
- item timeline = `itemCount`.
- item streaming = 1 jika `streaming`.
- item spacer bawah = 1.
- `lastItemIndex = (if (hasOlder) 1 else 0) + itemCount + (if (streaming) 1 else 0) + 1 - 1`.
- `itemCount == 0` → `lastItemIndex = 0`.

- [ ] **Step 1: Tulis test yang gagal**

`ConversationScrollTest`:
- `TimelineWindow(false, 3, false).lastItemIndex == 3`.
- `TimelineWindow(true, 3, false).lastItemIndex == 4`.
- `TimelineWindow(true, 3, true).lastItemIndex == 5`.
- `TimelineWindow(false, 0, false).lastItemIndex == 0`.
- `isNearBottom(8, 10)` true; `isNearBottom(5, 10)` false; `isNearBottom(7, 10)` true dengan threshold 2.

- [ ] **Step 2: Jalankan test**

Run: `./gradlew :app:testDebugUnitTest --tests "dev.rollink.curhato.ConversationScrollTest"`
Expected: FAIL karena file belum ada.

- [ ] **Step 3: Implementasikan `ConversationScroll.kt`**

Hanya data class + dua fungsi murni. Tidak ada akses Compose/Android.

- [ ] **Step 4: Test + commit**

Run: `./gradlew :app:testDebugUnitTest --tests "dev.rollink.curhato.ConversationScrollTest"`
Expected: PASS.

```bash
git add app/src/main/java/dev/rollink/curhato/ui/ConversationScroll.kt \
        app/src/test/java/dev/rollink/curhato/ConversationScrollTest.kt
git commit -m "feat(scroll): add testable timeline window policy"
```

---

## Task 3: Initial jump instan + auto-follow near-bottom

**Files:**
- Modify: `app/src/main/java/dev/rollink/curhato/ui/ConversationScreen.kt`

**Interfaces:**
- Consumes: `TimelineWindow`, `isNearBottom`.
- Produces: `listState`, `initialJumpDone`, `hasNewMessages`, `lastItemId`.

**State:**
```kotlin
val listState = rememberSaveable(active.id, saver = LazyListState.Saver) { LazyListState() }
var initialJumpDone by rememberSaveable(active.id) { mutableStateOf(false) }
var hasNewMessages by rememberSaveable(active.id) { mutableStateOf(false) }
var lastItemId by remember(active.id) { mutableStateOf<String?>(null) }
```

- [ ] **Step 1: Ganti `rememberLazyListState()`**

Gunakan `rememberSaveable(active.id, saver = LazyListState.Saver)`. Pastikan ganti percakapan menghasilkan state baru, tetapi rotasi mempertahankan posisi.

- [ ] **Step 2: Ganti `LaunchedEffect` scroll**

Hapus efek lama:
```kotlin
LaunchedEffect(state.timeline.size, state.streamingText.length) {
    val target = state.timeline.size + if (state.streamingText.isNotBlank()) 1 else 0
    if (target > 0) listState.animateScrollToItem(target - 1)
}
```

Ganti dengan logika:
1. `val window = TimelineWindow(state.hasOlder, state.timeline.size, state.streamingText.isNotBlank())`.
2. Jika `state.timeline.isEmpty()` → return.
3. `val lastId = state.timeline.lastOrNull()?.id`.
4. Jika `!initialJumpDone`:
   - `listState.scrollToItem(window.lastItemIndex)` (instan).
   - `initialJumpDone = true`; `lastItemId = lastId`; return.
5. `val appended = lastId != null && lastId != lastItemId`.
6. `val streamingChanged = state.streamingText.isNotBlank()` (effect keyed on length).
7. Jika `appended || streamingChanged`:
   - `val near = isNearBottom(listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0, listState.layoutInfo.totalItemsCount)`.
   - Jika `near` → `listState.animateScrollToItem(window.lastItemIndex)`; `hasNewMessages = false`.
   - Jika tidak → `hasNewMessages = true`.
8. `lastItemId = lastId`.

- [ ] **Step 3: Jangan auto-scroll saat prepend**

Pastikan `loadOlder()` tidak memicu `hasNewMessages`: `lastId` tetap sama saat item lama ditambahkan di atas. Jika `hasOlder` berubah tetapi `lastId` sama, jangan scroll.

- [ ] **Step 4: Test + build**

Run:
```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/dev/rollink/curhato/ui/ConversationScreen.kt
git commit -m "feat(scroll): jump to newest on open and follow near bottom"
```

---

## Task 4: Pill “Pesan baru ↓”

**Files:**
- Modify: `app/src/main/java/dev/rollink/curhato/ui/ConversationScreen.kt`

- [ ] **Step 1: Tambahkan overlay pill**

Di `Box` timeline, di atas `LazyColumn`:
```kotlin
AnimatedVisibility(
    visible = hasNewMessages,
    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
) {
    Button(
        onClick = {
            scope.launch {
                listState.animateScrollToItem(window.lastItemIndex)
                hasNewMessages = false
            }
        },
        colors = ButtonDefaults.buttonColors(containerColor = AuroraTeal, contentColor = Obsidian),
    ) {
        Icon(Icons.Outlined.ArrowDownward, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Pesan baru", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
```
- Content description aksesibilitas: “Pesan baru, lompat ke bawah”.
- Pill tidak boleh menutupi composer; letakkan di dalam area timeline dengan padding bawah.

- [ ] **Step 2: Clear pill saat pengguna kembali ke bawah**

```kotlin
LaunchedEffect(listState) {
    snapshotFlow {
        val info = listState.layoutInfo
        isNearBottom(info.visibleItemsInfo.lastOrNull()?.index ?: 0, info.totalItemsCount)
    }.collect { near -> if (near) hasNewMessages = false }
}
```

- [ ] **Step 3: Test + commit**

Run: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`
Expected: PASS.

```bash
git add app/src/main/java/dev/rollink/curhato/ui/ConversationScreen.kt
git commit -m "feat(scroll): show new messages pill when reading older"
```

---

## Task 5: Kirim pesan sendiri selalu ke bawah

**Files:**
- Modify: `app/src/main/java/dev/rollink/curhato/ui/ConversationScreen.kt`

- [ ] **Step 1: Tambahkan flag force-scroll**

```kotlin
var forceScroll by remember { mutableStateOf(false) }
```
Di `ComposerBar`:
```kotlin
onSend = { text, images ->
    forceScroll = true
    vm.send(text, images)
}
```
Di efek scroll, sebelum logika `appended`:
```kotlin
if (forceScroll) {
    listState.animateScrollToItem(window.lastItemIndex)
    hasNewMessages = false
    forceScroll = false
    lastItemId = lastId
    return@LaunchedEffect
}
```
- Berlaku untuk teks dan gambar.

- [ ] **Step 2: Test + commit**

Run: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`
Expected: PASS.

```bash
git add app/src/main/java/dev/rollink/curhato/ui/ConversationScreen.kt
git commit -m "feat(scroll): force bottom after sending a message"
```

---

## Task 6: QA matrix scroll

**Files:**
- Create: `docs/qa/conversation-scroll.md`

- [ ] **Step 1: Tulis checklist**

Matrix:
0. Home sukses load → banner Offline hilang, pill `online`; mode airplane → banner Offline + pill `offline`.
0b. Kartu Home dan header percakapan tidak menampilkan dua pill “Running”.
1. Buka percakapan 100+ event → langsung di pesan terbaru, tanpa animasi dari atas.
2. Buka dari cache lalu network merge → tetap di bawah.
3. Scroll ke atas 10 layar → event baru masuk → posisi tetap, pill muncul.
4. Tap pill → ke bawah, pill hilang.
5. Di bawah → event baru → auto-follow.
6. Kirim teks saat di atas → langsung ke bawah.
7. Kirim gambar saat di atas → langsung ke bawah dan gambar tampil.
8. Tap “Muat event lebih awal” → posisi tidak melompat, pill tidak muncul.
9. Rotasi → posisi bertahan.
10. Ganti percakapan lalu kembali → posisi percakapan masing-masing benar.
11. Deep link/notifikasi → langsung ke pesan terbaru.
12. Percakapan kosong / satu pesan → tidak crash.

- [ ] **Step 2: Jalankan QA + catat hasil**

- [ ] **Step 3: Commit checklist**

```bash
git add docs/qa/conversation-scroll.md
git commit -m "docs: add conversation scroll QA matrix"
```

---

## Task 7: Rilis 0.3.3

**Files:**
- Modify: `app/build.gradle.kts` (`versionCode = 9`, `versionName = "0.3.3"`)
- Modify: `README.md`, `ROADMAP.md`, `AGENTS.md`

- [ ] **Step 1: Bump versi**
- [ ] **Step 2: Test + lint + build**

Run:
```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
./gradlew :app:assembleRelease
```
Expected: PASS; APK signed.

- [ ] **Step 3: Verifikasi APK**

Run:
```bash
sha256sum app/build/outputs/apk/release/app-release.apk
$ANDROID_HOME/build-tools/35.0.0/aapt2 dump badging app/build/outputs/apk/release/app-release.apk | grep package:
$ANDROID_HOME/build-tools/35.0.0/apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```
Expected: `versionCode='9' versionName='0.3.3'`; sertifikat `ce3ae2eb...`.

- [ ] **Step 4: Rilis + CI**

Commit, push `main`, buat release `v0.3.3`, upload APK, verifikasi SHA, pastikan CI hijau.

**Acceptance:** semua QA scroll lulus; pill hanya muncul saat jauh dari bawah; initial open instan; tidak ada “Running” ganda; banner Offline tidak muncul saat koneksi sukses.

---

## Execution Handoff

Plan ini **belum dieksekusi**. Setelah review:

- **Native** — saya kerjakan Task 1–7 langsung, karena semuanya di satu layar dan saling terkait.
- **Subagent-driven** — tiap task diimplementasikan dan direview terpisah; lebih ketat, lebih lambat.

Rekomendasi: **Native**, lalu satu review akhir sebelum rilis 0.3.3.
