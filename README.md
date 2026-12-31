<div align="center">

# 🏦 BankIt

### An event-driven digital banking platform

*Secure money transfers, real-time fraud detection and an AI assistant that answers questions about your money.*

*Built with Spring Boot, React, Python, LangGraph, Oracle, Kafka & Redis.*

<br/>

![Java](https://img.shields.io/badge/Java-26-orange?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.5.14-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![Python](https://img.shields.io/badge/Python-3.12-3776AB?style=for-the-badge&logo=python&logoColor=white)
![Oracle](https://img.shields.io/badge/Oracle_XE-F80000?style=for-the-badge&logo=oracle&logoColor=white)
![Apache Kafka](https://img.shields.io/badge/Apache_Kafka-231F20?style=for-the-badge&logo=apachekafka&logoColor=white)
![Redis](https://img.shields.io/badge/Redis-DC382D?style=for-the-badge&logo=redis&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?style=for-the-badge&logo=docker&logoColor=white)

![JWT](https://img.shields.io/badge/Auth-JWT-000000?style=flat-square&logo=jsonwebtokens)
![Spring Security](https://img.shields.io/badge/Spring_Security-6DB33F?style=flat-square&logo=springsecurity&logoColor=white)
![React](https://img.shields.io/badge/Frontend-React_+_TypeScript-0D47D9?style=flat-square&logo=react&logoColor=white)
![AI Assistant](https://img.shields.io/badge/AI_Assistant-LangGraph_+_Groq-1C3C3C?style=flat-square&logo=langgraph&logoColor=white)
![Swagger](https://img.shields.io/badge/API_Docs-OpenAPI_3-85EA2D?style=flat-square&logo=swagger&logoColor=black)
![WebSocket](https://img.shields.io/badge/Realtime-STOMP_WebSocket-010101?style=flat-square&logo=socketdotio&logoColor=white)
![License](https://img.shields.io/badge/License-MIT-blue?style=flat-square)

</div>

---

## 📖 Overview

**BankIt** is a full-stack digital banking application that models the core of a real retail bank: users hold bank accounts, move money to one another, add beneficiaries, request payments, and receive real-time notifications — all while every sensitive action is audited and every transaction is silently screened for fraud.

The system solves several problems that matter in real financial software:

| Problem | How BankIt solves it |
| :--- | :--- |
| **Money movement must be atomic and safe** | Transfers run inside a single `@Transactional` unit that locks both accounts, validates, debits, credits, and records the transaction together. An optional `Idempotency-Key` header makes sure a repeated request is paid only once. |
| **Fraud must be caught without slowing users down** | Fraud analysis runs **asynchronously** via Kafka *after* the transaction commits, so the user gets an instant response while a separate consumer screens the transaction against four rules. |
| **Reads must stay fast under load** | Redis caches balances and dashboard analytics, with targeted cache eviction on every transfer. |
| **Every action must be traceable** | A dedicated audit log records logins, transfers, password changes, registrations and more. |
| **Sessions must be revocable** | JWTs are stateless, but logout blacklists the token in Redis until it naturally expires. |

The **frontend is a React + TypeScript web app** (`frontend/`) and communicates with the Spring Boot backend purely over REST + WebSocket.

The **AI assistant is a separate Python service** (`bankit-ai/`). Only the backend talks to it, and the bank works normally without it.

---

## 📸 Screenshots

**The AI assistant** answers questions with the customer's own data

![The assistant compares two months of spending and lists the security alerts](Images/assistant.png)

**The home page** shows the balance, this month's totals and the latest transactions

![Home page with the balance and recent transactions](Images/home.png)

<sub>All names, accounts and amounts are demo data.</sub>

---

## ✨ Features

- 💻 **React Web App** — separate pages for customers and admins, works on desktop and phone
- 🤖 **AI Assistant** — customers ask about their balance, spending, transactions and security alerts in normal language (read-only)
- 🏷️ **Spending Categories** — an optional category on every transfer, seen only by the sender
- 🔐 **JWT Authentication** — stateless login with HMAC-SHA256 signed tokens (24h expiry)
- 👥 **Role-Based Access Control** — `CUSTOMER` and `ADMIN` roles enforced via method-level security
- 🏦 **Automatic Account Provisioning** — every new user gets an active INR bank account on registration
- 💸 **Money Transfer** — atomic, validated peer-to-peer transfers by phone number or email, safe to retry with an `Idempotency-Key`
- 🏧 **Cash Deposits & Withdrawals** — recorded by admins and shown in history and statements
- 🧊 **Account Freeze** — admins can freeze and unfreeze an account
- 🙍 **Profile Management** — users can update their name, phone and email
- 📨 **Payment Requests** — request money from other users; approve / reject / cancel workflow
- 👨‍👩‍👦 **Beneficiary Management** — add, search, view, nickname and remove saved payees
- 🚨 **Fraud Detection** — asynchronous rule engine (high-value, rapid transfers, account draining, unusual amounts) with admin alerts and review
- 🔔 **Real-Time Notifications** — Kafka-driven notifications delivered live over STOMP WebSockets
- 📊 **Dashboard Analytics** — total balance, transaction count, money sent/received, beneficiary count
- 🧾 **PDF Account Statements** — date-ranged statements rendered from HTML to PDF
- 📝 **Audit Logging** — full trail of security- and money-sensitive actions (admin-only access)
- 🔑 **OTP Password Reset** — email-based OTP with Redis-backed expiry & cooldown
- 🚪 **Token Blacklisting** — logout invalidates JWTs via Redis until expiry
- ⚡ **Redis Caching** — cached balances & analytics, cleared after every transfer
- 📚 **OpenAPI / Swagger UI** — self-documenting REST API
- 🩺 **Spring Boot Actuator** — health & metrics endpoints
- 🐳 **Dockerized** — one command starts everything: website, backend, AI assistant, Oracle, Kafka, Redis and Zookeeper

---

## 🛠️ Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Backend** | Java 26 · Spring Boot 3.5.14 · Spring Web · Spring Data JPA (Hibernate) |
| **Frontend** | React 19 · TypeScript · Vite · React Router · STOMP.js |
| **AI Assistant** | Python 3.12 · FastAPI · LangChain · LangGraph · Pydantic · Groq (`openai/gpt-oss-120b`) |
| **Database** | Oracle Database XE (`ojdbc11`, Oracle dialect) |
| **Messaging** | Apache Kafka (Confluent 7.4.4) + Zookeeper |
| **Caching / In-Memory** | Redis (Spring Data Redis) |
| **Authentication** | Spring Security · JWT (`jjwt` 0.11.5, HS256) |
| **Realtime** | Spring WebSocket · STOMP · SockJS |
| **Email** | Spring Boot Starter Mail (any SMTP service, e.g. Brevo or Gmail) |
| **PDF / Templating** | OpenHTMLtoPDF (HTML template) |
| **API Docs** | SpringDoc OpenAPI 3 (Swagger UI) |
| **Monitoring** | Spring Boot Actuator |
| **Containerization** | Docker (multi-stage) · Docker Compose |
| **Build & Tooling** | Maven (wrapper included) · Lombok |

---

## 🏗️ Architecture

BankIt follows a **layered, event-driven architecture**. The synchronous request path is kept lean — validation, balance movement and persistence — while everything that can happen *after* a transaction (fraud screening, notifications) is offloaded to Kafka consumers.

```
React Frontend
        │  (REST / WebSocket)
        ▼
   REST Controllers        ──►  Swagger / OpenAPI
        │
        ▼
   Service Layer  ◄────────►  Redis (cache: balance, analytics)
        │
        ▼
   JPA Repositories
        │
        ▼
   Oracle Database
        │
        │  on transfer commit → publish event
        ▼
   Kafka (transaction-events)
        ├──►  Fraud Detection Consumer  ──►  FRAUD_ALERT table
        └──►  Notification Consumer      ──►  NOTIFICATION table + WebSocket push
```

The AI assistant is a side branch of this picture, see [AI Assistant](#-ai-assistant).

**Where Redis fits:** Redis is a first-class citizen — it caches expensive reads (balance, dashboard analytics), stores OTPs and reset sessions with TTLs, and holds blacklisted JWTs after logout.

**Where Kafka fits:** After a money transfer commits, `TransferCompletedListener` publishes a `TransactionCompletedEvent` to the `transaction-events` topic. Two independent consumer groups react to it — one runs fraud detection, the other creates and pushes notifications — fully decoupled from the transfer request.

### System Diagram

```mermaid
flowchart TD
    subgraph Client
        FE["🖥️ React Frontend<br/>(TypeScript + Vite)"]
    end

    subgraph Backend["☕ Spring Boot Backend"]
        SEC["🔐 JWT Filter + Spring Security"]
        CTRL["🎯 REST Controllers"]
        SVC["⚙️ Service Layer"]
        REPO["🗄️ JPA Repositories"]
        PROD["📤 Transaction Event Producer"]
        WS["🔔 WebSocket (STOMP)"]
    end

    subgraph Infra["Infrastructure"]
        DB[("🛢️ Oracle DB")]
        REDIS[("⚡ Redis<br/>cache · JWT blacklist · OTP")]
        KAFKA{{"📨 Kafka<br/>transaction-events"}}
    end

    subgraph Consumers["Kafka Consumers"]
        FRAUD["🚨 Fraud Detection<br/>(fraud-detection-group)"]
        NOTIF["🔔 Notification<br/>(notification-group)"]
    end

    FE -->|REST + Bearer JWT| SEC --> CTRL --> SVC
    SVC <--> REPO --> DB
    SVC <-->|cache| REDIS
    SEC <-->|blacklist check| REDIS
    SVC -->|on transfer| PROD --> KAFKA
    KAFKA --> FRAUD --> DB
    KAFKA --> NOTIF --> DB
    NOTIF --> WS -->|live push| FE
```

---

## 📂 Project Structure

The codebase is organized by **feature / bounded context** (each domain owns its controller, service, repository, entity and DTOs), plus shared `common` and `config` modules.

```
BankIt/
├── docker-compose.yml            # The whole app
├── Dockerfile                    # Multi-stage build (Maven → JRE Alpine)
├── pom.xml                       # Maven dependencies
├── bankit-ai/                    # AI assistant (Python), it has its own README
│   ├── app/
│   │   ├── api/                  # Endpoints, only for the backend
│   │   ├── graph/                # The LangGraph flow: LLM ↔ tools
│   │   ├── tools/                # Everything the assistant can do, all read-only
│   │   ├── security/             # Token check, removing private data
│   │   └── ...                   # clients, config, memory, prompts, services
│   ├── knowledge/                # Help pages the assistant may use
│   ├── tests/
│   ├── docker-compose.yml        # Only the chat memory, for development
│   └── docker-compose.app.yml    # The assistant as a part of the whole app
├── frontend/
│   ├── src/
│   │   ├── api/                  # Every call to the backend
│   │   ├── components/           # Parts used by more than one page
│   │   ├── context/              # Login, live notifications, pop-up messages
│   │   ├── hooks/                # Loading data, idempotency keys
│   │   ├── pages/                # One file per page, admin pages in admin/
│   │   ├── utils/                # Formatting and form checks
│   │   ├── types.ts              # The shapes of the backend's data
│   │   └── styles.css            # The whole theme
│   ├── Dockerfile, nginx.conf    # The website in Docker
│   ├── package.json              # Libraries and commands
│   └── vite.config.ts            # Dev server, passes /api and /ws to the backend
└── src/main/
    ├── resources/
    │   ├── application.yaml       # Central configuration (env-driven)
    │   └── templates/            # HTML template (PDF statement)
    └── java/com/project/BankIt_backend/
        ├── auth/                 # Login, register, OTP, logout, JWT tokens
        ├── security/             # JWT service, filter, Spring Security config
        ├── user/                 # User & Role entities, user management
        ├── account/             # Bank accounts, balance, account creation
        ├── transaction/          # Transaction entity & history
        ├── payment/             # Money transfer + payment requests
        ├── beneficiary/          # Saved payees management
        ├── notification/         # In-app + WebSocket notifications
        ├── fraud_detection/      # Rule-based fraud engine & alerts
        ├── audit/                # Audit logging (admin-visible trail)
        ├── dashboard/            # Aggregated analytics
        ├── assistant/            # AI assistant: chat API, conversations, signed tokens
        ├── internalapi/          # Read-only data for the AI service (/internal)
        ├── demo/                 # Made-up customers, only with DEMO_DATA=true
        ├── statement/            # PDF statement generation
        ├── email/                # SMTP email (OTP)
        ├── kafka_/               # Producer, consumers, topics, events
        │   ├── producer/
        │   ├── consumer/
        │   ├── config/
        │   └── event/
        ├── config/               # Redis, WebSocket, first-start setup
        └── common/
            ├── enums/            # AuditAction, FraudRule, NotificationType, ...
            └── exception/        # Domain exceptions + global handler
```

<details>
<summary><b>📦 Package responsibilities</b></summary>

| Package | Responsibility |
| :--- | :--- |
| `auth` | Registration, login, JWT issuance, logout (token blacklisting), OTP flow, password reset |
| `security` | `JwtService` (sign/verify), `JwtAuthenticationFilter`, `SpringSecurity` filter chain, `ApplicationConfig` |
| `user` | `User` (implements `UserDetails`) & `Role` entities, profile and admin user operations |
| `account` | Account entity, auto-provisioning, balance retrieval (cached), admin freeze and cash endpoints |
| `transaction` | Transaction entity, paginated history, single-transaction lookup |
| `payment` | `PaymentService` — the atomic transfer engine + payment-request lifecycle, deposits & withdrawals |
| `beneficiary` | Add / search / list / nickname / remove beneficiaries |
| `notification` | Notification persistence, unread counts, WebSocket delivery |
| `fraud_detection` | `FraudDetectionService` — four fraud rules + `FraudAlert` persistence, `FraudAlertService` — admin review |
| `audit` | `AuditLogService` + admin-only query endpoints |
| `dashboard` | Cached aggregation of balance, counts, money in/out |
| `assistant` | Chat API for customers, who owns which conversation, tokens for the AI service |
| `internalapi` | Read-only data of one customer, only for the AI service |
| `demo` | Made-up customers with six months of transactions, off by default |
| `statement` | Date-ranged PDF statement generation |
| `email` | SMTP integration (OTP) |
| `kafka_` | Event producer, fraud & notification consumers, topic config, event DTO |
| `config` | `RedisConfig` (cache manager + TTLs), `WebSocketConfig`, `WebSocketSecurityConfig`, `DataInitializer` (roles, bank cash account, first admin) |
| `common` | Shared enums and centralized exception handling |

</details>

---

## 💻 Frontend

A **React + TypeScript** single-page app, built with Vite and styled with plain CSS.

| Who | Pages |
| :--- | :--- |
| **Everyone** | Login · Sign up · Forgot password · Notifications · Profile & change password |
| **Customer** | Home · Send money · Payment requests · Beneficiaries · Transactions · Statements · Assistant |
| **Admin** | Accounts (deposit, withdraw, freeze) · Users · Fraud alerts · Audit logs |

- **Login:** the JWT is kept in `sessionStorage`, so it survives a page refresh and is gone when the tab is closed. When the backend no longer accepts it, the user is sent back to the login page.
- **Roles:** pages are shown by role, and the backend checks the role again on every request.
- **Safe payments:** every transfer, deposit and withdrawal is sent with an `Idempotency-Key`, so trying again after a lost connection does not pay twice.
- **Live updates:** a STOMP WebSocket connection shows new notifications right away and refreshes the open page.

---

## 🗄️ Database

BankIt uses **Oracle** with Hibernate `ddl-auto: update`, so tables are created/updated automatically from the JPA entities. The core tables are:

| Table | Purpose | Key Relationships |
| :--- | :--- | :--- |
| `USERS` | Registered users (implements Spring `UserDetails`) | ↔ `ROLES` (many-to-many via `USER_ROLES`) |
| `ROLES` | System roles (`CUSTOMER`, `ADMIN`) | ↔ `USERS` |
| `USER_ROLES` | Join table linking users to roles | `USERS` ↔ `ROLES` |
| `ACCOUNTS` | Bank accounts (balance, currency, status) | → `USERS` (many-to-one) |
| `TRANSACTION` | Completed transfers, deposits and withdrawals | → `ACCOUNTS` (sender & receiver) |
| `TRANSFER_KEYS` | Used idempotency keys, so a repeated transfer is paid once | user ID, transaction ID |
| `BENEFICIARY` | Saved payees | → `USERS`, → `ACCOUNTS` |
| `PAYMENT_REQUESTS` | Money requests between users | → `USERS` (requester & requestedFrom) |
| `NOTIFICATION` | In-app notifications | → `USERS` (sender & receiver) |
| `AUDIT_LOG` | Security/money action trail | → `USERS` |
| `FRAUD_ALERT` | Fraud alerts raised by the engine | → `TRANSACTION` |
| `AI_CONVERSATION` | Who owns an assistant conversation (not the messages) | user ID |
| `TOKEN` | Issued JWTs with revoked/expired flags | → `USERS` |

### Entity-Relationship Diagram

```mermaid
erDiagram
    USERS ||--o{ ACCOUNTS : owns
    USERS }o--o{ ROLES : "USER_ROLES"
    USERS ||--o{ TOKEN : holds
    USERS ||--o{ BENEFICIARY : saves
    USERS ||--o{ AUDIT_LOG : generates
    ACCOUNTS ||--o{ TRANSACTION : "sends / receives"
    ACCOUNTS ||--o{ BENEFICIARY : "referenced as payee"
    USERS ||--o{ PAYMENT_REQUESTS : "requester / requestedFrom"
    USERS ||--o{ NOTIFICATION : "sender / receiver"
    TRANSACTION ||--o{ FRAUD_ALERT : "screened by"

    USERS {
        Long userId PK
        String fullName
        String username UK
        String email UK
        String phoneNumber UK
        String password
        String status
        datetime createdAt
    }
    ACCOUNTS {
        Long accountId PK
        Long userId FK
        String accountNo
        Decimal balance
        String currency
        String status
    }
    TRANSACTION {
        Long transactionId PK
        Long senderAccountId FK
        Long receiverAccountId FK
        Decimal amount
        String transactionType
        String status
        String referenceNumber
        String description
        String category "optional, chosen by the sender"
        datetime transactionDate
    }
    PAYMENT_REQUESTS {
        Long requestId PK
        Long requesterId FK
        Long requestedFromId FK
        Decimal amount
        String status
        datetime createdAt
    }
    FRAUD_ALERT {
        Long alertId PK
        Long transactionId FK
        String ruleTriggered
        String severity
        String status
    }
```

---

## 🔐 Authentication Flow

BankIt uses **stateless JWT authentication**. Sessions are `STATELESS`; every protected request must carry `Authorization: Bearer <token>`. A custom `JwtAuthenticationFilter` runs before Spring's `UsernamePasswordAuthenticationFilter`.

**Step by step:**

1. User logs in with username/email + password (`POST /api/auth/login`).
2. `AuthenticationManager` validates credentials; the account's `ACTIVE` status is checked.
3. `JwtService` generates an **HS256-signed** token with the username as subject and a **24-hour** expiry. Previous valid tokens for the user are revoked and the new one persisted to `TOKEN`.
4. On every subsequent request, `JwtAuthenticationFilter` extracts the token, resolves the username, loads the `UserDetails`, and validates:
   - the signature & expiry are valid, **and**
   - the token is **not blacklisted in Redis**.
5. If valid, an authenticated context is set for the request.
6. On logout, the token is added to Redis as `BLACKLISTED` with a TTL equal to its remaining lifetime — so it can never be reused even though it hasn't expired yet.

```mermaid
sequenceDiagram
    participant U as 🖥️ Frontend
    participant F as 🔐 JwtAuthFilter
    participant A as AuthenticationService
    participant DB as 🛢️ Oracle
    participant R as ⚡ Redis

    U->>A: POST /api/auth/login (credentials)
    A->>DB: validate user & ACTIVE status
    A->>A: generate HS256 JWT (24h)
    A->>DB: revoke old tokens, save new token
    A-->>U: 200 { token }

    Note over U,F: Subsequent protected request
    U->>F: GET /api/... (Bearer token)
    F->>F: verify signature & expiry
    F->>DB: load UserDetails
    F->>R: token blacklisted?
    alt valid & not blacklisted
        F-->>U: ✅ request proceeds
    else invalid / blacklisted
        F-->>U: 403 Forbidden
    end

    Note over U,R: Logout
    U->>R: blacklist token (TTL = remaining life)
```

---

## 💸 Money Transfer Flow

The transfer is the heart of BankIt. `PaymentService.performTransfer()` runs inside a single `@Transactional` boundary. Everything that isn't essential to *completing* the transfer (fraud checks, notifications) is deferred to Kafka.

**What happens on a transfer:**

1. **Resolve parties** — current user is the sender; recipient resolved by phone/email.
2. **Lock & validation** — both accounts are locked, then checked: an `Idempotency-Key` that was already used returns the first result; sender account exists & is `ACTIVE`; amount > 0; sufficient balance; receiver exists & is `ACTIVE`; sender ≠ receiver.
3. **Balance movement** — debit sender, credit receiver, persist both accounts.
4. **Transaction record** — a `TRANSACTION` row is created with a reference number.
5. **Audit log** — a `MONEY_TRANSFERRED` entry is written.
6. **Commit** — everything above is saved together, or not at all.
7. **Cache eviction** — `balance` and `data_analytics` caches are evicted for **both** users.
8. **Kafka event** — a `TransactionCompletedEvent` is published to `transaction-events`.
9. **Response** — the transaction details are returned to the caller.

Downstream, **asynchronously**: the fraud consumer screens the transaction, and the notification consumer creates + pushes a notification.

```mermaid
flowchart TD
    Start([POST /api/payment/transfer]) --> Resolve[Resolve sender & receiver]
    Resolve --> Lock[Lock both accounts]
    Lock --> V{Validation}
    V -->|Sender inactive| E1[/AccountInactiveException/]
    V -->|Amount ≤ 0| E2[/InvalidTransferAmountException/]
    V -->|Insufficient funds| E3[/InsufficientBalanceException/]
    V -->|Self-transfer| E4[/RequestingYourselfException/]
    V -->|✅ Valid| Debit[Debit sender · Credit receiver]
    Debit --> Save[(Save accounts + TRANSACTION)]
    Save --> Audit[Write MONEY_TRANSFERRED audit log]
    Audit --> Commit[(Commit)]
    Commit --> Evict[Evict balance & analytics caches]
    Evict --> Publish[[Publish TransactionCompletedEvent → Kafka]]
    Publish --> Resp([Return TransactionResponseDTO])

    Publish -.async.-> Fraud[🚨 Fraud Detection Consumer]
    Publish -.async.-> Notif[🔔 Notification Consumer]
    Fraud -.-> FA[(FRAUD_ALERT)]
    Notif -.-> N[(NOTIFICATION + WebSocket push)]
```

---

## 📨 Kafka

Kafka decouples the **write path** from **side effects**, so fraud screening and notifications run outside the money transfer. If Kafka is down, the transfer still succeeds after a short wait (up to 5 seconds), but its fraud check and notification are skipped.

| Aspect | Detail |
| :--- | :--- |
| **Topic** | `transaction-events` (3 partitions, 1 replica) |
| **Event** | `TransactionCompletedEvent` — transactionId, senderId, receiverId, title, message, notificationType |
| **Producer** | `TransactionEventProducer` — publishes after a transfer commits, keyed by transaction ID |
| **Serialization** | JSON (`JsonSerializer` / `JsonDeserializer`) |
| **Consumer offset** | `earliest` |

### Consumers

| Consumer | Group ID | Responsibility |
| :--- | :--- | :--- |
| `FraudDetectionConsumer` | `fraud-detection-group` | Loads the transaction and runs it through the fraud engine |
| `NotificationConsumer` | `notification-group` | Creates an in-app notification and pushes it live over WebSocket |

Because each consumer is in its **own group**, both receive every event independently — fraud analysis and notification delivery run in parallel and are fully isolated from one another.

### 🚨 How Fraud Detection Works

When the fraud consumer receives an event, `FraudDetectionService.analyze()` runs the transaction against **four rules**. Any triggered rule creates a `FRAUD_ALERT` (status `OPEN`) with a severity:

| Rule | Trigger condition | Severity |
| :--- | :--- | :--- |
| **High Value Transaction** | Amount > ₹50,000 | 🔴 HIGH |
| **Rapid Transfers** | ≥ 5 transfers from the account within 10 minutes | 🔴 HIGH |
| **Account Draining** | ≥ 90% of balance transferred **and** ≤ ₹30,000 left | 🔴 HIGH |
| **Unusual Amount** | Amount > 3× the average of the last 10 transfers (needs ≥ 5 prior) | 🟠 MEDIUM |

The alerts in the database after two test transfers:

![Rows of the FRAUD_ALERT table](Images/img_11.png)

---

## ⚡ Redis

Redis serves **four distinct roles** in BankIt:

| Use Case | Detail |
| :--- | :--- |
| **Application caching** | Balances and dashboard analytics cached via `@Cacheable` |
| **JWT blacklist** | On logout, the token is stored as `BLACKLISTED` with a TTL equal to its remaining lifetime; the auth filter rejects any blacklisted token |
| **OTP storage** | Password-reset OTPs stored with a 5-minute TTL, plus a 30-second resend cooldown key |
| **Reset sessions** | After OTP verification, a `reset-session` key (5-min TTL) authorizes the actual password change |

### Cache configuration & TTLs

Defined in `RedisConfig` using a `RedisCacheManager` with JSON serialization:

| Cache | TTL | Populated by |
| :--- | :--- | :--- |
| `balance` | 20 minutes | `AccountService.getBalance()` |
| `data_analytics` | 20 minutes | `DashboardService.getDashboard()` |
| *(default)* | 1 hour | any other cache |

**Cache eviction:** After every transfer, deposit or withdrawal commits, `TransferCompletedListener` evicts the `balance` and `data_analytics` caches for **both** sides, so users see the new balance right away.

---

## 🤖 AI Assistant

Customers ask questions like *"How much did I spend on food this month?"* on the **Assistant** page. The assistant can only **read** data. It cannot send money or change anything.

```mermaid
flowchart LR
    FE["🖥️ React"] -->|login JWT| BE["☕ Spring Boot"]
    BE -->|"signed chat token (2 min)"| AI["🐍 bankit-ai<br/>FastAPI + LangGraph"]
    AI -->|"tool token + service key"| INT["☕ /internal/ai<br/>read-only"]
    INT --> DB[("🛢️ Oracle")]
    AI <--> MEM[("⚡ Own Redis<br/>chat memory, 7 days")]
    AI -->|question + needed data| LLM["☁️ Groq"]
```

1. Spring Boot checks the login and that the conversation belongs to this customer, then signs two tokens that are valid for 2 minutes.
2. The Python service checks the chat token. The LLM picks a tool, for example *money summary*.
3. The tool asks Spring Boot for the data. The customer comes from the signed tool token, so the LLM cannot choose another one.
4. The LLM writes the answer from the tool result. All totals and percentages are worked out in code, not by the LLM.

### Security

| Risk | Protection |
| :--- | :--- |
| Seeing someone else's data | The customer ID comes only from signed tokens. No tool or endpoint accepts one |
| The LLM moving money | There is no tool for it, and `/internal` only reads |
| Orders hidden in a transaction description | Descriptions are treated as data. Even if the LLM is fooled, it can only read this customer's own data |
| Private data at the LLM provider | Only the last 4 digits of the account number are sent. Long numbers, login tokens and recognisable OTPs or passwords are removed from questions and descriptions |
| Copies at other companies | LangSmith tracing is always off, even if an environment variable turns it on |
| A broken or missing AI service | Only the assistant shows an error, the bank keeps working |
| Attacks from the network | In Docker every port is open only for this computer, and the website passes on only `/api` and `/ws` |

**What Groq gets:** the question, the last few messages and the data needed for the answer, including names, amounts and descriptions. [Groq says](https://console.groq.com/docs/your-data) it does not keep this by default, but may log it for up to 30 days to investigate errors or abuse. To turn that off, enable *Zero Data Retention* in the [Data Controls](https://console.groq.com/settings/data-controls).

**Before using this for a real bank:** encrypt the connections between the services (TLS), set passwords for the backend's Redis and for Kafka, and add rate limits. Removing private data finds common patterns, not everything.

Setup, tests and the help pages are described in [bankit-ai/README.md](bankit-ai/README.md).

---

## 🐳 Docker

One command starts the whole app. **Multi-stage Dockerfiles** keep the images small. For the backend:

- **Stage 1 (build):** `maven:3.9.16-eclipse-temurin-26` — caches dependencies, then builds the JAR (`-DskipTests`).
- **Stage 2 (runtime):** `eclipse-temurin:26-jre-alpine` — runs only the packaged JAR, exposing port `8080`.

### `docker-compose` services

| Container | Image | Port(s) | Role |
| :--- | :--- | :--- | :--- |
| `bankit-frontend` | *built from `frontend/Dockerfile`* | `3000` | Website (nginx), passes `/api` and `/ws` to the backend |
| `bankit-app` | *built from Dockerfile* | `8080` | Spring Boot application |
| `bankit-ai` | *built from `bankit-ai/Dockerfile`* | – | AI assistant |
| `redis-ai` | `redis:8.6.3` | – | Chat memory of the assistant |
| `oracle-db-1` | `gvenzl/oracle-xe` | `1522` → `1521` | Oracle database (with healthcheck) |
| `redis-1` | `redis:latest` | `6379` | Cache / blacklist / OTP store |
| `zookeeper-1` | `confluentinc/cp-zookeeper:7.4.4` | `2181` | Kafka coordination |
| `kafka-1` | `confluentinc/cp-kafka:7.4.4` | `9092` | Event streaming |

All ports are published on `127.0.0.1` only, so other computers in your network cannot connect.

**How services communicate:** All containers share Compose's default network and address each other by **service name** (e.g. the app connects to `oracle-db-1:1521`, `kafka-1:29092`, `redis-1:6379`). Kafka advertises two listeners — `PLAINTEXT` (`29092`) for in-network containers and `PLAINTEXT_HOST` (`9092`) for host access.

**Startup ordering:** `bankit-app` uses `depends_on` with `condition: service_healthy` on Oracle (waiting for the DB healthcheck to pass) and `service_started` on Kafka and Redis, so the app only boots once its dependencies are ready.

> **Volumes:** Oracle data is stored in the named volume `oracle-data` and the chats in `redis-ai-app-data`, so they survive `docker compose down` and container recreation. `docker compose down -v` deletes them.

---

## 📡 API Endpoints

> Base URL: `http://localhost:8080`
> 🔓 = public · 🔒 = requires JWT · 👑 = requires `ADMIN` role

<details open>
<summary><b>🔐 Authentication — <code>/api/auth</code></b></summary>

| Method | Endpoint | Description | Auth |
| :--- | :--- | :--- | :---: |
| `POST` | `/register-user` | Register a new customer (auto-creates a bank account) | 🔓 |
| `POST` | `/register-admin` | Register a new admin user | 👑 |
| `POST` | `/login` | Authenticate and receive a JWT | 🔓 |
| `POST` | `/logout` | Blacklist the current JWT | 🔓* |
| `PUT` | `/change-password` | Change password (while logged in) | 🔒 |
| `GET` | `/me` | Get the current user's full name | 🔒 |
| `POST` | `/send-otp` | Send a password-reset OTP by email | 🔓 |
| `POST` | `/verify-otp` | Verify the OTP | 🔓 |
| `PUT` | `/forgot-password/reset` | Reset password after OTP verification | 🔓 |

<sub>*Logout is handled by a Spring Security logout handler at `/api/auth/logout`.</sub>
</details>

<details>
<summary><b>💰 Accounts — <code>/api/account</code></b></summary>

| Method | Endpoint | Description | Auth |
| :--- | :--- | :--- | :---: |
| `GET` | `/{userId}` | List my own accounts | 🔒 |
| `GET` | `/balance` | Total balance of the current user (cached) | 🔒 |
</details>

<details>
<summary><b>💸 Payments — <code>/api/payment</code></b></summary>

| Method | Endpoint | Description | Auth |
| :--- | :--- | :--- | :---: |
| `POST` | `/transfer` | Transfer money to another user (optional `category` and `Idempotency-Key` header) | 🔒 |
| `POST` | `/send-request` | Request money from another user | 🔒 |
| `GET` | `/load-incoming-req` | List incoming (pending) payment requests | 🔒 |
| `POST` | `/approve-request/{requestId}` | Approve & pay a payment request | 🔒 |
| `POST` | `/reject-request/{requestId}` | Reject a payment request | 🔒 |
| `POST` | `/cancel-request/{requestId}` | Cancel my own pending request | 🔒 |
| `GET` | `/outgoing-request-lists` | List the current user's outgoing requests | 🔒 |
| `GET` | `/stats-count` | Approved / pending / rejected / cancelled request counts | 🔒 |
</details>

<details>
<summary><b>🤖 Assistant — <code>/api/assistant/conversations</code> (Customers only)</b></summary>

| Method | Endpoint | Description | Auth |
| :--- | :--- | :--- | :---: |
| `POST` | `/` | Start a conversation | 🔒 |
| `GET` | `/` | List my conversations | 🔒 |
| `POST` | `/{conversationId}/messages` | Ask a question: `{"message": "..."}` | 🔒 |
| `GET` | `/{conversationId}/messages` | Show the messages | 🔒 |
| `DELETE` | `/{conversationId}` | Delete the conversation | 🔒 |
</details>

<details>
<summary><b>🔁 Transactions — <code>/api/transactions</code></b></summary>

| Method | Endpoint | Description | Auth |
| :--- | :--- | :--- | :---: |
| `GET` | `/my-transactions?page=&size=` | Paginated transaction history | 🔒 |
| `GET` | `/{transactionId}` | Get a single transaction | 🔒 |
</details>

<details>
<summary><b>👥 Beneficiaries — <code>/api/beneficiary</code></b></summary>

| Method | Endpoint | Description | Auth |
| :--- | :--- | :--- | :---: |
| `POST` | `/add` | Add a beneficiary | 🔒 |
| `GET` | `/` | List my beneficiaries | 🔒 |
| `GET` | `/{beneficiaryId}` | Get a beneficiary | 🔒 |
| `PUT` | `/{beneficiaryId}/nickname` | Change the nickname of a beneficiary | 🔒 |
| `GET` | `/search/{accountNumber}` | Find a user by account number | 🔒 |
| `DELETE` | `/{beneficiaryId}` | Remove a beneficiary | 🔒 |
</details>

<details>
<summary><b>🔔 Notifications — <code>/api/notification</code></b></summary>

| Method | Endpoint | Description | Auth |
| :--- | :--- | :--- | :---: |
| `GET` | `/all-notifications` | List all notifications | 🔒 |
| `GET` | `/notification-count` | Unread notification count | 🔒 |
| `PATCH` | `/{notificationId}/read` | Mark one as read | 🔒 |
| `PATCH` | `/read-all` | Mark all as read | 🔒 |
</details>

<details>
<summary><b>📊 Dashboard, Statements & Users</b></summary>

| Method | Endpoint | Description | Auth |
| :--- | :--- | :--- | :---: |
| `GET` | `/api/dashboard` | Aggregated analytics for the current user | 🔒 |
| `GET` | `/api/statement/pdf?startDate=&endDate=` | Download a PDF account statement | 🔒 |
| `GET` | `/api/users/me` | My profile | 🔒 |
| `PUT` | `/api/users/me` | Update my name, phone or email | 🔒 |
| `GET` | `/api/users/all` | List all users | 👑 |
| `DELETE` | `/api/users/{userId}` | Soft-delete a user | 👑 |
</details>

<details>
<summary><b>👑 Accounts & Fraud Alerts — <code>/api/admin</code> (Admin only)</b></summary>

| Method | Endpoint | Description | Auth |
| :--- | :--- | :--- | :---: |
| `GET` | `/accounts` | List all accounts | 👑 |
| `POST` | `/accounts/deposit` | Deposit cash into an account | 👑 |
| `POST` | `/accounts/withdraw` | Withdraw cash from an account | 👑 |
| `POST` | `/accounts/{accountNumber}/freeze` | Freeze an account | 👑 |
| `POST` | `/accounts/{accountNumber}/unfreeze` | Unfreeze an account | 👑 |
| `GET` | `/fraud-alerts?status=&page=&size=` | List fraud alerts | 👑 |
| `PUT` | `/fraud-alerts/{alertId}/status` | Mark under review, resolved or false positive | 👑 |
</details>

<details>
<summary><b>📝 Audit Logs — <code>/api/audit-logs</code> (Admin only)</b></summary>

| Method | Endpoint | Description | Auth |
| :--- | :--- | :--- | :---: |
| `GET` | `/` | All audit logs | 👑 |
| `GET` | `/recent` | Recent audit logs | 👑 |
| `GET` | `/user/{userId}` | Logs for a user | 👑 |
| `GET` | `/action/{action}` | Logs by action type | 👑 |
| `GET` | `/user/{userId}/action/{action}` | Logs by user + action | 👑 |
| `GET` | `/between?start=&end=` | Logs within a date range | 👑 |
</details>

> 📚 Full interactive documentation is available at **`/swagger-ui/index.html`** when the app is running.

---

## ⚙️ Installation

### Prerequisites

- **Docker** & **Docker Compose** (recommended path — brings up the whole app)
- *Or*, for local (non-Docker) runs: **JDK 26**, **Maven**, and locally running **Oracle XE**, **Redis**, **Kafka + Zookeeper**
- **Node.js 22.12+** for the frontend and **Python 3.12** for the assistant, only for running them without Docker

### 1. Clone the repository

```bash
git clone https://github.com/ashab003/Bankit.git
cd Bankit
```

### 2. Configure environment variables

The app reads secrets from environment variables (see [Environment Variables](#-environment-variables)). Copy `.env.example` to `.env` and fill in at least `DB_PASSWORD`, `JWT_SECRET` and `MAIL_PASSWORD`, plus `ORACLE_PASSWORD` when using Docker Compose. On a new database, also set the three `ADMIN_*` values to get a first admin.

> 🔒 **Security note:** All secrets live in `.env`, which is ignored by git. Never commit it.

**AI assistant (optional):** without this part the bank works, only the assistant is turned off.

1. Copy `bankit-ai/.env.example` to `bankit-ai/.env`. Set `BANKIT_AI_LLM_API_KEY` (free key from https://console.groq.com/keys) and `BANKIT_AI_REDIS_PASSWORD` (any long random text).
2. Create the keys the two services use to trust each other. This needs Python 3.12:

```powershell
cd bankit-ai
py -3.12 -m venv .venv
.venv\Scripts\python -m pip install -r requirements.txt
.venv\Scripts\python scripts\create_keys.py
cd ..
```

**Demo customers (optional):** `DEMO_DATA=true` and a `DEMO_PASSWORD` create `demo_asha`, `demo_rohan`, `demo_kavya`, `demo_imran` and `demo_neha` with six months of transactions. Only for your own computer.

### 3. Run everything with Docker (recommended)

```bash
docker compose up --build
```

This builds the images and starts the website, the backend, the assistant, Oracle, Redis, Kafka and Zookeeper. Docker needs about 4 GB of memory. The backend waits for the Oracle healthcheck before booting. Then open `http://localhost:3000`.

### 4. Run the backend locally (alternative)

Start only Redis and Kafka with Docker, and use your own Oracle:

```bash
docker compose up -d redis-1 kafka-1
./mvnw clean package -DskipTests
./mvnw spring-boot:run   # reads the secrets from .env
```

For the assistant, also follow [Run in bankit-ai/README.md](bankit-ai/README.md#run).

### 5. Run the frontend locally

With the backend running, open a second terminal:

```bash
cd frontend
npm install     # only the first time
npm run dev
```

Then open `http://localhost:5173`. The dev server passes `/api` and `/ws` on to `http://localhost:8080`; set `BACKEND_URL` to use another address.

> `npm run build` creates the production files in `frontend/dist`. The web server that hosts them must also pass `/api` and `/ws` to the backend, and answer every other path with `index.html`.

### 6. Access the app

| Service | URL |
| :--- | :--- |
| Web app | `http://localhost:3000` with Docker, `http://localhost:5173` with `npm run dev` |
| REST API | `http://localhost:8080` |
| Swagger UI | `http://localhost:8080/swagger-ui/index.html` |
| Actuator health | `http://localhost:8080/actuator/health` |

---

## 🔑 Environment Variables

| Variable | Description |
| :--- | :--- |
| `JWT_SECRET` | Base64-encoded HMAC secret used to sign & verify JWTs **(required)** |
| `MAIL_PASSWORD` | SMTP password for sending OTP emails: a Brevo SMTP key or a Gmail app password **(required)** |
| `MAIL_HOST` | SMTP server (default: `smtp.gmail.com`; Brevo: `smtp-relay.brevo.com`) |
| `MAIL_USERNAME` | SMTP login of the mail service |
| `MAIL_FROM` | Sender address of the emails (default: `MAIL_USERNAME`) |
| `DB_HOST` | Oracle host (default: `localhost`) |
| `DB_PORT` | Oracle port (default: `1521`) |
| `DB_NAME` | Oracle service/PDB name (default: `FREEPDB1`; Compose uses `XEPDB1`) |
| `DB_USER` | Oracle username (default: `BANKAPP`) |
| `DB_PASSWORD` | Oracle password of `DB_USER` **(required)** |
| `ORACLE_PASSWORD` | Oracle `SYSTEM` password **(required for Docker Compose only)** |
| `ADMIN_USERNAME`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` | First admin, created on startup only if there is no admin yet |
| `ASSISTANT_PRIVATE_KEY`, `ASSISTANT_SERVICE_KEY` | Keys for the AI assistant, created by `bankit-ai/scripts/create_keys.py`. Without them only the assistant is turned off |
| `ASSISTANT_URL` | Where the AI service runs (default: `http://127.0.0.1:8000`) |
| `DEMO_DATA`, `DEMO_PASSWORD` | `true` creates made-up customers with this password (default: `false`) |
| `REDIS_HOST` | Redis host (default: `localhost`) |
| `KAFKA_HOST` | Kafka bootstrap host (default: `localhost`) |
| `KAFKA_PORT` | Kafka bootstrap port (default: `9092`; Compose uses `29092` in-network) |

The settings of the AI service are in [`bankit-ai/.env.example`](bankit-ai/.env.example).

---

## 🚀 Running with Docker

```bash
# Build images and start the whole app in the foreground
docker compose up --build

# Start in the background
docker compose up --build -d

# Tail the application logs
docker compose logs -f bankit-app

# Stop everything
docker compose down
```

Once healthy:

- **Website** → `http://localhost:3000`
- **API** → `http://localhost:8080`
- **Swagger UI** → `http://localhost:8080/swagger-ui/index.html`
- **Oracle** → `localhost:1522` · **Redis** → `localhost:6379` · **Kafka** → `localhost:9092`

The `bankit-app` container will hold until Oracle passes its healthcheck, so the first boot may take a little longer while the database initializes.

---

## 🔮 Future Improvements

- 🧪 **More tests** — so far mostly the assistant is covered (next: Testcontainers for Oracle/Kafka/Redis)
- 🤖 **ML-based fraud detection** — augment the rule engine with anomaly-detection models
- 📈 **Analytics dashboard** — richer admin-side fraud & transaction analytics
- 🔄 **Kafka KRaft mode** — drop Zookeeper in favor of KRaft
- 📱 **Native mobile app** — next to the React web app
- 🚦 **Rate limiting** — protect auth and transfer endpoints
- ⚙️ **CI/CD pipeline** — automated build, test and image publishing
- ☸️ **Kubernetes deployment** — Helm charts for scalable orchestration
- 📡 **Monitoring & tracing** — Prometheus, Grafana and distributed tracing on top of Actuator

---

## 🤝 Contributing

Contributions are welcome! To contribute:

1. **Fork** the repository
2. Create a feature branch — `git checkout -b feature/amazing-feature`
3. **Commit** your changes — `git commit -m "feat: add amazing feature"`
4. **Push** the branch — `git push origin feature/amazing-feature`
5. Open a **Pull Request** describing your change

Please keep the feature-based package structure, follow the existing coding conventions, and add tests where practical.

---

## 📄 License

This project is released under the **MIT License**.

```
MIT License

Copyright (c) 2026 BankIt

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

---

<div align="center">

**Built with ☕ Spring Boot · 💻 React · 🐍 Python · 🛢️ Oracle · 📨 Kafka · ⚡ Redis · 🐳 Docker**

⭐ *If you find this project useful, consider giving it a star!*

</div>
