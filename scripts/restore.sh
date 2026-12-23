#!/usr/bin/env bash
set -euo pipefail
export MSYS_NO_PATHCONV=1

# Restore LiveMenu PostgreSQL database and uploaded photos from a local backup
# directory or from S3-compatible storage (e.g. Oracle Object Storage) using --from-s3 <TIMESTAMP>.
# Usage:
#   ./scripts/restore.sh ./backups/<TIMESTAMP>
#   ./scripts/restore.sh --from-s3 <TIMESTAMP>

if [ -f .env ]; then
  set -a
  # shellcheck disable=SC1091
  . ./.env
  set +a
fi

if [ "${1:-}" = "--from-s3" ]; then
  TIMESTAMP="${2:?Usage: ./scripts/restore.sh --from-s3 <TIMESTAMP>}"
  : "${BACKUP_S3_BUCKET:?BACKUP_S3_BUCKET is required}"
  : "${BACKUP_S3_ENDPOINT:?BACKUP_S3_ENDPOINT is required}"
  : "${BACKUP_S3_REGION:?BACKUP_S3_REGION is required}"
  : "${BACKUP_S3_ACCESS_KEY:?BACKUP_S3_ACCESS_KEY is required}"
  : "${BACKUP_S3_SECRET_KEY:?BACKUP_S3_SECRET_KEY is required}"
  BACKUP_DIR="./backups/${TIMESTAMP}"
  mkdir -p "${BACKUP_DIR}"
  S3_PREFIX="s3://${BACKUP_S3_BUCKET}/${TIMESTAMP}"

  echo "Downloading backup ${S3_PREFIX}..."
  if command -v aws >/dev/null 2>&1; then
    AWS_ACCESS_KEY_ID="${BACKUP_S3_ACCESS_KEY}" \
    AWS_SECRET_ACCESS_KEY="${BACKUP_S3_SECRET_KEY}" \
    AWS_DEFAULT_REGION="${BACKUP_S3_REGION}" \
    aws --endpoint-url "${BACKUP_S3_ENDPOINT}" s3 cp "${S3_PREFIX}/db.sql.gz" "${BACKUP_DIR}/db.sql.gz"
    AWS_ACCESS_KEY_ID="${BACKUP_S3_ACCESS_KEY}" \
    AWS_SECRET_ACCESS_KEY="${BACKUP_S3_SECRET_KEY}" \
    AWS_DEFAULT_REGION="${BACKUP_S3_REGION}" \
    aws --endpoint-url "${BACKUP_S3_ENDPOINT}" s3 cp "${S3_PREFIX}/uploads.tar.gz" "${BACKUP_DIR}/uploads.tar.gz"
  else
    docker run --rm \
      -e AWS_ACCESS_KEY_ID="${BACKUP_S3_ACCESS_KEY}" \
      -e AWS_SECRET_ACCESS_KEY="${BACKUP_S3_SECRET_KEY}" \
      -e AWS_DEFAULT_REGION="${BACKUP_S3_REGION}" \
      -v "$(pwd)/backups/${TIMESTAMP}:/backup" \
      amazon/aws-cli --endpoint-url "${BACKUP_S3_ENDPOINT}" s3 cp "${S3_PREFIX}/db.sql.gz" /backup/db.sql.gz
    docker run --rm \
      -e AWS_ACCESS_KEY_ID="${BACKUP_S3_ACCESS_KEY}" \
      -e AWS_SECRET_ACCESS_KEY="${BACKUP_S3_SECRET_KEY}" \
      -e AWS_DEFAULT_REGION="${BACKUP_S3_REGION}" \
      -v "$(pwd)/backups/${TIMESTAMP}:/backup" \
      amazon/aws-cli --endpoint-url "${BACKUP_S3_ENDPOINT}" s3 cp "${S3_PREFIX}/uploads.tar.gz" /backup/uploads.tar.gz
  fi
else
  BACKUP_DIR="${1:?Usage: ./scripts/restore.sh <backup_dir> | --from-s3 <TIMESTAMP>}"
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
