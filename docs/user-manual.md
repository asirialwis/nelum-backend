# Nelum: the complete manual

Everything you need to understand, run, use and extend this project, in one file. Written for a developer who knows
some Spring Boot and React, and is new to banking, Kafka and Grafana.

## Contents

**Understand**
1. [The business idea](#1-the-business-idea)
2. [What exists today](#2-what-exists-today)
3. [The architecture](#3-the-architecture), with [the folders](#inside-one-service) and
   [how to find the API behind a page](#from-a-page-to-the-code)
4. [Each service in detail](#4-each-service-in-detail)
5. [Follow one payment through the code](#5-follow-one-payment-through-the-code)
6. [Security and encryption](#6-security-and-encryption)

**Run**

7. [Three ways to run it](#7-three-ways-to-run-it)
8. [Backend in IntelliJ IDEA](#8-backend-in-intellij-idea)
9. [Frontend in VS Code](#9-frontend-in-vs-code)
10. [Running with no Docker at all](#10-running-with-no-docker-at-all)

**Use**

11. [Using the bank as a customer](#11-using-the-bank-as-a-customer)
12. [Logs with Grafana, Loki and Alloy](#12-logs-with-grafana-loki-and-alloy)
13. [Looking inside Oracle, Kafka and Redis](#13-looking-inside-oracle-kafka-and-redis)

**Continue**

14. [Your first feature, step by step](#14-your-first-feature-step-by-step)
15. [Recipes for other changes](#15-recipes-for-other-changes)
16. [Git and the pipeline](#16-git-and-the-pipeline)
17. [A learning plan](#17-a-learning-plan)

**Look up**

18. [When something goes wrong](#18-when-something-goes-wrong)
19. [Command cheat sheet](#19-command-cheat-sheet)
20. [A to Z](#20-a-to-z)

**If you have ten minutes now:** read section 1, start the app with [way A](#way-a-everything-in-docker), then make a
transfer as described in [section 11](#11-using-the-bank-as-a-customer).

---

## 1. The business idea

Nelum is a digital banking website, the kind of product Sampath Vishwa, ComBank Digital, NDB NEOS and FriMi are. A
customer who already has an account can do from home what used to need a branch visit.

### Who is involved

| Who | What they want |
|---|---|
| Customer | See their money, send it, pay bills, and trust that it is safe |
| The bank (Nelum) | Fewer branch visits, fee income, customers who stay |
| Other banks | Receive transfers from Nelum's customers |
| LankaPay | Runs CEFTS, the network that moves money between Sri Lankan banks in real time |
| Billers | Get electricity, water and phone bills paid |
| Central Bank (CBSL) | Sets rules: limits, fees, security, customer protection |

### How the bank earns from it

- **Fees.** Nelum charges Rs. 25 for a transfer to another bank. Transfers inside Nelum are free.
- **Lower costs.** An online transfer costs far less than a cashier's time.
- **Deposits.** Money kept in accounts is what a bank lends out. Lending itself is not in this project.

### The one idea everything depends on: double entry

A bank never just "changes a balance". Every movement is written twice: money leaves one account and enters another.
The two sides must be equal.

Nimal sends Rs. 1,000 to an account at Sampath Bank, with a fee of Rs. 25:

| Account | Debit (out) | Credit (in) |
|---|---|---|
| Nimal's savings | 1,000 | |
| CEFTS clearing (money on its way to other banks) | | 1,000 |
| Nimal's savings | 25 | |
| Fee income (the bank's earnings) | | 25 |
| **Total** | **1,025** | **1,025** |

If the totals ever differ, there is a bug, and you can prove it with one SQL query. Together these four lines are a
**journal**. All journals together are the **ledger**.

### What can go wrong, and what the business expects

These cases shaped the code more than the happy path did:

| Situation | What the bank must do | Where it is solved |
|---|---|---|
| Customer clicks "Send" twice | Pay once | Idempotency key |
| Two payments at the same moment, money for only one | Refuse one | Row lock in the ledger |
| The other bank refuses the transfer | Return amount and fee | Reversing journal |
| The other bank does not answer | Do not guess. Ask again until it answers | `PaymentRecovery` |
| Someone steals a password | Still cannot move money | One-time code for every payment |
| Employee copies the database | Cannot read names, NICs or phone numbers | Field encryption |

---

## 2. What exists today

| Area | Works now | Not built yet |
|---|---|---|
| Sign-in | Password plus one-time code, lockout, sign-out when idle | Registration, password reset, passkeys |
| Accounts | Balances, transaction history | Search, PDF statements, opening an account |
| Transfers | Own accounts, inside Nelum, other banks | Scheduled transfers. The other-bank network is **simulated** |
| Bills | Four invented billers | Real billers, templates |
| Payees | Add, remove, pay | Editing |
| Notifications | Inside the app | SMS, email |
| Profile | View (masked), change address | Change email or phone |
| Operations | Logs, tests, containers, pipeline | Tracing, alerts, deployment |

It is a serious starting point, not a finished bank. [security.md](security.md#not-ready-for-production) lists what is
missing before real customers could use it.

---

## 3. The architecture

```mermaid
flowchart TB
    B["Browser"] --> W["Web app :3000<br/>Next.js, nelum-frontend"]
    W --> G["api-gateway :8080"]
    G --> I["identity-service :8081"]
    G --> C["customer-service :8082"]
    G --> A["account-service :8083"]
    G --> P["payment-service :8084"]
    G --> N["notification-service :8085"]
    P -->|"is this code right?"| I
    P -->|"move the money"| A
    P -->|"payment events"| K[("Kafka")]
    K --> N
    G -.->|"rate limits"| R[("Redis")]
    I & C & A & P & N --> O[("Oracle<br/>one schema each")]
```

### What each piece is for

| Piece | Think of it as | Why it is here |
|---|---|---|
| Next.js web app | The counter where customers stand | Shows pages. Keeps tokens on the server, away from the browser |
| api-gateway | The guard at the door | One entrance: checks tokens, limits request rates, forwards to the right service |
| Microservices | Departments | Each does one job and owns its data |
| Oracle | The vault with a locked room per department | Permanent data. A service cannot open another's room |
| Kafka | An internal post office | Payment says "this happened". Others read it when they can |
| Redis | A notepad | Counts requests per user for rate limiting. Losing it does no harm |
| Loki and Grafana | CCTV and its screen | Collect and show logs |

### Two ways services talk

**Ask and wait (REST).** payment-service asks account-service to move money and must know the answer before it
continues.

**Announce and carry on (Kafka).** payment-service announces "payment completed". If notification-service is down, the
payment is unaffected, and the message is delivered later.

Rule of thumb: need the answer to continue? REST. Just telling others? Kafka.

### Why microservices, honestly

For an app this size, one application would be simpler. You chose microservices to learn them, and banks do use them.
The price is visible here: timeouts, recovery, correlation ids and an outbox all exist because services talk over a
network. Being able to explain that trade-off is worth a lot in interviews.

### Inside one service

Every service has the same folders, so once you know one, you know them all. This is `payment-service`:

```
lk.nelum.banking.payment
  PaymentServiceApplication   starts the service
  controller                  HTTP: reads the request, validates it, returns JSON
  service                     business rules: may this happen? in what order?
  repository                  database access (Spring Data JPA)
  model                       one class per table, with the rules that protect its data
  dto                         what goes in and out as JSON: ...Request and ...Response
  client                      calls to other services and to CEFTS
  messaging                   sends and receives Kafka messages
  scheduler                   work that runs on a timer
  config                      settings and Spring beans
```

Some services have others: `security` (keys, tokens and one-time codes), `converter` (encrypts columns), `seed` (demo
data), `util`. Tests use the same folders under `src/test/java`.

A request goes **controller, service, repository**, and the answer comes back the same way:

- A controller never uses a repository. If it needs data, a service gets it.
- A `model` class never leaves the service as JSON. The controller turns it into a `...Response`, so adding a column
  cannot publish it by accident.
- `service` does not know about HTTP requests or JSON.

### From a page to the code

You are looking at a page and want to find the API behind it. There are three ways.

**1. The "API calls" button**, bottom right on every page when the web app runs with `npm run dev`. It lists what the
page called and what answered:

```
GET /account-service/api/v1/accounts -> 200 in 30 ms
account-service AccountController.list
```

In IntelliJ, press Ctrl+N and type `AccountController`. You are there. The last line of each entry is the correlation
id, for [searching the logs](#12-logs-with-grafana-loki-and-alloy).

The browser's Network tab does **not** show these calls. The browser talks only to the web app, and the web app's
server calls the bank, so that tokens never reach the browser.

**2. The URL.** Read it from left to right:

```
/payment-service / api/v1 / payees
 the service       version  the controller: PayeeController
```

- The first part is the folder in `services/`.
- The last part is the resource. Each one has its own controller, whose `@RequestMapping` is the URL without the
  service name. In IntelliJ, press Ctrl+Shift+F and search for `/api/v1/payees`.

The gateway removes the service name, so the service itself, its logs and Swagger show `/api/v1/payees`.

**3. The logs.** Every line says `handled by PayeeController.list`. This also works in production, where the button does
not exist. See [section 12](#12-logs-with-grafana-loki-and-alloy).

| Page | Calls when it opens | Calls when you act |
|---|---|---|
| Login | | `AuthController.encryptionKey`, `login`, `mfa` |
| Every page | `NotificationController.recent` | Sign out: `AuthController.logout` |
| Overview | `AccountController.list`, `transactions` | |
| Account | `AccountController.get`, `transactions` | |
| Transfer | `AccountController.list`, `PayeeController.list`, `BankController.list` | `PaymentController.transfer`, `authorise` |
| Bills | `AccountController.list`, `BillerController.list` | `PaymentController.bill`, `authorise` |
| Payees | `PayeeController.list`, `BankController.list` | `PayeeController.add`, `remove` |
| Activity | `PaymentController.recent` | |
| Notifications | `NotificationController.recent` | `NotificationController.markAllRead` |
| Profile | `CustomerController.profile` | `CustomerController.changeAddress` |

Going the other way, from an API to the pages that use it: search the frontend for `/payment-service/api/v1/payees`. The
full URL is written out at every call.

### Shared code

- `libs/platform-crypto`: field encryption
- `libs/platform-web`: token checks, error format, request logging, common settings
  ([platform-defaults.yml](../libs/platform-web/src/main/resources/platform-defaults.yml))

Only technical code belongs there. If you feel like putting a `Payment` class in a shared library, stop: that would tie
the services together again.

---

## 4. Each service in detail

The tables show the address inside each service. From outside, put the gateway and the service name in front:
`/api/v1/accounts` is `http://localhost:8080/account-service/api/v1/accounts`. Addresses under `/internal` are for other
services only; the gateway has no route to them.

### api-gateway (8080)

- [application.yml](../services/api-gateway/src/main/resources/application.yml): **start here.** The `routes` list
  sends each path to the service it starts with. A path not listed cannot be reached from outside.
- [GatewaySecurityConfiguration](../services/api-gateway/src/main/java/lk/nelum/banking/gateway/config/GatewaySecurityConfiguration.java):
  no valid token, no entry (except sign-in).
- [RequestLogFilter](../services/api-gateway/src/main/java/lk/nelum/banking/gateway/filter/RequestLogFilter.java): gives every
  request its correlation id.

### identity-service (8081)

Who are you, and can you prove it?

| Endpoint | Purpose |
|---|---|
| `GET /api/v1/auth/encryption-key` | Public key the browser encrypts the password with |
| `POST /api/v1/auth/login` | Step 1: username and encrypted password |
| `POST /api/v1/auth/mfa` | Step 2: one-time code. Returns tokens |
| `POST /api/v1/auth/refresh`, `/logout` | Renew or end the session |
| `POST /internal/v1/step-up` | "Is this code right for this user?" Used for payments |
| `POST /oauth2/token` | Gives a service its own token |
| `GET /.well-known/jwks.json` | Public key for checking tokens |

Read [AuthService](../services/identity-service/src/main/java/lk/nelum/banking/identity/service/AuthService.java) first.
Tables: `users`, `mfa_challenges`, `refresh_tokens`, `auth_audit_events`.

### customer-service (8082)

Personal details. The smallest service, so the best one to read first.

| Endpoint | Purpose |
|---|---|
| `GET /api/v1/customers/me` | Profile, with NIC, email and phone masked |
| `PUT /api/v1/customers/me/address` | Change the address |

Look at [Customer](../services/customer-service/src/main/java/lk/nelum/banking/customer/model/Customer.java) and
[PiiConverters](../services/customer-service/src/main/java/lk/nelum/banking/customer/converter/PiiConverters.java) to see how a
field becomes encrypted without the rest of the code noticing. Table: `customers`.

### account-service (8083)

The heart of the bank: accounts and the ledger.

| Endpoint | Purpose |
|---|---|
| `GET /api/v1/accounts`, `/accounts/{id}` | The customer's own accounts |
| `GET /api/v1/accounts/{id}/transactions` | History, page by page |
| `POST /internal/v1/journals` | Post a balanced journal |
| `GET /internal/v1/accounts/{accountNumber}` | Does this account exist, and whose is it? |

[LedgerService](../services/account-service/src/main/java/lk/nelum/banking/account/service/LedgerService.java) is the only code
that changes a balance. Its test,
[LedgerIT](../services/account-service/src/test/java/lk/nelum/banking/account/service/LedgerIT.java), shows what must never
break. Tables: `accounts`, `journals`, `ledger_entries`.

### payment-service (8084)

Organises a payment from start to finish. The most interesting and most difficult service.

| Endpoint | Purpose |
|---|---|
| `POST /api/v1/payments/transfers`, `/payments/bills` | Create a payment. Moves no money yet |
| `POST /api/v1/payments/{id}/authorise` | Confirm with a one-time code. Now money moves |
| `GET /api/v1/payments`, `/payments/{id}` | Activity |
| `GET`, `POST`, `DELETE /api/v1/payees` | Saved payees |
| `GET /api/v1/banks`, `/billers` | Lists for the forms |

| Class | Job |
|---|---|
| `PaymentService` | Checks a new payment and handles the code |
| `PaymentStore` | Every state change, each in one short database transaction |
| `PaymentProcessor` | Takes an authorised payment to its final state |
| `PaymentRecovery` | Every 30 seconds, continues payments that got stuck |
| `OutboxRelay` | Every second, sends waiting events to Kafka |
| `CeftsGateway` | The interface to other banks. `SimulatedCeftsGateway` pretends to be them |

Tables: `payments`, `payees`, `banks`, `billers`, `daily_usage`, `outbox_events`.

### notification-service (8085)

Listens to Kafka and turns events into messages.
[PaymentEventListener](../services/notification-service/src/main/java/lk/nelum/banking/notification/messaging/PaymentEventListener.java)
receives them, and `NotificationService` is where SMS and email would be added. Endpoints: `GET /api/v1/notifications`, `POST /api/v1/notifications/read`.
Table: `notifications`.

---

## 5. Follow one payment through the code

Open these files side by side while you read. Nimal sends Rs. 1,000 to Sampath Bank.

```mermaid
sequenceDiagram
    participant B as Browser and web app
    participant P as payment-service
    participant I as identity-service
    participant A as account-service
    participant X as CEFTS (simulated)
    participant N as notification-service
    B->>P: create transfer
    P->>A: is this Nimal's account?
    P-->>B: PENDING_AUTHORISATION, fee 25
    B->>P: authorise with code
    P->>I: is the code right?
    P->>A: post journal PAY-{id}
    Note over P: DEBITED
    P->>X: send
    X-->>P: accepted
    P-->>B: COMPLETED
    P--)N: event through Kafka
```

1. **The form.** `payment-flow.tsx` in the frontend makes an **idempotency key**, a random id for this attempt, and
   calls the Server Action `createTransfer`.
2. **Create.** `PaymentService.createTransfer` checks that the source account is Nimal's, that the bank exists and that
   the amount is allowed. It saves the payment as `PENDING_AUTHORISATION`. If the same key arrives again, the first
   payment is returned.
3. **Review.** Nimal sees the name, amount and fee, and types a code from the authenticator app.
4. **Authorise.** `PaymentService.authorise` asks identity-service to check the code. Then
   `PaymentStore.startProcessing` locks the payment, reserves part of the daily limit and sets `PROCESSING`.
5. **Take the money.** `PaymentProcessor.process` sends a journal to account-service with the reference
   `PAY-{payment id}`. `LedgerService.post` locks the account row, checks the balance and writes the four lines.
   The payment becomes `DEBITED`.
6. **Send to the other bank.** `CeftsGateway.submit`. Three answers are possible:
   - Accepted: `COMPLETED`.
   - Refused: a second journal, `REV-{payment id}`, gives everything back. `REVERSED`.
   - No answer: the payment **stays** `DEBITED`. `PaymentRecovery` asks again after about a minute.
7. **Tell the customer.** `PaymentStore.transition` saves an event in `outbox_events` in the same transaction as the
   new status. `OutboxRelay` sends it to Kafka. notification-service stores the message.

### The states

```mermaid
stateDiagram-v2
    [*] --> PENDING_AUTHORISATION
    PENDING_AUTHORISATION --> PROCESSING: code accepted
    PENDING_AUTHORISATION --> EXPIRED: 15 minutes
    PROCESSING --> COMPLETED: inside Nelum, bills
    PROCESSING --> FAILED: not enough money
    PROCESSING --> DEBITED: other banks
    DEBITED --> COMPLETED: accepted
    DEBITED --> REVERSED: refused, money returned
```

### Three patterns to remember

**Idempotency.** Doing it twice has the same effect as doing it once. The ledger remembers each reference, so "post
`PAY-123`" can safely be repeated after a timeout.

**Saga with compensation.** There is no single transaction across services. Each step commits by itself, and if a later
step fails, an opposite step undoes the earlier one.

**Transactional outbox.** You cannot save to Oracle and send to Kafka in one atomic step. So the event is saved in
Oracle together with the change, and sent afterwards. It may be sent twice, never lost. The receiver ignores repeats.

### See it live

1. Start with [way B](#way-b-services-on-your-machine) and run payment-service in **Debug** mode in IntelliJ.
2. Put breakpoints in `PaymentService.createTransfer`, `PaymentService.authorise` and `PaymentProcessor.process`.
3. Make a transfer in the browser and step through with F8.

Do not wait too long at a breakpoint: the gateway gives up after 30 seconds. The payment still finishes.

---

## 6. Security and encryption

[security.md](security.md) has the full list. This is the idea behind it.

**Signing in.** The browser encrypts the password with identity-service's public key, so neither the web app nor the
gateway can read it. The database stores an Argon2id hash, which is slow to guess on purpose. A one-time code
follows. Five wrong attempts lock the user for 15 minutes.

**Staying signed in.** Two tokens. The **access token** lasts 5 minutes and is shown to services. The **refresh token**
gets a new access token and changes on every use. Both sit in an encrypted cookie that JavaScript cannot read. The web
app renews them in `src/proxy.ts`.

**Every service checks.** The gateway checks the token, and then each service checks it again. The customer's id is
taken from the token, never from the request. That is why you cannot see someone else's account by changing an id.

**Services have passports too.** payment-service uses its own token with fixed permissions
(`ledger.post stepup.verify ...`). In containers, services also show each other certificates (mutual TLS).

**Encrypted columns.** Each value gets its own random key, and that key is locked with a master key. Changing the
master key later does not mean encrypting everything again. To still find a customer by NIC, a keyed hash is stored
next to it (`nic_bidx`).

**Where the secrets are.** `./scripts/bootstrap-dev.sh` generates them into `.env` and `certs/`. Git ignores both.

> **Never delete `.env` while you want to keep the data.** Without its keys, encrypted columns cannot be read, and
> Oracle still expects the old passwords. To start over completely, see
> [Start again from zero](#start-again-from-zero).

---

## 7. Three ways to run it

First, once per computer. You need JDK 21, Node 22, Docker, OpenSSL and Python 3 (for one-time codes).

```bash
cd nelum-backend  && ./scripts/bootstrap-dev.sh     # secrets and certificates
cd nelum-frontend && npm install && ./scripts/bootstrap-dev.sh
```

| | Way A | Way B | Way C |
|---|---|---|---|
| Services | Docker | **Your machine** | Your machine |
| Oracle, Kafka, Redis | Docker | Docker | Your machine or another server |
| Good for | Showing it, using Grafana | **Daily development, debugging** | Computers without Docker |
| Gateway address | `https://localhost:8080` | `http://localhost:8080` | `http://localhost:8080` |

Use one way at a time, because they share the same ports. Switching keeps your data: A and B use the same database.

### Way A: everything in Docker

```bash
# in nelum-backend
docker compose --profile apps --profile logs up -d --build
# in nelum-frontend
docker compose up -d --build
```

Open <http://localhost:3000>. The first build takes several minutes. Leave out `--profile logs` if memory is short.

Stop it (data is kept):

```bash
# in nelum-frontend
docker compose stop
# in nelum-backend
docker compose --profile apps --profile logs stop
```

After changing code, run the same `up -d --build` command again.

### Way B: services on your machine

This is how you will normally work. The services run **without Docker**, as ordinary Java programs. Only Oracle, Kafka
and Redis stay in Docker, because installing Oracle on Ubuntu is not worth the trouble.

**1. Stop the app containers if way A is running** (commands above).

**2. Start the infrastructure:**

```bash
# in nelum-backend
docker compose up -d
docker compose ps          # wait until oracle, kafka and redis say "healthy"
```

**3. Start the services. Choose one:**

- In IntelliJ: run **all services** ([section 8](#8-backend-in-intellij-idea)).
- In a terminal: `./scripts/dev.sh`. Ctrl+C stops them all. Logs go to `target/logs`.
- Mixed, which is best on 16 GB of memory: let the script run most of them and debug one in IntelliJ:

```bash
./scripts/dev.sh identity-service customer-service account-service notification-service api-gateway
# then start payment-service in IntelliJ
```

- One service by hand:

```bash
./mvnw -q package -DskipTests
SPRING_PROFILES_ACTIVE=local java -jar services/account-service/target/account-service.jar
```

**4. Start the web app:**

```bash
# in nelum-frontend
npm run dev
```

**5. Check that everything works together:**

```bash
# in nelum-backend
node scripts/smoke-test.mjs
```

It signs in, pays, checks refusals and ends with `All checks passed.` It makes real (demo) payments as Nimal.

Which services do you need? identity-service and api-gateway always. Pages need the service that owns their data, and
transfers need account-service and payment-service. Startup order does not matter.

**Way C** has [its own section](#10-running-with-no-docker-at-all).

---

## 8. Backend in IntelliJ IDEA

### Open the project

1. **File > Open**, choose the `nelum-backend` folder (the folder, not a service inside it).
2. IntelliJ finds `pom.xml` and loads all modules. Wait until the progress bar at the bottom is done.
3. **File > Project Structure > Project**: set the SDK to a JDK 21.

### Run

The repository contains ready run configurations in `.run`. Pick one from the menu at the top right:

- **all services** starts all six.
- **account-service** and the others start one.

The **Services** tool window (Alt+8) shows them with their logs, and lets you stop or restart each one.

If a configuration is missing or shows an error, create it yourself:

1. **Run > Edit Configurations > + > Spring Boot**
2. Module: `account-service`. Main class: `lk.nelum.banking.account.AccountServiceApplication`
3. Active profiles: `local`
4. Working directory: the `nelum-backend` folder. The service reads `.env` from there.

`local` matters: it creates the demo data and the CEFTS simulator. Without it, payment-service does not start.

### Debug

1. Click next to a line number to set a breakpoint.
2. Start the service with the bug icon (Shift+F9).
3. Do something in the browser. IntelliJ stops at your line.

| Key | Does |
|---|---|
| F8 | Next line |
| F7 | Into the method |
| Shift+F8 | Out of the method |
| F9 | Continue |
| Alt+F8 | Evaluate any expression |

Right-click a breakpoint to add a condition, for example `amount.intValue() > 1000`.

### Tests

Click the green arrow beside a test class or method. `*Test` classes are fast. `*IT` classes start their own temporary
Oracle in Docker, so Docker must be running. They do not touch your data.

### Database

IntelliJ IDEA Ultimate can browse and query the database. Setup is in
[Connect from IntelliJ IDEA](#connect-from-intellij-idea).

### Finding your way

| Shortcut | Finds |
|---|---|
| Shift twice | Anything |
| Ctrl+N | A class |
| Ctrl+B | Where something is defined |
| Alt+F7 | Everywhere it is used |
| Ctrl+Alt+H | Who calls this method (very useful here) |
| Ctrl+Alt+L | Formats the file |

These are the default Linux and Windows shortcuts. If Ctrl+Alt+L locks your screen, Ubuntu has taken it; use **Code >
Reformat Code**.

### Try an endpoint

In way B, each service has a page for its API, for example <http://localhost:8083/swagger-ui.html>. Most calls need a
token, so the easiest way to test is the web app or the smoke test.

---

## 9. Frontend in VS Code

1. **File > Open Folder**, choose `nelum-frontend`.
2. Install the extensions **ESLint** and **Tailwind CSS IntelliSense**.
3. Open a terminal with Ctrl+` and run `npm run dev`.
4. Open <http://localhost:3000>. Pages update when you save.

The backend must be running in **way B**. If it runs in containers, the gateway uses HTTPS and `npm run dev` cannot
reach it with the default settings.

### Where things are

| Folder | Contains |
|---|---|
| `src/app/(bank)` | One folder per page. `transfer/page.tsx` is `/transfer` |
| `src/features` | The forms, and `actions.ts` files with Server Actions |
| `src/components` | Buttons, fields, cards |
| `src/lib/api.ts` | Every call to the gateway goes through here |
| `src/proxy.ts` | Runs before each page: session and security headers |

### Server or client?

Files that start with `"use client"` run in the browser and can react to clicks. All others run on the server and can
load data with `await api(...)`. Default to the server. Use the client only for interaction.

```
page.tsx (server)          loads accounts with api()
  -> transfer-form.tsx (client)   handles typing and clicks
       -> actions.ts (server)     calls the gateway
```

### Debug

Press F5 and choose **Next.js: debug server**. Breakpoints work in pages, actions and `proxy.ts`. For code marked
`"use client"`, use the browser's developer tools (F12 > Sources) or the second configuration.

`console.log` in server code appears in the **terminal**, not in the browser.

### Before you commit

```bash
npm run lint && npm run typecheck && npm test && npm run build
```

Next.js 16 differs from older tutorials. The matching documentation is inside the project:
`node_modules/next/dist/docs`.

---

## 10. Running with no Docker at all

The Java services and the web app never need Docker. Only the infrastructure has to come from somewhere else.
Everything is set with environment variables, so no code changes.

> What was tested: Kafka exactly as below, with all services and the smoke test. The Oracle and Redis steps follow
> their normal installation and were not tested on this computer.

### Oracle

Oracle offers no package for **Ubuntu**; its Linux packages are for Oracle Linux and Red Hat. Your options:

- **Windows, Oracle Linux or Red Hat:** install [Oracle Database Free](https://www.oracle.com/database/free/get-started/).
- **Ubuntu:** use an Oracle server on another computer or a virtual machine. Otherwise, keep only Oracle in Docker with
  `docker compose up -d oracle`.

Then create one user per service. Take the passwords from your `.env`:

```sql
-- as SYSTEM or SYSDBA, connected to FREEPDB1. Repeat for
-- CUSTOMER_SVC, ACCOUNT_SVC, PAYMENT_SVC and NOTIFICATION_SVC
CREATE USER IDENTITY_SVC IDENTIFIED BY "<IDENTITY_DB_PASSWORD from .env>"
  DEFAULT TABLESPACE users QUOTA UNLIMITED ON users;
GRANT CREATE SESSION, CREATE TABLE, CREATE SEQUENCE, CREATE TRIGGER TO IDENTITY_SVC;
```

The services create their tables and demo data at first start. The version must be 23 or later, because the tables use
the `BOOLEAN` type.

### Kafka

Kafka is a Java program, so JDK 21 is enough:

```bash
curl -LO https://archive.apache.org/dist/kafka/4.1.1/kafka_2.13-4.1.1.tgz
tar xzf kafka_2.13-4.1.1.tgz && cd kafka_2.13-4.1.1
# once. The default data folder is in /tmp; change log.dirs in config/server.properties to keep it
bin/kafka-storage.sh format --standalone -t "$(bin/kafka-storage.sh random-uuid)" -c config/server.properties
# every time. It listens on port 9092
bin/kafka-server-start.sh config/server.properties
```

### Redis

```bash
sudo apt install redis-server
sudo systemctl disable --now redis-server                  # we start our own, with the password
redis-server --port 6380 --requirepass "$(grep ^REDIS_PASSWORD= .env | cut -d= -f2)"   # in nelum-backend
```

### Start the services

```bash
# in nelum-backend
export DB_URL=jdbc:oracle:thin:@//localhost:1521/FREEPDB1
export KAFKA_BOOTSTRAP_SERVERS=localhost:9092
./scripts/dev.sh
```

In IntelliJ, put the same two variables in the **Environment variables** field of each run configuration. Then run
`npm run dev` in the frontend as usual. Grafana is optional: without Docker, search the files in `target/logs`.

### All settings

| Variable | Default | Used by |
|---|---|---|
| `DB_URL` | `jdbc:oracle:thin:@//localhost:1522/FREEPDB1` | All except the gateway |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9094` | payment, notification |
| `REDIS_HOST`, `REDIS_PORT` | `localhost`, `6380` | gateway |
| `IDENTITY_URL`, `ACCOUNT_URL`, ... | `http://localhost:808x` | gateway, payment |
| `JWKS_URI` | identity-service on 8081 | All |
| `GATEWAY_URL` (frontend `.env.local`) | `http://localhost:8080` | Web app |

---

## 11. Using the bank as a customer

### Sign in

1. Open <http://localhost:3000>.
2. Username `nimal` or `kavitha`, password `Nelum#2026`.
3. Enter the 6-digit code.

**Getting the code, the quick way:** run `./scripts/totp.sh` in `nelum-backend`.

**Or like a real customer:** in Google Authenticator or a similar app, add an account with a setup key. Name: anything.
Key: `JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP`. Type: time based.

> Each code works **once**. After signing in, wait for the next code (up to 30 seconds) before you confirm a payment.
> Five wrong attempts lock the user for 15 minutes.

### What you can do

| Page | Use it for |
|---|---|
| Overview | Balances and the latest transactions. Click an account for its history |
| Transfer | Send to a saved payee, your own other account, or a new account |
| Bills | Pay an invented biller |
| Payees | Save accounts you pay often. Adding one needs a code |
| Activity | Every payment with its status |
| Notifications | What happened to your payments |
| Profile | Your details, partly hidden. Change your address |

### Demo accounts

| Owner | Account | Type |
|---|---|---|
| Nimal | 100010001001 | Savings |
| Nimal | 100010001002 | Current |
| Kavitha | 100020002001 | Savings |

### Bill references that are accepted

| Biller | Format | Example |
|---|---|---|
| Island Electricity, Island Water | 10 digits | `1234567890` |
| Lagoon Mobile | 07 and 8 digits | `0771234567` |
| Lagoon Fibre | LF and 6 digits | `LF123456` |

### Situations worth trying

| Do this | Expect |
|---|---|
| Transfer to Sampath Bank, account ending in `0000` | "Payment returned". Amount and fee are back |
| Transfer to Sampath Bank, account ending in `9999` | "Payment in progress". Completed about a minute later |
| Transfer more than your balance | "Payment not sent", no money moved |
| Transfer more than Rs. 1,000,000 in a day | Refused: daily limit |
| Use the same code twice | Refused |
| Leave the page alone for 10 minutes | Signed out |

---

## 12. Logs with Grafana, Loki and Alloy

### What they are

You have six services. To find out why a payment failed, you would have to open six log files. These three tools solve
that:

```mermaid
flowchart LR
    S["Services write log lines"] --> A["Alloy<br/>collects them"]
    A --> L["Loki<br/>stores them"]
    L --> G["Grafana<br/>shows them to you"]
```

- **Alloy** is the postman. It picks up what every container prints and delivers it to Loki. You never open it.
- **Loki** is the archive. It keeps log lines for 7 days and answers searches. It has no screen of its own.
- **Grafana** is the website where you search and look at charts. **This is the only one you use.**

They only collect logs from **containers**, so use [way A](#way-a-everything-in-docker). In way B, use
[the files](#logs-without-grafana).

### Open Grafana

```bash
# in nelum-backend
docker compose --profile apps --profile logs up -d
grep GRAFANA_PASSWORD .env
```

Go to <http://localhost:3001>. User `admin`, password from the line above. The dashboard **Nelum requests** opens. If
not: **Dashboards** in the left menu, then **Nelum requests**.

### How to read a log line

```
payment-service  POST /api/v1/payments/transfers -> 503 in 185 ms, called by user a000...0002, handled by PaymentController.transfer, SERVICE_UNAVAILABLE at LedgerClient.find:37
```

| Part | Meaning |
|---|---|
| `payment-service` | The service that wrote the line |
| `POST /api/v1/payments/transfers` | The API that was called |
| `503` | Result. 2xx worked, 4xx was refused, 5xx is broken |
| `185 ms` | How long it took |
| `called by user ...` | Who called. For internal calls: `service payment-service` |
| `handled by PaymentController.transfer` | The Java method that received the call. Missing if security refused it first |
| `SERVICE_UNAVAILABLE` | Error code |
| `at LedgerClient.find:37` | Class, method and **line number**. Open it in IntelliJ |

A line that starts with `calling account-service:8083 ...` is a call this service made **to another** service.

### The dashboard

| Panel | Question it answers |
|---|---|
| Failed API calls per minute | Is something wrong right now? |
| Slowest APIs | What is slow? |
| Errors and refused calls | What failed, and where in the code? |
| API calls | Who called what? |
| One request from start to end | What happened to this one request? |

At the top: **Service** limits everything to one service. The clock sets the time range. **If you see nothing, choose a
longer time range first.** Most "empty Grafana" problems are that.

### Exercise 1: find the cause of an error

1. Break something on purpose:

   ```bash
   docker stop nelum-account-service-1
   ```

2. In the web app, open the Overview page. It fails.
3. In Grafana, look at **Errors and refused calls**. Click the newest red line to open its details.
4. Copy the value of `correlationId`.
5. Paste it into **Correlation id** at the top and press Enter.
6. **One request from start to end** now shows the route the request took, and which service did not answer.
7. Repair it: `docker start nelum-account-service-1`

Every production investigation follows these steps: see the error, take its id, follow the id.

You can also start from the other side. Error responses contain `correlationId`, and every response has the header
`X-Correlation-Id`.

### Exercise 2: search by yourself with Explore

The dashboard has fixed questions. **Explore** is for your own.

1. Click **Explore** in the left menu. **Loki** is selected at the top.
2. In **Builder** mode: *Select label* `service`, *Select value* `payment-service`.
3. Click the blue refresh button at the top right. The log lines appear below.
4. Type a word in **Line contains** to filter.
5. Switch from **Builder** to **Code** to see the query you just built. That language is **LogQL**.

Turn on **Explain query** to have Grafana describe what a query does.

### LogQL in five minutes

A query is a pipeline. Read it from left to right:

```
{service="payment-service"}  | json                 | status >= 400
 which logs?                   split into fields      keep only these
```

Copy these into Explore, in Code mode:

| I want to see | Query |
|---|---|
| Everything from one service | `{service="payment-service"}` |
| All errors in all services | `{service=~".+-service", level="ERROR"}` |
| Lines containing a word | `{service="payment-service"} \|= "INSUFFICIENT_FUNDS"` |
| Refused and failed calls | `{service="payment-service"} \| json \| status >= 400` |
| Slow calls | `{service=~".+-service"} \| json \| durationMs > 200` |
| One error code | `{service="payment-service"} \| json \| errorCode = "IDEMPOTENCY_KEY_REUSED"` |
| Calls from payment to account | `{service="payment-service"} \| json \| target =~ "account-service.*"` |
| What Nimal did | `{service=~".+-service"} \| json \| caller = "user a0000000-0000-4000-8000-000000000001"` |
| Shorter lines | `{service="account-service"} \| json \| line_format "{{.api}} {{.status}} {{.durationMs}}ms"` |

If you read this file as plain text, leave out the backslashes: write `|`, not `\|`.

| Symbol | Means |
|---|---|
| `=` and `!=` | Equal, not equal |
| `=~` | Matches a pattern. `.+-service` is "anything ending in -service" |
| `\|=` and `!=` after the braces | Line contains, line does not contain |

Numbers and charts work too. Errors per service over time:

```
sum by (service) (count_over_time({service=~".+-service", level="ERROR"}[5m]))
```

From the inside out: take the errors, count them in 5-minute windows, add them up per service.

### Exercise 3: your own panel

1. **Dashboards > New > New dashboard**, then add a visualization and choose **Loki**.
2. Switch to **Code** and paste the query above.
3. Choose **Time series** on the right, give it a title, and save.

The dashboard **Nelum requests** comes from
[a file](../infra/logs/grafana/dashboards/requests.json), so changes to it in the browser are not kept. Save a copy
instead.

### Exercise 4: get warned

1. **Alerting > Alert rules > New alert rule**. Name: `Too many server errors`.
2. Switch to **Code** and paste:

   ```
   sum(count_over_time({service="api-gateway"} | json | status >= 500 [5m])) or vector(0)
   ```

3. Alert condition: **WHEN QUERY IS ABOVE** `5`. Click **Preview alert rule condition**.
4. Create a folder and an evaluation group (every `1m`), pending period `1m`.
5. Choose the default contact point and **Save**.

Stop account-service and reload the Overview page more than five times. After a minute or two the rule turns to **Firing** on the
Alert rules page. No email arrives, because no mail server is set up. That is a good follow-up exercise.

### Logs without Grafana

```bash
# way A: containers
docker compose logs -f payment-service

# way B: files
tail -f target/logs/payment-service.log
grep -h "<correlation id>" target/logs/*.log
```

In IntelliJ, each service's log is in the **Services** window.

### Writing your own log lines

```java
private static final Logger log = LoggerFactory.getLogger(MyClass.class);

log.info("Payee {} added", payee.getId());
```

- `info`: something normal and worth knowing. `warn`: unexpected, but handled. `error`: someone must look at it.
- Use `{}` instead of `+`.
- **Never log** passwords, codes, tokens, NICs, full account numbers or request bodies. Ids are fine.
- The correlation id is added for you.

---

## 13. Looking inside Oracle, Kafka and Redis

### Oracle

There is one database, with one user per service. Each user sees only its own tables, so you make **five
connections**, all with the same address:

| Setting | Value |
|---|---|
| Host | `localhost` |
| Port | `1522` (not the usual 1521) |
| Service name | `FREEPDB1` (a **service name**, not a SID) |

| User | Password: this line in `.env` | Tables |
|---|---|---|
| `IDENTITY_SVC` | `IDENTITY_DB_PASSWORD` | `users`, `mfa_challenges`, `refresh_tokens`, `auth_audit_events` |
| `CUSTOMER_SVC` | `CUSTOMER_DB_PASSWORD` | `customers` |
| `ACCOUNT_SVC` | `ACCOUNT_DB_PASSWORD` | `accounts`, `journals`, `ledger_entries` |
| `PAYMENT_SVC` | `PAYMENT_DB_PASSWORD` | `payments`, `payees`, `banks`, `billers`, `daily_usage`, `outbox_events` |
| `NOTIFICATION_SVC` | `NOTIFICATION_DB_PASSWORD` | `notifications` |

Every schema also has `flyway_schema_history`, where Flyway notes which migrations have run. Leave it alone.

First start Oracle and show the passwords:

```bash
# in nelum-backend
docker compose up -d --wait oracle
grep _DB_PASSWORD .env
```

Copy only the part after `=`. The tables appear after each service has started once.

#### Connect from SQL Developer

1. Open SQL Developer. In the **Connections** panel on the left, click the green **+** (New Database Connection).
2. Fill in:

   | Field | Value |
   |---|---|
   | Name | `nelum account` (any name you like) |
   | Authentication Type | Default |
   | Username | `ACCOUNT_SVC` |
   | Password | value of `ACCOUNT_DB_PASSWORD`. Tick **Save Password** |
   | Connection Type | Basic |
   | Hostname | `localhost` |
   | Port | `1522` |
   | **Service name** | `FREEPDB1`. Select this option instead of **SID** |

3. Click **Test**. The bottom left must say `Status: Success`.
4. Click **Save**, then **Connect**.
5. For the next service, change the name, username and password, and click **Save** again. Repeat for all five.

Using it:

| I want to | Do |
|---|---|
| See the tables | Open the connection, then **Tables** |
| See the rows | Click a table, then the **Data** tab |
| Run one statement | Put the cursor in it, Ctrl+Enter |
| Run the whole sheet | F5 |
| Save or undo changes | F11 commits, F12 rolls back |

#### Connect from IntelliJ IDEA

1. **View > Tool Windows > Database**, then **+ > Data Source > Oracle**.
2. Fill in:

   | Field | Value |
   |---|---|
   | Name | `nelum account` |
   | Connection type | Service name |
   | Host, Port | `localhost`, `1522` |
   | Service | `FREEPDB1` |
   | User | `ACCOUNT_SVC` |
   | Password | value of `ACCOUNT_DB_PASSWORD`. Save: Forever |

   Or choose **URL only** and paste `jdbc:oracle:thin:@//localhost:1522/FREEPDB1`.
3. If you see **Download missing driver files** at the bottom, click it.
4. Click **Test Connection**, then **OK**.
5. For the next service, right-click the data source, choose **Duplicate**, and change the name, user and password.

If no tables show, open the **Schemas** tab of the data source, tick the user's own schema, and refresh.

Double-click a table to see its rows. Right-click the data source and choose **New > Query Console** to write SQL, and
run it with Ctrl+Enter.

#### If it does not connect

| Error | Solution |
|---|---|
| Connection refused, `ORA-12541`, `ORA-17820` | Oracle is not running. `docker compose up -d --wait oracle`. Is the port 1522? |
| `ORA-12505` | You chose SID. Choose **Service name** |
| `ORA-12514` | The service name is misspelled, or Oracle is still starting |
| `ORA-01017` | Wrong user or password. Copy it from `.env` again, without spaces |
| `ORA-00942: table or view does not exist` | Right query, wrong connection. Check the table list above |

#### Before you change data by hand

- Looking is always safe. **Never change balances or journals**: the ledger would no longer add up.
- **Commit or roll back at once.** An open change keeps the row locked, and the service waits for you.
- Change tables only with a new Flyway migration, never with `ALTER TABLE` here.

#### Or in a terminal

```bash
set -a; . ./.env; set +a
docker exec -it nelum-oracle-1 sqlplus "ACCOUNT_SVC/$ACCOUNT_DB_PASSWORD@//localhost:1521/FREEPDB1"
```

#### Useful queries

The comment names the connection to use.

```sql
-- ACCOUNT_SVC: the most important check in the bank. Must always be 0
SELECT SUM(CASE direction WHEN 'DEBIT' THEN amount ELSE -amount END) AS must_be_zero FROM ledger_entries;

-- ACCOUNT_SVC: the latest movements
SELECT j.reference, a.account_number, e.direction, e.amount, e.balance_after
FROM journals j
JOIN ledger_entries e ON e.journal_id = j.id
JOIN accounts a ON a.id = e.account_id
ORDER BY e.id DESC FETCH FIRST 10 ROWS ONLY;

-- PAYMENT_SVC: payments by status
SELECT status, COUNT(*) FROM payments GROUP BY status;

-- PAYMENT_SVC: events not sent to Kafka yet. Should be 0 after a second
SELECT COUNT(*) FROM outbox_events WHERE published_at IS NULL;

-- CUSTOMER_SVC: see that personal data is really encrypted
SELECT nic_enc FROM customers;

-- IDENTITY_SVC: unlock a demo user
UPDATE users SET locked_until = NULL, failed_attempts = 0 WHERE username = 'nimal';
COMMIT;
```

Try `UPDATE ledger_entries SET amount = 1;` as well. The database refuses: the ledger is append-only.

### Kafka

A **topic** is a named stream of messages. Ours is `nelum.payments.v1`. A **consumer group** remembers how far it has
read. Messages that fail four times go to `nelum.payments.v1-dlt`, the dead letter topic.

```bash
# watch events while you make a payment (Ctrl+C to stop)
docker exec -it nelum-kafka-1 /opt/kafka/bin/kafka-console-consumer.sh \
  --bootstrap-server localhost:19092 --topic nelum.payments.v1 --from-beginning

# is notification-service keeping up? LAG should be 0 (or "-" for a partition not used yet)
docker exec nelum-kafka-1 /opt/kafka/bin/kafka-consumer-groups.sh \
  --bootstrap-server localhost:19092 --describe --group notification-service
```

### Redis

```bash
set -a; . ./.env; set +a
docker exec nelum-redis-1 redis-cli -a "$REDIS_PASSWORD" --no-auth-warning --scan
```

You see `request_rate_limiter...` keys for a few seconds after using the app. Then they expire.

---

## 14. Your first feature, step by step

Show customers how much they can still send today. It touches every layer, and this exact code was built and tested
before it was written here. **Type it yourself instead of pasting it.**

Work in way B, with payment-service running from IntelliJ.

**0. A branch in each repository**

```bash
git switch -c feature/daily-limit
```

**1. Repository.** In `repository/PaymentRepository`, before the last `}`:

```java
    @Query(nativeQuery = true, value = """
            SELECT amount FROM daily_usage WHERE customer_id = :customerId AND usage_date = :day""")
    Optional<BigDecimal> findUsedLimit(String customerId, LocalDate day);
```

**2. Test first.** Create `PaymentStoreTest` next to `PaymentProcessorTest`, in the `service` folder of the tests:

```java
package lk.nelum.banking.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import lk.nelum.banking.payment.config.PaymentProperties;
import lk.nelum.banking.payment.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class PaymentStoreTest {

    @Test
    void dailyLimitUsesTheSriLankanDate() {
        UUID customer = UUID.randomUUID();
        PaymentRepository payments = mock();
        // 20:00 UTC on the 26th is already 01:30 on the 27th in Colombo.
        when(payments.findUsedLimit(customer.toString(), LocalDate.of(2026, 12, 27)))
                .thenReturn(Optional.of(new BigDecimal("400")));
        var properties = new PaymentProperties("", "", "9001", Duration.ofMinutes(15),
                new BigDecimal("1000"), new BigDecimal("5000"), new BigDecimal("25"));
        var store = new PaymentStore(payments, mock(), properties, JsonMapper.builder().build(),
                Clock.fixed(Instant.parse("2026-12-26T20:00:00Z"), ZoneOffset.UTC));

        assertThat(store.dailyLimit(customer).remaining()).isEqualByComparingTo("600");
    }
}
```

It does not compile yet, because `dailyLimit` is missing. That is the point: the test says what you want.

**3. The answer.** Create `dto/DailyLimitResponse`:

```java
package lk.nelum.banking.payment.dto;

import java.math.BigDecimal;

public record DailyLimitResponse(BigDecimal limit, BigDecimal used, BigDecimal remaining) {
}
```

**4. Business logic.** In `service/PaymentStore`, above `create`. IntelliJ adds the imports with Alt+Enter:

```java
    @Transactional(readOnly = true)
    public DailyLimitResponse dailyLimit(UUID customerId) {
        LocalDate today = LocalDate.ofInstant(clock.instant(), BANK_ZONE);
        BigDecimal used = payments.findUsedLimit(customerId.toString(), today).orElse(BigDecimal.ZERO);
        return new DailyLimitResponse(properties.dailyLimit(), used, properties.dailyLimit().subtract(used));
    }
```

Run the test. Green. Then let `service/PaymentService` offer it, above `findOwn`, because that is the class the
controller knows:

```java
    public DailyLimitResponse dailyLimit(UUID customerId) {
        return store.dailyLimit(customerId);
    }
```

**5. Endpoint.** In `controller/PaymentController`:

```java
    @GetMapping("/daily-limit")
    DailyLimitResponse dailyLimit(@AuthenticationPrincipal Jwt jwt) {
        return payments.dailyLimit(CurrentCustomer.from(jwt).customerId());
    }
```

The customer comes from the token, so nobody can ask for someone else's limit. The gateway needs no change, because
everything under `/payment-service/api/` already goes to this service. Restart payment-service.

**6. Frontend type.** At the end of `src/lib/types.ts`:

```ts
export type DailyLimit = { limit: number; used: number; remaining: number };
```

**7. Page.** In `src/app/(bank)/transfer/page.tsx`, load it with the other data and show it:

```tsx
import { formatMoney } from "@/lib/format";
import type { Account, Bank, DailyLimit, Payee } from "@/lib/types";

  const [accounts, payees, banks, limit, { payee }] = await Promise.all([
    api<Account[]>("/account-service/api/v1/accounts"),
    api<Payee[]>("/payment-service/api/v1/payees"),
    api<Bank[]>("/payment-service/api/v1/banks"),
    api<DailyLimit>("/payment-service/api/v1/payments/daily-limit"),
    searchParams,
  ]);

      <PageTitle>Transfer money</PageTitle>
      <p className="mb-4 text-muted">You can send {formatMoney(limit.remaining)} more today.</p>
```

**8. Check it.** Open the Transfer page. The "API calls" button shows `PaymentController.dailyLimit`. Make a payment, come
back. The number went down by the amount.

**9. Finish.** Run all checks, commit, push and open a pull request ([section 16](#16-git-and-the-pipeline)).

```bash
./mvnw verify                                                        # backend
npm run lint && npm run typecheck && npm test && npm run build       # frontend
```

**Think further:** what should the page show if this one call fails? Right now the whole page fails. Look at how
`layout.tsx` handles a failing notification-service.

---

## 15. Recipes for other changes

**Change a table.** Never edit an old migration; Flyway notices and refuses to start. Add a new file next to it, such as
`V2__add_payment_category.sql`, and restart the service. Then add the field to the entity. If they do not match, the
service stops at startup and says which column is wrong.

**Refuse something for a business reason:**

```java
throw ApiException.rejected("PAYEE_LIMIT_REACHED", "You can save up to 50 payees");
```

The code goes to logs and programs, and the message goes to the customer. Write it for them.

**Encrypt another column.** Copy the pattern in `PiiConverters`, with a new context name. Do not rename a context later:
existing data could no longer be decrypted.

**Call another service.** Follow `LedgerClient`. Decide what a refusal means (4xx) and what no answer means (an
exception). They are not the same.

**React to a payment in another service.** Listen to `nelum.payments.v1` with your own consumer group, like
`PaymentEventListener`. Remember ids you have handled, because an event can arrive twice.

**Add a new service.** For example `card-service`:

1. Copy `customer-service` as a starting point and rename the package.
2. Add it to `<modules>` in the root `pom.xml`.
3. Choose a port. Add a schema in `infra/oracle/01-create-service-schemas.sh`. That script only runs on an empty
   database, so create the user by hand on yours ([SQL](#oracle)).
4. Add its password to `scripts/bootstrap-dev.sh` and your `.env`.
5. Add its route to the gateway's `application.yml`, starting with the service name like the others.
6. Add it to `compose.yaml`, `scripts/dev.sh` and `.run`, and to the certificate list in `bootstrap-dev.sh`.

First ask whether it needs its own data and its own release schedule. If not, it belongs in an existing service.

**Rules for code that handles money**

- `BigDecimal`, never `double`. Compare with `compareTo`, not `equals`.
- Only `LedgerService` changes balances.
- Lock the row on the **first** read, as explained in `LedgerService.lockAccounts`.
- No remote calls inside a database transaction.
- A timeout is not a failure.
- Take the customer id from the token.

---

## 16. Git and the pipeline

```bash
git switch main && git pull
git switch -c feature/transaction-search     # one branch per change
# work, then:
git add -p                                   # look at each change before adding it
git commit -m "feat(account): add transaction search"
git push -u origin feature/transaction-search
```

Open a pull request on GitHub, read your own changes once more, wait for the green tick, and merge.

Commit messages say what kind of change it is: `feat`, `fix`, `docs`, `test`, `refactor` or `chore`.

**The pipeline** (`.github/workflows/ci.yml`) builds and tests every push to `main` and every pull request on a clean
machine. If it is red, open the **Actions** tab, click the run, and read the first error, not the last.

Before every push, check that `git status` does not list `.env` or `certs/`. Git ignores them, so they should never
appear.

---

## 17. A learning plan

A suggestion for evenings and weekends. Go slower if you like; understanding matters more than speed.

| Week | Goal | Do |
|---|---|---|
| 1 | Know the product | Sections 1 to 3. Use the app. Try every situation in section 11 |
| 2 | Know the code | Read customer-service completely, then follow a payment with the debugger |
| 3 | Know the hard part | Read `LedgerIT`. In `LedgerService.lockAccounts`, read the account without a lock first and watch the tests fail. Undo it |
| 4 | First feature | Section 14 |
| 5 | Operations | All Grafana exercises. Stop services one by one and predict what breaks |
| 6 | Own feature | Transaction search: index, API, page, tests. No instructions this time |
| 7 and 8 | Security | Integration tests for `AuthService`, then a registration flow |
| After that | Choose | [roadmap.md](roadmap.md): scheduled payments, SMS, tracing, Kubernetes |

**Test yourself.** If you can answer these without looking, you understand the project:

1. Why does a payment have both `PROCESSING` and `DEBITED`?
2. What happens if payment-service crashes right after the ledger posted the journal?
3. Why does fee income have no balance column value?
4. Why is the event written to Oracle before it goes to Kafka?
5. Why does each service check the token when the gateway already did?
6. What would break if `.env` were lost?

<details>
<summary>Answers</summary>

1. After `DEBITED` the customer's money has moved. A failure must return it. Before that, there is nothing to return.
2. The payment stays `PROCESSING`. Recovery posts the same reference again, the ledger recognises it and does nothing,
   and the payment continues.
3. Every payment with a fee would have to lock that one row, one after another. Its balance is the sum of its entries.
4. So that the status change and the event are saved together or not at all.
5. Anyone who gets into the internal network, or a wrong route in the gateway, would otherwise have full access.
6. The keys. Encrypted personal data and one-time code secrets would be lost for good.
</details>

---

## 18. When something goes wrong

| Problem | Cause and solution |
|---|---|
| `Port 8080 was already in use` | Another way is still running. Stop the containers or `dev.sh`. Find the program with `ss -ltnp \| grep 8080` |
| `Could not resolve placeholder 'ACCOUNT_DB_PASSWORD'` | `.env` was not found. Run `./scripts/bootstrap-dev.sh`, and set the working directory in IntelliJ to `nelum-backend` |
| `ORA-01017: invalid username/password` | `.env` was recreated after the database. [Start again from zero](#start-again-from-zero) |
| `ORA-12541` or connection refused on 1522 | Oracle is not running or still starting. `docker compose ps` must say healthy |
| payment-service: no bean of type `CeftsGateway` | The profile `local` is missing |
| Service stops with a Flyway checksum error | You edited an old migration. Undo it and add a new one |
| `Schema-validation: missing column` | The entity and the migration do not match |
| `Could not find artifact lk.nelum.banking:...` | Add `-am`: `./mvnw package -am -pl services/account-service` |
| "That code is not valid" | Already used, or expired. Wait for the next one. Is your computer's clock right? |
| "The username or password is not correct", but it is | The user may be locked. Wait 15 minutes, or [unlock it](#useful-queries) |
| "Too many attempts" | The rate limit. Wait a minute |
| "This page could not load" | A service is down. Check the logs for `no answer` |
| Web app: `fetch failed` with `npm run dev` | The backend runs in containers with HTTPS. Use way B |
| `SESSION_SECRET must be 32 bytes` | Run `./scripts/bootstrap-dev.sh` in `nelum-frontend` |
| Grafana shows nothing | Choose a longer time range. Are you in way A? Did you start `--profile logs`? |
| `*IT` tests fail at once | Docker is not running |
| Everything is slow | Memory. Leave out `--profile logs` and run fewer services. `docker stats` shows who uses it |

**How to debug anything here:** which service returned the error first? Search the correlation id, take the
**earliest** ERROR line, and open the class and line it names.

### Start again from zero

**This deletes all accounts, payments and logs, and all generated keys.** Demo data comes back at the next start.

```bash
# in nelum-backend
docker compose --profile apps --profile logs down -v
rm -rf .env certs
./scripts/bootstrap-dev.sh
```

If you only want a fresh database, keep `.env` and `certs` and run just the first command.

---

## 19. Command cheat sheet

**Backend** (in `nelum-backend`)

| I want to | Command |
|---|---|
| Start infrastructure only | `docker compose up -d` |
| Start everything in Docker | `docker compose --profile apps --profile logs up -d --build` |
| Stop everything in Docker | `docker compose --profile apps --profile logs stop` |
| See what is running | `docker compose --profile apps --profile logs ps` |
| Run services without Docker | `./scripts/dev.sh` |
| Run only some | `./scripts/dev.sh identity-service api-gateway` |
| Get a one-time code | `./scripts/totp.sh` |
| Fast tests | `./mvnw test` |
| All tests | `./mvnw verify` |
| Test one service | `./mvnw verify -am -pl services/account-service` |
| Test everything together, way B | `node scripts/smoke-test.mjs` |
| The same, way A | `NODE_EXTRA_CA_CERTS=certs/public/ca.crt node scripts/smoke-test.mjs https://localhost:8080` |
| Follow a log | `docker compose logs -f payment-service` |

**Frontend** (in `nelum-frontend`)

| I want to | Command |
|---|---|
| Develop | `npm run dev` |
| Check everything | `npm run lint && npm run typecheck && npm test && npm run build` |
| Run in Docker | `docker compose up -d --build` |

**Addresses**

| What | Where |
|---|---|
| Web app | <http://localhost:3000> |
| Grafana | <http://localhost:3001> |
| Gateway | `localhost:8080` |
| API pages (way B only) | `http://localhost:8081/swagger-ui.html` to `8085` |
| Oracle | `localhost:1522`, service `FREEPDB1` |
| Kafka | `localhost:9094` |
| Redis | `localhost:6380` |

---

## 20. A to Z

| Term | Meaning |
|---|---|
| **Access token** | Short-lived proof of who you are, shown with every request |
| **Alloy** | Collects logs from containers and sends them to Loki |
| **Argon2id** | A deliberately slow way to hash passwords |
| **BFF** | Backend for frontend: the server part of our web app, between browser and gateway |
| **Blind index** | A keyed hash that makes an encrypted column searchable |
| **CBSL** | Central Bank of Sri Lanka |
| **CEFTS** | The network for real-time transfers between Sri Lankan banks |
| **CI** | Continuous integration: automatic build and tests on every push |
| **Clearing account** | Holds money on its way to another bank |
| **Compensation** | An opposite action that undoes an earlier step |
| **Correlation id** | One id that marks everything belonging to one request |
| **Credit, debit** | In this project: money into, money out of the customer's account |
| **CSP** | Content Security Policy: tells the browser which scripts may run |
| **DEK, KEK** | The key that encrypts data, and the key that encrypts that key |
| **Dead letter topic** | Where messages go that could not be processed |
| **Double entry** | Every movement is recorded in two accounts |
| **Envelope encryption** | Data locked with one key, and that key locked with another |
| **Flyway** | Applies database changes in order, once each |
| **Gateway** | The single entrance to all services |
| **GL account** | General ledger account: one of the bank's own accounts, such as fee income |
| **Grafana** | The website for viewing logs and charts |
| **HMAC** | A hash that needs a secret key |
| **Idempotent** | Doing it twice has the same effect as doing it once |
| **Journal** | One balanced set of debits and credits |
| **JWE, JWT** | An encrypted token, a signed token |
| **JWKS** | The published public keys for checking tokens |
| **Kafka** | Passes messages between services |
| **KYC** | Know your customer: checking someone's identity |
| **LankaPay** | Operates Sri Lanka's payment networks |
| **Ledger** | The full, permanent record of all journals |
| **LogQL** | The search language of Loki |
| **Loki** | Stores logs |
| **MFA** | Multi-factor authentication: password plus something else |
| **mTLS** | Encrypted connection where both sides show a certificate |
| **NIC** | National identity card |
| **Nonce** | A random value used once |
| **Outbox** | A table of events waiting to be sent |
| **Payee** | Someone you pay |
| **PII** | Personally identifiable information |
| **Profile (Docker)** | A named group of containers: `apps`, `logs` |
| **Profile (Spring)** | A named set of settings: `local`, `mtls`, `container` |
| **Rate limit** | The most requests someone may send in a period |
| **Redis** | A fast in-memory store |
| **Refresh token** | Used to get a new access token |
| **Reversal** | A journal that returns money |
| **Row lock** | Makes others wait until you have finished with a row |
| **Saga** | A process across services made of separate steps |
| **Schema** | A user's own area in Oracle |
| **Scope** | A permission inside a token |
| **Server Action** | A server function a React form can call |
| **Step-up** | Asking for a code again for something sensitive |
| **Testcontainers** | Starts a real database for a test and removes it afterwards |
| **TOTP** | Time-based one-time password, the 6 digits |
| **UUID** | A random id that does not repeat |
| **Virtual threads** | Lightweight Java threads, switched on in all services |
| **Way A, B, C** | The three ways to run this project, [section 7](#7-three-ways-to-run-it) |
| **X-Handled-By** | Response header, in development only: the service and Java method that answered |
| **X-Correlation-Id** | The response header with the correlation id |
| **YAML** | The format of the settings files |
| **Zero trust** | Every service checks every request, wherever it comes from |

---

More detail: [architecture decisions](architecture.md), [security](security.md), [market research](research.md),
[roadmap](roadmap.md).
