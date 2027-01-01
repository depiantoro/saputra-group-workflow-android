# WORKFLOW — Enterprise Workforce & Operations Management System (Android Native)

Proyek Android Native (**Kotlin + Jetpack Compose + Material 3 + Room + DataStore + WorkManager + ML Kit OCR**) berdasarkan **Blueprint Final v1.0** dengan arsitektur **Hybrid Offline–Online**.

> **Status saat ini:** Android APK dibangun melalui GitHub Actions, dengan unit test dan assemble dijalankan pada CI. APK bukan bagian dari source tree; build sukses membuktikan kompilasi dan test unit, bukan pengujian runtime pada perangkat. Perubahan lokal yang belum masuk ke commit/build Actions belum tersedia di APK.

## Login & Mode Offline

Login memerlukan akun Supabase aktif dan koneksi internet. Seed Room hanya membuat data organisasi/divisi/template; **tidak ada akun demo lokal atau kata sandi `demo1234`**. Setelah berhasil login, catatan produksi dan transaksi keuangan disimpan lokal saat offline lalu disinkronkan ketika koneksi tersedia. Login ulang tetap memerlukan internet.

## Struktur Utama

- `gradle/libs.versions.toml` — Version catalog kompatibel (`AGP 8.7.3`, `Kotlin 2.0.21`, `KSP 2.0.21-1.0.27`, `Compose BOM 2025.01.00`, `Room 2.6.1`, `ML Kit 16.0.1`).
- `core/designsystem/` — `BrandTokens.kt` (token warna terpusat untuk ekstraksi logo final), `Theme.kt` (Light & Dark, 4dp grid), `Components.kt` (16 komponen reusable).
- `core/security/` — `PasswordHasher.kt`, `PermissionEngine.kt` (RBAC 4 peran + immutable approved report), `SessionManager.kt` (DataStore + expiry 12 jam).
- `core/database/` — `WorkflowEntities.kt` (22 tabel Room), `WorkflowDaos.kt`, `WorkflowDatabase.kt` dengan migrasi lokal.
- `core/ocr/` — `OcrTextRecognizer.kt` (Google ML Kit Latin bundled offline-first + `OcrFieldMapper`).
- `core/sync/` — `SyncWorker.kt` (WorkManager mengirim antrean laporan kerja, produksi, dan transaksi keuangan ke Supabase).
- `ui/` — Navigasi, laporan kerja, produksi per produk/shift, keuangan, dan layar operasional lainnya.
- `app/src/test/` — `PermissionAndSyncUnitTest.kt`.
- `.github/workflows/build-android-apk.yml` — Build CI otomatis di GitHub Actions (`ubuntu-latest`, Java 17, Android SDK 35, Gradle 8.10.2).

## Produksi & Laporan Keuangan

- Catatan produksi mencakup produk, shift, tanggal, target, hasil baik, reject, pemakaian bahan, dan biaya. Input disimpan di Room saat offline lalu masuk antrean sinkronisasi.
- Terapkan migration Supabase terbaru dan deploy Edge Function `production` agar catatan dapat dibagikan antarperangkat. Ikuti `supabase/README.md`.
- Keuangan menyediakan ringkasan pemasukan, pengeluaran, saldo bersih per bulan, dan ekspor CSV. Transaksi juga tersimpan lokal dan menunggu sinkronisasi; biaya produksi pada catatan shift tidak otomatis dibukukan ke pengeluaran agar tidak tercatat ganda.
- Lakukan build ulang setelah backend baru di-deploy dan uji login serta sinkronisasi pada akun/perangkat nyata sebelum penggunaan produksi.

## Buku Panduan Pengguna

Lihat [buku panduan PDF](PANDUAN_PENGGUNA.pdf) atau [versi Markdown](PANDUAN_PENGGUNA.md) untuk panduan login, hak akses, pekerjaan, laporan, produksi per shift, keuangan, sinkronisasi, dan batasan build saat ini.

## Cara Mengganti Logo & Warna Merek Final

1. Unggah/ganti ikon di `app/src/main/res/drawable/ic_launcher_workflow.xml` (atau `mipmap-*` launcher icon).
2. Perbarui konstanta nama dan warna di `BrandTokens.kt` — perubahan otomatis diterapkan ke seluruh layar Light & Dark mode.

## Cara Build APK (Gratis Rp0 via GitHub Actions)

1. Push folder `workflow-android/` ini ke repository GitHub.
2. Buka tab **Actions** → **Build ProductionKu Android APK** → klik **Run workflow**.
3. Setelah selesai, unduh artifact **`productionku-android-debug`** (`ProductionKu.apk`).

## Catatan Keamanan & Tahap Selanjutnya

- Sinkronisasi produksi memerlukan migration dan Edge Function Supabase `production`; transaksi keuangan memerlukan function `finance`. Terapkan backend sebelum merilis APK baru.
- Validasi RBAC di klien adalah lapisan UX; pada Fase 6 backend **wajib** memvalidasi ulang seluruh izin di server.
