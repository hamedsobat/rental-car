#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
restore_db="drive_restore_check_$(date +%s)_$$"
dump_path="$(mktemp "${TMPDIR:-/tmp}/drive-backup.XXXXXX")"
cleanup() {
  docker compose exec -T db dropdb -U drive --if-exists "$restore_db" >/dev/null
  rm -f -- "$dump_path"
}
trap cleanup EXIT
docker compose exec -T db pg_dump -U drive -d drive --format=custom > "$dump_path"
expected="$(docker compose exec -T db psql -U drive -d drive -Atc 'SELECT count(*) FROM reservations')"
docker compose exec -T db createdb -U drive "$restore_db"
docker compose exec -T db pg_restore -U drive -d "$restore_db" --no-owner --no-acl --exit-on-error < "$dump_path"
actual="$(docker compose exec -T db psql -U drive -d "$restore_db" -Atc 'SELECT count(*) FROM reservations')"
if [[ "$expected" != "$actual" ]]; then
  echo "Restore verification failed: reservation counts differ" >&2
  exit 1
fi
echo "Backup and restore verified: $actual reservations restored into an isolated temporary database."
