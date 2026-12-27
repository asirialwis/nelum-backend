# Nelum backend

Spring Boot microservices for a digital banking application: accounts, transfers, bills, payees and
notifications. The web app lives in its own repository, `nelum-frontend`.

Nelum is a fictional bank. The interbank network is simulated and all people and billers are invented.

| Service | Port | Owns |
|---|---|---|
| api-gateway | 8080 | Routing, token check, rate limits |
| identity-service | 8081 | Users, sign-in, one-time codes, tokens |
| customer-service | 8082 | Personal details (encrypted) |
| account-service | 8083 | Accounts and the double-entry ledger |
| payment-service | 8084 | Transfers, bills, payees, limits |
| notification-service | 8085 | Messages to customers |

Java 21, Spring Boot 4.2, Spring Cloud 2026.0, Oracle Database 23ai Free, Kafka, Redis.

## Run it

You need Docker, JDK 21, OpenSSL and about 6 GB of free memory.

```bash
./scripts/bootstrap-dev.sh                   # once: random secrets in .env, dev certificates in certs/
```

**Everything in containers**, with mutual TLS between services:

```bash
docker compose --profile apps up -d --build  # gateway on https://localhost:8080
NODE_EXTRA_CA_CERTS=certs/public/ca.crt node scripts/smoke-test.mjs https://localhost:8080
```

**For daily development**, infrastructure in containers and services on your machine, over plain HTTP:

```bash
docker compose up -d                         # Oracle on 1522, Redis on 6380, Kafka on 9094
./scripts/dev.sh                             # all services from jars, gateway on http://localhost:8080
node scripts/smoke-test.mjs
```

To debug one service, start its `*ServiceApplication` class in your IDE with the profile `local`. Use one mode at a
time: both use port 8080 and the same database.

### Demo users

| Username | Password | One-time code |
|---|---|---|
| `nimal` | `Nelum#2026` | `./scripts/totp.sh` |
| `kavitha` | `Nelum#2026` | `./scripts/totp.sh` |

You can also add the secret `JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP` to an authenticator app. Each code works once, so
wait for the next one between signing in and paying. Five wrong attempts lock a user for 15 minutes.

Transfers to another bank go to a simulator: account numbers ending in `0000` are refused and the money comes back;
those ending in `9999` time out first and finish about a minute later.

### URLs

A public URL starts with the service that answers it: `/payment-service/api/v1/payees` is `PayeeController` in
`services/payment-service`. The web app in development mode has an "API calls" button that shows this for each page. See
[From a page to the code](docs/user-manual.md#from-a-page-to-the-code).

### API docs

In development each service has Swagger UI, for example <http://localhost:8083/swagger-ui.html>.

## Logs

Every service writes one line per API call it receives and one per call it makes to another service.

```bash
docker compose --profile apps --profile logs up -d   # adds Grafana, Loki and a log collector (about 0.5 GB)
grep GRAFANA_PASSWORD .env                           # user: admin
```

Open <http://localhost:3001>. To find out why a request failed: open its line under "Errors and refused calls", copy
the `correlationId`, and paste it into the box at the top. "One request from start to end" then shows every service
it went through. The same id is in the `X-Correlation-Id` response header and in every error response.

With `./scripts/dev.sh` the logs are plain files instead, in `target/logs`. Search them all at once with
`grep <correlation id> target/logs/*.log`.

## Test

```bash
./mvnw test                                  # unit tests
./mvnw verify                                # also integration tests against a real Oracle (needs Docker)
./mvnw verify -am -pl services/account-service   # one service; -am also builds the libraries it uses
```

## Layout

```
libs/platform-crypto   field encryption, blind index
libs/platform-web      token checks, error format, correlation ids, shared defaults, mTLS profile
services/*             one Spring Boot application each, all with the same packages:
                       controller, service, repository, model, dto, config, ...
infra/oracle           creates one schema per service
scripts                secrets, dev runner, one-time codes, smoke test
docs                   start with architecture.md
```

## Documentation

- **[User manual](docs/user-manual.md): start here.** The business, the code, running it, Grafana, and how to continue
- [Architecture](docs/architecture.md): how a payment works, and why things are the way they are
- [Security](docs/security.md): encryption, keys, and what is still missing before production
- [Research](docs/research.md): Sri Lankan digital banking, features and rules
- [Roadmap](docs/roadmap.md): what to build next, in a good order for learning
