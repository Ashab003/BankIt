from typing import Annotated, Any

from langchain_core.tools import tool
from langgraph.prebuilt import ToolRuntime
from pydantic import Field

from app.tools.context import AssistantContext


@tool
async def get_fraud_alerts(
    runtime: ToolRuntime[AssistantContext, Any],
    limit: Annotated[int, Field(ge=1, le=20, description="How many to return")] = 5,
) -> list[dict[str, Any]]:
    """Get security alerts on transfers the customer sent, newest first, with the reason.

    Use this when the customer asks why a transaction was flagged or about a fraud alert.
    One transfer can have several alerts, one for each rule. An empty list means no alerts.
    """
    alerts = await runtime.context.bank.get_fraud_alerts(limit)
    return [alert.model_dump(mode="json") for alert in alerts]
