"""Configuration. Toutes les cles viennent des variables d'environnement, jamais du code ni du navigateur."""
from pydantic import SecretStr
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file=".env", extra="ignore")
    database_url: SecretStr | None = None
    cors_origins: str = "http://localhost:5173"
    app_token: SecretStr | None = None          # si defini, exige l'en-tete X-App-Token
    rate_limit_per_minute: int = 1200
    planet_api_key: SecretStr | None = None
    maxar_api_key: SecretStr | None = None
    sh_client_id: SecretStr | None = None
    sh_client_secret: SecretStr | None = None
    gee_service_account: str | None = None
    gee_key_file: str | None = None
    static_dir: str | None = None


settings = Settings()


def secret(v: SecretStr | None) -> str | None:
    return (v.get_secret_value() or None) if v else None
