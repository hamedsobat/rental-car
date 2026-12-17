-- Preserve existing accounts, reservation subjects, passwords and initialization state.
-- V1/V2 are retained unchanged because they have already been applied to persistent databases.
ALTER TABLE demo_users RENAME TO user_accounts;
ALTER TABLE demo_seed_state RENAME TO sample_data_history;
ALTER TABLE sample_data_history RENAME COLUMN id TO version;
ALTER TABLE sample_data_history DROP CONSTRAINT demo_seed_state_id_check;
ALTER TABLE sample_data_history ADD CONSTRAINT sample_data_history_version_check CHECK (version > 0);
