# Kompatibilitas Android Curhato

Workflow `.github/workflows/device-matrix.yml` menjalankan instrumented tests pada emulator API 26, 29, dan 35 dengan runner `ubuntu-24.04` dan KVM.

- Pemicu: manual atau mingguan.
- Satu job per API level; kegagalan satu level tidak membatalkan level lain.
- `OH_TEST_TOKEN` bersifat opsional; tes live/login yang membutuhkannya akan melewati skenario sesuai guard di test.
- Laporan setiap API disimpan sebagai artifact terpisah selama 14 hari.

Matriks emulator ini menguji perbedaan level Android, tetapi bukan bukti kompatibilitas semua perangkat atau OEM fisik. Tes perangkat nyata tetap perlu dilakukan terpisah.
