import asyncio
import logging
from dataclasses import dataclass
from datetime import date
from typing import Literal
from uuid import uuid4

from langchain_core.language_models import BaseChatModel
from langchain_core.messages import AIMessage, HumanMessage
from langgraph.checkpoint.base import BaseCheckpointSaver
from langsmith import tracing_context

from app.clients.bank_client import BankClient
from app.graph.assistant_graph import build_assistant_graph
from app.memory.conversation import Conversation
from app.security.private_data import hide_private_data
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


@dataclass(frozen=True)
class ChatMessage:
    role: Literal["user", "assistant"]
    text: str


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
        new_message = HumanMessage(hide_private_data(question), id=str(uuid4()))
        try:
            # LangChain can copy every chat to LangSmith, another company. Never do that, whatever
            # the environment says
            with tracing_context(enabled=False):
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
        log.info("Answered with tools: %s", ", ".join(tools_used) or "none")
        return Answer(text=messages[-1].text, tools_used=tools_used)

    async def forget(self, conversation: Conversation) -> None:
        """Deletes everything that was said in this conversation."""
        try:
            await self._memory.adelete_thread(conversation.thread_id)
        except Exception as error:
            raise self._memory_problem(error) from error

    async def history(self, conversation: Conversation) -> list[ChatMessage]:
        """The questions and answers, without the tool calls in between."""
        try:
            state = await self._graph.aget_state(
                {"configurable": {"thread_id": conversation.thread_id}}
            )
        except Exception as error:
            raise self._memory_problem(error) from error

        history = []
        for message in state.values.get("messages", []):
            if isinstance(message, HumanMessage):
                history.append(ChatMessage("user", message.text))
            elif isinstance(message, AIMessage) and not message.tool_calls:
                history.append(ChatMessage("assistant", message.text))
        return history

    @staticmethod
    def _memory_problem(error: Exception) -> AssistantUnavailableError:
        log.error("The chat memory failed: %s", type(error).__name__)
        return AssistantUnavailableError("The assistant is not available right now.")
