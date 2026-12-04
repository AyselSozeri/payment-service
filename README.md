# Payment Service API

[![CI](https://github.com/AyselSozeri/payment-service/actions/workflows/ci.yml/badge.svg)](https://github.com/AyselSozeri/payment-service/actions/workflows/ci.yml)

A small, production-style payment service built with **Java 21** and **Spring Boot**.
It accepts payments through a REST API, guarantees **idempotent** creation, reliably publishes a
`PaymentCreated` event to **Apache Kafka** using the **transactional outbox pattern**, and processes that event with an
**idempotent consumer** (with retry and a dead-letter topic).

## Tech stack

- Java 21, Spring Boot 4.1, Gradle
- Spring Data JPA / Hibernate, PostgreSQL 17
- Flyway (versioned database migrations)
- Apache Kafka 4.1 (KRaft mode), Spring for Apache Kafka
- springdoc-openapi (Swagger UI)
- JUnit 5, Mockito, Testcontainers, Awaitility
- Docker, Docker Compose

## Architecture

```
Client
  |  POST /payments  (Idempotency-Key header)
  v
PaymentController  ->  PaymentService
                            |
                            | ONE database transaction:
                            |   1. insert into payments
                            |   2. insert into outbox_events (the PaymentCreated event as JSON)
                            v
                        PostgreSQL
                            ^
                            | polls unpublished rows every second
                            |
                      OutboxPublisher  ->  Kafka topic: payment-created
                                                  |
                                                  v
                                 PaymentEventConsumer  ->  PaymentService.completePaymentOnce
                                                  |
                                                  | after retries are exhausted
                                                  v
                                 Kafka topic: payment-created-dlt (dead-letter)
```

A payment is created with status `CREATED`. The consumer picks up the event, simulates processing
and moves the payment to `COMPLETED`.

## Run with Docker Compose

Requirements: Docker Desktop (or Docker Engine with Compose).

```bash
docker compose up -d --build
```

This starts PostgreSQL, Kafka and the application. Then open:

- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI definition: http://localhost:8080/v3/api-docs

Stop everything with `docker compose down` (add `-v` to also delete the database volume).

## API

### Create a payment

```bash
curl -X POST http://localhost:8080/payments \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: order-123" \
  -d '{"amount": 150.50, "currency": "TRY"}'
```

### Get a payment

```bash
curl http://localhost:8080/payments/{id}
```

### Status codes

- `201 Created`: new payment created
- `200 OK`: the same `Idempotency-Key` was already used with the same body; the original payment is returned
- `400 Bad Request`: validation error or missing `Idempotency-Key` header
- `404 Not Found`: payment does not exist
- `409 Conflict`: the `Idempotency-Key` was already used with a different body

Errors share one JSON shape: `timestamp`, `status`, `message`, `details`.

## Design decisions

**Idempotency.** `Idempotency-Key` has a unique constraint in the database. The service first looks the key up
(same key + same body returns the original payment, different body returns 409). If two identical requests
arrive at the same time, the unique constraint lets only one insert win; the loser catches the
`DataIntegrityViolationException`, reads the winner's row and replays it. This is covered by a concurrent
integration test.

**Transactional outbox.** Saving a payment and publishing a Kafka event are two writes to two different systems, so
one of them could succeed while the other fails (the "dual write" problem). Instead, the service writes the payment and
the event into the `outbox_events` table in a single database transaction. A scheduled `OutboxPublisher` reads
unpublished rows, sends them to Kafka, waits for the broker's acknowledgement and only then marks the row as published.
If Kafka is down, rows simply wait and are sent once it is back, so no event is lost. The publisher may send an event
twice (for example if the app crashes right after Kafka accepts it), which is safe because the consumer is idempotent.

**Idempotent consumer.** Kafka delivers messages at least once, so an event can arrive twice. Every event has an
`eventId`. The consumer checks the `processed_events` table; a known event is skipped. Completing the payment and
recording the event happen in one database transaction.

**Retry and dead-letter topic.** A failing event is retried 3 more times, 1 second apart. If it still fails it is
written to `payment-created-dlt` instead of being lost.

**Database migrations.** The schema is managed by Flyway. Versioned SQL files live in
`src/main/resources/db/migration` (`V1__create_tables.sql`, `V2__create_outbox.sql`, ...) and run automatically at
startup. Hibernate is set to `ddl-auto=validate`, so it only checks that the tables match the entities and never
changes the schema itself.

**Money.** Amounts use `BigDecimal` (`numeric(19,2)`), never floating point. Amounts are compared with `compareTo`.

## Tests

```bash
./gradlew test        # Windows: .\gradlew test
```

- Unit tests (Mockito): idempotency rules, outbox writing and idempotent consumer logic in `PaymentService`
- Web layer tests (`@WebMvcTest` + MockMvc): status codes, validation, error responses
- Integration tests (Testcontainers): real PostgreSQL and Kafka, Flyway migrations on an empty database,
  asynchronous completion through outbox and Kafka, duplicate requests and 10 concurrent requests with the same key

Integration tests need Docker running.

## Project structure

```
src/main/java/com/aysel/paymentservice
  controller/   REST endpoints
  service/      business logic
  repository/   Spring Data JPA repositories
  entity/       JPA entities (Payment, ProcessedEvent, OutboxEvent, PaymentStatus)
  dto/          request / response objects
  event/        Kafka event, outbox publisher and consumer
  config/       Kafka topics and consumer error handling
  exception/    custom exceptions and global error handler
src/main/resources/db/migration
                Flyway SQL migrations
```

## Known limitations

- Outbox rows are never deleted after they are published; a real system would clean them up periodically.
- The outbox publisher polls the database. With several application instances, more than one may pick up the same row
  and publish it twice (the idempotent consumer makes this harmless; row locking would avoid it).
- Payment processing in the consumer is simulated.
- No authentication, single Kafka broker, single partition.