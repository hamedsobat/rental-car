# Backend architecture

Drive reserves one car from a fleet pool. A pool is one branch and one car type, identified by `(branchId, carType)`. PostgreSQL stores the capacity, reservations, agreed prices, and events. The central rule is **confirmed reservations at any instant must fit the capacity of their pool**.

```mermaid
flowchart LR
    Client["API client or React studio"] --> Controller["Spring MVC controllers"]
    Controller --> Service["Reservation and fleet services"]
    Service --> Rules["RentalPolicy and AvailabilityCalculator"]
    Service --> Repository["Spring Data JPA repositories"]
    Repository --> DB[("PostgreSQL")]
    DB --> Relay["Outbox relay"]
    Relay --> Broker["RabbitMQ"]
    Broker --> Listener["Notification listener"]
    Listener --> DB
```

## Time and capacity

A rental period is `[pickup, return)`. Pickup is included and return is excluded. The return is `pickup + days × 24 hours`.

For the requested period, the capacity check uses this calculation.

```text
occupied(t) = number of confirmed rentals at instant t in the pool
peak        = max occupied(t) across the requested period
available   = pool capacity - peak
```

Consider a pool of two cars. Booking A runs Monday 10:00 to Tuesday 10:00. Booking B runs Tuesday 10:00 to Wednesday 10:00. A search spanning both bookings intersects two rentals. Peak occupancy is one because A ends exactly when B begins. One car remains available throughout the two-day request.

The repository projects the start and end times of confirmed overlaps. The calculator clips each overlap to the requested period and sums the changes at each boundary (`+1` for pickup, `−1` for return). A sweep over those times finds the peak. With `k` overlaps, this takes O(k log k) time and O(k) space. Fleet search and booking use the same calculation. [AvailabilityCalculator](../src/main/java/com/hamedsobat/carrental/domain/AvailabilityCalculator.java) · [FleetService](../src/main/java/com/hamedsobat/carrental/service/FleetService.java)

## Confirm a booking

The diagram shows a valid pickup and a new request key.

```mermaid
sequenceDiagram
    participant Client as API client
    participant Service as ReservationService
    participant DB as PostgreSQL
    Client->>Service: Submit booking and idempotency key
    Note over Service,DB: One READ COMMITTED transaction
    Service->>DB: Claim the customer-scoped key
    Service->>DB: Lock and refresh the fleet row
    Service->>DB: Read confirmed overlapping rental periods
    alt Capacity is available throughout the rental
        Service->>DB: Save the reservation with its agreed price
        Service->>DB: Link the key and write audit and outbox records
        Service->>DB: Commit
        Service-->>Client: 201 Created
    else Capacity is exhausted for part of the rental
        Service->>DB: Roll back, including the key claim
        Service-->>Client: 409 NO_AVAILABILITY
    end
```

1. **Handle retries.** The idempotency service hashes the branch, car type, pickup, and duration. A unique insert claims the key. If another transaction has already claimed it, the service compares the stored hash and returns the existing reservation for a match. It checks for a replay before validating the pickup horizon for a new booking.
2. **Check the locked pool.** A pessimistic write lock serializes changes to one fleet row across API instances. The overlap query runs after the lock is acquired, so it sees the previous writer's committed bookings.
3. **Write atomically.** The reservation captures the daily rate and total from the locked fleet row. A flush retrieves the database-generated reference and creation time. The key link, audit entry, and notification event commit in the same transaction.

Availability searches read a snapshot. A booking uses the authoritative capacity check inside its transaction. Operations on different pools can proceed independently. [ReservationService](../src/main/java/com/hamedsobat/carrental/service/ReservationService.java) · [IdempotencyService](../src/main/java/com/hamedsobat/carrental/service/IdempotencyService.java)

## Cancel a booking or change fleet capacity

- **Cancellation.** Check access to the reservation, lock its fleet row, and refresh the reservation. The refresh sees a cancellation that committed while this request waited for the lock. A new cancellation before pickup sets `CANCELLED`, records the timestamp, and writes the audit and outbox entries. A repeated cancellation returns the stored result.
- **Fleet changes.** An operator takes the same fleet lock. The service measures peak occupancy from the current time through the last return, including rentals already in progress. It rejects a capacity reduction below that commitment. Existing bookings keep their agreed rates.

## Data and delivery

```mermaid
erDiagram
    BRANCHES ||--o{ FLEET_CAPACITY : has
    CAR_CATEGORIES ||--o{ FLEET_CAPACITY : categorizes
    FLEET_CAPACITY ||--o{ RESERVATIONS : serves
    RESERVATIONS o|--o{ IDEMPOTENCY_KEYS : links
    PROCESSED_EVENTS ||--o| NOTIFICATIONS : identifies
```

Spring Data JPA handles entity reads and writes. Flyway manages the schema, including the composite fleet key, foreign keys, checks on rental periods and prices, and the reference sequence. Native queries cover idempotency claims, processed-event claims, and outbox worker selection. [Database schema](../src/main/resources/db/migration/B3__reservation_schema.sql)

The outbox stores `RESERVATION_CONFIRMED` and `RESERVATION_CANCELLED` events. A worker locks a due event with `FOR UPDATE SKIP LOCKED`, publishes it to RabbitMQ with broker confirmation, then marks it published. If it crashes between publish and commit, RabbitMQ may receive the event again. The consumer claims the event ID and writes the notification in a single transaction, so duplicate delivery produces one notification.

## Code map

| Package | Responsibility |
| --- | --- |
| `controller`, `dto` | HTTP endpoints, input validation, and response records |
| `service` | Booking, cancellation, availability, account access, and transaction boundaries |
| `domain` | Time windows, rental rules, reservation status, and peak occupancy |
| `repository`, `entity`, `mapper` | Queries, persisted state, and response mapping |
| `messaging` | Outbox publishing and notification consumption |
| `config`, `security`, `exception` | Bean configuration, token identity, and HTTP error mapping |

The controller reads identity from the JWT. Customers see their own bookings, and operators can manage fleet capacity and inspect audit records. Spring wires dependencies with `@Autowired` fields. The outbox relay registers metrics after its fields are injected.

[Reservation API](RESERVATIONS.md) · [Operations](OPERATIONS.md) · [Verification](VERIFICATION.md)
