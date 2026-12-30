from abc import ABC, abstractmethod
from datetime import date

from app.clients.models import Account, FraudAlert, MoneySummary, Transaction, TransactionQuery


class BankClient(ABC):
    """Read-only access to the data of one customer.

    A client always belongs to exactly one customer, so no method takes a user id.
    """

    @abstractmethod
    async def get_accounts(self) -> list[Account]: ...

    @abstractmethod
    async def find_transactions(self, query: TransactionQuery) -> list[Transaction]: ...

    @abstractmethod
    async def get_summary(self, from_date: date, to_date: date) -> MoneySummary: ...

    @abstractmethod
    async def get_fraud_alerts(self, limit: int) -> list[FraudAlert]:
        """Newest first, and only for transfers this customer sent, never for received ones."""
