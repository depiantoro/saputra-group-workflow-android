# WORKFLOW — Enterprise Workforce & Operations Management System (Android Native)

Proyek Android Native (**Kotlin + Jetpack Compose + Material 3 + Room + DataStore + WorkManager + ML Kit OCR**) berdasarkan **Blueprint Final v1.0** dengan arsitektur **Hybrid Offline–Online**.

> **Status saat ini:** Source code fondasi + 28 layar + 16 komponen reusable + 20 tabel Room + unit test + workflow CI native sudah selesai ditulis. **APK belum dikompilasi/diuji** karena perangkat lokal ini belum memiliki JDK, Gradle, atau Android SDK — silakan bangun lewat **GitHub Actions** (Rp0) atau **Android Studio**.

## Akun Uji Lokal (Seeded via Room + PBKDF2-HMAC-SHA256)

Kata sandi untuk seluruh akun demo lokal: `demo1234` (disimpan sebagai hash PBKDF2 dengan salt acak, bukan teks biasa). **Wajib diganti sebelum produksi.**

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

- Android terhubung ke Supabase Auth dan REST untuk login serta sinkronisasi laporan.
- Kartu analisa AI pemilik memanggil Edge Function `ringkas-laporan` menggunakan access token sesi pengguna.
- Gunakan publishable key Supabase di aplikasi; jangan menanamkan service role key atau rahasia layanan apa pun.
- Validasi RBAC di klien adalah lapisan UX; seluruh endpoint Supabase tetap wajib dilindungi RLS dan kebijakan peran server.
