"""Removes secrets from text that people typed, before the LLM or the chat memory gets it.

It finds what can be recognised, not everything. The website also tells customers never to type a password.
"""

import re

# 9 digits or more, or groups like on a bank card. Dates and normal amounts are shorter
_LONG_NUMBER = re.compile(r"(?<!\d)(?:\d{9,}|\d{4}(?:[ -]\d{4}){2,4})(?!\d)")
_LOGIN_TOKEN = re.compile(r"eyJ[\w-]+\.[\w-]+\.[\w-]*")
_CODE = re.compile(r"\b(otp|pin|cvv)\b(\D{0,15}?)(?<!\d)\d{3,8}(?!\d)", re.IGNORECASE)
# only with a digit in it, so "my password is wrong" stays readable
_PASSWORD = re.compile(r"\b(password|passcode)(\s*(?:is|:|=)\s*)(?=\S*\d)\S+", re.IGNORECASE)


def hide_private_data(text: str) -> str:
    text = _LOGIN_TOKEN.sub("[removed]", text)
    text = _PASSWORD.sub(r"\1\2[removed]", text)
    text = _CODE.sub(r"\1\2[removed]", text)
    # the last four digits stay, so "the account ending in 4821" still makes sense
    return _LONG_NUMBER.sub(lambda number: "XXXX" + number.group()[-4:], text)
