"""Chat with the assistant in the terminal, over made-up sample data.

Start with: python -m app.chat
"""

import asyncio
import sys
from datetime import date
from uuid import uuid4

from app.clients.llm import create_llm
from app.clients.sample_bank_client import SampleBankClient
from app.config.settings import get_settings
from app.memory.conversation import Conversation
from app.memory.redis_memory import open_memory
from app.services.assistant import AssistantService, AssistantUnavailableError


async def main() -> None:
    # the Windows terminal cannot always print ₹ without this
    sys.stdin.reconfigure(encoding="utf-8")
    sys.stdout.reconfigure(encoding="utf-8")

    settings = get_settings()
    async with open_memory(settings) as memory:
        await chat(AssistantService(create_llm(settings), memory))


async def chat(service: AssistantService) -> None:
    print("BankIt assistant (sample data). 'new' forgets this conversation, 'exit' stops.")
    conversation = Conversation(customer_id=1, conversation_id=uuid4())

    while True:
        try:
            question = input("\nYou: ").strip()
        except (EOFError, KeyboardInterrupt):
            break
        if question.lower() == "exit":
            break
        if not question:
            continue
        if question.lower() == "new":
            await service.forget(conversation)
            conversation = Conversation(customer_id=1, conversation_id=uuid4())
            print("Started a new conversation.")
            continue

        today = date.today()
        try:
            answer = await service.ask(question, conversation, SampleBankClient(today), today)
        except AssistantUnavailableError as error:
            print(f"AI:  {error} ({type(error.__cause__).__name__})")
            continue
        print(f"AI:  {answer.text}")
        print(f"     [tools: {', '.join(answer.tools_used) or 'none'}]")


if __name__ == "__main__":
    asyncio.run(main())
