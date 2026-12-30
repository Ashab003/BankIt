from collections import defaultdict
from datetime import date, datetime, time, timedelta
from decimal import Decimal

from app.clients.bank_client import BankClient
from app.clients.models import (
    Account,
    CategoryTotal,
    CounterpartyTotal,
    FraudAlert,
    MoneySummary,
    Transaction,
    TransactionQuery,
)

# (days ago, direction, type, amount, counterparty, description, category)
SAMPLE_ROWS = [
    (0, "SENT", "TRANSFER", "450.00", "Priya Sharma", "Lunch", "FOOD"),
    (1, "SENT", "TRANSFER", "12000.00", "Rahul Verma", "New phone", "SHOPPING"),
    (2, "RECEIVED", "TRANSFER", "1500.00", "Anita Rao", "Trip share", None),
    (4, "SENT", "WITHDRAWAL", "3000.00", "BankIt Cash", "Cash withdrawal", None),
    (6, "SENT", "TRANSFER", "799.50", "Priya Sharma", None, None),
    (9, "RECEIVED", "DEPOSIT", "20000.00", "BankIt Cash", "Cash deposit", None),
    (15, "SENT", "TRANSFER", "8500.00", "Suresh Patel", "Rent share", "RENT"),
    (33, "SENT", "TRANSFER", "8500.00", "Suresh Patel", "Rent share", "RENT"),
    (36, "SENT", "TRANSFER", "2200.00", "Priya Sharma", "Groceries", "FOOD"),
    (38, "SENT", "TRANSFER", "8000.00", "Rahul Verma", "Winter clothes", "SHOPPING"),
    (40, "RECEIVED", "DEPOSIT", "25000.00", "BankIt Cash", "Cash deposit", None),
]

# (transaction id, rule, explanation, severity, status)
SAMPLE_ALERTS = [
    (
        999,
        "UNUSUAL_AMOUNT",
        "The amount was much higher than your usual transfers.",
        "MEDIUM",
        "OPEN",
    ),
    (
        991,
        "ACCOUNT_DRAINING",
        "The transfer used most of the money in your account.",
        "HIGH",
        "FALSE_POSITIVE",
    ),
]


class SampleBankClient(BankClient):
    """Made-up data for building the assistant. It never contains a real customer.

    The sums here only imitate the backend, which does the real calculations.
    """

    def __init__(self, today: date) -> None:
        self._transactions = [
            Transaction(
                transaction_id=1000 - position,
                date=datetime.combine(today - timedelta(days=days_ago), time(12)),
                direction=direction,
                type=type_,
                amount=Decimal(amount),
                counterparty=counterparty,
                description=description,
                status="SUCCESS",
                category=category,
            )
            for position, (days_ago, direction, type_, amount, counterparty, description, category)
            in enumerate(SAMPLE_ROWS)
        ]

    async def get_accounts(self) -> list[Account]:
        return [
            Account(account_ending="4821", balance=Decimal("42350.75"), currency="INR", status="ACTIVE")
        ]

    async def find_transactions(self, query: TransactionQuery) -> list[Transaction]:
        found = [
            t
            for t in self._transactions
            if (query.from_date is None or t.date.date() >= query.from_date)
            and (query.to_date is None or t.date.date() <= query.to_date)
            and (query.min_amount is None or t.amount >= query.min_amount)
            and (query.direction is None or t.direction == query.direction)
            and (query.type is None or t.type == query.type)
            and (query.category is None or t.category == query.category)
        ]
        if query.sort == "largest":
            found.sort(key=lambda t: t.amount, reverse=True)
        else:
            found.sort(key=lambda t: t.date, reverse=True)
        return found[: query.limit]

    async def get_summary(self, from_date: date, to_date: date) -> MoneySummary:
        in_period = [t for t in self._transactions if from_date <= t.date.date() <= to_date]

        sent_to: dict[str, Decimal] = defaultdict(Decimal)
        by_category: dict[str, Decimal] = defaultdict(Decimal)
        for t in in_period:
            if t.direction == "SENT":
                sent_to[t.counterparty] += t.amount
                is_cash = t.type == "WITHDRAWAL"
                name = t.category or ("CASH_WITHDRAWAL" if is_cash else "UNCATEGORISED")
                by_category[name] += t.amount

        def largest_first(totals: dict[str, Decimal]) -> list[tuple[str, Decimal]]:
            return sorted(totals.items(), key=lambda item: item[1], reverse=True)

        return MoneySummary(
            from_date=from_date,
            to_date=to_date,
            transaction_count=len(in_period),
            total_sent=sum(sent_to.values(), Decimal("0.00")),
            total_received=sum(
                (t.amount for t in in_period if t.direction == "RECEIVED"), Decimal("0.00")
            ),
            top_recipients=[
                CounterpartyTotal(counterparty=n, amount=a) for n, a in largest_first(sent_to)[:5]
            ],
            sent_by_category=[
                CategoryTotal(category=n, amount=a) for n, a in largest_first(by_category)
            ],
        )

    async def get_fraud_alerts(self, limit: int) -> list[FraudAlert]:
        by_id = {t.transaction_id: t for t in self._transactions}
        return [
            FraudAlert(
                alert_id=50 - position,
                transaction_id=transaction_id,
                transaction_date=by_id[transaction_id].date,
                amount=by_id[transaction_id].amount,
                recipient=by_id[transaction_id].counterparty,
                rule=rule,
                explanation=explanation,
                severity=severity,
                status=status,
            )
            for position, (transaction_id, rule, explanation, severity, status)
            in enumerate(SAMPLE_ALERTS)
        ][:limit]
