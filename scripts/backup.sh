#!/usr/bin/env bash
set -euo pipefail
export MSYS_NO_PATHCONV=1

# Daily backup script for LiveMenu PostgreSQL database and uploaded photos.
# Usage: ./scripts/backup.sh [backup_dir]

BACKUP_ROOT="${1:-./backups}"
TIMESTAMP="$(date -u +%Y%m%dT%H%M%SZ)"
TARGET_DIR="${BACKUP_ROOT}/${TIMESTAMP}"

mkdir -p "${TARGET_DIR}"

if [ -f .env ]; then
  set -a
  # shellcheck disable=SC1091
  . ./.env
  set +a
fi

DB_USER="${POSTGRES_USER:-livemenu}"
DB_NAME="${POSTGRES_DB:-livemenu}"

echo "Backing up PostgreSQL database '${DB_NAME}'..."
docker compose exec -T postgres pg_dump -U "${DB_USER}" --clean --if-exists "${DB_NAME}" | gzip > "${TARGET_DIR}/db.sql.gz"

echo "Backing up uploaded photos from backend /app/uploads..."
docker compose exec -T backend tar czf - -C /app/uploads . > "${TARGET_DIR}/uploads.tar.gz"

# Retain last 14 daily backups
ls -1dt "${BACKUP_ROOT}"/*/ 2>/dev/null | tail -n +15 | xargs -r rm -rf

echo "Backup complete: ${TARGET_DIR}"
