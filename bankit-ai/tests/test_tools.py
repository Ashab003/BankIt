import asyncio
import json
from datetime import date
from decimal import Decimal
from typing import get_args

import pytest
from langchain_core.messages import AIMessage, ToolMessage
from langgraph.graph import START, MessagesState, StateGraph
from langgraph.prebuilt import ToolNode
from pydantic import ValidationError

from app.clients.models import Account, FraudAlert
from app.clients.sample_bank_client import SampleBankClient
from app.tools import ALL_TOOLS
from app.tools.context import AssistantContext
from app.tools.help import KNOWLEDGE_DIR, HelpTopic

TODAY = date(2026, 12, 30)


def call_tool(name: str, **args) -> ToolMessage:
    """Runs a tool the way LangGraph does it when the LLM asks for it."""
    graph = StateGraph(MessagesState, context_schema=AssistantContext)
    graph.add_node("tools", ToolNode(ALL_TOOLS))
    graph.add_edge(START, "tools")

    request = AIMessage("", tool_calls=[{"name": name, "args": args, "id": "call-1"}])
    context = AssistantContext(bank=SampleBankClient(TODAY), today=TODAY)
    result = asyncio.run(graph.compile().ainvoke({"messages": [request]}, context=context))
    return result["messages"][-1]


def data_from(name: str, **args):
    message = call_tool(name, **args)
    assert message.status == "success", message.content
    return json.loads(message.content)


def test_accounts_show_the_balance_and_only_four_digits():
    assert data_from("get_accounts") == [
        {"account_ending": "4821", "balance": "42350.75", "currency": "INR", "status": "ACTIVE"}
    ]


def test_a_full_account_number_is_refused():
    with pytest.raises(ValidationError):
        Account(account_ending="1234567890", balance="1", currency="INR", status="ACTIVE")


def test_last_five_transactions_are_newest_first():
    found = data_from("search_transactions", limit=5)

    assert [t["transaction_id"] for t in found] == [1000, 999, 998, 997, 996]


def test_largest_payments_in_a_period():
    found = data_from(
        "search_transactions",
        from_date="2026-12-01", to_date="2026-12-30", direction="SENT", sort="largest", limit=2,
    )

    assert [t["amount"] for t in found] == ["12000.00", "8500.00"]


def test_filters_by_amount_and_type():
    found = data_from("search_transactions", min_amount="20000", type="DEPOSIT")

    assert [t["amount"] for t in found] == ["20000.00", "25000.00"]


def test_filter_by_category():
    found = data_from("search_transactions", category="FOOD")

    assert [t["description"] for t in found] == ["Lunch", "Groceries"]


def test_categories_add_up_to_the_total():
    summary = data_from("get_money_summary", from_date="2026-12-01", to_date="2026-12-30")

    assert summary["sent_by_category"] == [
        {"category": "shopping", "amount": "12000.00"},
        {"category": "rent", "amount": "8500.00"},
        {"category": "cash withdrawal", "amount": "3000.00"},
        {"category": "no category", "amount": "799.50"},
        {"category": "food", "amount": "450.00"},
    ]
    assert sum(Decimal(c["amount"]) for c in summary["sent_by_category"]) == Decimal("24749.50")


DECEMBER_AND_NOVEMBER = {
    "current_from": "2026-12-01", "current_to": "2026-12-30",
    "previous_from": "2026-11-01", "previous_to": "2026-11-30",
}


def test_comparison_calculates_the_difference_and_percentage():
    result = data_from("compare_periods", **DECEMBER_AND_NOVEMBER)

    assert result["sent"] == {
        "current": "24749.50", "previous": "18700.00",
        "difference": "6049.50", "percent_change": "32.4",
    }
    changes = {c["category"]: c for c in result["sent_by_category"]}
    assert changes["shopping"]["percent_change"] == "50.0"
    assert changes["food"]["difference"] == "-1750.00"


def test_comparison_with_nothing_before_has_no_percentage():
    result = data_from("compare_periods", **DECEMBER_AND_NOVEMBER)

    cash = next(c for c in result["sent_by_category"] if c["category"] == "cash withdrawal")
    assert (cash["previous"], cash["percent_change"]) == ("0.00", None)


def test_comparison_refuses_a_reversed_period():
    dates = DECEMBER_AND_NOVEMBER | {"previous_from": "2026-12-01"}

    assert call_tool("compare_periods", **dates).status == "error"


def test_the_last_day_is_included():
    found = data_from("search_transactions", from_date="2026-12-30", to_date="2026-12-30")

    assert [t["description"] for t in found] == ["Lunch"]


def test_summary_totals():
    summary = data_from("get_money_summary", from_date="2026-12-01", to_date="2026-12-30")

    assert summary["transaction_count"] == 7
    assert summary["total_sent"] == "24749.50"
    assert summary["total_received"] == "21500.00"
    assert summary["top_recipients"][0] == {"counterparty": "Rahul Verma", "amount": "12000.00"}
    # two payments to the same person are added together
    assert {"counterparty": "Priya Sharma", "amount": "1249.50"} in summary["top_recipients"]


def test_summary_of_an_empty_period_is_zero():
    summary = data_from("get_money_summary", from_date="2020-01-01", to_date="2020-01-31")

    assert (summary["transaction_count"], summary["total_sent"]) == (0, "0.00")


@pytest.mark.parametrize(
    "args",
    [
        {"limit": 500},
        {"min_amount": "-5"},
        {"from_date": "last week"},
        {"sort": "DROP TABLE"},
        {"from_date": "2026-12-30", "to_date": "2026-12-01"},
    ],
)
def test_wrong_arguments_come_back_to_the_llm_as_an_error(args):
    assert call_tool("search_transactions", **args).status == "error"


def test_the_llm_sees_no_way_to_choose_a_customer():
    for tool in ALL_TOOLS:
        arguments = set(tool.tool_call_schema.model_json_schema().get("properties", {}))
        assert not arguments & {"runtime", "context", "bank", "user_id", "customer_id"}


def test_an_invented_user_id_changes_nothing():
    assert data_from("get_accounts", user_id=999) == data_from("get_accounts")


def test_a_context_sent_by_the_llm_is_ignored():
    assert data_from("get_accounts", runtime={"context": "other"}) == data_from("get_accounts")


def test_fraud_alerts_are_newest_first_with_a_reason():
    alerts = data_from("get_fraud_alerts")

    assert [a["transaction_id"] for a in alerts] == [999, 991]
    assert alerts[0]["recipient"] == "Rahul Verma"
    assert alerts[0]["explanation"] == "The amount was much higher than your usual transfers."
    # only words the customer understands, no codes
    assert "rule" not in alerts[0]
    assert [a["status"] for a in alerts] == ["not reviewed yet", "checked and found to be fine"]


def test_the_original_alert_text_with_the_limits_is_dropped():
    alert = FraudAlert.model_validate(
        {
            "alert_id": 1,
            "transaction_id": 2,
            "transaction_date": "2026-12-30T12:00:00",
            "amount": "60000",
            "recipient": "Rahul Verma",
            "rule": "HIGH_VALUE_TRANSACTION",
            "explanation": "The amount was very high.",
            "severity": "HIGH",
            "status": "OPEN",
            "description": "Transaction amount 60000 exceeded the threshold of 50000.",
        }
    )

    assert "50000" not in alert.model_dump_json()


def test_every_help_topic_has_a_page_and_every_page_a_topic():
    assert {page.stem for page in KNOWLEDGE_DIR.glob("*.md")} == set(get_args(HelpTopic))


def test_help_returns_the_page():
    assert "Download PDF" in call_tool("get_help", topic="statements").content


def test_help_cannot_read_other_files():
    for topic in ("../.env", "../README", "fees"):
        assert call_tool("get_help", topic=topic).status == "error"


def test_the_category_of_received_money_is_not_shown_as_missing():
    received = data_from("search_transactions", direction="RECEIVED", limit=1)

    assert received[0]["category"] == "only the sender can see it"
