from langchain.chat_models import init_chat_model
from langchain_core.language_models import BaseChatModel

from app.config.settings import Settings


def create_llm(settings: Settings) -> BaseChatModel:
    """The only place that knows which LLM provider is used."""
    if settings.llm_api_key is None or not settings.llm_api_key.get_secret_value():
        raise ValueError("BANKIT_AI_LLM_API_KEY is not set. Put it in bankit-ai/.env")

    return init_chat_model(
        model=settings.llm_model,
        model_provider=settings.llm_provider,
        api_key=settings.llm_api_key,
        temperature=0,  # the same question should give the same answer
        timeout=20,
        max_retries=2,
    )
