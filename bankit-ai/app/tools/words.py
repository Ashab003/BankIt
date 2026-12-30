from typing import Any

_SPECIAL = {"UNCATEGORISED": "no category"}


def to_words(code: str) -> str:
    """CASH_WITHDRAWAL -> cash withdrawal"""
    return _SPECIAL.get(code, code.replace("_", " ").lower())


def codes_to_words(item: dict[str, Any], *fields: str) -> dict[str, Any]:
    """Replaces codes of the backend, so the LLM cannot repeat them to the customer.

    Only for fields with fixed values, never for names or descriptions.
    """
    return item | {name: to_words(item[name]) for name in fields if item[name] is not None}
