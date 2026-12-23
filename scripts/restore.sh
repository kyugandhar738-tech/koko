#!/usr/bin/env bash
set -euo pipefail
export MSYS_NO_PATHCONV=1

# Restore LiveMenu PostgreSQL database and uploaded photos from a local backup
# directory or from DigitalOcean Spaces (SGP1) using --from-spaces <TIMESTAMP>.
# Usage:
#   ./scripts/restore.sh ./backups/<TIMESTAMP>
#   ./scripts/restore.sh --from-spaces <TIMESTAMP>

if [ -f .env ]; then
  set -a
  # shellcheck disable=SC1091
  . ./.env
  set +a
fi

if [ "${1:-}" = "--from-spaces" ]; then
  TIMESTAMP="${2:?Usage: ./scripts/restore.sh --from-spaces <TIMESTAMP>}"
  : "${DO_SPACES_BUCKET:?DO_SPACES_BUCKET is required}"
  : "${DO_SPACES_ACCESS_KEY:?DO_SPACES_ACCESS_KEY is required}"
  : "${DO_SPACES_SECRET_KEY:?DO_SPACES_SECRET_KEY is required}"
  SPACES_REGION="${DO_SPACES_REGION:-sgp1}"
  SPACES_ENDPOINT="${DO_SPACES_ENDPOINT:-https://sgp1.digitaloceanspaces.com}"
  BACKUP_DIR="./backups/${TIMESTAMP}"
  mkdir -p "${BACKUP_DIR}"
  S3_PREFIX="s3://${DO_SPACES_BUCKET}/${TIMESTAMP}"

  echo "Downloading backup ${S3_PREFIX} from DigitalOcean Spaces..."
  if command -v aws >/dev/null 2>&1; then
    AWS_ACCESS_KEY_ID="${DO_SPACES_ACCESS_KEY}" \
    AWS_SECRET_ACCESS_KEY="${DO_SPACES_SECRET_KEY}" \
    AWS_DEFAULT_REGION="${SPACES_REGION}" \
    aws --endpoint-url "${SPACES_ENDPOINT}" s3 cp "${S3_PREFIX}/db.sql.gz" "${BACKUP_DIR}/db.sql.gz"
    AWS_ACCESS_KEY_ID="${DO_SPACES_ACCESS_KEY}" \
    AWS_SECRET_ACCESS_KEY="${DO_SPACES_SECRET_KEY}" \
    AWS_DEFAULT_REGION="${SPACES_REGION}" \
    aws --endpoint-url "${SPACES_ENDPOINT}" s3 cp "${S3_PREFIX}/uploads.tar.gz" "${BACKUP_DIR}/uploads.tar.gz"
  else
    docker run --rm \
      -e AWS_ACCESS_KEY_ID="${DO_SPACES_ACCESS_KEY}" \
      -e AWS_SECRET_ACCESS_KEY="${DO_SPACES_SECRET_KEY}" \
      -e AWS_DEFAULT_REGION="${SPACES_REGION}" \
      -v "$(pwd)/backups/${TIMESTAMP}:/backup" \
      amazon/aws-cli --endpoint-url "${SPACES_ENDPOINT}" s3 cp "${S3_PREFIX}/db.sql.gz" /backup/db.sql.gz
    docker run --rm \
      -e AWS_ACCESS_KEY_ID="${DO_SPACES_ACCESS_KEY}" \
      -e AWS_SECRET_ACCESS_KEY="${DO_SPACES_SECRET_KEY}" \
      -e AWS_DEFAULT_REGION="${SPACES_REGION}" \
      -v "$(pwd)/backups/${TIMESTAMP}:/backup" \
      amazon/aws-cli --endpoint-url "${SPACES_ENDPOINT}" s3 cp "${S3_PREFIX}/uploads.tar.gz" /backup/uploads.tar.gz
  fi
else
  BACKUP_DIR="${1:?Usage: ./scripts/restore.sh <backup_dir> | --from-spaces <TIMESTAMP>}"
fi

if [ ! -f "${BACKUP_DIR}/db.sql.gz" ] || [ ! -f "${BACKUP_DIR}/uploads.tar.gz" ]; then
  echo "Error: ${BACKUP_DIR} must contain db.sql.gz and uploads.tar.gz" >&2
  exit 1
fi

DB_USER="${POSTGRES_USER:-livemenu}"
DB_NAME="${POSTGRES_DB:-livemenu}"

echo "Restoring PostgreSQL database '${DB_NAME}'..."
gunzip -c "${BACKUP_DIR}/db.sql.gz" | docker compose exec -T postgres psql -U "${DB_USER}" -d "${DB_NAME}"

echo "Restoring uploaded photos to backend /app/uploads..."
docker compose exec -T backend sh -c "rm -rf /app/uploads/* && tar xzf - -C /app/uploads" < "${BACKUP_DIR}/uploads.tar.gz"

echo "Restore complete from ${BACKUP_DIR}"
