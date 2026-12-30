"""The chat, only for the BankIt backend. A browser never calls these endpoints."""

from collections.abc import Callable
from dataclasses import dataclass
from datetime import date
from typing import Annotated, Literal

from fastapi import APIRouter, Depends, Header, HTTPException, Request
from pydantic import BaseModel, Field

from app.clients.bank_client import BankClient
from app.memory.conversation import Conversation
from app.security.tokens import InvalidTokenError, TokenVerifier
from app.services.assistant import (
    AssistantBusyError,
    AssistantService,
    AssistantUnavailableError,
)

router = APIRouter(prefix="/v1", tags=["chat"])


@dataclass(frozen=True)
class Services:
    """What the endpoints need. main.py creates it once at the start."""

    assistant: AssistantService
    verifier: TokenVerifier
    create_bank: Callable[[str], BankClient]  # from a tool token to the data of its customer


def get_services(request: Request) -> Services:
    return request.app.state.services


ServicesDep = Annotated[Services, Depends(get_services)]


def get_conversation(
    services: ServicesDep, authorization: Annotated[str, Header()] = ""
) -> Conversation:
    """The customer and conversation come only from the signed token."""
    scheme, _, token = authorization.partition(" ")
    try:
        if scheme.lower() != "bearer":
            raise InvalidTokenError("There is no token.")
        return services.verifier.verify(token)
    except InvalidTokenError as error:
        raise HTTPException(status_code=401, detail="The token is not valid.") from error


ConversationDep = Annotated[Conversation, Depends(get_conversation)]


class Question(BaseModel):
    question: str = Field(min_length=1, max_length=1000)
    today: date  # from the backend, so both use the same day


class AnswerResponse(BaseModel):
    answer: str


class MessageResponse(BaseModel):
    role: Literal["user", "assistant"]
    text: str


@router.post("/messages")
async def ask(
    body: Question,
    conversation: ConversationDep,
    services: ServicesDep,
    x_tool_token: Annotated[str, Header(min_length=1)],
) -> AnswerResponse:
    bank = services.create_bank(x_tool_token)
    try:
        answer = await services.assistant.ask(body.question, conversation, bank, body.today)
    except AssistantBusyError as error:
        raise HTTPException(status_code=429, detail=str(error)) from error
    except AssistantUnavailableError as error:
        raise HTTPException(status_code=503, detail=str(error)) from error
    return AnswerResponse(answer=answer.text)


@router.get("/messages")
async def history(conversation: ConversationDep, services: ServicesDep) -> list[MessageResponse]:
    try:
        messages = await services.assistant.history(conversation)
    except AssistantUnavailableError as error:
        raise HTTPException(status_code=503, detail=str(error)) from error
    return [MessageResponse(role=message.role, text=message.text) for message in messages]


@router.delete("/messages", status_code=204)
async def delete(conversation: ConversationDep, services: ServicesDep) -> None:
    try:
        await services.assistant.forget(conversation)
    except AssistantUnavailableError as error:
        raise HTTPException(status_code=503, detail=str(error)) from error
