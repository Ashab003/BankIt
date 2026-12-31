# BankIt AI

The Python service behind the BankIt assistant. It is separate from the Spring Boot backend,
which stays the only owner of logins, banking rules and the database.

The LangGraph assistant answers questions with read-only tools: accounts, transactions, summaries,
comparisons, fraud alerts and help pages. The data comes from the BankIt backend.

Only the backend calls this service. The website talks to the backend:

| Website to backend (normal login) | What it does |
| :--- | :--- |
| `POST /api/assistant/conversations` | Starts a conversation |
| `GET /api/assistant/conversations` | Lists the customer's conversations |
| `POST /api/assistant/conversations/{id}/messages` | Asks a question: `{"message": "..."}` |
| `GET /api/assistant/conversations/{id}/messages` | Shows the messages |
| `DELETE /api/assistant/conversations/{id}` | Deletes the conversation |

## Setup (Windows PowerShell, Python 3.12)

```powershell
cd bankit-ai
py -3.12 -m venv .venv
.venv\Scripts\python -m pip install -r requirements-dev.txt
Copy-Item .env.example .env
```

## Run

To run the whole app in Docker, use `docker compose up --build` in the main folder. The steps here are for
working on this service.

First do "Chat in the terminal" and "Keys" below once. The service does not start without the LLM key, the
keys and the chat memory. The backend looks for it at `ASSISTANT_URL`, by default http://127.0.0.1:8000.

```powershell
docker compose up -d --wait
.venv\Scripts\python -m uvicorn app.main:create_app --factory --port 8000 --reload
```

- Health check: http://localhost:8000/health
- API docs: http://localhost:8000/docs (only when `BANKIT_AI_ENVIRONMENT=development`)

## Chat in the terminal

In `.env`, set `BANKIT_AI_LLM_API_KEY` (free key from https://console.groq.com/keys) and
`BANKIT_AI_REDIS_PASSWORD` (any long random text). Then start the chat memory and the chat:

```powershell
docker compose up -d --wait
.venv\Scripts\python -m app.chat
```

This uses made-up sample data. To chat as a demo customer with data from Oracle, start this service and the
backend with `DEMO_DATA=true` (see the `.env.example` of the backend) and add the username:

```powershell
.venv\Scripts\python -m app.chat demo_asha
```

Your question and the data the tools return are sent to Groq. Its free plan limits requests per minute,
and one question needs at least two.

## Test

```powershell
.venv\Scripts\python -m pytest -m "not redis"   # needs nothing else running
.venv\Scripts\python -m pytest -m redis         # needs the Redis container
```

## Keys

The backend signs a token for every chat message, and this service checks it. This service also sends
a service key when it asks the backend for data. Create the keys once, after both `.env` files exist:

```powershell
.venv\Scripts\python scripts\create_keys.py
```

The private key goes into the `.env` of the backend, the public key into `bankit-ai/.env`, and the service
key into both. Existing keys are kept. To replace one, delete its value in both files and run it again.
Without the keys only the assistant is turned off.

## Help pages

The assistant answers questions about using BankIt only from the pages in `knowledge/`.
To add a page, create `knowledge/<topic>.md` and add the topic to `HelpTopic` in `app/tools/help.py`.
Update the pages when the screens of the app change.

## Chat memory

Conversations are kept in the assistant's own Redis (`docker-compose.yml` in this folder, port 6380),
not in the Redis of the backend. A conversation is deleted after 7 days without use. Only the last
6 questions and their answers are sent to the LLM.

In Docker (`docker-compose.app.yml`) the assistant has a second, separate chat memory, because the
Docker database has other customers.

## Private data

`app/security/private_data.py` removes long numbers, login tokens and recognisable OTPs and passwords from
questions, names and descriptions, before the LLM or the chat memory gets them. LangSmith tracing is
always turned off in `app/services/assistant.py`.
