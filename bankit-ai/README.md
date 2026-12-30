# BankIt AI

The Python service behind the BankIt assistant. It is separate from the Spring Boot backend,
which stays the only owner of logins, banking rules and the database.

So far it answers `GET /health` and has read-only account and transaction tools for the LLM.
The LangGraph assistant uses them to answer questions. All data is made up, no real customer data is connected yet.

## Setup (Windows PowerShell, Python 3.12)

```powershell
cd bankit-ai
py -3.12 -m venv .venv
.venv\Scripts\python -m pip install -r requirements-dev.txt
Copy-Item .env.example .env
```

## Run

```powershell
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

Your question and the sample data are sent to Groq. Its free plan limits requests per minute,
and one question needs at least two.

## Test

```powershell
.venv\Scripts\python -m pytest -m "not redis"   # needs nothing else running
.venv\Scripts\python -m pytest -m redis         # needs the Redis container
```

## Chat memory

Conversations are kept in the assistant's own Redis (`docker-compose.yml` in this folder, port 6380),
not in the Redis of the backend. A conversation is deleted after 7 days without use. Only the last
6 questions and their answers are sent to the LLM.
