import base64
import binascii
from uuid import UUID

import jwt
from cryptography.exceptions import UnsupportedAlgorithm
from cryptography.hazmat.primitives.asymmetric.rsa import RSAPublicKey
from cryptography.hazmat.primitives.serialization import load_der_public_key

from app.config.settings import Settings
from app.memory.conversation import Conversation

ISSUER = "bankit-backend"
AUDIENCE = "bankit-ai"


class InvalidTokenError(Exception):
    """The request does not come from the BankIt backend, or its token is too old."""


class TokenVerifier:
    """Checks the tokens of the backend. It has only the public key, so it cannot create one."""

    def __init__(self, settings: Settings) -> None:
        if not settings.token_public_key:
            raise ValueError("BANKIT_AI_TOKEN_PUBLIC_KEY is not set. Run scripts/create_keys.py")
        try:
            key = load_der_public_key(base64.b64decode(settings.token_public_key, validate=True))
        except (binascii.Error, ValueError, UnsupportedAlgorithm) as error:
            raise ValueError("BANKIT_AI_TOKEN_PUBLIC_KEY is not a valid key") from error
        if not isinstance(key, RSAPublicKey):
            raise ValueError("BANKIT_AI_TOKEN_PUBLIC_KEY is not an RSA key")
        self._key = key

    def verify(self, token: str) -> Conversation:
        """Returns the customer and conversation. This is the only trusted source for them."""
        try:
            claims = jwt.decode(
                token,
                self._key,
                algorithms=["RS256"],  # never taken from the token itself
                issuer=ISSUER,
                audience=AUDIENCE,
                leeway=5,  # the clocks of two computers are never exactly the same
                options={"require": ["exp", "iat", "iss", "aud", "sub", "conversation_id"]},
            )
            return Conversation(
                customer_id=int(claims["sub"]),
                conversation_id=UUID(claims["conversation_id"]),
            )
        except (jwt.PyJWTError, ValueError, TypeError, AttributeError) as error:
            # no details for the caller, they would only help an attacker
            raise InvalidTokenError("The token is not valid.") from error
