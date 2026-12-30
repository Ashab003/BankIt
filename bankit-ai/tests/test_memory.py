import asyncio
from contextlib import asynccontextmanager
from datetime import date
from uuid import uuid4

import pytest
from fakes import ScriptedModel, wants
from langchain_core.messages import AIMessage, HumanMessage, ToolMessage
from langgraph.checkpoint.memory import InMemorySaver

from app.clients.sample_bank_client import SampleBankClient
from app.config.settings import get_settings
from app.memory.conversation import MAX_TURNS, Conversation, recent_messages
from app.memory.redis_memory import open_memory
from app.services.assistant import AssistantService, AssistantUnavailableError

TODAY = date(2026, 12, 30)


@asynccontextmanager
async def in_memory():
    yield InMemorySaver()


def in_redis():
    return open_memory(get_settings())


# the same tests run without Docker, and with -m redis against the real Redis
both_memories = pytest.mark.parametrize(
    "open_store", [in_memory, pytest.param(in_redis, marks=pytest.mark.redis)]
)


def conversation(customer_id: int = 1) -> Conversation:
    return Conversation(customer_id=customer_id, conversation_id=uuid4())


async def ask(service: AssistantService, chat: Conversation, question: str):
    return await service.ask(question, chat, SampleBankClient(TODAY), TODAY)


def questions_in(messages) -> list[str]:
    return [m.content for m in messages if isinstance(m, HumanMessage)]


@both_memories
def test_a_follow_up_question_comes_with_the_earlier_messages(open_store):
    async def run():
        model = ScriptedModel(
            replies=[wants(("get_accounts", {})), AIMessage("first answer"), AIMessage("second")]
        )
        chat = conversation()
        async with open_store() as store:
            service = AssistantService(model, store)
            await ask(service, chat, "first")
            answer = await ask(service, chat, "and now?")
            await service.forget(chat)
        assert questions_in(model.received[-1]) == ["first", "and now?"]
        assert "first answer" in [m.content for m in model.received[-1]]
        # only the tools of this question, not the ones from before
        assert answer.tools_used == []

    asyncio.run(run())


@both_memories
def test_another_customer_cannot_open_a_conversation(open_store):
    async def run():
        model = ScriptedModel(replies=[AIMessage("a"), AIMessage("b")])
        mine = conversation(customer_id=1)
        same_id_other_customer = Conversation(2, mine.conversation_id)
        async with open_store() as store:
            service = AssistantService(model, store)
            await ask(service, mine, "my secret")
            await ask(service, same_id_other_customer, "what did they say?")
            await service.forget(mine)
            await service.forget(same_id_other_customer)
        assert questions_in(model.received[-1]) == ["what did they say?"]

    asyncio.run(run())


@both_memories
def test_forget_deletes_only_this_conversation(open_store):
    async def run():
        model = ScriptedModel(replies=[AIMessage(str(i)) for i in range(4)])
        first, second = conversation(), conversation()
        async with open_store() as store:
            service = AssistantService(model, store)
            await ask(service, first, "one")
            await ask(service, second, "two")
            await service.forget(first)
            await ask(service, first, "one again")
            await ask(service, second, "two again")
            await service.forget(first)
            await service.forget(second)
        assert questions_in(model.received[2]) == ["one again"]
        assert questions_in(model.received[3]) == ["two", "two again"]

    asyncio.run(run())


@pytest.mark.redis
def test_redis_keeps_a_conversation_after_a_restart_and_deletes_it_after_seven_days():
    async def run():
        model = ScriptedModel(replies=[AIMessage("a"), AIMessage("b")])
        chat = conversation()
        async with in_redis() as store:
            await ask(AssistantService(model, store), chat, "before")

        # a new connection and a new service, as after a restart
        async with in_redis() as store:
            service = AssistantService(model, store)
            await ask(service, chat, "after")

            pattern = f"*{chat.conversation_id}*"
            keys = [key async for key in store._redis.scan_iter(pattern)]
            lifetimes = [await store._redis.ttl(key) for key in keys]
            await service.forget(chat)
            left = [key async for key in store._redis.scan_iter(pattern)]

        assert questions_in(model.received[-1]) == ["before", "after"]
        week = 7 * 24 * 60 * 60
        assert keys and all(week - 60 <= seconds <= week for seconds in lifetimes)
        assert left == []

    asyncio.run(run())


def test_a_conversation_still_works_after_a_tool_crashed():
    class BrokenBank(SampleBankClient):
        async def get_accounts(self):
            raise RuntimeError("backend is down")

    async def run():
        model = ScriptedModel(replies=[wants(("get_accounts", {})), AIMessage("works again")])
        service = AssistantService(model, InMemorySaver())
        chat = conversation()
        with pytest.raises(AssistantUnavailableError):
            await service.ask("balance?", chat, BrokenBank(TODAY), TODAY)

        assert (await ask(service, chat, "try again")).text == "works again"
        # the request without a result is not sent to the LLM
        assert not any(isinstance(m, AIMessage) and m.tool_calls for m in model.received[-1])

    asyncio.run(run())


def test_only_the_last_turns_are_sent_and_no_turn_is_cut():
    history = []
    for i in range(MAX_TURNS + 3):
        call = {"name": "get_accounts", "args": {}, "id": f"c{i}"}
        history += [
            HumanMessage(f"q{i}"),
            AIMessage("", tool_calls=[call]),
            ToolMessage("result", tool_call_id=f"c{i}"),
            AIMessage(f"a{i}"),
        ]

    sent = recent_messages(history)

    assert questions_in(sent) == [f"q{i}" for i in range(3, MAX_TURNS + 3)]
    assert len(sent) == MAX_TURNS * 4
