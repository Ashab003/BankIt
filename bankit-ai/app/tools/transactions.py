from datetime import date
from decimal import Decimal
from typing import Annotated, Any

from langchain_core.tools import ToolException, tool
from langgraph.prebuilt import ToolRuntime
from pydantic import Field

from app.clients.models import (
    Category,
    Direction,
    SortOrder,
    Transaction,
    TransactionQuery,
    TransactionType,
)
from app.tools.context import AssistantContext
from app.tools.words import codes_to_words


def _check_dates(from_date: date | None, to_date: date | None) -> None:
    if from_date and to_date and from_date > to_date:
        raise ToolException("from_date must not be after to_date.")


def _for_the_llm(transaction: Transaction) -> dict[str, Any]:
    data = transaction.model_dump(mode="json")
    if transaction.direction == "RECEIVED":
        # an empty category would read like "the sender chose none"
        data["category"] = "only the sender can see it"
        return codes_to_words(data, "direction", "type", "status")
    return codes_to_words(data, "direction", "type", "status", "category")


@tool
async def search_transactions(
    runtime: ToolRuntime[AssistantContext, Any],
    from_date: Annotated[date | None, Field(description="First day, YYYY-MM-DD")] = None,
    to_date: Annotated[date | None, Field(description="Last day, included, YYYY-MM-DD")] = None,
    min_amount: Annotated[Decimal | None, Field(gt=0, description="Only this amount or more")] = None,
    direction: Annotated[Direction | None, Field(description="SENT is money out, RECEIVED is money in")] = None,
    type: Annotated[TransactionType | None, Field(description="Kind of transaction")] = None,
    category: Annotated[Category | None, Field(description="Only money sent has one")] = None,
    sort: Annotated[SortOrder, Field(description="newest first or largest first")] = "newest",
    limit: Annotated[int, Field(ge=1, le=20, description="How many to return")] = 10,
) -> list[dict[str, Any]]:
    """List the customer's transactions, for example the last five or the largest this month.

    The list can be cut off by limit, so never add up its amounts. Use get_money_summary for totals.
    """
    _check_dates(from_date, to_date)
    query = TransactionQuery(
        from_date=from_date,
        to_date=to_date,
        min_amount=min_amount,
        direction=direction,
        type=type,
        category=category,
        sort=sort,
        limit=limit,
    )
    transactions = await runtime.context.bank.find_transactions(query)
    return [_for_the_llm(t) for t in transactions]


@tool
async def get_money_summary(
    runtime: ToolRuntime[AssistantContext, Any],
    from_date: Annotated[date, Field(description="First day, YYYY-MM-DD")],
    to_date: Annotated[date, Field(description="Last day, included, YYYY-MM-DD")],
) -> dict[str, Any]:
    """Get exact totals for a period: money sent, money received, spending by
    category, and who received the most.

    Use this for every question about how much was spent or received.
    """
    _check_dates(from_date, to_date)
    summary = await runtime.context.bank.get_summary(from_date, to_date)
    data = summary.model_dump(mode="json")
    data["sent_by_category"] = [codes_to_words(c, "category") for c in data["sent_by_category"]]
    return data


# a ToolException is sent back to the LLM as text, so it can correct its own mistake
search_transactions.handle_tool_error = True
get_money_summary.handle_tool_error = True
