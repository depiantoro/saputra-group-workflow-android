import os


class Settings:
    APP_NAME: str = "Saputra Group — Workforce & Operations API"
    APP_VERSION: str = "1.0.0"
    DATABASE_URL: str = os.getenv(
        "DATABASE_URL",
        "sqlite:///./saputra_workflow_local.db",
    )
    SECRET_KEY: str = os.getenv("SECRET_KEY", "dev-only-change-before-production-32chars")
    TOKEN_EXPIRE_MINUTES: int = int(os.getenv("TOKEN_EXPIRE_MINUTES", "720"))
    ALLOWED_ORIGINS: list[str] = [
        o.strip() for o in os.getenv("ALLOWED_ORIGINS", "").split(",") if o.strip()
    ]
    AUTO_CREATE_TABLES: bool = os.getenv("AUTO_CREATE_TABLES", "false").lower() == "true"


settings = Settings()
