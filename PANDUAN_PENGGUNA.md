# Buku Panduan Pengguna ProductionKu

**Versi aplikasi:** 1.1.0
**Build source:** commit `2327b12`
**Platform:** Android
**Pembaca:** Owner, Admin, Supervisor, dan Karyawan

Panduan ini menjelaskan fungsi APK sebagaimana tersedia pada build tersebut. APK berhasil melewati unit test dan build GitHub Actions, tetapi belum diuji langsung pada perangkat nyata. Ketersediaan fitur online bergantung pada konfigurasi dan deployment Supabase.

## 1. Gambaran aplikasi

ProductionKu adalah aplikasi operasional untuk mencatat pekerjaan, laporan kerja, hasil produksi per shift, data karyawan, dan keuangan. Sebagian catatan disimpan di database lokal ponsel agar dapat dibuat tanpa jaringan setelah pengguna berhasil masuk. Beberapa fitur online tetap membutuhkan koneksi internet.

### Yang dapat dilakukan

- Melihat ringkasan pekerjaan dan progres operasional.
- Membuat pekerjaan, membaginya ke karyawan, dan mengelola checklist.
- Menyimpan data karyawan dan struktur divisi/tim pada perangkat.
- Membuat laporan kerja melalui formulir, foto bukti, atau OCR.
- Memeriksa dan menyetujui laporan, atau mengembalikannya untuk revisi.
- Mencatat produksi per produk dan shift: target, hasil baik, reject, bahan, biaya, dan catatan.
- Menghitung estimasi upah berdasarkan pekerjaan selesai, tarif, bonus, dan potongan.
- Mencatat pemasukan/pengeluaran serta melihat ringkasan per bulan dan mengekspor CSV.
- Melihat status antrean sinkronisasi, notifikasi, audit lokal, dan membuat file snapshot JSON.

### Batasan yang penting diketahui

- **Masuk memerlukan internet dan akun Supabase aktif.** Tidak ada akun demo lokal yang bisa dipakai untuk masuk.
- **APK saja tidak berarti backend sudah siap.** Repositori memuat migration dan Edge Function Supabase untuk produksi serta keuangan, tetapi deployment backend untuk akun perusahaan perlu dipastikan oleh administrator.
- Catatan produksi dan transaksi keuangan dapat disimpan lokal terlebih dahulu. Catatan yang gagal dikirim tetap harus terlihat sebagai menunggu sinkronisasi atau perlu tinjauan; jangan anggap sudah tersimpan di server sebelum statusnya tersinkron.
- Formulir laporan kerja juga disimpan lokal dan masuk antrean. Foto bukti dan gambar OCR disimpan di perangkat; sinkronisasi laporan tidak mengunggah berkas foto.
- Pekerjaan, checklist, progres, data karyawan, upah, dan foto karyawan disimpan lokal pada build ini. Antrean untuk tipe data yang belum didukung server tidak otomatis menjadi sinkron hanya karena ponsel online.
- Data keuangan tersimpan lokal dan dapat disinkronkan, tetapi tab rekening upah mengambil/menyimpan data melalui server dan memerlukan koneksi.
- Ekspor backup adalah **snapshot JSON terbatas** di penyimpanan privat aplikasi. Fitur ini bukan pemulihan database satu klik, tidak mengekspor foto/bukti atau seluruh data karyawan, dan saat ini tidak menyediakan tombol berbagi/pemulihan.
- Biaya produksi adalah bagian dari laporan shift; biaya itu **tidak otomatis** menjadi transaksi pengeluaran. Catat pengeluaran secara terpisah hanya bila perlu, untuk menghindari penghitungan ganda.

## 2. Masuk dan peran pengguna

### Masuk

1. Pastikan ponsel terhubung ke internet.
2. Masukkan email dan kata sandi akun perusahaan yang sudah aktif.
3. Tekan **Masuk**. Jika akun belum aktif atau profil server belum siap, hubungi administrator.
4. Jika aplikasi meminta penggantian kata sandi sementara, buat kata sandi baru minimal 12 karakter dan konfirmasikan.
5. Untuk keluar, buka **Atur → Keluar dari Akun**.

Sesi aplikasi kedaluwarsa setelah 12 jam. Login ulang memerlukan internet. Layar **Pemulihan Akun** saat ini hanya mencatat permintaan secara lokal di layar dan mengarahkan pengguna untuk menghubungi administrator; layar itu tidak mengirim email reset otomatis.

### Hak akses menurut peran

| Peran | Akses utama |
|---|---|
| **Owner** | Semua modul; mengelola karyawan dan tugas, gambar instruksi tugas, memeriksa laporan, analitik, keuangan/rekening upah, pengelolaan upah, pengaturan, dan ringkasan AI. |
| **Admin** | Mengelola karyawan dan pekerjaan, melihat laporan dan analitik, memakai menu keuangan, pengaturan, audit, serta memeriksa laporan. Halaman pengelolaan upah semua karyawan dibatasi untuk Owner. |
| **Supervisor** | Melihat pekerjaan tim, membuat/membagi pekerjaan, membuat laporan, memeriksa laporan tim, dan melihat analitik. Tidak mendapat akses keuangan atau nomor identitas penuh. |
| **Karyawan** | Melihat pekerjaan yang tersedia untuk perannya, mengelola checklist yang tersedia, membuat laporan kerja, dan melihat profil. Produksi dapat dicatat dari dashboard, tetapi daftar catatan yang ditampilkan dibatasi ke catatan milik sendiri. |

Peran pada aplikasi menentukan tampilan dan tindakan yang tersedia. Hak akses penting tetap perlu diperiksa di backend; jangan jadikan tampilan aplikasi sebagai satu-satunya kontrol keamanan.

## 3. Navigasi dasar

Setelah login, gunakan bilah navigasi bawah:

- **Beranda** — ringkasan pekerjaan, progres, dan tindakan cepat sesuai peran.
- **Tugas** — daftar pekerjaan, pencarian, filter status, dan detail pekerjaan.
- **Tim** — daftar karyawan dan struktur organisasi, tersedia bagi peran yang mendapat akses.
- **Laporan** — membuat dan membuka laporan kerja.
- **Analitik** — statistik operasional lokal bagi peran yang diizinkan.
- **Atur** — profil, tema, status sinkronisasi, backup, hak akses, audit, dan keluar.

Di dashboard, **Produksi per Shift** tersedia sebagai tindakan cepat. Menu **Keuangan & Rekening Upah** tersedia bagi Owner/Admin.

## 4. Beranda dan analitik

Dashboard menampilkan total pekerjaan, pekerjaan berjalan/selesai/terlambat, progres operasional, laporan menunggu pemeriksaan, dan ringkasan divisi sesuai data yang tersedia lokal.

Owner dapat membuka **Analisa AI (7 hari terakhir)**. Ringkasan meminta koneksi ke Edge Function Supabase dan tidak tersedia offline. Jika gagal, coba lagi saat internet tersedia atau minta administrator memeriksa deployment function.

Menu **Analitik Operasional** menghitung tingkat penyelesaian pekerjaan dan persetujuan laporan dari data lokal yang sudah ada di perangkat. Angka ini bukan laporan server terpusat dan tidak akan mencakup data perangkat lain yang belum tersinkron.

## 5. Mengelola pekerjaan

1. Buka **Tugas**.
2. Cari berdasarkan judul atau jenis pekerjaan. Gunakan filter **Semua**, **Berjalan**, atau **Terlambat**.
3. Owner/Admin/Supervisor yang memiliki izin dapat menekan tombol tambah.
4. Isi judul, instruksi, lokasi, jenis pekerjaan, prioritas, dan divisi; simpan pekerjaan.
5. Owner dapat menambahkan gambar instruksi melalui kamera atau galeri.
6. Buka detail pekerjaan untuk melihat tenggat, status, progres, gambar, dan checklist.
7. Dari detail, buka **Kelola Checklist** untuk menambah dan menandai aktivitas selesai.
8. Pengguna yang memiliki izin dapat membuka **Pembagian Tugas Tim** dan memilih karyawan untuk ditugaskan.
9. Gunakan **Buat Laporan Pekerjaan** untuk melaporkan hasil tugas.

**Catatan:** pekerjaan, pembagian, checklist, progres, dan gambar instruksi pada build ini tersimpan lokal. Jangan mengandalkan data tersebut akan muncul di perangkat lain secara otomatis.

## 6. Tim dan karyawan

Menu **Tim** menampilkan karyawan, pencarian nama/kode/jabatan, dan struktur divisi/kelompok. Pengguna berizin dapat menambahkan atau mengubah biodata, jabatan, divisi, nomor kontak, alamat, tanggal masuk, foto profil, dan foto identitas.

Owner/Admin dengan izin pengelolaan pengguna dapat memilih **Aktifkan Akun**, memasukkan email, dan memilih peran Karyawan atau Supervisor. Aktivasi memerlukan backend Supabase yang tersedia. Kata sandi sementara hanya ditampilkan satu kali; sampaikan dengan aman dan minta pengguna menggantinya saat masuk pertama kali.

Nomor identitas penuh dan foto identitas dibatasi untuk Owner/Admin; tampilan untuk peran lain menyamarkan nomor identitas. Simpan data pribadi hanya jika memang diperlukan dan lindungi perangkat yang memuatnya.

Data karyawan dan foto yang dimasukkan pada layar lokal ini belum otomatis tersinkron ke perangkat lain.

## 7. Laporan kerja, foto, dan OCR

### Membuat laporan dengan formulir

1. Buka **Laporan → Formulir**.
2. Pilih divisi.
3. Isi aktivitas, jumlah hasil (opsional), kendala, dan catatan.
4. Tekan **Kirim Laporan**.

### Melampirkan foto

Pilih **Foto**, izinkan akses kamera bila diminta, ambil foto, lalu lanjutkan ke formulir laporan. Foto bukti disimpan lokal sebagai lampiran. Pastikan perangkat yang menyimpan bukti tetap terjaga; berkas ini tidak ikut terkirim oleh sinkronisasi laporan pada build saat ini.

### Menggunakan OCR

1. Pilih **OCR**.
2. Ambil gambar dokumen cetak atau pilih dari galeri.
3. Tunggu pembacaan teks lokal.
4. Periksa dan koreksi aktivitas, jumlah hasil, kendala, dan catatan.
5. Konfirmasi dan kirim laporan.

OCR menggunakan ML Kit Latin yang berjalan di perangkat. Hasil pengenalan dapat keliru, khususnya angka dan teks buram; **selalu cocokkan hasil dengan dokumen asli sebelum mengirim**.

### Memeriksa laporan

Pengguna dengan izin pemeriksaan membuka laporan lalu memilih **Periksa / Validasi Laporan**. Pilih setujui untuk mengunci laporan, atau kembalikan untuk revisi dan masukkan catatan. Pembuat laporan dapat memperbaiki laporan berstatus revisi dan mengirim ulang. Laporan yang sudah disetujui tidak dapat diedit biasa.

Status yang umum:

- **Menunggu Pemeriksaan** — laporan sudah diajukan.
- **Disetujui** — pemeriksa menyetujui laporan.
- **Perlu Revisi** — pembuat harus memperbaiki dan mengirim ulang.
- **Menunggu Sinkronisasi / Konflik** — periksa menu status sinkronisasi; ini bukan tanda server telah menerima laporan.

## 8. Pencatatan produksi per shift

1. Dari Beranda, pilih **Produksi per Shift**.
2. Tekan **Catat hasil shift**.
3. Isi nama produk, pilih shift **Pagi/Siang/Malam**, dan isi tanggal `YYYY-MM-DD`.
4. Masukkan angka target, hasil baik, jumlah reject, serta biaya produksi dalam rupiah. Nilai nol diperbolehkan untuk reject dan biaya.
5. Isi pemakaian bahan dan catatan bila diperlukan.
6. Tekan **Simpan**. Catatan masuk ke database lokal dan antrean sinkronisasi.

Layar merangkum hasil, reject, dan biaya untuk catatan hari ini serta menampilkan daftar catatan. Pengguna biasa melihat catatan produksinya sendiri; Owner/Admin dapat melihat semua catatan lokal organisasi.

**Satuan hasil tidak dicatat terpisah** pada build saat ini. Tuliskan konteks satuan pada nama produk/catatan bila diperlukan, dan gunakan pola yang konsisten. Catatan produksi belum menyediakan edit/hapus. Periksa tanggal, angka, produk, dan shift sebelum menyimpan.

Function server `production` dan migration tersedia di source code, tetapi administrator perlu memastikan keduanya sudah diterapkan/deploy ke Supabase. Jika belum, sinkronisasi dapat gagal dan catatan akan tetap lokal/tertunda.

## 9. Keuangan dan upah

### Pemasukan dan pengeluaran

Hanya Owner/Admin yang dapat membuka **Keuangan & Upah → Kas**.

1. Pilih periode **Bulan ini**, **Bulan lalu**, atau **Semua**.
2. Lihat total pemasukan, pengeluaran, serta selisih bersih untuk transaksi yang tersimpan di perangkat.
3. Tekan **Catat pemasukan / pengeluaran**.
4. Pilih jenis transaksi, isi kategori, jumlah rupiah positif, tanggal, dan keterangan opsional.
5. Simpan. Transaksi masuk ke Room lokal dan antrean sinkronisasi.
6. Gunakan **Ekspor laporan CSV** untuk menyimpan daftar beserta ringkasan ke lokasi yang dipilih pada ponsel.

Periode dan CSV dihitung dari transaksi yang tersedia lokal. Tunggu sinkronisasi berhasil pada perangkat yang menjadi sumber data sebelum menjadikan ekspor sebagai laporan gabungan. CSV dapat memuat informasi finansial sensitif; simpan dan kirim hanya kepada pihak berwenang.

Function `finance` harus tersedia untuk membaca/menyinkronkan transaksi. Untuk rekaman transaksi baru, build ini memakai ID tetap agar pengulangan sinkronisasi tidak membuat duplikat. Catatan biaya shift tidak masuk otomatis ke daftar pengeluaran.

### Rekening upah

Tab **Rekening upah** memuat daftar rekening melalui backend dan memungkinkan Owner/Admin memperbarui bank, nomor rekening, dan nama pemilik. Fitur ini memerlukan koneksi serta function `finance` aktif. Nomor rekening disamarkan hingga pengguna menekan ikon lihat; sembunyikan kembali setelah selesai dan jangan mengambil tangkapan layar yang memuat nomor penuh.

### Perhitungan upah

Owner dapat membuka **Cek Upah Semua Karyawan**. Perhitungan yang ditampilkan:

`maksimum(0, jumlah tugas selesai × tarif per tugas + bonus − potongan)`

Owner dapat memperbarui tarif, bonus, potongan, catatan, dan status **Belum/Lunas**. Ini adalah estimasi/perhitungan dan status pencatatan pembayaran; aplikasi **tidak mengirim transfer bank** dan perubahan upah belum menjadi pengeluaran kas otomatis.

## 10. Sinkronisasi, notifikasi, pengaturan, dan backup

### Status sinkronisasi

Buka **Atur → Status Sinkronisasi** untuk melihat antrean, tipe data, status, dan pesan kesalahan. Tekan **Jalankan Sinkronisasi Sekarang** saat ada jaringan.

- **SYNCED / Tersinkron** — item telah diakui oleh proses sinkronisasi.
- **PENDING / Menunggu** — belum terkirim, sedang menunggu jaringan/akun pembuat, atau tipe data belum didukung.
- **CONFLICT_REVIEW / Perlu Tinjauan** — server menolak perubahan atau perlu tindakan administrator.

Jika item tetap Pending, buka detail pesan. Cek koneksi, pastikan akun yang masuk sesuai pembuat catatan, dan pastikan migration/function backend terkait sudah aktif. Jangan menghapus data aplikasi atau uninstall saat ada item Pending; tindakan itu dapat menghilangkan satu-satunya salinan lokal.

### Notifikasi dan audit

Notifikasi yang tersedia di perangkat dapat dibuka dan ditandai dibaca. Audit log merekam aktivitas lokal tertentu, misalnya login, perubahan data, dan ekspor. Keduanya tidak otomatis berarti semua aktivitas organisasi sudah masuk ke server terpusat.

### Tema, hak akses, dan logout

**Atur** menyediakan profil, sakelar mode gelap, status sinkronisasi, backup lokal, daftar pengguna/hak akses, audit (bila diizinkan), dan logout. Layar daftar hak akses saat ini menampilkan pengguna dan peran; bukan alat untuk mengubah peran atau izin.

### Backup lokal

Tekan **Ekspor Backup Lokal** untuk membuat file snapshot JSON terbatas dalam penyimpanan privat aplikasi. Catat lokasi yang ditampilkan. File tidak otomatis tersalin ke cloud atau perangkat lain. Simpan perangkat dengan aman; jangan uninstall aplikasi sebelum snapshot yang diperlukan dipindahkan secara aman melalui prosedur yang disetujui perusahaan.

## 11. Pemecahan masalah

| Kendala | Yang perlu dilakukan |
|---|---|
| Tidak bisa masuk | Pastikan internet aktif, email/kata sandi benar, akun aktif, dan profil Supabase sudah dikonfigurasi. Hubungi administrator; akun demo lokal tidak tersedia. |
| Akun karyawan tidak bisa diaktifkan | Pastikan Owner/Admin masuk, email belum dipakai, migration organisasi sudah diterapkan, dan Edge Function `create-user` berjalan. |
| Produksi/keuangan terus Pending | Pertahankan data pada perangkat, buka pesan di Status Sinkronisasi, sambungkan jaringan, masuk sebagai pembuat untuk mencoba kembali, dan minta admin memeriksa function serta database Supabase. |
| Rekening tidak tampil/berubah | Tab ini perlu jaringan dan Edge Function `finance`; periksa status backend dan organisasi akun. |
| OCR salah membaca angka | Ulangi foto dengan pencahayaan/fokus lebih baik dan koreksi semua kolom di layar pemeriksaan. |
| Kamera tidak terbuka | Beri izin kamera Android untuk aplikasi; kamera opsional untuk fungsi lainnya. |
| CSV tidak ditemukan | Periksa lokasi yang dipilih pada dialog penyimpanan Android (mis. Downloads/Files) dan izin/ruang penyimpanan. |
| Upah tidak sesuai | Periksa tugas yang ditandai selesai, penugasan karyawan, tarif, bonus, dan potongan. Upah dihitung dari tugas selesai, bukan transaksi pembayaran. |

## 12. Checklist sebelum penggunaan operasional

Administrator/Owner sebaiknya menyelesaikan seluruh hal berikut sebelum mengandalkan aplikasi untuk catatan produksi atau laporan keuangan resmi:

- Terapkan seluruh migration Supabase yang diperlukan, termasuk yang terbaru.
- Deploy dan uji Edge Function `finance` dan `production`, selain function autentikasi/laporan yang digunakan aplikasi.
- Pastikan profil pengguna memiliki peran, status aktif, dan organisasi yang benar.
- Uji akun Owner, Admin, Supervisor, dan Karyawan terpisah.
- Uji input pada mode offline, pemulihan koneksi, dan cek status sinkron pada perangkat lain.
- Pastikan berkas foto bukti dan identitas disimpan/ditransfer dengan prosedur aman; berkas bukti laporan belum disinkronkan oleh build ini.
- Cocokkan transaksi dan laporan CSV dengan sumber keuangan resmi sebelum dipakai sebagai pembukuan.
- Jangan menganggap status upah Lunas sebagai bukti transfer bank.
- Simpan salinan APK dan keystore signing release milik perusahaan dengan aman.

Build APK dan unit test sukses bukan sertifikasi keamanan, uji lapangan, atau jaminan kesiapan produksi. Lakukan uji penerimaan pada perangkat dan backend perusahaan sebelum distribusi luas.
