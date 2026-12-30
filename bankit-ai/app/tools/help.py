from typing import Annotated, Literal

from langchain_core.tools import tool
from pydantic import Field

from app.config.settings import PROJECT_DIR

KNOWLEDGE_DIR = PROJECT_DIR / "knowledge"

# one page in the knowledge folder for each topic, a test checks that they match
HelpTopic = Literal[
    "send_money",
    "beneficiaries",
    "payment_requests",
    "statements",
    "cash",
    "profile_and_password",
    "security_checks",
]


@tool
def get_help(topic: Annotated[HelpTopic, Field(description="The page to read")]) -> str:
    """Read an approved BankIt help page.

    Use this for questions about how BankIt works or how to do something in the app.
    """
    return (KNOWLEDGE_DIR / f"{topic}.md").read_text(encoding="utf-8")
