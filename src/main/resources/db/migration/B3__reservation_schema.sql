-- Schema-only baseline for new databases. Historical V1-V3 remain unchanged for validation and upgrades.
CREATE TABLE branches (
    id uuid PRIMARY KEY,
    name varchar(100) NOT NULL,
    city varchar(80) NOT NULL,
    address varchar(200) NOT NULL,
    time_zone varchar(60) NOT NULL
);

CREATE TABLE car_categories (
    car_type varchar(10) PRIMARY KEY CHECK (car_type IN ('SEDAN', 'SUV', 'VAN')),
    name varchar(80) NOT NULL,
    tagline varchar(160) NOT NULL,
    description varchar(500) NOT NULL,
    seats integer NOT NULL CHECK (seats > 0),
    bags integer NOT NULL CHECK (bags >= 0),
    transmission varchar(30) NOT NULL,
    fuel varchar(30) NOT NULL
);

CREATE TABLE fleet_capacity (
    branch_id uuid NOT NULL REFERENCES branches(id),
    car_type varchar(10) NOT NULL REFERENCES car_categories(car_type),
    capacity integer NOT NULL CHECK (capacity BETWEEN 0 AND 10000),
    daily_rate numeric(10,2) NOT NULL CHECK (daily_rate > 0),
    PRIMARY KEY (branch_id, car_type)
);

CREATE SEQUENCE reservation_reference_seq START 1001;
CREATE TABLE reservations (
    id uuid PRIMARY KEY,
    reference varchar(40) NOT NULL UNIQUE DEFAULT ('DR-' || nextval('reservation_reference_seq')),
    branch_id uuid NOT NULL,
    car_type varchar(10) NOT NULL,
    customer_id varchar(160) NOT NULL,
    customer_name varchar(120) NOT NULL,
    starts_at timestamptz NOT NULL,
    ends_at timestamptz NOT NULL,
    days integer NOT NULL CHECK (days BETWEEN 1 AND 365),
    daily_rate numeric(10,2) NOT NULL CHECK (daily_rate > 0),
    total_price numeric(12,2) NOT NULL CHECK (total_price > 0),
    currency varchar(3) NOT NULL DEFAULT 'PLN' CHECK (currency = 'PLN'),
    status varchar(12) NOT NULL DEFAULT 'CONFIRMED' CHECK (status IN ('CONFIRMED', 'CANCELLED')),
    created_at timestamptz NOT NULL DEFAULT now(),
    cancelled_at timestamptz,
    FOREIGN KEY (branch_id, car_type) REFERENCES fleet_capacity(branch_id, car_type),
    CHECK (ends_at > starts_at),
    CHECK (ends_at = starts_at + days * interval '24 hours'),
    CHECK (total_price = daily_rate * days),
    CHECK ((status = 'CANCELLED') = (cancelled_at IS NOT NULL))
);

CREATE INDEX reservations_overlap_idx ON reservations(branch_id, car_type, starts_at, ends_at)
    WHERE status = 'CONFIRMED';
CREATE INDEX reservations_customer_idx ON reservations(customer_id, created_at DESC, id);

CREATE TABLE idempotency_keys (
    customer_id varchar(160) NOT NULL,
    request_key varchar(100) NOT NULL,
    request_hash varchar(64) NOT NULL,
    reservation_id uuid REFERENCES reservations(id),
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (customer_id, request_key)
);

CREATE TABLE audit_events (
    id uuid PRIMARY KEY,
    actor_id varchar(160) NOT NULL,
    action varchar(60) NOT NULL,
    entity_id varchar(160) NOT NULL,
    details jsonb NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE outbox_events (
    id uuid PRIMARY KEY,
    event_type varchar(80) NOT NULL,
    payload jsonb NOT NULL,
    status varchar(12) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','PUBLISHED','FAILED')),
    attempts integer NOT NULL DEFAULT 0,
    next_attempt_at timestamptz NOT NULL DEFAULT now(),
    last_error varchar(500),
    created_at timestamptz NOT NULL DEFAULT now(),
    published_at timestamptz
);
CREATE INDEX outbox_pending_idx ON outbox_events(next_attempt_at) WHERE status = 'PENDING';

CREATE TABLE processed_events (event_id uuid PRIMARY KEY, processed_at timestamptz NOT NULL DEFAULT now());
CREATE TABLE notifications (
    id uuid PRIMARY KEY,
    event_id uuid NOT NULL UNIQUE REFERENCES processed_events(event_id),
    customer_id varchar(160) NOT NULL,
    message varchar(300) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);

-- Accounts are ordinary application data; Compose supplies optional sample rows.
CREATE TABLE user_accounts (
    id varchar(160) PRIMARY KEY,
    email varchar(160) NOT NULL UNIQUE,
    name varchar(120) NOT NULL,
    password_hash varchar(100) NOT NULL,
    role varchar(20) NOT NULL CHECK (role IN ('CUSTOMER','OPERATOR'))
);
CREATE TABLE sample_data_history (
    version integer PRIMARY KEY,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT sample_data_history_version_check CHECK (version > 0)
);
