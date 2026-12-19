# Audit Tahap 1 — Saputra Grup Production 2.0

**Status:** audit selesai; baseline tes yang tersedia lulus. Repo belum siap untuk produksi. Implementasi tahap berikutnya harus menangani temuan risiko tinggi di bawah sebelum ada rilis produksi.

**Snapshot audit:** branch `development/prod-2-audit`, basis commit `5462247` pada `main`, tanggal 20 Desember 2026. Audit memeriksa 77 file sumber dan konfigurasi di luar direktori build dan `.git`.

## Ringkasan kondisi saat ini

Proyek yang ada adalah aplikasi Android Kotlin native dengan Jetpack Compose, Room, DataStore, WorkManager, CameraX, dan ML Kit Text Recognition offline. UI memuat alur masuk, dashboard berbasis peran, pekerjaan, tim, laporan, OCR, analitik ringkas, notifikasi, pengaturan, kontrol akses, status sinkronisasi, dan audit log.

Backend adalah FastAPI dengan model SQLAlchemy yang mencerminkan 20 entitas lokal dan dapat memakai PostgreSQL. Backend saat ini bukan integrasi Supabase: tidak ada Supabase Auth, migrasi Supabase, atau Row Level Security. API memiliki endpoint masuk, profil, pekerjaan, laporan, review laporan, sinkronisasi batch, analitik, audit log, dan ekspor backup.

Aplikasi dapat digunakan lokal dengan data demo. Sinkronisasi belum menjadi sinkronisasi multi-perangkat dua arah. Forecasting dan integrasi Gemini belum ditemukan dalam implementasi. OCR berjalan melalui ML Kit native, bukan Tesseract.js.

## Peta fitur dan modul

| Area | Implementasi yang ditemukan | Batas kondisi saat audit |
|---|---|---|
| Android UI | Jetpack Compose; file layar auth, dashboard, task, team, report, dan system | Alur tersedia sebagai fondasi; belum diaudit dengan uji perangkat/e2e |
| Peran lokal | `OWNER`, `ADMIN`, `SUPERVISOR`, `KARYAWAN`; `PermissionEngine` mengatur visibilitas dan aksi lokal | Otorisasi klien bukan kontrol keamanan server |
| Penyimpanan lokal | 20 entitas Room: organisasi, role, permission, user, department, team, employee, project, task, assignment, checklist, template, report, field, attachment, OCR, approval, notification, audit log, sync queue | Room masih versi 1; belum ada jalur migrasi aman |
| Backend | FastAPI, SQLAlchemy, bearer token, pembatasan organisasi dan beberapa pemeriksaan permission | Belum terhubung sebagai layanan produksi; belum ada pengujian API end-to-end atau tenancy lintas organisasi |
| Sinkronisasi | Outbox lokal `sync_queue`, WorkManager, idempotency key, retry dan deteksi konflik laporan APPROVED | Worker membiarkan antrean `PENDING` saat URL atau token kosong; endpoint `/sync/batch` mencatat item ke antrean server, tetapi belum menerapkan payload ke entitas bisnis atau menyediakan pull/inbox untuk perubahan server-ke-perangkat |
| OCR | Kamera Android dan ML Kit Latin bundled; `OcrFieldMapper` membuat draf serta memberi peringatan; data OCR memiliki flag `isReviewedByUser` | Belum Tesseract.js; audit perlu memastikan setiap jalur UI memaksa verifikasi sebelum submit dan uji akurasi dokumen nyata |
| Forecast/AI | Tidak ditemukan modul forecasting atau Gemini | Belum diimplementasikan |
| Audit & backup | Entitas audit log dan endpoint ekspor sebagian data | Cakupan audit belum menyatakan semua perubahan bisnis; ekspor belum mencakup semua 20 tabel maupun restore yang teruji |
| Testing/CI | Satu file tes unit Android; empat tes keamanan inti backend; dua workflow GitHub Actions | Belum ada tes migrasi/restore, sinkronisasi multiperangkat, konflik menyeluruh, uji isolasi tenant, integritas akuntansi, atau UI end-to-end |

## Struktur database yang ditemukan

Android Room mendefinisikan 20 tabel di `app/src/main/java/com/workflow/ops/core/database/WorkflowEntities.kt`. ID disimpan sebagai `String`; banyak tabel memuat `organizationId` dan beberapa tabel memakai `version`/`updatedAt`. Beberapa kolom memiliki indeks unik, termasuk email pengguna, nomor laporan, dan idempotency key. Hubungan antartabel terutama direpresentasikan melalui kolom ID; entitas tidak mendeklarasikan foreign key Room.

`WorkflowDatabase.kt` menetapkan schema versi 1 dan `exportSchema = true`. Builder masih memanggil `fallbackToDestructiveMigration()`. Bila versi schema berubah tanpa migration yang cocok, Room dapat menghapus dan membuat ulang database lokal. Ini bertentangan langsung dengan ketentuan menjaga data pengguna.

Backend mendefinisikan tabel yang sepadan di `backend/app/models/entities.py`. Tidak ditemukan folder migration Alembic atau berkas kebijakan RLS. Pengaturan Docker Compose mengaktifkan `AUTO_CREATE_TABLES=true` dan menyediakan nilai fallback password database serta secret untuk penggunaan lokal.

## Risiko yang harus ditangani

| Tingkat | Temuan | Dampak | Arah penanganan |
|---|---|---|---|
| P0 | `fallbackToDestructiveMigration()` pada Room | Upgrade schema dapat menghapus database pengguna | Hapus fallback destruktif setelah menyiapkan migrasi versioned; uji migrasi dari schema 1 memakai fixture dan pastikan seluruh data tetap utuh |
| P0 | Kredensial akun demo `demo1234` dan fallback `SECRET_KEY` development | Tidak aman untuk autentikasi produksi | Pisahkan mode demo; blokir konfigurasi development saat produksi; rotasi dan pengelolaan secret di server |
| P0 | Belum ada Supabase Auth atau RLS | Kebijakan multi-tenant belum ditegakkan oleh database Supabase | Tentukan arsitektur Supabase, tenant claims, kebijakan RLS, dan tes akses antarorganisasi sebelum produksi |
| P1 | Sinkronisasi saat ini belum dua arah dan belum menerapkan payload pada data backend | Status `SYNCED` dapat berarti item antrean diterima, bukan seluruh entitas bisnis tersalin | Definisikan kontrak inbox/outbox, cursor pull, transaksi atomik, status terminal, retry/backoff, dan konflik; jangan menandai entitas tersinkron sebelum tersimpan |
| P1 | Tumpukan OCR yang diminta berbeda dari implementasi | Tesseract.js adalah pustaka JavaScript; app saat ini Kotlin native dengan ML Kit | Putuskan secara eksplisit apakah syaratnya OCR Tesseract atau sekadar OCR offline; jangan mengganti mesin tanpa akurasi dan ukuran APK diuji |
| P1 | Backup/restore belum terbukti lengkap | Pengguna dapat kehilangan atau memulihkan data secara tidak konsisten | Tetapkan format ekspor, versi, cakupan semua entitas dan lampiran; uji round-trip pada salinan sebelum pemakaian |
| P1 | Tes keamanan dan data belum menutup API multi-tenant serta aturan transaksi | Kebocoran tenant atau perubahan status laporan dapat luput | Tambahkan tes API integrasi, RLS, otorisasi per-peran, duplikasi, konflik, dan invarian laporan sebelum merge |
| P2 | Forecast dan Gemini belum ada | Kebutuhan forecast tidak terpenuhi | Buat baseline statistik yang deterministik; Gemini tetap opsional, tidak menyimpan key di aplikasi, dan hasilnya hanya rekomendasi untuk ditinjau pengguna |
| P2 | Docker Compose memiliki default secret/password dan membuat tabel otomatis | Konfigurasi contoh berisiko tersalin ke deployment | Jadikan deployment gagal saat secret belum disetel; gunakan migrasi eksplisit dan secret eksternal |

## Backup dan branch

Backup sumber sebelum perubahan audit tersimpan sebagai arsip lokal:

`/home/ubuntu/backups/saputra-group-workflow-pre-audit-20261220.tar.gz`

Branch pengembangan terpisah sudah dibuat dan dipush ke GitHub:

`development/prod-2-audit`

Tidak ada file aplikasi yang diubah pada audit ini. Branch baru berisi basis kode yang sama dengan `main` pada commit `5462247` sebelum laporan ini ditambahkan.

## Hasil pengujian baseline

- Backend: `python3 -m unittest discover -s tests -v` — **4 tes lulus**: token (round-trip/tamper/expiry), konflik laporan APPROVED, hash password, dan matriks empat peran.
- Android: GitHub Actions run [50345186250](https://github.com/depiantoro/saputra-group-workflow-android/actions/runs/50345186250) pada commit `5462247` — **`testDebugUnitTest` dan `assembleDebug` lulus**; artifact debug berhasil diunggah.
- Build backend di server/production, tes instrumen Android, uji device offline, migrasi database, dan restore belum diuji.

## Instalasi APK uji

APK debug hasil run CI dapat diunduh dari artifact run GitHub Actions yang ditautkan di atas. Setelah mengunduh `saputra-group-android-debug`, ekstrak ZIP artifact, salin `app-debug.apk` ke perangkat Android, izinkan pemasangan aplikasi dari sumber yang diizinkan, lalu pasang. Gunakan hanya untuk uji; akun demo dan backend belum siap untuk produksi.

Untuk build lokal, buka root proyek `saputra-group-workflow-android` di Android Studio dengan JDK 17 dan Android SDK platform 35. Jalankan Gradle sync, kemudian **Build → Build Bundle(s) / APK(s) → Build APK(s)**. Output debug ada di `app/build/outputs/apk/debug/app-debug.apk`.

## Kriteria masuk Tahap 2

Audit inventaris, skema, risiko, backup, dan branch sudah lengkap. Baseline tes yang tersedia lulus. Tahap 2 dapat dimulai pada branch pengembangan, dengan syarat semua perubahan database diuji terhadap salinan schema 1 dan tidak memakai jalur destruktif. Sebelum memilih implementasi OCR dan sinkronisasi server, keputusan arsitektur harus mempertahankan data, menguji kompatibilitas, serta membedakan status antrean dari status data bisnis yang benar-benar tersimpan.

## Daftar perubahan pada Tahap 1

- Ditambahkan: `docs/AUDIT_STAGE_1.md` (laporan ini).
- File aplikasi, skema database, layanan backend, dan workflow CI tidak diubah oleh audit.
- Belum ada perubahan yang digabung ke `main`.
