# Panduan Build APK — Saputra Group (`workflow-android`)

Perangkat lokal ini **belum memiliki** Android Studio, JDK, Gradle, Android SDK, maupun Git, sehingga file `.apk` **tidak dapat** dikompilasi langsung di sini. Berikut **2 cara resmi & gratis (Rp0)** untuk menghasilkan file `.apk` yang siap dipasang di HP Android:

---

## Cara 1 — Build Otomatis di Cloud via GitHub Actions (Paling Ringan, Rp0)

1. Buat repository baru di GitHub (misalnya `saputra-group-workflow-android`, boleh Private).
2. Unggah **seluruh isi folder** `workflow-android/` ke repository tersebut (pastikan folder `.github/workflows/` ikut terunggah!).
   - Jika menggunakan Git di komputer Anda:
     ```bash
     git init
     git add .
     git commit -m "Initial Saputra Group Android app"
     git branch -M main
     git remote add origin https://github.com/<USERNAME>/<REPO>.git
     git push -u origin main
     ```
3. Buka tab **Actions** → pilih **Build ProductionKu Android APK** → klik **Run workflow**.
4. Tunggu proses selesai hijau (± 5–8 menit pada run pertama), lalu buka **Artifacts** → unduh **`productionku-android-debug`**.
5. Ekstrak `.zip` → salin `ProductionKu.apk` ke HP Android → izinkan *Instal aplikasi dari sumber tidak dikenal* → **Install**.

### (Opsional) Build Signed Release APK di GitHub Actions
Buat keystore sekali saja (di komputer yang memiliki JDK):
```bash
keytool -genkeypair -v -keystore saputra-release.jks -alias saputra -keyalg RSA -keysize 2048 -validity 10000
```
Simpan **4 Secret** di **Settings → Secrets and variables → Actions → Secrets**:
- `RELEASE_KEYSTORE_BASE64` (hasil base64 file `saputra-release.jks`)
- `RELEASE_STORE_PASSWORD`
- `RELEASE_KEY_ALIAS` (`saputra`)
- `RELEASE_KEY_PASSWORD`

Workflow akan otomatis membangun dan mengunggah **`productionku-android-release`** (`ProductionKu.apk`) jika semua Secret penandatanganan tersedia.

*(Opsional)* Jika backend FastAPI sudah di-deploy, isi **Variable** `SYNC_API_BASE_URL` (mis. `https://api.domainanda.com`).

---

## Cara 2 — Build Lokal via Android Studio (Rp0)

1. Install **Android Studio** (termasuk JDK & Android SDK API 35).
2. Pilih **Open** → arahkan ke folder `workflow-android/`.
3. Tunggu **Gradle Sync** selesai.
4. Klik menu **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
5. File hasil ada di `app/build/outputs/apk/debug/app-debug.apk`.

---

## Login Pertama (Mode Offline-First Lokal)

Setelah APK terpasang di HP, aplikasi langsung dapat dipakai **tanpa internet**:
- **Owner:** `owner@workflow.local` / `demo1234`
- **Admin:** `admin@workflow.local` / `demo1234`
- **Supervisor:** `supervisor@workflow.local` / `demo1234`
- **Karyawan:** `karyawan@workflow.local` / `demo1234`

> **Penting:** Ganti kata sandi demo dan hubungkan backend produksi sebelum dipakai secara resmi oleh karyawan.
