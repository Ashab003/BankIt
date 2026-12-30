from datetime import date
from typing import Any, TypeVar

import httpx
from pydantic import TypeAdapter, ValidationError

from app.clients.bank_client import BankClient
from app.clients.models import Account, FraudAlert, MoneySummary, Transaction, TransactionQuery

T = TypeVar("T")

_ACCOUNTS = TypeAdapter(list[Account])
_TRANSACTIONS = TypeAdapter(list[Transaction])
_SUMMARY = TypeAdapter(MoneySummary)
_FRAUD_ALERTS = TypeAdapter(list[FraudAlert])


class BankUnavailableError(Exception):
    """The BankIt backend did not give a usable answer."""


class SpringBankClient(BankClient):
    """Reads the data of one customer from the BankIt backend.

    The customer is inside the tool token, which only the backend can create. This class cannot
    choose another one.
    """

    def __init__(self, http: httpx.AsyncClient, service_key: str, tool_token: str) -> None:
        self._http = http
        self._headers = {"X-Service-Key": service_key, "Authorization": f"Bearer {tool_token}"}

    async def get_accounts(self) -> list[Account]:
        return await self._get("/accounts", _ACCOUNTS)

    async def find_transactions(self, query: TransactionQuery) -> list[Transaction]:
        return await self._get(
            "/transactions",
            _TRANSACTIONS,
            fromDate=query.from_date,
            toDate=query.to_date,
            minAmount=query.min_amount,
            direction=query.direction,
            type=query.type,
            category=query.category,
            sort=query.sort.upper(),
            limit=query.limit,
        )

    async def get_summary(self, from_date: date, to_date: date) -> MoneySummary:
        return await self._get(
            "/transactions/summary", _SUMMARY, fromDate=from_date, toDate=to_date
        )

    async def get_fraud_alerts(self, limit: int) -> list[FraudAlert]:
        return await self._get("/fraud-alerts", _FRAUD_ALERTS, limit=limit)

    async def _get(self, path: str, answer_type: TypeAdapter[T], **filters: Any) -> T:
        params = {name: str(value) for name, value in filters.items() if value is not None}
        try:
            response = await self._http.get(
                f"/internal/ai{path}", params=params, headers=self._headers
            )
        except httpx.HTTPError as error:
            raise BankUnavailableError(f"No answer: {type(error).__name__}") from error

        # redirects are not followed, so the keys can never be sent to another address
        if response.status_code != 200:
            raise BankUnavailableError(f"The backend answered with {response.status_code}")
        try:
            return answer_type.validate_json(response.content)
        except ValidationError as error:
            # "from None", because the original error contains the customer's data
            raise BankUnavailableError(
                f"The backend sent an unexpected format ({error.error_count()} problems)"
            ) from None
