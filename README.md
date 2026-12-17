# Drive Rental Studio

Reserve a Sedan, SUV, or Van for a pickup time and a number of days. The Spring Boot API manages finite inventory for each branch and car type. It confirms bookings in PostgreSQL, records cancellations, and sends in-app updates through RabbitMQ.

## Run locally

Start Docker with Compose and run this command from the project root.

```bash
docker compose up --build --wait --wait-timeout 240
```

Sign in with one of the accounts created by the Compose initializer. [Open Drive Rental Studio](http://localhost:8080)

| Role | Username | Password |
| --- | --- | --- |
| Customer | `alex@drive.local` | `drive-demo` |
| Operator | `operator@drive.local` | `drive-demo` |

Start with the reservation API walkthrough to sign in, check availability, book a car, retry the same request, and cancel it. The API listens on port 8081 by default. [Reservation API walkthrough](docs/RESERVATIONS.md) · [Swagger UI](http://localhost:8081/docs)

## Reservation rules

- A reservation holds one car from a branch and category for **1–365 days**. Each day is exactly 24 elapsed hours.
- The rental window is `[pickup, return)`. A car returning at 10:00 can serve a new 10:00 pickup.
- The API locks the relevant fleet row, checks peak occupancy over the requested period, and confirms the booking if capacity is available throughout.
- The reservation stores the agreed daily rate and total in PLN. Operators can update rates for future bookings.
- Customers manage their own reservations. Operators can see all bookings and manage fleet capacity. A confirmed booking can be cancelled before pickup.

The booking covers a car category. Individual vehicle assignment and payment are outside the assessment scope. [Backend design and transaction diagrams](docs/ARCHITECTURE.md)

## Read the code

| Start here | What to look for |
| --- | --- |
| [ReservationController](src/main/java/com/hamedsobat/carrental/controller/ReservationController.java) | HTTP validation, booking responses, and authenticated identity |
| [ReservationService](src/main/java/com/hamedsobat/carrental/service/ReservationService.java) | Booking, lookup, listing, cancellation, and transaction boundaries |
| [AvailabilityCalculator](src/main/java/com/hamedsobat/carrental/domain/AvailabilityCalculator.java) | Peak occupancy across overlapping rentals |
| [Sample data SQL](docker/postgres/sample-data.sql) | Branches, fleet, accounts, and bookings created by Compose |

## Verify and operate

Use Java 21 or later, Maven 3.9 or later, and Docker to run the backend suite against isolated PostgreSQL and RabbitMQ containers.

```bash
mvn verify
```

- Run the frontend checks and see the latest test results. [Verification](docs/VERIFICATION.md)
- Find service ports, initialization details, logs, metrics, and the restore check. [Operations](docs/OPERATIONS.md)

AI assistance was used for design, implementation, tests, and documentation.
