import asyncio
from datetime import date
from uuid import uuid4

import pytest
from fakes import ScriptedModel, wants
from langchain_core.messages import AIMessage, SystemMessage, ToolMessage
from langgraph.checkpoint.memory import InMemorySaver

from app.clients.llm import create_llm
from app.clients.sample_bank_client import SampleBankClient
from app.config.settings import Settings
from app.graph.assistant_graph import MAX_TOOL_ROUNDS, NO_ANSWER
from app.memory.conversation import Conversation
from app.services.assistant import AssistantBusyError, AssistantService, AssistantUnavailableError

TODAY = date(2026, 12, 30)


def ask(model: ScriptedModel, **options):
    service = AssistantService(model, InMemorySaver(), **options)
    conversation = Conversation(customer_id=1, conversation_id=uuid4())
    return asyncio.run(service.ask("a question", conversation, SampleBankClient(TODAY), TODAY))


def test_the_llm_gets_the_tool_result_and_then_answers():
    model = ScriptedModel(replies=[wants(("get_accounts", {})), AIMessage("You have ₹42,350.75.")])

    answer = ask(model)

    assert answer.text == "You have ₹42,350.75."
    assert answer.tools_used == ["get_accounts"]
    tool_result = model.received[1][-1]
    assert isinstance(tool_result, ToolMessage)
    assert "42350.75" in tool_result.content


def test_a_question_can_be_answered_without_tools():
    answer = ask(ScriptedModel(replies=[AIMessage("Hello!")]))

    assert (answer.text, answer.tools_used) == ("Hello!", [])


def test_several_tools_can_run_for_one_question():
    model = ScriptedModel(
        replies=[
            wants(("get_accounts", {}), ("search_transactions", {"limit": 1})),
            AIMessage("done"),
        ]
    )

    answer = ask(model)

    assert answer.tools_used == ["get_accounts", "search_transactions"]
    assert [type(m) for m in model.received[1][-2:]] == [ToolMessage, ToolMessage]


def test_the_llm_can_correct_a_wrong_argument():
    model = ScriptedModel(
        replies=[
            wants(("search_transactions", {"limit": 500})),
            wants(("search_transactions", {"limit": 5})),
            AIMessage("done"),
        ]
    )

    assert ask(model).text == "done"
    assert model.received[1][-1].status == "error"
    assert model.received[2][-1].status == "success"


def test_an_llm_that_never_stops_asking_is_stopped():
    # a new message each time, LangGraph replaces a message that has the same id
    model = ScriptedModel(replies=[wants(("get_accounts", {})) for _ in range(50)])

    assert ask(model).text == NO_ANSWER
    assert len(model.received) == MAX_TOOL_ROUNDS


def test_an_empty_reply_becomes_a_clear_message():
    assert ask(ScriptedModel(replies=[AIMessage("  ")])).text == NO_ANSWER


def test_the_system_prompt_comes_first_and_has_the_date():
    model = ScriptedModel(replies=[AIMessage("ok")])
    ask(model)

    first = model.received[0][0]
    assert isinstance(first, SystemMessage)
    assert "Wednesday, 30 December 2026" in first.content


def test_a_provider_failure_hides_the_details(caplog):
    model = ScriptedModel(replies=[RuntimeError("provider said: secret detail")])

    with pytest.raises(AssistantUnavailableError) as error:
        ask(model)

    assert "secret detail" not in str(error.value)
    assert "secret detail" not in caplog.text


def test_a_rate_limit_asks_the_customer_to_wait():
    class RateLimited(Exception):
        status_code = 429

    with pytest.raises(AssistantBusyError):
        ask(ScriptedModel(replies=[RateLimited()]))


def test_a_slow_answer_is_stopped():
    class SlowModel(ScriptedModel):
        async def _agenerate(self, *args, **kwargs):
            await asyncio.sleep(5)

    with pytest.raises(AssistantUnavailableError):
        ask(SlowModel(replies=[]), timeout_seconds=0.05)


def test_a_missing_api_key_gives_a_helpful_error():
    with pytest.raises(ValueError, match="BANKIT_AI_LLM_API_KEY"):
        create_llm(Settings(_env_file=None, llm_api_key=None))


def test_the_api_key_is_never_printed():
    settings = Settings(_env_file=None, llm_api_key="not-a-real-key")

    assert "not-a-real-key" not in repr(settings)
    assert "not-a-real-key" not in repr(create_llm(settings))
