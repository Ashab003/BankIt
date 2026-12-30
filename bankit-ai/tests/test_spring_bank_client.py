import asyncio
from datetime import date
from decimal import Decimal

import httpx
import pytest

from app.clients.models import TransactionQuery
from app.clients.spring_bank_client import BankUnavailableError, SpringBankClient

TRANSACTION = """[{"transaction_id": 7, "date": "2026-12-15T12:00:00", "direction": "SENT",
"type": "TRANSFER", "amount": "10.50", "counterparty": "Ravi", "description": null,
"status": "SUCCESS", "category": "FOOD"}]"""


def call(action, answer):
    """Runs one call against a fake backend. Returns the result and the request it received."""
    requests = []

    def backend(request: httpx.Request) -> httpx.Response:
        requests.append(request)
        if isinstance(answer, Exception):
            raise answer
        return answer

    async def run():
        transport = httpx.MockTransport(backend)
        async with httpx.AsyncClient(transport=transport, base_url="http://bank") as http:
            return await action(SpringBankClient(http, "the-key", "the-token"))

    return asyncio.run(run()), requests[0]


def test_both_proofs_are_sent():
    _, request = call(lambda bank: bank.get_accounts(), httpx.Response(200, text="[]"))

    assert request.method == "GET"
    assert request.url == "http://bank/internal/ai/accounts"
    assert request.headers["X-Service-Key"] == "the-key"
    assert request.headers["Authorization"] == "Bearer the-token"


def test_transactions_are_read_with_exact_amounts():
    found, _ = call(
        lambda bank: bank.find_transactions(TransactionQuery()),
        httpx.Response(200, text=TRANSACTION),
    )

    assert found[0].amount == Decimal("10.50")
    assert found[0].category == "FOOD"


def test_only_used_filters_are_sent_with_the_names_of_the_backend():
    query = TransactionQuery(
        from_date=date(2026, 12, 1), min_amount=Decimal("99.50"), category="FOOD",
        sort="largest", limit=3,
    )
    _, request = call(lambda bank: bank.find_transactions(query), httpx.Response(200, text="[]"))

    assert dict(request.url.params) == {
        "fromDate": "2026-12-01", "minAmount": "99.50", "category": "FOOD",
        "sort": "LARGEST", "limit": "3",
    }


@pytest.mark.parametrize(
    "answer",
    [
        httpx.Response(401),
        httpx.Response(500, text="secret detail"),
        httpx.Response(302, headers={"Location": "http://evil.example"}),
        httpx.Response(200, text="<html>secret detail</html>"),
        httpx.Response(200, text='[{"account_ending": "secret detail"}]'),
        httpx.ConnectError("secret detail"),
        httpx.ReadTimeout("secret detail"),
    ],
    ids=["refused", "crashed", "redirect", "not json", "wrong format", "not running", "slow"],
)
def test_every_problem_becomes_one_error_without_details(answer):
    with pytest.raises(BankUnavailableError) as error:
        call(lambda bank: bank.get_accounts(), answer)

    assert "secret detail" not in str(error.value)
