# UI/UX Audit — 2026-12-01

Lingkup: seluruh `app/src/main/java/dev/rollink/curhato/ui/*` (Auth, Home, Launch, Provisioning, Conversation, Inspector, Settings, Components, CodeViews, Theme), `res/layout`, `res/values`, serta alur state di `CurhatoViewModel`/`ComposerDraft`.
Metode: pembacaan kode statis + build/lint nyata. Tidak ada emulator/perangkat, jadi perilaku visual dan TalkBack **belum diverifikasi** di perangkat.

## Temuan & perbaikan

| ID | Severity | Temuan | Bukti | Perbaikan |
|---|---|---|---|---|
| U1 | **High** | Kirim ganda menghilangkan pesan: tombol kirim tetap aktif saat `busy == "send"`, `submit()` langsung mengosongkan teks, lalu `vm.send` menolak karena masih sibuk | `ConversationScreen.kt:906,939`; `CurhatoViewModel.kt:584` | `canSend(sending)` + test `ComposerDraftTest` |
| U2 | **High** | Layar Provisioning tidak bisa di-scroll; pada layar kecil atau font besar tombol "Coba lagi"/"Kembali" terpotong | `ProvisioningScreen.kt:48-56,143` | `verticalScroll` + spacer tetap |
| U3 | Medium | Keyboard menutupi kolom cari file dan kolom perintah terminal di Inspector | `InspectorSheet.kt:66-73` | `imePadding()` |
| U4 | Medium | Tema terang: warna ANSI terminal tetap memakai nilai terang (mis. `#E8ECF8`) di atas permukaan putih → nyaris tak terbaca; garis grid latar juga putih | `data/Format.kt` (palet ANSI), `Components.kt:88-98` | `adaptAnsiColor()` + `AnsiThemeTest` (kontras ≥ 4,5), grid memakai `Mist` |
| U5 | Medium | Target sentuh di bawah 48dp: `SmallAction` 30dp, tombol salin 28-30dp, hapus lampiran 18dp, baris file ±30dp, tab inspector ±33dp, saran repo/branch ±33dp, header kartu aksi ±40dp | lihat diff | 48dp (lampiran 44dp) |
| U6 | Medium | Semantik pembaca layar: pilihan mode, chip mode, dan tab inspector tidak mengumumkan status terpilih | `HomeScreen.kt` (`ModeOption`), `SettingsSheet.kt` (`ModeChip`), `InspectorSheet.kt` (tab) | `selectable(...)` + `Role.RadioButton`/`Role.Tab` |
| U7 | Low | `InfoRow` memakai label selebar tetap 92dp → terpotong pada font scale besar | `InspectorSheet.kt:604-615` | label `weight(0.38f)` |
| U8 | Low | Campur bahasa pada teks yang dilihat pengguna: "Message the agent…", "shared", "protected", "Server default", "Launch agent", "ok" | beberapa file | "Tulis pesan ke agent…", "dibagikan", "terlindungi", "Default server", "Jalankan agent", "selesai" |
| U9 | Low | Hint composer menyebut `Ctrl+Enter` yang tidak relevan di perangkat sentuh | `ConversationScreen.kt:1064` | "Enter = baris baru · maks 4 gambar" |
| U10 | Low | Workspace tanpa file menampilkan area kosong tanpa penjelasan | `InspectorSheet.kt` FilesTab | `EmptyState("Workspace kosong")` |
| U11 | Low | Widget memakai string & warna hardcoded → 3 peringatan `HardcodedText` di lint | `res/layout/widget_curhato.xml` | pindah ke `strings.xml`/`colors.xml` |

Tidak diubah (dicatat):

| ID | Severity | Catatan |
|---|---|---|
| U12 | Info | `ConversationListPane` (tablet) belum punya pull-to-refresh maupun tombol hapus pencarian seperti versi ponsel |
| U13 | Info | File tree otomatis membuka semua folder; repo besar menghasilkan daftar panjang (lazy list, tidak crash) |
| U14 | Info | `DiffView` merender hingga 500 baris × 5 `Text` (±2.500 composable) → potensi jank pada diff besar |
| U15 | Info | Dialog ganti nama tidak memfokuskan kolom teks otomatis |

## Verifikasi

| Perintah | Hasil |
|---|---|
| `./gradlew :app:testDebugUnitTest` | **BUILD SUCCESSFUL** — 70 test, 0 gagal (69 offline + `LiveApiTest` opsional) |
| `./gradlew :app:lintDebug` | **BUILD SUCCESSFUL** — 0 error, 47 warning (GradleDependency, Overdraw, SmallSp, ObsoleteSdkInt, UseTomlInstead; `HardcodedText` widget sudah hilang) |
| `./gradlew :app:assembleDebug` | **BUILD SUCCESSFUL** — `versionName 0.7.2`, `versionCode 15` |
| `./gradlew :app:assembleRelease` | **BUILD SUCCESSFUL** — unsigned, karena `keystore.properties` tidak tersedia di lingkungan ini |

Bukti metadata APK (`aapt dump badging`): `package: name='rollink.curhato' versionCode='15' versionName='0.7.2'`; debug APK bertanda `application-debuggable`, release APK tidak.

## Belum diverifikasi

- Tampilan nyata di tema terang/gelap, font scale 1,3-2,0, dan RTL (hanya diuji lewat unit test kontras dan pembacaan kode).
- Perilaku TalkBack setelah `selectable`/`Role` ditambahkan.
- Alur app lock (biometric) — butuh perangkat dengan kredensial aktif.
- Jank `DiffView`/file tree pada data besar.
