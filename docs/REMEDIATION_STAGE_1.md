# Perbaikan Temuan Audit Tahap 1

**Status:** mitigasi prioritas tinggi selesai pada branch `development/prod-2-audit`; perubahan belum digabung ke `main`.

## Perubahan yang diterapkan

- Room tidak lagi memakai `fallbackToDestructiveMigration()`. Upgrade schema tanpa migration eksplisit kini gagal dengan aman, bukan menghapus database pengguna. Schema saat ini tetap versi 1; perubahan ini belum menambahkan migration 1→2 karena belum ada perubahan kolom atau tabel yang perlu dimigrasikan.
- Backend tidak lagi memakai signing secret tetap yang diketahui. Production menolak secret yang kosong, kurang dari 32 karakter, atau masih berupa placeholder. Development membuat secret acak saat secret tidak disediakan.
- Docker Compose mewajibkan `POSTGRES_PASSWORD` dan `SECRET_KEY`; nilai password dan secret contoh dikosongkan agar operator mengisinya sendiri.
- Tes konfigurasi baru mencakup secret production wajib dan kuat, serta secret development acak.
- Akun demo dan password bersama hanya di-seed pada build debug. Build release menolak alamat `@workflow.local` sampai autentikasi organisasi terhubung.

## File yang berubah

- `app/src/main/java/com/workflow/ops/core/database/WorkflowDatabase.kt`
- `backend/app/core/config.py`
- `backend/docker-compose.yml`
- `backend/.env.example`
- `backend/README.md`
- `backend/tests/test_config.py`
- `app/src/main/java/com/workflow/ops/data/WorkflowRepository.kt`

Commit perbaikan: `7adce22` (`fix: prevent destructive upgrades and insecure backend secrets`).

## Hasil pengujian

- Backend unit tests: **8 lulus** melalui `python3 -m unittest discover -s tests -v`.
- Pemeriksaan sintaks Python: **lulus** melalui `python3 -m compileall -q app tests`.
- Android GitHub Actions run [50524884606](https://github.com/depiantoro/saputra-group-workflow-android/actions/runs/50524884606): **`testDebugUnitTest` dan `assembleDebug` lulus**.
- Setelah akun demo dibatasi ke debug, Android GitHub Actions run [50561580373](https://github.com/depiantoro/saputra-group-workflow-android/actions/runs/50561580373): **lulus**; APK debug dibuat dari commit `49598b1`.
- Backend GitHub Actions run [50524876225](https://github.com/depiantoro/saputra-group-workflow-android/actions/runs/50524876225): **lulus**.
- `git diff --check` dan pencarian untuk fallback destruktif/secret tetap lama: **lulus**.
- Pemeriksaan Docker Compose lokal tidak dijalankan karena Docker CLI tidak tersedia di lingkungan ini.

APK debug terbaru tersedia di `/home/ubuntu/saputra-current-debug/app-debug.apk`.

## Pemasangan APK uji

Unduh APK dari tautan file yang disediakan bersama laporan ini. Pasang pada perangkat Android melalui sideload. Build ini untuk pengujian; belum memiliki konfigurasi backend produksi atau kunci signing release.

## Masalah yang masih terbuka

Perbaikan di atas tidak mengklaim seluruh sasaran Saputra Grup Production 2.0 selesai. Pekerjaan berikut masih perlu diselesaikan pada tahap implementasi dan tidak boleh dilewati:

- Integrasi Supabase Auth/PostgreSQL dan kebijakan RLS belum ada.
- Konektor Supabase sempat tampil terautentikasi tetapi daftar project kosong. Login ulang sudah diminta; status terakhir `unauthenticated`, jadi belum dapat memeriksa project maupun schema pengguna.
- Sinkronisasi server-ke-perangkat dan penerapan payload bisnis belum ada; endpoint batch saat ini hanya mencatat antrean.
- Migration Room versi berikutnya, snapshot schema, dan uji migrasi/restore belum dibuat karena belum ada perubahan skema domain yang disepakati.
- Ekspor lokal belum mencakup seluruh entitas dan belum memiliki jalur restore tervalidasi.
- Keputusan OCR masih terbuka: kode memakai ML Kit native, sementara arahan menyebut Tesseract.js.
- Forecast statistik lokal dan analisis Gemini belum diimplementasikan.
- Tes lintas tenant, multi-perangkat, konflik transaksi, dan integritas laporan belum tersedia.

Integrasi Supabase dan pilihan mesin OCR memerlukan keputusan arsitektur. Tidak ada layanan berbayar yang diaktifkan dan tidak ada secret yang ditanam ke aplikasi Android.
