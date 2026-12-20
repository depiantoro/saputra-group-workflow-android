# WORKFLOW — Enterprise Workforce & Operations Management System (Android Native)

Proyek Android Native (**Kotlin + Jetpack Compose + Material 3 + Room + DataStore + WorkManager + ML Kit OCR**) berdasarkan **Blueprint Final v1.0** dengan arsitektur **Hybrid Offline–Online**.

> **Status saat ini (20 Desember 2026):** APK debug berhasil dibangun melalui GitHub Actions dan dapat dipakai untuk uji lokal/offline. Build ini bukan rilis produksi: autentikasi multiuser, integrasi Supabase, sinkronisasi data bisnis dua arah, backup/restore penuh, serta release signing dan tes perangkat nyata masih belum selesai.

## Akun Uji Lokal — Debug APK Saja

Build debug mengisi akun demo lokal berikut dengan password `demo1234` (hash PBKDF2 dengan salt acak). Akun ini hanya untuk pengujian offline; build release menolak akun `@workflow.local` dan tidak menyediakan onboarding produksi.

- **Owner:** `owner@workflow.local`
- **Admin:** `admin@workflow.local`
- **Supervisor:** `supervisor@workflow.local`
- **Karyawan:** `karyawan@workflow.local`

## Struktur Utama

- `gradle/libs.versions.toml` — Version catalog kompatibel (`AGP 8.7.3`, `Kotlin 2.0.21`, `KSP 2.0.21-1.0.27`, `Compose BOM 2025.01.00`, `Room 2.6.1`, `ML Kit 16.0.1`).
- `core/designsystem/` — `BrandTokens.kt` (token warna terpusat untuk ekstraksi logo final), `Theme.kt` (Light & Dark, 4dp grid), `Components.kt` (16 komponen reusable).
- `core/security/` — `PasswordHasher.kt`, `PermissionEngine.kt` (RBAC 4 peran + immutable approved report), `SessionManager.kt` (DataStore + expiry 12 jam).
- `core/database/` — `WorkflowEntities.kt` (20 tabel multi-tenant dengan `organizationId`, UUID, `version`), `WorkflowDaos.kt`, `WorkflowDatabase.kt`.
- `core/ocr/` — `OcrTextRecognizer.kt` (Google ML Kit Latin bundled offline-first + `OcrFieldMapper`).
- `core/sync/` — `SyncWorker.kt` (WorkManager idempotent sync worker; menandai antrean `PENDING` sampai backend FastAPI dihubungkan pada Fase 6+).
- `ui/` — Navigasi dan implementasi 28 layar (`AUTH-01..03`, `DASH-01..04`, `TASK-01..05`, `TEAM-01..03`, `REPORT-01..06`, `ANALYTIC-01`, `NOTIF-01`, `SET-01..02`, `SYNC-01`, `AUDIT-01`).
- `app/src/test/` — `PermissionAndSyncUnitTest.kt`.
- `.github/workflows/build-android-apk.yml` — Build CI otomatis di GitHub Actions (`ubuntu-latest`, Java 17, Android SDK 35, Gradle 8.10.2).

## Cara Mengganti Logo & Warna Merek Final

1. Unggah/ganti ikon di `app/src/main/res/drawable/ic_launcher_workflow.xml` (atau `mipmap-*` launcher icon).
2. Perbarui konstanta nama dan warna di `BrandTokens.kt` — perubahan otomatis diterapkan ke seluruh layar Light & Dark mode.

## Cara Build APK (Gratis Rp0 via GitHub Actions)

1. Push folder `workflow-android/` ini ke repository GitHub.
2. Buka tab **Actions** → **Build Native Android APK (WORKFLOW)** → klik **Run workflow**.
3. Setelah selesai, unduh artifact **`workflow-ops-android-debug`** (`app-debug.apk`).

## Catatan Keamanan & Tahap Selanjutnya

- `SyncWorker` akan membiarkan item lokal tertunda bila backend/token belum dikonfigurasi. Endpoint backend saat ini belum menerapkan payload ke tabel bisnis; item tersebut tidak boleh dianggap tersinkron.
- Validasi RBAC di klien adalah lapisan UX; pada Fase 6 backend **wajib** memvalidasi ulang seluruh izin di server.
- Jangan memasang build debug sebagai APK operasional karyawan atau memasukkan secret Supabase ke aplikasi Android.
