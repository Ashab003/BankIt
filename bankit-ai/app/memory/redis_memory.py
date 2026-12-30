from collections.abc import AsyncIterator
from contextlib import asynccontextmanager

from langgraph.checkpoint.redis.aio import AsyncRedisSaver
from redis.asyncio import Redis

from app.config.settings import Settings

SEVEN_DAYS_IN_MINUTES = 7 * 24 * 60


@asynccontextmanager
async def open_memory(settings: Settings) -> AsyncIterator[AsyncRedisSaver]:
    """Connects to the assistant's own Redis and closes the connection at the end."""
    if settings.redis_password is None or not settings.redis_password.get_secret_value():
        raise ValueError("BANKIT_AI_REDIS_PASSWORD is not set. Put it in bankit-ai/.env")

    client = Redis(
        host=settings.redis_host,
        port=settings.redis_port,
        password=settings.redis_password.get_secret_value(),
        socket_connect_timeout=3,
    )
    try:
        memory = AsyncRedisSaver(
            redis_client=client,
            # reading a conversation starts its seven days again
            ttl={"default_ttl": SEVEN_DAYS_IN_MINUTES, "refresh_on_read": True},
        )
        await memory.asetup()  # creates the search indexes, if they are missing
        yield memory
    finally:
        await client.aclose()
