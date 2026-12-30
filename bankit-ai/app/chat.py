"""Chat with the assistant in the terminal.

python -m app.chat              made-up sample data, only the chat memory has to run
python -m app.chat demo_asha    logs in to the BankIt backend, like the website does
"""

import asyncio
import sys
from abc import ABC, abstractmethod
from datetime import date
from getpass import getpass
from uuid import uuid4

import httpx

from app.clients.llm import create_llm
from app.clients.sample_bank_client import SampleBankClient
from app.config.settings import get_settings
from app.memory.conversation import Conversation
from app.memory.redis_memory import open_memory
from app.services.assistant import AssistantService, AssistantUnavailableError


class Chat(ABC):
    @abstractmethod
    async def ask(self, question: str) -> str: ...

    @abstractmethod
    async def start_again(self) -> None: ...


class SampleChat(Chat):
    """Runs the assistant right here, without the backend."""

    def __init__(self, service: AssistantService) -> None:
        self._service = service
        self._conversation = Conversation(0, uuid4())  # 0 is never a real customer

    async def ask(self, question: str) -> str:
        today = date.today()
        try:
            answer = await self._service.ask(
                question, self._conversation, SampleBankClient(today), today
            )
        except AssistantUnavailableError as error:
            return f"{error} ({type(error.__cause__).__name__})"
        return f"{answer.text}\n     [tools: {', '.join(answer.tools_used) or 'none'}]"

    async def start_again(self) -> None:
        await self._service.forget(self._conversation)
        self._conversation = Conversation(0, uuid4())


class BackendChat(Chat):
    """Uses the same API as the website. It never sees the tokens of the AI service."""

    _CONVERSATIONS = "/api/assistant/conversations"

    def __init__(self, http: httpx.AsyncClient) -> None:
        self._http = http
        self._headers: dict[str, str] = {}
        self._conversation_id = ""

    async def log_in(self, username: str, password: str) -> None:
        response = await self._http.post(
            "/api/auth/login", json={"usernameOrEmail": username, "password": password}
        )
        if response.status_code != 200:
            raise SystemExit("The username or password is wrong.")
        self._headers = {"Authorization": f"Bearer {response.json()['token']}"}
        await self._start()

    async def _start(self) -> None:
        response = await self._http.post(self._CONVERSATIONS, headers=self._headers)
        if response.status_code != 200:
            raise SystemExit(f"Could not start a conversation: {self._problem(response)}")
        self._conversation_id = response.json()["conversationId"]

    async def ask(self, question: str) -> str:
        response = await self._http.post(
            f"{self._CONVERSATIONS}/{self._conversation_id}/messages",
            json={"message": question},
            headers=self._headers,
        )
        return response.json()["answer"] if response.status_code == 200 else self._problem(response)

    async def start_again(self) -> None:
        await self._http.delete(
            f"{self._CONVERSATIONS}/{self._conversation_id}", headers=self._headers
        )
        await self._start()

    @staticmethod
    def _problem(response: httpx.Response) -> str:
        try:
            return response.json()["message"]
        except (ValueError, KeyError):
            return f"The backend answered with {response.status_code}. Are you still logged in?"


async def main() -> None:
    # the Windows terminal cannot always print ₹ without this
    sys.stdin.reconfigure(encoding="utf-8")
    sys.stdout.reconfigure(encoding="utf-8")
    settings = get_settings()

    if len(sys.argv) > 1:
        async with httpx.AsyncClient(base_url=settings.backend_url, timeout=70) as http:
            chat = BackendChat(http)
            try:
                await chat.log_in(sys.argv[1], getpass("Password: "))
            except httpx.HTTPError:
                raise SystemExit(f"The backend is not running at {settings.backend_url}") from None
            print(f"Logged in as {sys.argv[1]}.")
            await talk(chat)
    else:
        async with open_memory(settings) as memory:
            print("Made-up sample data.")
            await talk(SampleChat(AssistantService(create_llm(settings), memory)))


async def talk(chat: Chat) -> None:
    print("'new' forgets this conversation, 'exit' stops.")
    while True:
        try:
            question = input("\nYou: ").strip()
        except (EOFError, KeyboardInterrupt):
            break
        if question.lower() == "exit":
            break
        if not question:
            continue
        try:
            if question.lower() == "new":
                await chat.start_again()
                print("Started a new conversation.")
            else:
                print(f"AI:  {await chat.ask(question)}")
        except httpx.HTTPError:
            print("The backend does not answer. Please try again.")


if __name__ == "__main__":
    asyncio.run(main())
