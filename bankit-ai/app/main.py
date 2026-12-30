import logging

from fastapi import FastAPI

from app.api import health
from app.config.settings import Settings, get_settings


def create_app(settings: Settings | None = None) -> FastAPI:
    """Builds the application. Tests pass their own settings, uvicorn uses the real ones."""
    settings = settings or get_settings()
    logging.basicConfig(level=settings.log_level)

    # the interactive API docs are only for development
    is_development = settings.environment == "development"

    app = FastAPI(
        title="BankIt AI",
        docs_url="/docs" if is_development else None,
        redoc_url=None,
        openapi_url="/openapi.json" if is_development else None,
    )
    app.include_router(health.router)
    return app
