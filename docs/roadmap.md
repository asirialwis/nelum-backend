# Roadmap

Ordered so that each step teaches one new thing. Work on a branch, write the test first where you can, and open a pull
request even if you review it yourself.

## 1. Learn the code

- [ ] Follow one transfer with the debugger, from `PaymentController` to `LedgerService`.
- [ ] In `LedgerService.lockAccounts`, replace `lockCustomerAccount` with a plain read. Watch `LedgerIT` fail and explain
      why. Put it back.
- [ ] Stop account-service, authorise a payment, start it again. Watch the payment recover.

## 2. Small features

- [ ] Search and date filters for transactions. *Query design, indexes*
- [ ] Bill payment templates. *A full slice: migration, API, page*
- [ ] Show the remaining daily limit before paying. *API design*
- [ ] Download a statement as PDF. *Streaming responses*

## 3. Tests

- [ ] Integration tests for `AuthService`: lockout, code replay, refresh token reuse. *Testcontainers*
- [ ] Integration tests for `PaymentStore`: parallel limit reservations. *Concurrency*
- [ ] Contract tests between payment-service and account-service. *Spring Cloud Contract or Pact*
- [ ] Playwright tests in the frontend.

## 4. Bigger features

- [ ] Registration for existing customers, with an activation code. *Security flows*
- [ ] Changing email or phone, with a cooling-off period for payments afterwards. *Fraud thinking*
- [ ] Scheduled and recurring payments. *Reliable scheduling across instances*
- [ ] SMS and email notifications. *Provider adapters, retries, preferences*
- [ ] Card controls, fixed deposits, LANKAQR payments. *New services*
- [ ] Sinhala and Tamil. *Internationalisation*
- [ ] Staff back office with maker and checker approval. *Roles, four-eyes principle*

## 5. Operations

- [ ] Alerts in Grafana, for example when 5xx responses rise.
- [ ] Traces with OpenTelemetry and Tempo, metrics with Prometheus. Metrics are already at `/actuator/prometheus`.
- [ ] Circuit breakers and bulkheads with Resilience4j.
- [ ] Kubernetes manifests or a Helm chart, with autoscaling.
- [ ] Secrets in Vault, with a Vault `KeyWrapper`.
- [ ] Load tests with k6. Find the first bottleneck.
- [ ] The rest of the list in [security.md](security.md#not-ready-for-production).
