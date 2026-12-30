# BankIt AI

The Python service behind the BankIt assistant. It is separate from the Spring Boot backend,
which stays the only owner of logins, banking rules and the database.

So far it answers `GET /health` and has read-only tools for the LLM: accounts, transactions,
summaries, comparisons, fraud alerts and help pages.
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
