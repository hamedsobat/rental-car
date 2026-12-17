# Verification

The local checks on December 17, 2026 passed **72 automated tests** and the reservation API walkthrough.

| Check | Result | What it covers |
| --- | --- | --- |
| Domain tests | 19 passed | Rental limits, elapsed days, overlap boundaries, and peak occupancy |
| HTTP integration with PostgreSQL | 25 passed | Availability, booking, pricing, ownership, paging, cancellation, rollback, and retries |
| SQL initialization and migrations | 5 passed | Schema creation, atomic seeding, repeated startup, and existing data |
| Outbox and RabbitMQ integration | 3 passed | Publishing, delivery, duplicate handling, retry, and the delivery limit |
| Frontend unit tests | 14 passed | Search, booking interactions, authentication handling, and formatting |
| Browser journeys | 6 passed | Customer booking and cancellation, plus operator controls on desktop and mobile |
| Frontend build | Passed | TypeScript and Vite production build |

## Backend

Run from the root with Java 21 or later, Maven 3.9 or later, and Docker running. Integration tests use temporary PostgreSQL and RabbitMQ containers.

```bash
mvn verify
```

- The HTTP suite groups tests by booking, availability, idempotency, cancellation, access, fleet changes, and concurrency. The parallel tests verify capacity across two backend JVMs, one booking per request key, and one cancellation event per booking. [ReservationApiIT](../src/test/java/com/hamedsobat/carrental/integration/ReservationApiIT.java)
- The messaging suite drives the relay directly so retry tests can control when each delivery is attempted. Successful deliveries go through RabbitMQ and are verified in PostgreSQL. [MessagingIT](../src/test/java/com/hamedsobat/carrental/integration/MessagingIT.java)

Run `mvn test` for the domain tests or `mvn verify -Dit.test=ReservationApiIT` for the domain and reservation HTTP tests.

## Frontend and browser journeys

Use Node.js 22.12 or later and run these commands from the repository root. Start the Compose stack before running Playwright. [Quick start](../README.md#run-locally)

```bash
cd frontend
npm ci
npm test
npm run build
npx playwright install chromium
npm run test:e2e
```

Playwright defaults to `http://localhost:8080`. Set `BASE_URL` to target a separate stack. Browser journeys create and cancel bookings in the target database. Screenshots are saved in `output/screenshots`, and failures retain browser traces. [CI workflow](../.github/workflows/ci.yml)

## Confirmed local behavior

A fresh Compose project applied the schema and sample data, then ran the documented shell walkthrough. The new booking returned `201` with a total of 360 PLN for two days. The retry returned `200` with the same ID and `Idempotency-Replayed: true`. Cancellation returned `CANCELLED`. The desktop and mobile journeys used the seeded customer and operator accounts against the same temporary stack. [Reservation walkthrough](RESERVATIONS.md)

For a read-only availability smoke test, run `node scripts/load-test.mjs` with Compose running. For the temporary database restore check, see the operations guide. [Operations](OPERATIONS.md#verify-recovery)
