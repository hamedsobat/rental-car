# Reservation API

Follow this walkthrough to confirm one booking, replay the request, and cancel it. Use a fresh local demo or choose a fleet entry with availability. Run the blocks in order in the same shell with `curl`, `jq`, and Python 3 installed. [Local setup and accounts](../README.md#run-locally)

## 1. Sign in

The customer account uses `alex@drive.local` and `drive-demo`. The login response contains a bearer token in `token`. Password-mode tokens last two hours.

```bash
drive_api="${DRIVE_API_URL:-http://127.0.0.1:8081/api/v1}"
drive_token=$(curl -fsS "$drive_api/auth/login" \
  -H 'Content-Type: application/json' \
  --data '{"email":"alex@drive.local","password":"drive-demo"}' | jq -er '.token')
```

## 2. Find an available car

The example selects the first branch and searches for a two-day rental starting three days from now. The server reports available cars and the daily rate for each category.

```bash
drive_branch=$(curl -fsS "$drive_api/branches" | jq -er '.[0].id')
drive_pickup=$(python3 -c 'from datetime import datetime, timedelta, timezone; print((datetime.now(timezone.utc) + timedelta(days=3)).strftime("%Y-%m-%dT%H:%M:%SZ"))')

curl -fsS --get "$drive_api/fleet" \
  --data-urlencode "branchId=$drive_branch" \
  --data-urlencode "startsAt=$drive_pickup" \
  --data-urlencode 'days=2' |
  jq '[.[] | {carType, available, dailyRate, currency}]'
```

## 3. Create a reservation

Choose `SEDAN` for the default sample fleet. Use a fresh `Idempotency-Key` for each intentional new reservation. The API returns `201 Created` and a `Location` header for the reservation.

```bash
drive_key=$(python3 -c 'import uuid; print(uuid.uuid4())')
drive_request=$(jq -n --arg branch "$drive_branch" --arg pickup "$drive_pickup" \
  '{branchId: $branch, carType: "SEDAN", startsAt: $pickup, days: 2}')

drive_booking=$(curl -fsS "$drive_api/reservations" \
  -H "Authorization: Bearer $drive_token" \
  -H "Idempotency-Key: $drive_key" \
  -H 'Content-Type: application/json' \
  --data "$drive_request")

printf '%s\n' "$drive_booking" | jq '{id, reference, status, startsAt, endsAt, totalPrice, currency}'
drive_reservation=$(printf '%s\n' "$drive_booking" | jq -er '.id')
```

The response contains the reservation UUID in `id` and a human-readable `reference` such as `DR-1007`. The reservation holds the rate at booking time. Two days at 180 PLN per day cost 360 PLN.

## 4. Replay the booking request

Reuse the same key and request body. Expect `200 OK`, `Idempotency-Replayed: true`, and the same reservation ID. Changing the booking details under the same key returns `409 IDEMPOTENCY_CONFLICT`.

```bash
curl -fsSi "$drive_api/reservations" \
  -H "Authorization: Bearer $drive_token" \
  -H "Idempotency-Key: $drive_key" \
  -H 'Content-Type: application/json' \
  --data "$drive_request"
```

## 5. Cancel the reservation

Cancel before pickup. Expect `200 OK` with `status: CANCELLED` and a `cancelledAt` timestamp. Repeating the cancellation returns the same cancelled record. Confirmed and cancelled booking events appear asynchronously in the customer's notifications.

```bash
curl -fsS -X POST "$drive_api/reservations/$drive_reservation/cancellation" \
  -H "Authorization: Bearer $drive_token" |
  jq '{id, reference, status, cancelledAt}'

curl -fsS "$drive_api/notifications" -H "Authorization: Bearer $drive_token" | jq .
```

If the cancellation update is still pending, fetch notifications again after the outbox relay has run.

## Endpoint reference

Paths are relative to `/api/v1`. Customer and operator requests use `Authorization: Bearer <token>`.

| Method and path | Access | Purpose |
| --- | --- | --- |
| `POST /auth/login` | Public in password mode | Exchange email and password for a token |
| `GET /branches` | Public | Find pickup branches |
| `GET /fleet` | Public | Search by `branchId`, `startsAt`, and `days` |
| `POST /reservations` | Customer or operator | Confirm a booking using `Idempotency-Key` |
| `GET /reservations` | Customer or operator | List visible bookings with optional status and pagination |
| `GET /reservations/{id}` | Customer or operator | Read a visible booking by UUID |
| `POST /reservations/{id}/cancellation` | Customer or operator | Cancel a visible booking before pickup |
| `PUT /admin/fleet/{branchId}/{type}` | Operator | Set `capacity` and `dailyRate` for a branch and type |
| `GET /admin/audit` | Operator | Read recent audit events |
| `GET /notifications` | Customer or operator | Read recent notifications for the signed-in account |

Customers can read and cancel their own bookings. Operators can read and cancel any booking, subject to the same pickup deadline. Customer requests for another account's reservation return `404`.

Lists use zero-based `page` (default 0, maximum 100000) and `size` (default 20, range 1–100). The optional `status` accepts `CONFIRMED` or `CANCELLED`. `upcoming` counts all visible confirmed reservations with a future pickup, independent of the current status filter and page.

### Booking inputs and failures

| Input | Rule |
| --- | --- |
| `branchId` and `carType` | Choose an existing fleet entry. Types are `SEDAN`, `SUV`, and `VAN`. |
| `startsAt` | Provide an ISO 8601 timestamp with up to microsecond precision, for example `2026-12-20T10:00:00Z`. The walkthrough generates a future date. |
| `days` | Integer from 1 to 365. The return is pickup plus `days × 24 hours`. |
| Pickup horizon | New bookings start at or after the server's current time and within 730 days. Availability searches also accept pickups up to 24 hours in the past. |
| `Idempotency-Key` | 1–100 letters, digits, dots, colons, underscores, or hyphens. The key is scoped to the signed-in account. |

Errors use Problem Details. Business conflicts include a `code` field.

| Response | Meaning |
| --- | --- |
| `400` | Invalid input, date, rental length, or request key |
| `401` | Invalid credentials or missing/invalid bearer token |
| `403` | The account lacks operator privileges |
| `404` | The requested fleet entry or visible reservation could not be found |
| `409 NO_AVAILABILITY` | The fleet lacks capacity during at least part of the rental |
| `409 IDEMPOTENCY_CONFLICT` | A previously used request key has different booking details |
| `409 RENTAL_STARTED` | The confirmed rental has reached pickup time |
| `409 CAPACITY_COMMITTED` | The proposed capacity would break an existing booking commitment |
| `503` with `Retry-After: 1` | An inventory lock timed out. Retry a booking with its original key. |

[Backend design and transaction diagrams](ARCHITECTURE.md) · [OpenAPI in the local app](http://localhost:8081/docs)
