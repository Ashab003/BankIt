from functools import lru_cache
from pathlib import Path
from typing import Literal

from pydantic import SecretStr
from pydantic_settings import BaseSettings, SettingsConfigDict

PROJECT_DIR = Path(__file__).resolve().parents[2]


class Settings(BaseSettings):
    """Read from environment variables that start with BANKIT_AI_, or from bankit-ai/.env."""

    model_config = SettingsConfigDict(
        env_prefix="BANKIT_AI_",
        env_file=PROJECT_DIR / ".env",
        extra="ignore",
    )

    # production is the default, so forgetting to set it never exposes the API docs
    environment: Literal["development", "production"] = "production"
    log_level: Literal["DEBUG", "INFO", "WARNING", "ERROR"] = "INFO"

    # another provider needs its LangChain package installed, for example langchain-openai
    llm_provider: str = "groq"
    llm_model: str = "openai/gpt-oss-120b"
    llm_api_key: SecretStr | None = None  # SecretStr prints as ******, so it cannot end up in a log

    # the assistant's own Redis for chat memory, not the one of the BankIt backend
    # not "localhost": Windows tries IPv6 first and loses about 2 seconds on every connection
    redis_host: str = "127.0.0.1"
    redis_port: int = 6380
    redis_password: SecretStr | None = None

    # checks the tokens of the backend. A public key is not a secret
    token_public_key: str | None = None

    # where the data of the customers comes from
    backend_url: str = "http://127.0.0.1:8080"
    service_key: SecretStr | None = None


@lru_cache
def get_settings() -> Settings:
    return Settings()
