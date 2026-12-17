# Operations

## Run the Compose stack

Run these commands from the repository root with Docker running.

```bash
docker compose up --build --wait --wait-timeout 240
docker compose ps -a
```

The API applies Flyway migrations after PostgreSQL and RabbitMQ are healthy. The one-off `db-init` service then loads the sample data. The web service starts after `db-init` exits with code 0.

| Service | Default address | Local credentials |
| --- | --- | --- |
| Web | [http://localhost:8080](http://localhost:8080) | [Customer and operator accounts](../README.md#run-locally) |
| API | [http://localhost:8081/api/v1](http://localhost:8081/api/v1) | Bearer token from login |
| API readiness | [http://localhost:8081/actuator/health/readiness](http://localhost:8081/actuator/health/readiness) | Public |
| PostgreSQL | `localhost:15432`, database `drive` | `drive` / `drive-local-database` |
| RabbitMQ console | [http://localhost:15672](http://localhost:15672) | `drive` / `drive-local-broker` |

Published ports bind to localhost. Compose reads local overrides from `.env` when present. [Example environment file](../.env.example)

### Data lifecycle

- On a fresh database, Flyway runs the schema-only B3 baseline. After migration, the Compose SQL fixture creates three branches, three categories, nine fleet rows, two accounts, and six reservations.
- The initializer claims version 1 in `sample_data_history` and inserts the sample rows in the same statement. A failed initialization rolls back the claim along with the rows. Repeat startup preserves the existing data and the original sample dates.
- Existing databases use the historical V1–V3 migration files for validation and upgrades. Preserve the contents and filenames of those scripts. [Sample data SQL](../docker/postgres/sample-data.sql) · [Migration files](../src/main/resources/db/migration)

Use `docker compose down` to stop the stack and retain its named volumes. For an intentional demo reset, `docker compose down --volumes` deletes the database and broker volumes. The next startup creates a fresh set of sample data.

## Diagnose the API and notifications

| Check | Command or location |
| --- | --- |
| Service and initializer status | `docker compose ps -a` |
| SQL initialization output | `docker compose logs db-init` |
| API logs | `docker compose logs --tail=100 api` |
| API readiness | `GET /actuator/health/readiness` |
| Prometheus metrics | `GET /actuator/prometheus` with an operator bearer token |
| Consumer failures | Queue `drive.notifications.failed` in the RabbitMQ console |

After startup, API readiness includes the database so bookings can continue during a broker outage. Booking events wait in the outbox for delivery. To inspect publishing progress, group events by status in PostgreSQL.

```bash
docker compose exec db psql -U drive -d drive \
  -c 'SELECT status, count(*) FROM outbox_events GROUP BY status;'
```

A `PENDING` event becomes eligible when `next_attempt_at` is due. A `PUBLISHED` event has broker confirmation. Ten failed publish attempts move an event to `FAILED`. After resolving the cause of an outbox failure, retry the selected row by setting it to `PENDING`, resetting its attempt count, and making `next_attempt_at` due. Keep its event ID and payload so the consumer can recognize redelivery.

The API adds `X-Request-ID` to responses for log correlation. OpenTelemetry trace export uses `OTEL_ENABLED=true` and the collector URL in `OTEL_ENDPOINT`. For booking activity, check `drive.booking.requests`, `drive.booking.cancellations`, `drive.outbox.pending`, and `drive.outbox.deliveries` in the metrics registry.

## Verify recovery

With the stack running, run the restore check from the repository root. It dumps the database, restores it into a temporary database, checks reservation counts, and removes that temporary database when it finishes.

```bash
bash scripts/backup-restore-test.sh
```

## Configure external authentication

For a separate deployment, activate the `production` Spring profile and set `AUTH_MODE=oidc`, `AUTH_ISSUER_URI`, and `AUTH_AUDIENCE`. The identity provider supplies a stable subject and a `roles` claim with `CUSTOMER` or `OPERATOR`. Build the frontend with `VITE_AUTH_AUTHORITY` and `VITE_AUTH_CLIENT_ID` for Authorization Code with PKCE.

Provision the fleet separately from the local sample initializer. Configure database and broker connections, secrets, TLS, and the identity provider's redirect origins for the target environment. [Production Spring settings](../src/main/resources/application-production.yml) · [Local verification scope](VERIFICATION.md)
