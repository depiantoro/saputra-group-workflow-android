import os
import secrets


def resolve_secret_key(app_env: str, configured_secret: str | None) -> str:
    """Require a strong explicit signing key in production; use an ephemeral key in dev."""
    environment = app_env.strip().lower()
    secret = (configured_secret or "").strip()
    if environment in {"prod", "production"}:
        if not secret:
            raise RuntimeError("SECRET_KEY wajib diatur pada environment production.")
        if len(secret) < 32:
            raise RuntimeError("SECRET_KEY production harus berisi minimal 32 karakter.")
        if secret.lower().startswith(("ganti_", "change-me", "dev-only")):
            raise RuntimeError("SECRET_KEY production masih berupa placeholder yang tidak aman.")
        return secret
    return secret or secrets.token_urlsafe(48)


class Settings:
    APP_NAME: str = "Saputra Group — Workforce & Operations API"
    APP_VERSION: str = "1.0.0"
    APP_ENV: str = os.getenv("APP_ENV", "development").strip().lower()
    DATABASE_URL: str = os.getenv(
        "DATABASE_URL",
        "sqlite:///./saputra_workflow_local.db",
    )
    SECRET_KEY: str = resolve_secret_key(APP_ENV, os.getenv("SECRET_KEY"))
    TOKEN_EXPIRE_MINUTES: int = int(os.getenv("TOKEN_EXPIRE_MINUTES", "720"))
    ALLOWED_ORIGINS: list[str] = [
        o.strip() for o in os.getenv("ALLOWED_ORIGINS", "").split(",") if o.strip()
    ]
    AUTO_CREATE_TABLES: bool = os.getenv("AUTO_CREATE_TABLES", "false").lower() == "true"


settings = Settings()
