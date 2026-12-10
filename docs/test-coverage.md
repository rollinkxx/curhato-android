# Cakupan pengujian Curhato

Workflow `.github/workflows/coverage.yml` menghasilkan laporan JaCoCo terpisah:

1. **JVM/Robolectric unit coverage** melalui `:app:createDebugUnitTestCoverageReport`.
2. **Android instrumented coverage** melalui `:app:createDebugAndroidTestCoverageReport` pada emulator API 35.

Laporan HTML/XML diunggah sebagai artifact selama 14 hari:

- `curhato-unit-coverage`
- `curhato-android-coverage`

Coverage hanya diaktifkan pada build type `debug`; release tidak diinstrumentasi. `LiveApiTest` dan `LoginE2ETest` tetap dapat dilewati jika token layanan yang diperlukan tidak tersedia.

## Batas interpretasi

- Coverage menunjukkan bagian kode yang dieksekusi, bukan jaminan perilaku benar.
- Unit dan instrumented coverage dilaporkan terpisah.
- Belum ditetapkan ambang persentase sebagai gate merge; baseline perlu dikumpulkan dan ditinjau terlebih dahulu.
- Endpoint OpenHands dan kualitas layanan eksternal memerlukan contract/integration test tersendiri; coverage tidak menggantikan tes tersebut.

Dokumentasi resmi AGP: https://developer.android.com/studio/test/coverage-report
