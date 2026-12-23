#!/usr/bin/env bash
set -euo pipefail
export MSYS_NO_PATHCONV=1

# Restore LiveMenu PostgreSQL database and uploaded photos from a backup directory.
# Usage: ./scripts/restore.sh ./backups/<TIMESTAMP>

BACKUP_DIR="${1:?Usage: ./scripts/restore.sh <backup_dir>}"

if [ ! -f "${BACKUP_DIR}/db.sql.gz" ] || [ ! -f "${BACKUP_DIR}/uploads.tar.gz" ]; then
  echo "Error: ${BACKUP_DIR} must contain db.sql.gz and uploads.tar.gz" >&2
  exit 1
fi

if [ -f .env ]; then
  set -a
  # shellcheck disable=SC1091
  . ./.env
  set +a
fi

DB_USER="${POSTGRES_USER:-livemenu}"
DB_NAME="${POSTGRES_DB:-livemenu}"

echo "Restoring PostgreSQL database '${DB_NAME}'..."
gunzip -c "${BACKUP_DIR}/db.sql.gz" | docker compose exec -T postgres psql -U "${DB_USER}" -d "${DB_NAME}"

echo "Restoring uploaded photos to backend /app/uploads..."
docker compose exec -T backend sh -c "rm -rf /app/uploads/* && tar xzf - -C /app/uploads" < "${BACKUP_DIR}/uploads.tar.gz"

echo "Restore complete from ${BACKUP_DIR}"
