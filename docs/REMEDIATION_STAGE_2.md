# Perbaikan Operasional — Tahap 2

**Tanggal:** 20 Desember 2026  
**Branch:** `development/prod-2-audit`  
**Status:** perubahan tahap ini lolos regression test lokal; belum digabung ke `main`.

## Tujuan dan perubahan

Tahap ini menutup dua perilaku backend yang dapat memberi sinyal kesiapan secara keliru, dan memperbarui panduan penggunaan agar tidak mengarahkan karyawan memasang build debug sebagai produk.

- `GET /health` sekarang menjalankan `SELECT 1` dan mengembalikan HTTP 503 jika query database gagal. Respons sehat menyertakan `database: ok`.
- `/sync/batch` tidak lagi memberi status `SYNCED` hanya karena metadata antrean tercatat. Karena handler belum menerapkan payload ke entitas bisnis, item baru dan retry ditandai `REJECTED`; item lokal tetap perlu dipertahankan. Konflik pada laporan yang telah disetujui tetap diarahkan ke tinjauan konflik.
- Ditambahkan tes endpoint yang memakai SQLite in-memory, termasuk health database sukses/gagal, item sync yang belum diterapkan, dan retry idempotent.
- `README.md` dan `BUILD_APK.md` diperbarui: akun demo hanya untuk debug, APK bukan rilis karyawan, dan sync belum siap.

## File yang berubah

- `backend/app/main.py`
- `backend/app/routers/sync.py`
- `backend/tests/test_api_safety.py` (baru)
- `README.md`
- `BUILD_APK.md`
- `docs/REMEDIATION_STAGE_2.md` (dokumen ini)

## Pengujian

- `python -m unittest discover -s tests -v`: **12 tes lulus** (8 tes sebelumnya + 4 tes endpoint baru).
- `python -m compileall -q app tests`: lulus.
- `git diff --check`: lulus.
- Tes endpoint memakai database SQLite in-memory; tidak terhubung ke database produksi atau Supabase.
- Android tidak diubah dalam tahap ini; APK debug yang tersedia berasal dari CI Android yang sudah lulus pada run [50561580373](https://github.com/depiantoro/saputra-group-workflow-android/actions/runs/50561580373). APK itu hanya untuk uji lokal/offline, bukan signed release.

## APK uji dan cara pemasangan

APK debug yang saat ini tersedia: `/home/ubuntu/saputra-current-debug/app-debug.apk` (sekitar 62 MB).

1. Unduh APK ke perangkat Android.
2. Buka file APK dan izinkan pemasangan dari sumber yang dipilih jika Android meminta.
3. Masuk dalam mode uji dengan akun demo debug dari `BUILD_APK.md`.
4. Gunakan data lokal saja; data tidak tersinkron ke karyawan/perangkat lain pada kondisi saat ini.

## Status Supabase

Pemeriksaan dilakukan hanya dengan GET/HEAD; tidak ada DDL atau mutasi. URL environment yang tersedia mengarah ke Dashboard, sehingga host API diturunkan dari Project Reference. Endpoint Auth merespons HTTP 200. REST OpenAPI memerlukan akses `service_role`, yang tidak tersedia/digunakan. Endpoint tabel `public.organizations` memberikan `PGRST205` (tabel tidak ditemukan dalam schema cache); endpoint tabel aplikasi lain yang diuji juga 404.

Ini belum membuktikan seluruh project kosong dan belum cukup untuk memeriksa migration maupun RLS. Konektor Supabase belum terautentikasi dan API key yang tersedia tidak memberikan akses metadata admin. URL API serta kunci yang benar harus diverifikasi melalui konektor/akses pengguna sebelum deployment.

## Risiko dan pekerjaan yang belum selesai

- API FastAPI belum dijalankan/deploy ke host produksi dan belum dibuktikan menggunakan database Supabase pengguna.
- Supabase Auth, schema/migrations, dan RLS belum dibuat atau diuji lintas organisasi.
- Sinkronisasi dua arah belum berfungsi; endpoint sekarang dengan sengaja menolak payload yang belum memiliki handler bisnis.
- Backend belum mempunyai migration tool/tes upgrade skema; jangan mengaktifkan `AUTO_CREATE_TABLES` untuk menganggap migrasi produksi telah selesai.
- Belum ada uji perangkat nyata, pemulihan/backup penuh, kunci signing release, atau regression test multi-tenant.
- Karena blocker tersebut, jangan gunakan APK debug untuk operasional perusahaan atau mengklaim aplikasi produksi siap.

## Langkah berikutnya

1. Autentikasikan konektor Supabase agar project metadata, schema, migrations, dan RLS dapat diperiksa tanpa menampilkan `service_role` ke klien.
2. Tetapkan sumber autentikasi dan kontrak data per entitas; buat migrasi terkontrol dan tes akses lintas tenant di project uji.
3. Implementasikan satu alur sync end-to-end pada database uji, lengkap dengan payload nyata, transaksi/idempotensi, pull cursor, dan pengujian konflik. Setelah tesnya lulus barulah worker mengubah item menjadi `SYNCED`.
4. Jalankan regression test lengkap, build APK, dan uji pemasangan/perangkat sebelum merge atau release.
