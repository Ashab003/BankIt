"""Creates the keys that the backend and this service use to trust each other.

- A key pair: the backend signs tokens with the private key, this service checks them with the public one.
- A service key: this service sends it with every request to the backend.

Keys that already exist are kept. Start with: .venv\\Scripts\\python scripts\\create_keys.py
"""

import base64
import secrets
from pathlib import Path

from cryptography.hazmat.primitives.asymmetric import rsa
from cryptography.hazmat.primitives.serialization import (
    Encoding,
    NoEncryption,
    PrivateFormat,
    PublicFormat,
)

AI_ENV = Path(__file__).resolve().parents[1] / ".env"
BACKEND_ENV = AI_ENV.parents[1] / ".env"


def create_key_pair() -> tuple[str, str]:
    key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    private = key.private_bytes(Encoding.DER, PrivateFormat.PKCS8, NoEncryption())
    public = key.public_key().public_bytes(Encoding.DER, PublicFormat.SubjectPublicKeyInfo)
    return base64.b64encode(private).decode(), base64.b64encode(public).decode()


def create_service_key() -> tuple[str, str]:
    key = secrets.token_urlsafe(32)
    return key, key  # both sides need the same one


# (name in the backend's .env, name in bankit-ai/.env, how to create the two values)
KEYS = [
    ("ASSISTANT_PRIVATE_KEY", "BANKIT_AI_TOKEN_PUBLIC_KEY", create_key_pair),
    ("ASSISTANT_SERVICE_KEY", "BANKIT_AI_SERVICE_KEY", create_service_key),
]


def has_value(content: bytes, name: str) -> bool:
    return any(
        line.partition(b"=")[0].strip() == name.encode() and line.partition(b"=")[2].strip()
        for line in content.splitlines()
    )


def with_value(content: bytes, name: str, value: str) -> bytes:
    """Replaces an empty 'name=' line, or adds a new line at the end."""
    lines = [
        line for line in content.splitlines(keepends=True)
        if line.partition(b"=")[0].strip() != name.encode()
    ]
    text = b"".join(lines)
    if text and not text.endswith(b"\n"):
        text += b"\n"
    return text + f"{name}={value}\n".encode()


def main() -> None:
    for path in (BACKEND_ENV, AI_ENV):
        if not path.exists():
            raise SystemExit(f"{path} does not exist. Copy it from .env.example first.")

    backend, ai = BACKEND_ENV.read_bytes(), AI_ENV.read_bytes()
    created = []

    for backend_name, ai_name, create in KEYS:
        in_backend, in_ai = has_value(backend, backend_name), has_value(ai, ai_name)
        if in_backend and in_ai:
            continue
        if in_backend or in_ai:
            raise SystemExit(
                f"Only one of {backend_name} and {ai_name} has a value. They belong together, "
                "so delete that value and run this again. Nothing was changed."
            )
        backend_value, ai_value = create()
        backend = with_value(backend, backend_name, backend_value)
        ai = with_value(ai, ai_name, ai_value)
        created += [backend_name, ai_name]

    if not created:
        print("All keys already exist. Nothing was changed.")
        return

    BACKEND_ENV.write_bytes(backend)
    AI_ENV.write_bytes(ai)
    print(f"Created: {', '.join(created)}")
    print("Restart both services to use the new keys.")


if __name__ == "__main__":
    main()
