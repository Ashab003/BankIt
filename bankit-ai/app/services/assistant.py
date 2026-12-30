import asyncio
import logging
from dataclasses import dataclass
from datetime import date
from uuid import uuid4

from langchain_core.language_models import BaseChatModel
from langchain_core.messages import AIMessage, HumanMessage
from langgraph.checkpoint.base import BaseCheckpointSaver

from app.clients.bank_client import BankClient
from app.graph.assistant_graph import build_assistant_graph
from app.memory.conversation import Conversation
from app.tools.context import AssistantContext

log = logging.getLogger(__name__)


class AssistantUnavailableError(Exception):
    """The answer could not be created, for example because the LLM provider is down."""


class AssistantBusyError(AssistantUnavailableError):
    """The LLM provider's rate limit is reached. Trying again a little later works."""


@dataclass(frozen=True)
class Answer:
    text: str
    tools_used: list[str]


class AssistantService:
    def __init__(
        self, model: BaseChatModel, memory: BaseCheckpointSaver, timeout_seconds: float = 45
    ) -> None:
        self._graph = build_assistant_graph(model, memory)
        self._memory = memory
        self._timeout = timeout_seconds

    async def ask(
        self, question: str, conversation: Conversation, bank: BankClient, today: date
    ) -> Answer:
        # the id shows which messages are new, the result also contains the whole history
        new_message = HumanMessage(question, id=str(uuid4()))
        try:
            async with asyncio.timeout(self._timeout):
                result = await self._graph.ainvoke(
                    {"messages": [new_message]},
                    config={"configurable": {"thread_id": conversation.thread_id}},
                    context=AssistantContext(bank=bank, today=today),
                    durability="exit",  # save once at the end, not after every node
                )
        except Exception as error:
            # only the type: the message of a provider error can contain the customer's data
            log.error("The assistant failed: %s", type(error).__name__)
            # every provider answers "too many requests" with HTTP status 429
            if getattr(error, "status_code", None) == 429:
                raise AssistantBusyError(
                    "The assistant is busy. Please try again in a minute."
                ) from error
            raise AssistantUnavailableError("The assistant is not available right now.") from error

        ids = [message.id for message in result["messages"]]
        messages = result["messages"][ids.index(new_message.id) :]
        tools_used = [
            call["name"] for m in messages if isinstance(m, AIMessage) for call in m.tool_calls
        ]
        return Answer(text=messages[-1].text, tools_used=tools_used)

    async def forget(self, conversation: Conversation) -> None:
        """Deletes everything that was said in this conversation."""
        await self._memory.adelete_thread(conversation.thread_id)
