from functools import lru_cache
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file=".env", extra="ignore")
    # PostgreSQL in production, e.g. postgresql+psycopg://user:pass@host/db
    # SQLite fallback keeps local dev/tests working with zero setup.
    database_url: str = "sqlite:///./global_cve.db"
    admin_token: str = ""  # empty => admin endpoints disabled (503), never open
    nvd_api_key: str = ""
    github_token: str = ""
    http_timeout_seconds: float = 30.0
    max_page_size: int = 200
    user_agent: str = "GLOBAL-CVE/0.1 (+https://example.invalid/global-cve)"


@lru_cache
def get_settings() -> Settings:
    return Settings()
