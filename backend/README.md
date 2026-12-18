# Saputra Group — FastAPI + PostgreSQL Backend (Fase 6)

Backend modular monolith (**Rp0 lisensi software / open-source**) yang terhubung dengan aplikasi Android Native `workflow-android`.

## Fitur Utama
- **Multi-tenant (`organization_id`)** pada seluruh query bisnis (20 tabel ORM SQLAlchemy 2.0 selaras dengan Room Android).
- **Keamanan:** Hash password `PBKDF2-HMAC-SHA256` + salt acak (kompatibel penuh dengan format Android `PasswordHasher.kt`), bearer token bertanda tangan HMAC-SHA256 dengan expiry, serta validasi RBAC 4 peran di sisi server.
- **Sync Idempotent & Guard Konflik:** Endpoint `POST /sync/batch` mengabaikan pengiriman ulang dengan `idempotency_key` yang sama dan mengalihkan konflik pada laporan `APPROVED` ke `CONFLICT_REVIEW`.
- **Audit Log & Backup:** Seluruh mutasi penting dicatat di `audit_logs`, dan Owner dapat mengekspor backup melalui `GET /backup/export`.

## Cara Menjalankan Lokal (Docker Compose)
```bash
cp .env.example .env
# Edit SECRET_KEY dan POSTGRES_PASSWORD di .env
docker compose up --build
```
Dokumentasi API interaktif (Swagger) tersedia di `http://localhost:8000/docs`.

## Menjalankan Unit Test Inti (Stdlib Python)
```bash
python -m unittest discover -s tests -v
```
