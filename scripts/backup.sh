#!/usr/bin/env bash
set -euo pipefail
export MSYS_NO_PATHCONV=1

# Daily backup script for LiveMenu PostgreSQL database and uploaded photos.
# Uploads a copy to an S3-compatible private bucket (e.g. Oracle Object Storage)
# when BACKUP_S3_BUCKET is set.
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

# Off-server copy to Oracle Object Storage (S3-compatible, private bucket)
if [ -n "${BACKUP_S3_BUCKET:-}" ]; then
  : "${BACKUP_S3_ENDPOINT:?BACKUP_S3_ENDPOINT is required when BACKUP_S3_BUCKET is set}"
  : "${BACKUP_S3_REGION:?BACKUP_S3_REGION is required when BACKUP_S3_BUCKET is set}"
  : "${BACKUP_S3_ACCESS_KEY:?BACKUP_S3_ACCESS_KEY is required when BACKUP_S3_BUCKET is set}"
  : "${BACKUP_S3_SECRET_KEY:?BACKUP_S3_SECRET_KEY is required when BACKUP_S3_BUCKET is set}"
  S3_PREFIX="s3://${BACKUP_S3_BUCKET}/${TIMESTAMP}"

  echo "Uploading backup to S3-compatible storage (${S3_PREFIX})..."
  if command -v aws >/dev/null 2>&1; then
    AWS_ACCESS_KEY_ID="${BACKUP_S3_ACCESS_KEY}" \
    AWS_SECRET_ACCESS_KEY="${BACKUP_S3_SECRET_KEY}" \
    AWS_DEFAULT_REGION="${BACKUP_S3_REGION}" \
    aws --endpoint-url "${BACKUP_S3_ENDPOINT}" s3 cp "${TARGET_DIR}/db.sql.gz" "${S3_PREFIX}/db.sql.gz"
    AWS_ACCESS_KEY_ID="${BACKUP_S3_ACCESS_KEY}" \
    AWS_SECRET_ACCESS_KEY="${BACKUP_S3_SECRET_KEY}" \
    AWS_DEFAULT_REGION="${BACKUP_S3_REGION}" \
    aws --endpoint-url "${BACKUP_S3_ENDPOINT}" s3 cp "${TARGET_DIR}/uploads.tar.gz" "${S3_PREFIX}/uploads.tar.gz"
  else
    docker run --rm \
      -e AWS_ACCESS_KEY_ID="${BACKUP_S3_ACCESS_KEY}" \
      -e AWS_SECRET_ACCESS_KEY="${BACKUP_S3_SECRET_KEY}" \
      -e AWS_DEFAULT_REGION="${BACKUP_S3_REGION}" \
      -v "$(pwd)/${TARGET_DIR#./}:/backup:ro" \
      amazon/aws-cli --endpoint-url "${BACKUP_S3_ENDPOINT}" s3 cp /backup/db.sql.gz "${S3_PREFIX}/db.sql.gz"
    docker run --rm \
      -e AWS_ACCESS_KEY_ID="${BACKUP_S3_ACCESS_KEY}" \
      -e AWS_SECRET_ACCESS_KEY="${BACKUP_S3_SECRET_KEY}" \
      -e AWS_DEFAULT_REGION="${BACKUP_S3_REGION}" \
      -v "$(pwd)/${TARGET_DIR#./}:/backup:ro" \
      amazon/aws-cli --endpoint-url "${BACKUP_S3_ENDPOINT}" s3 cp /backup/uploads.tar.gz "${S3_PREFIX}/uploads.tar.gz"
  fi
fi

# Retain last 14 daily local backups
ls -1dt "${BACKUP_ROOT}"/*/ 2>/dev/null | tail -n +15 | xargs -r rm -rf

echo "Backup complete: ${TARGET_DIR}"
