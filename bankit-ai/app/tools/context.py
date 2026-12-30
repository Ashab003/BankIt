from dataclasses import dataclass
from datetime import date

from app.clients.bank_client import BankClient


@dataclass(frozen=True)
class AssistantContext:
    """Given to the tools by our own code for each message. The LLM never sees it."""

    bank: BankClient
    today: date
