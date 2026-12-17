-- Compose-only sample data. This file is not packaged with the application.
-- Password for both accounts: drive-demo (BCrypt, cost 10).
-- One atomic statement claims the seed version and inserts all dependent rows.
-- Concurrent runs serialize on the version key; retries never overwrite existing data.
WITH initialized AS (
    INSERT INTO sample_data_history(version) VALUES (1)
    ON CONFLICT (version) DO NOTHING
    RETURNING version
),
sample_branches AS (
    INSERT INTO branches(id, name, city, address, time_zone)
    SELECT branch.id::uuid, branch.name, branch.city, branch.address, branch.time_zone
    FROM (VALUES
        ('11111111-1111-1111-1111-111111111111', 'Kraków City Studio', 'Kraków', 'ul. Pawia 5, Kraków', 'Europe/Warsaw'),
        ('22222222-2222-2222-2222-222222222222', 'Gdańsk Waterfront', 'Gdańsk', 'ul. Szafarnia 10, Gdańsk', 'Europe/Warsaw'),
        ('33333333-3333-3333-3333-333333333333', 'Warsaw Central', 'Warsaw', 'ul. Złota 59, Warsaw', 'Europe/Warsaw')
    ) AS branch(id, name, city, address, time_zone)
    CROSS JOIN initialized
    ON CONFLICT (id) DO NOTHING
    RETURNING id
),
sample_categories AS (
    INSERT INTO car_categories(car_type, name, tagline, description, seats, bags, transmission, fuel)
    SELECT category.car_type, category.name, category.tagline, category.description,
           category.seats, category.bags, category.transmission, category.fuel
    FROM (VALUES
        ('SEDAN', 'The City Sedan', 'A little everyday extraordinary.',
         'Quiet comfort, thoughtful details, and room for everything that matters. Your perfect companion for city streets and open roads.',
         5, 3, 'Automatic', 'Hybrid'),
        ('SUV', 'The Adventure SUV', 'Take the scenic route.',
         'More space, more possibility. An elevated driving experience for weekends away and wherever curiosity takes you.',
         5, 4, 'Automatic', 'Hybrid'),
        ('VAN', 'The Touring Van', 'Good company. Great journeys.',
         'Bring everyone along. Generous space and effortless comfort turn every group trip into a journey worth remembering.',
         8, 6, 'Automatic', 'Diesel')
    ) AS category(car_type, name, tagline, description, seats, bags, transmission, fuel)
    CROSS JOIN initialized
    ON CONFLICT (car_type) DO NOTHING
    RETURNING car_type
),
sample_fleet AS (
    INSERT INTO fleet_capacity(branch_id, car_type, capacity, daily_rate)
    SELECT fleet.branch_id::uuid, fleet.car_type, fleet.capacity, fleet.daily_rate
    FROM (VALUES
        ('11111111-1111-1111-1111-111111111111', 'SEDAN', 6, 180),
        ('11111111-1111-1111-1111-111111111111', 'SUV',   4, 290),
        ('11111111-1111-1111-1111-111111111111', 'VAN',   2, 360),
        ('22222222-2222-2222-2222-222222222222', 'SEDAN', 4, 180),
        ('22222222-2222-2222-2222-222222222222', 'SUV',   3, 290),
        ('22222222-2222-2222-2222-222222222222', 'VAN',   2, 360),
        ('33333333-3333-3333-3333-333333333333', 'SEDAN', 8, 200),
        ('33333333-3333-3333-3333-333333333333', 'SUV',   5, 310),
        ('33333333-3333-3333-3333-333333333333', 'VAN',   3, 380)
    ) AS fleet(branch_id, car_type, capacity, daily_rate)
    CROSS JOIN initialized
    CROSS JOIN (SELECT count(*) FROM sample_branches) AS branches_ready
    CROSS JOIN (SELECT count(*) FROM sample_categories) AS categories_ready
    ON CONFLICT (branch_id, car_type) DO NOTHING
    RETURNING branch_id, car_type
),
accounts AS (
    INSERT INTO user_accounts(id, email, name, password_hash, role)
    SELECT account.id, account.email, account.name,
           '$2a$10$i3y5dgG44CIU/iJvGDXi9OhSk0D2SX95pga3xu2NYW5uV5GM/1B4y', account.role
    FROM (VALUES
        ('demo-customer', 'alex@drive.local', 'Alex Morgan', 'CUSTOMER'),
        ('demo-operator', 'operator@drive.local', 'Jamie Taylor', 'OPERATOR')
    ) AS account(id, email, name, role)
    CROSS JOIN initialized
    ON CONFLICT (id) DO NOTHING
    RETURNING id
),
pickup AS (
    SELECT ((CURRENT_TIMESTAMP AT TIME ZONE 'Europe/Warsaw')::date + 2 + time '10:00')
           AT TIME ZONE 'Europe/Warsaw' AS starts_at
),
sample_reservations AS (
    INSERT INTO reservations(id, branch_id, car_type, customer_id, customer_name,
                             starts_at, ends_at, days, daily_rate, total_price, status, cancelled_at)
    SELECT gen_random_uuid(), sample.branch_id::uuid, sample.car_type, sample.customer_id, sample.customer_name,
           pickup.starts_at + sample.start_offset * interval '24 hours',
           pickup.starts_at + (sample.start_offset + sample.days) * interval '24 hours',
           sample.days, sample.daily_rate, sample.days * sample.daily_rate,
           CASE WHEN sample.cancelled THEN 'CANCELLED' ELSE 'CONFIRMED' END,
           CASE WHEN sample.cancelled THEN CURRENT_TIMESTAMP ELSE NULL END
    FROM (VALUES
        ('11111111-1111-1111-1111-111111111111', 'SUV',   'demo-customer', 'Alex Morgan',  0, 3, 290, false),
        ('11111111-1111-1111-1111-111111111111', 'SEDAN', 'demo-other',    'Jordan Lee',   0, 2, 180, false),
        ('11111111-1111-1111-1111-111111111111', 'SEDAN', 'demo-other',    'Jordan Lee',   2, 2, 180, false),
        ('22222222-2222-2222-2222-222222222222', 'SEDAN', 'demo-customer', 'Alex Morgan',  8, 2, 180, false),
        ('11111111-1111-1111-1111-111111111111', 'VAN',   'demo-customer', 'Alex Morgan', -14, 2, 360, false),
        ('11111111-1111-1111-1111-111111111111', 'SEDAN', 'demo-customer', 'Alex Morgan',  5, 1, 180, true)
    ) AS sample(branch_id, car_type, customer_id, customer_name, start_offset, days, daily_rate, cancelled)
    CROSS JOIN pickup
    CROSS JOIN initialized
    CROSS JOIN (SELECT count(*) FROM sample_fleet) AS fleet_ready
    RETURNING id
),
initialization_audit AS (
    INSERT INTO audit_events(id, actor_id, action, entity_id, details)
    SELECT gen_random_uuid(), 'system', 'SAMPLE_DATA_INITIALIZED', 'sample-data', '{"version":1}'::jsonb
    FROM initialized
    RETURNING id
)
SELECT (SELECT count(*) FROM sample_branches) AS branches_created,
       (SELECT count(*) FROM sample_categories) AS categories_created,
       (SELECT count(*) FROM sample_fleet) AS fleet_rows_created,
       (SELECT count(*) FROM accounts) AS accounts_created,
       (SELECT count(*) FROM sample_reservations) AS reservations_created,
       (SELECT count(*) FROM initialization_audit) AS audit_events_created;
