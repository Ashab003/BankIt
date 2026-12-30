from datetime import date
from decimal import ROUND_HALF_UP, Decimal
from typing import Annotated, Any

from langchain_core.tools import ToolException, tool
from langgraph.prebuilt import ToolRuntime
from pydantic import BaseModel, Field

from app.clients.models import CategoryTotal
from app.tools.context import AssistantContext
from app.tools.words import codes_to_words


class Change(BaseModel):
    current: Decimal
    previous: Decimal
    difference: Decimal
    percent_change: Decimal | None  # None when the previous amount is 0


class CategoryChange(Change):
    category: str


def calculate_change(current: Decimal, previous: Decimal) -> Change:
    percent = None
    if previous != 0:
        percent = ((current - previous) * 100 / previous).quantize(Decimal("0.1"), ROUND_HALF_UP)
    return Change(
        current=current, previous=previous, difference=current - previous, percent_change=percent
    )


def _compare_categories(
    current: list[CategoryTotal], previous: list[CategoryTotal]
) -> list[dict[str, Any]]:
    now = {c.category: c.amount for c in current}
    before = {c.category: c.amount for c in previous}
    changes = [
        CategoryChange(
            category=name,
            **calculate_change(
                now.get(name, Decimal("0.00")), before.get(name, Decimal("0.00"))
            ).model_dump(),
        )
        for name in dict.fromkeys([*now, *before])
    ]
    return [codes_to_words(change.model_dump(mode="json"), "category") for change in changes]


@tool
async def compare_periods(
    runtime: ToolRuntime[AssistantContext, Any],
    current_from: Annotated[date, Field(description="First day of the newer period")],
    current_to: Annotated[date, Field(description="Last day of the newer period, included")],
    previous_from: Annotated[date, Field(description="First day of the older period")],
    previous_to: Annotated[date, Field(description="Last day of the older period, included")],
) -> dict[str, Any]:
    """Compare money sent, money received and spending by category between two periods.

    Returns exact differences and percentages. Use this for every "compare" or "more or less
    than" question, also when it is about one category.
    """
    if current_from > current_to or previous_from > previous_to:
        raise ToolException("The first day of a period must not be after its last day.")

    current = await runtime.context.bank.get_summary(current_from, current_to)
    previous = await runtime.context.bank.get_summary(previous_from, previous_to)

    return {
        "sent": calculate_change(current.total_sent, previous.total_sent).model_dump(mode="json"),
        "received": calculate_change(
            current.total_received, previous.total_received
        ).model_dump(mode="json"),
        "sent_by_category": _compare_categories(
            current.sent_by_category, previous.sent_by_category
        ),
    }


compare_periods.handle_tool_error = True
