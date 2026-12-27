# Architecture

```mermaid
flowchart LR
    B[Browser] --> W[Next.js web tier]
    W --> G[api-gateway]
    G --> I[identity]
    G --> C[customer]
    G --> A[account]
    G --> P[payment]
    G --> N[notification]
    P -- check code --> I
    P -- post journal --> A
    P -- outbox --> K[(Kafka)]
    K --> N
    P --> X[CEFTS simulator]
    G -.-> R[(Redis)]
```

Identity, customer, account, payment and notification each have their own Oracle schema.

## How a payment works

1. `POST /payment-service/api/v1/payments/transfers` validates and stores the payment as `PENDING_AUTHORISATION`. No money moves. The
   `Idempotency-Key` header makes a double click harmless.
2. The customer reviews it, including the real holder's name for accounts at Nelum.
3. `POST .../payments/{id}/authorise` checks a one-time code with identity-service, reserves the daily limit and sets
   `PROCESSING`.
4. payment-service posts a journal to the ledger. Refused, for example for lack of money: `FAILED`.
5. For another bank, the payment becomes `DEBITED` and goes to CEFTS. Accepted: `COMPLETED`. Refused: a reversing
   journal returns the amount and fee, and it becomes `REVERSED`.
6. Each final state is written together with an outbox event. The relay sends it to Kafka, and
   notification-service tells the customer.

**A timeout is not a failure.** After one, the money may have moved. The payment keeps its state, and
`PaymentRecovery` repeats the step with the same reference until there is an answer.

## Decisions

**One Oracle instance, one schema per service.** Services cannot read each other's tables: there are no
cross-schema grants. Moving a service to its own database means changing `DB_URL`. One container per service would need
roughly 2 GB of memory each on a laptop.

**Double-entry ledger.** Every movement has equal debits and credits, so `SUM(debits) - SUM(credits)` over the whole
table must be zero. A trigger blocks changes to entries; mistakes are corrected with a reversing journal.

**Row locks for balances, no balance for internal accounts.** Customer accounts are locked in account-number order, so
opposite transfers cannot deadlock. Bank accounts such as fee income keep no running balance. Otherwise every payment
would wait for the same row.

**Read the row for the first time with the lock.** An earlier version looked the account up and then locked it.
Hibernate returned its cached copy, and parallel debits lost updates. `LedgerIT` found it. Keep those tests.

**REST where the caller needs the answer, Kafka where it does not.** Posting to the ledger is synchronous.
Notifications can be late, and they must not stop payments.

**Outbox instead of sending to Kafka directly.** A database commit and a Kafka send cannot be made atomic. Writing the
event in the same transaction can. Delivery is at least once, so consumers ignore event ids they already have.

**Service names in public URLs.** `/account-service/api/v1/accounts` tells a developer where to look, and a new endpoint
needs no gateway change. The price: moving an endpoint to another service changes its URL, and outsiders can see
how the bank is divided. A public API for other companies should hide that behind neutral paths.

**No service registry.** Docker and Kubernetes already resolve service names through DNS.

**Small shared libraries.** They contain technical code only. Business types are not shared: notification-service has
its own `PaymentEvent` with just the fields it uses, so the two services can be released separately.

**Own identity service.** It is here for learning. A real bank would more likely use Keycloak or a commercial product.
Services only depend on a JWKS URL and standard claims, so it can be replaced.

## Scaling

Services hold no session state, so you can run several copies. Scheduled jobs are safe to run on all of them: the
outbox uses `SKIP LOCKED`, and recovery only repeats idempotent steps. Events are keyed by customer, which keeps their
order per customer across partitions. Things to add as volume grows: partitioning of `ledger_entries` by date, removal
of published outbox rows, and a read replica for statements.
