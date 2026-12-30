import logging
from collections.abc import AsyncIterator
from contextlib import asynccontextmanager

import httpx
from fastapi import FastAPI

from app.api import chat, health
from app.clients.llm import create_llm
from app.clients.spring_bank_client import SpringBankClient
from app.config.settings import Settings, get_settings
from app.memory.redis_memory import open_memory
from app.security.tokens import TokenVerifier
from app.services.assistant import AssistantService


@asynccontextmanager
async def open_services(settings: Settings) -> AsyncIterator[chat.Services]:
    """Creates everything the chat needs. A missing setting stops the startup with a clear error."""
    if settings.service_key is None or not settings.service_key.get_secret_value():
        raise ValueError("BANKIT_AI_SERVICE_KEY is not set. Run scripts/create_keys.py")
    service_key = settings.service_key.get_secret_value()
    verifier = TokenVerifier(settings)
    model = create_llm(settings)

    async with (
        open_memory(settings) as memory,
        httpx.AsyncClient(base_url=settings.backend_url, timeout=10) as http,
    ):
        yield chat.Services(
            assistant=AssistantService(model, memory),
            verifier=verifier,
            create_bank=lambda tool_token: SpringBankClient(http, service_key, tool_token),
        )


def create_app(settings: Settings | None = None) -> FastAPI:
    """Builds the application. Tests pass their own settings, uvicorn uses the real ones."""
    settings = settings or get_settings()
    logging.basicConfig(level=settings.log_level)
    # httpx logs every address, and ours contain the dates and amounts a customer asked for
    logging.getLogger("httpx").setLevel(logging.WARNING)

    @asynccontextmanager
    async def lifespan(app: FastAPI) -> AsyncIterator[None]:
        async with open_services(settings) as services:
            app.state.services = services
            yield

    # the interactive API docs are only for development
    is_development = settings.environment == "development"

    app = FastAPI(
        title="BankIt AI",
        docs_url="/docs" if is_development else None,
        redoc_url=None,
        openapi_url="/openapi.json" if is_development else None,
        lifespan=lifespan,
    )
    app.include_router(health.router)
    app.include_router(chat.router)
    return app
