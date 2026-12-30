from dataclasses import dataclass
from uuid import UUID

from langchain_core.messages import AIMessage, AnyMessage, HumanMessage, ToolMessage

MAX_TURNS = 6


@dataclass(frozen=True)
class Conversation:
    """Says whose conversation it is. Both ids come from our own code, never from the LLM."""

    customer_id: int
    conversation_id: UUID

    @property
    def thread_id(self) -> str:
        # the customer is part of the key, so a guessed conversation id finds nothing
        return f"{self.customer_id}:{self.conversation_id}"


def recent_messages(messages: list[AnyMessage]) -> list[AnyMessage]:
    """The part of the history that is sent to the LLM: the last few turns.

    A turn is one question with everything that followed it, so it is never cut in the middle.
    """
    questions = [i for i, message in enumerate(messages) if isinstance(message, HumanMessage)]
    start = questions[-MAX_TURNS] if len(questions) > MAX_TURNS else 0
    return _without_unanswered_tool_calls(messages[start:])


def _without_unanswered_tool_calls(messages: list[AnyMessage]) -> list[AnyMessage]:
    # If a tool failed, its request was saved without a result. LLM providers refuse such a
    # history, so without this the conversation would be broken forever.
    answered = {m.tool_call_id for m in messages if isinstance(m, ToolMessage)}
    dropped: set[str] = set()
    kept: list[AnyMessage] = []

    for message in messages:
        if isinstance(message, AIMessage) and message.tool_calls:
            ids = {call["id"] for call in message.tool_calls}
            if not ids <= answered:
                dropped |= ids
                continue
        if isinstance(message, ToolMessage) and message.tool_call_id in dropped:
            continue
        kept.append(message)
    return kept
