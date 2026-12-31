"""What the assistant is allowed to know about a customer's money.

Fields that are not listed here are dropped, so they can never reach the LLM.
"""

from datetime import date, datetime
from decimal import Decimal
from typing import Annotated, Literal

from pydantic import AfterValidator, BaseModel, Field

from app.security.private_data import hide_private_data

Direction = Literal["SENT", "RECEIVED"]
TransactionType = Literal["TRANSFER", "DEPOSIT", "WITHDRAWAL"]
SortOrder = Literal["newest", "largest"]
Category = Literal[
    "FOOD", "SHOPPING", "RENT", "BILLS", "TRAVEL", "HEALTH", "ENTERTAINMENT", "OTHER"
]

# typed by a user, so it is data and never an instruction. It can contain anything, even an account number
TypedText = Annotated[str, AfterValidator(hide_private_data)]


class Account(BaseModel):
    # exactly 4 digits, so a full account number is refused here
    account_ending: str = Field(pattern=r"^\d{4}$")
    balance: Decimal
    currency: str
    status: str


class Transaction(BaseModel):
    transaction_id: int
    date: datetime
    direction: Direction
    type: TransactionType
    amount: Decimal
    counterparty: TypedText
    description: TypedText | None
    status: str
    category: Category | None = None  # chosen by the sender, only set on money sent


class TransactionQuery(BaseModel):
    from_date: date | None = None
    to_date: date | None = None  # this day is included
    min_amount: Decimal | None = None
    direction: Direction | None = None
    type: TransactionType | None = None
    category: Category | None = None
    sort: SortOrder = "newest"
    limit: int = Field(default=10, ge=1, le=20)


class FraudAlert(BaseModel):
    """An alert that BankIt's fraud detection has already created for a transfer.

    The original alert text contains the exact limits of the rules. It is left out on purpose.
    """

    alert_id: int
    transaction_id: int
    transaction_date: datetime
    amount: Decimal
    recipient: TypedText
    rule: Literal[
        "HIGH_VALUE_TRANSACTION", "RAPID_TRANSFERS", "UNUSUAL_AMOUNT", "ACCOUNT_DRAINING"
    ]
    explanation: str  # written by the backend, without any limits
    severity: Literal["LOW", "MEDIUM", "HIGH"]
    status: Literal["OPEN", "UNDER_REVIEW", "RESOLVED", "FALSE_POSITIVE"]


class CounterpartyTotal(BaseModel):
    counterparty: TypedText
    amount: Decimal


class CategoryTotal(BaseModel):
    category: str  # a Category, CASH_WITHDRAWAL or UNCATEGORISED
    amount: Decimal


class MoneySummary(BaseModel):
    from_date: date
    to_date: date
    transaction_count: int
    # same meaning as on the BankIt dashboard: withdrawals count as sent, deposits as received
    total_sent: Decimal
    total_received: Decimal
    top_recipients: list[CounterpartyTotal]
    sent_by_category: list[CategoryTotal]  # largest first, adds up to total_sent
