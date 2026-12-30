from typing import Any

from langchain_core.tools import tool
from langgraph.prebuilt import ToolRuntime

from app.tools.context import AssistantContext


@tool
async def get_accounts(runtime: ToolRuntime[AssistantContext, Any]) -> list[dict[str, Any]]:
    """Get the customer's bank accounts with current balance, currency and status.

    Use this for questions about the balance or about the accounts themselves.
    """
    accounts = await runtime.context.bank.get_accounts()
    return [account.model_dump(mode="json") for account in accounts]
