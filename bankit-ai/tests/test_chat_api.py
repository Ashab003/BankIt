import json
from datetime import date

import pytest
from fakes import ScriptedModel, wants
from fastapi.testclient import TestClient
from langchain_core.messages import AIMessage
from langgraph.checkpoint.memory import InMemorySaver
from test_tokens import PUBLIC_KEY, token

from app.api.chat import Services
from app.clients.sample_bank_client import SampleBankClient
from app.config.settings import Settings
from app.graph.assistant_graph import without_repeat
from app.main import create_app
from app.security.tokens import TokenVerifier
from app.services.assistant import AssistantService

BODY = {"question": "What is my balance?", "today": "2026-12-30"}


class Api:
    """The real endpoints, with a scripted LLM and sample data."""

    def __init__(self, replies: list) -> None:
        settings = Settings(_env_file=None, token_public_key=PUBLIC_KEY)
        self.model = ScriptedModel(replies=replies)
        self.tool_tokens: list[str] = []
        app = create_app(settings)
        app.state.services = Services(
            assistant=AssistantService(self.model, InMemorySaver()),
            verifier=TokenVerifier(settings),
            create_bank=self._create_bank,
        )
        self.http = TestClient(app)

    def _create_bank(self, tool_token: str) -> SampleBankClient:
        self.tool_tokens.append(tool_token)
        return SampleBankClient(date(2026, 12, 30))

    def ask(self, body=BODY, chat_token=None, **headers):
        headers = {"X-Tool-Token": "tool", **headers}
        headers["Authorization"] = f"Bearer {chat_token or token()}"
        return self.http.post("/v1/messages", json=body, headers=headers)

    def history(self, chat_token=None):
        return self.http.get(
            "/v1/messages", headers={"Authorization": f"Bearer {chat_token or token()}"}
        ).json()


def test_a_question_is_answered_with_the_tool_token_of_the_customer():
    api = Api([wants(("get_accounts", {})), AIMessage("You have ₹42,350.75.")])

    response = api.ask()

    assert response.status_code == 200
    assert response.json() == {"answer": "You have ₹42,350.75."}
    assert api.tool_tokens == ["tool"]


def test_history_shows_questions_and_answers_but_no_tool_results():
    api = Api([wants(("get_accounts", {})), AIMessage("the answer")])
    api.ask()

    assert api.history() == [
        {"role": "user", "text": "What is my balance?"},
        {"role": "assistant", "text": "the answer"},
    ]


def test_another_customer_sees_an_empty_history():
    api = Api([AIMessage("private")])
    api.ask()

    # the same conversation id, but the token belongs to customer 43
    assert api.history(token(sub="43")) == []


def test_delete_removes_the_messages():
    api = Api([AIMessage("private")])
    api.ask()

    response = api.http.delete("/v1/messages", headers={"Authorization": f"Bearer {token()}"})

    assert response.status_code == 204
    assert api.history() == []


@pytest.mark.parametrize("method", ["GET", "POST", "DELETE"])
@pytest.mark.parametrize("header", [None, "", "Bearer", "Bearer abc", "Basic abc"])
def test_every_endpoint_needs_a_valid_token(method, header):
    api = Api([])
    headers = {"X-Tool-Token": "tool"} | ({} if header is None else {"Authorization": header})

    response = api.http.request(
        method, "/v1/messages", json=BODY if method == "POST" else None, headers=headers
    )

    assert response.status_code == 401
    assert api.model.received == []


def test_a_tool_token_cannot_be_used_for_the_chat():
    assert Api([]).ask(chat_token=token(aud="bankit-internal")).status_code == 401


@pytest.mark.parametrize(
    "body",
    [{}, BODY | {"question": ""}, BODY | {"question": "x" * 1001}, BODY | {"today": "soon"}],
)
def test_a_wrong_body_is_refused(body):
    assert Api([]).ask(body=body).status_code == 422


def test_problems_have_their_own_status_and_no_details():
    class RateLimited(Exception):
        status_code = 429

    api = Api([RateLimited("secret"), RuntimeError("secret")])
    busy, broken = api.ask(), api.ask()

    assert (busy.status_code, broken.status_code) == (429, 503)
    assert "secret" not in json.dumps([busy.json(), broken.json()])


@pytest.mark.parametrize("space", ["", " ", "\n\n"])
def test_an_answer_written_twice_is_shown_and_remembered_once(space):
    sentence = "You spent ₹15,600.00 on travel."
    api = Api([AIMessage(sentence + space + sentence)])

    assert api.ask().json() == {"answer": sentence}
    assert api.history()[-1]["text"] == sentence


@pytest.mark.parametrize("text", ["55", "₹10 ₹10", "You spent ₹500.00 in May and ₹500.00 in June."])
def test_other_answers_are_not_changed(text):
    assert without_repeat(text) == text


def test_bold_marks_are_removed_because_the_page_shows_plain_text():
    assert Api([AIMessage("You spent **₹500.00**.")]).ask().json() == {"answer": "You spent ₹500.00."}
