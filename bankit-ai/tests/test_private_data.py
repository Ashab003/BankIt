import asyncio
from datetime import date
from uuid import uuid4

import pytest
from fakes import ScriptedModel, wants
from langchain_core.messages import AIMessage
from langgraph.checkpoint.memory import InMemorySaver
from langsmith.utils import get_env_var, tracing_is_enabled

from app.clients.models import Transaction
from app.clients.sample_bank_client import SampleBankClient
from app.memory.conversation import Conversation
from app.security.private_data import hide_private_data
from app.services.assistant import AssistantService

TODAY = date(2026, 12, 30)


@pytest.mark.parametrize(
    ("typed", "sent"),
    [
        ("Did I pay 1234567890?", "Did I pay XXXX7890?"),
        ("card 4111 1111 1111 1234", "card XXXX1234"),
        ("card 4111-1111-1111-1234", "card XXXX1234"),
        ("my OTP is 4821", "my OTP is [removed]"),
        ("PIN: 123456 please", "PIN: [removed] please"),
        ("my password is Secret123!", "my password is [removed]"),
        ("token eyJhbGciOi.eyJzdWIi.c2ln-x", "token [removed]"),
    ],
)
def test_secrets_are_removed(typed, sent):
    assert hide_private_data(typed) == sent


@pytest.mark.parametrize(
    "text",
    [
        "Payments over 5000 from 2026-12-01 to 2026-12-31",
        "Did I spend ₹1,25,000.00 or 12500000?",
        "My password is wrong, what do I do?",
        "How do I get an OTP?",
        "Compare 2025 2026",
    ],
)
def test_normal_questions_stay_the_same(text):
    assert hide_private_data(text) == text


def test_the_llm_and_the_memory_never_get_an_account_number_from_a_question():
    model = ScriptedModel(replies=[AIMessage("ok")])
    service = AssistantService(model, InMemorySaver())
    conversation = Conversation(1, uuid4())

    asyncio.run(
        service.ask("Who is 1234567890?", conversation, SampleBankClient(TODAY), TODAY)
    )
    history = asyncio.run(service.history(conversation))

    assert model.received[0][-1].text == "Who is XXXX7890?"
    assert history[0].text == "Who is XXXX7890?"


def test_names_and_descriptions_from_the_bank_are_cleaned_too():
    transaction = Transaction(
        transaction_id=1,
        date="2026-12-30T10:00:00",
        direction="SENT",
        type="TRANSFER",
        amount="1234567890.00",
        counterparty="Ravi 1234567890",
        description="to account 9876543210, OTP 4821",
        status="SUCCESS",
    )

    assert transaction.counterparty == "Ravi XXXX7890"
    assert transaction.description == "to account XXXX3210, OTP [removed]"
    assert str(transaction.amount) == "1234567890.00"  # real amounts are never touched


def test_langsmith_never_gets_the_chat_even_if_it_is_turned_on(monkeypatch):
    monkeypatch.setenv("LANGSMITH_TRACING", "true")
    monkeypatch.setenv("LANGSMITH_ENDPOINT", "http://127.0.0.1:9")  # nothing leaves this computer
    get_env_var.cache_clear()  # LangSmith remembers the old value
    assert tracing_is_enabled()
    seen = []

    class WatchingModel(ScriptedModel):
        def _generate(self, *args, **kwargs):
            seen.append(tracing_is_enabled())
            return super()._generate(*args, **kwargs)

    model = WatchingModel(replies=[wants(("get_accounts", {})), AIMessage("done")])
    service = AssistantService(model, InMemorySaver())
    asyncio.run(service.ask("hi", Conversation(1, uuid4()), SampleBankClient(TODAY), TODAY))

    get_env_var.cache_clear()

    assert seen == [False, False]
