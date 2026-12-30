import base64
from datetime import UTC, datetime, timedelta
from uuid import UUID

import jwt
import pytest
from cryptography.hazmat.primitives.asymmetric import rsa
from cryptography.hazmat.primitives.serialization import Encoding, PublicFormat

from app.config.settings import Settings
from app.memory.conversation import Conversation
from app.security.tokens import InvalidTokenError, TokenVerifier

CONVERSATION_ID = "3f0c1c1e-6f0e-4b52-9b0a-0d6a5f1f4c11"
KEY = rsa.generate_private_key(public_exponent=65537, key_size=2048)
OTHER_KEY = rsa.generate_private_key(public_exponent=65537, key_size=2048)
PUBLIC_DER = KEY.public_key().public_bytes(Encoding.DER, PublicFormat.SubjectPublicKeyInfo)
PUBLIC_KEY = base64.b64encode(PUBLIC_DER).decode()


def token(key=KEY, algorithm="RS256", remove=None, **changes) -> str:
    now = datetime.now(UTC)
    claims = {
        "iss": "bankit-backend",
        "aud": "bankit-ai",
        "sub": "42",
        "conversation_id": CONVERSATION_ID,
        "iat": now,
        "exp": now + timedelta(minutes=2),
    } | changes
    claims.pop(remove, None)
    return jwt.encode(claims, key, algorithm=algorithm)


def verify(value: str) -> Conversation:
    return TokenVerifier(Settings(_env_file=None, token_public_key=PUBLIC_KEY)).verify(value)


def test_a_valid_token_says_who_is_asking():
    assert verify(token()) == Conversation(42, UUID(CONVERSATION_ID))


def test_a_token_signed_with_another_key_is_refused():
    with pytest.raises(InvalidTokenError):
        verify(token(key=OTHER_KEY))


def test_a_changed_customer_is_refused():
    header, _, signature = token().split(".")
    other_payload = token(sub="43").split(".")[1]

    with pytest.raises(InvalidTokenError):
        verify(f"{header}.{other_payload}.{signature}")


@pytest.mark.parametrize(
    "changes",
    [
        {"exp": datetime.now(UTC) - timedelta(minutes=1)},
        {"iat": datetime.now(UTC) + timedelta(hours=1)},
        {"aud": "bankit-internal"},
        {"iss": "someone-else"},
        {"sub": "admin"},
        {"conversation_id": "not-a-uuid"},
        {"conversation_id": 5},
    ],
    ids=["expired", "from the future", "tool token", "issuer", "customer", "conversation", "type"],
)
def test_wrong_content_is_refused(changes):
    with pytest.raises(InvalidTokenError):
        verify(token(**changes))


@pytest.mark.parametrize("claim", ["exp", "iat", "iss", "aud", "sub", "conversation_id"])
def test_a_missing_claim_is_refused(claim):
    with pytest.raises(InvalidTokenError):
        verify(token(remove=claim))


def test_a_token_without_a_signature_is_refused():
    with pytest.raises(InvalidTokenError):
        verify(token(key=None, algorithm="none"))


def test_a_shared_secret_token_like_the_login_token_is_refused():
    with pytest.raises(InvalidTokenError):
        verify(token(key="a-shared-secret-that-is-long-enough-for-hs256", algorithm="HS256"))


@pytest.mark.parametrize("value", ["", "abc", "a.b.c"])
def test_garbage_is_refused(value):
    with pytest.raises(InvalidTokenError):
        verify(value)


@pytest.mark.parametrize("key", [None, "", "not a key", "bm90IGEga2V5"])
def test_a_missing_or_wrong_public_key_stops_the_startup(key):
    with pytest.raises(ValueError, match="BANKIT_AI_TOKEN_PUBLIC_KEY"):
        TokenVerifier(Settings(_env_file=None, token_public_key=key))
