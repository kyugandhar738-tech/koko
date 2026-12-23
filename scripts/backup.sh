#!/usr/bin/env bash
set -euo pipefail
export MSYS_NO_PATHCONV=1

# Daily backup script for LiveMenu PostgreSQL database and uploaded photos.
# Uploads a private copy to DigitalOcean Spaces (SGP1) when DO_SPACES_BUCKET is set.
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

# Off-server copy to DigitalOcean Spaces (SGP1, private ACL)
if [ -n "${DO_SPACES_BUCKET:-}" ]; then
  : "${DO_SPACES_ACCESS_KEY:?DO_SPACES_ACCESS_KEY is required when DO_SPACES_BUCKET is set}"
  : "${DO_SPACES_SECRET_KEY:?DO_SPACES_SECRET_KEY is required when DO_SPACES_BUCKET is set}"
  SPACES_REGION="${DO_SPACES_REGION:-sgp1}"
  SPACES_ENDPOINT="${DO_SPACES_ENDPOINT:-https://sgp1.digitaloceanspaces.com}"
  S3_PREFIX="s3://${DO_SPACES_BUCKET}/${TIMESTAMP}"

  run_aws() {
    if command -v aws >/dev/null 2>&1; then
      AWS_ACCESS_KEY_ID="${DO_SPACES_ACCESS_KEY}" \
      AWS_SECRET_ACCESS_KEY="${DO_SPACES_SECRET_KEY}" \
      AWS_DEFAULT_REGION="${SPACES_REGION}" \
      aws --endpoint-url "${SPACES_ENDPOINT}" "$@"
    else
      docker run --rm \
        -e AWS_ACCESS_KEY_ID="${DO_SPACES_ACCESS_KEY}" \
        -e AWS_SECRET_ACCESS_KEY="${DO_SPACES_SECRET_KEY}" \
        -e AWS_DEFAULT_REGION="${SPACES_REGION}" \
        -v "$(pwd)/${TARGET_DIR#./}:/backup:ro" \
        amazon/aws-cli --endpoint-url "${SPACES_ENDPOINT}" "$@"
    fi
  }

  echo "Uploading private backup to DigitalOcean Spaces (${S3_PREFIX})..."
  if command -v aws >/dev/null 2>&1; then
    run_aws s3 cp "${TARGET_DIR}/db.sql.gz" "${S3_PREFIX}/db.sql.gz" --acl private
    run_aws s3 cp "${TARGET_DIR}/uploads.tar.gz" "${S3_PREFIX}/uploads.tar.gz" --acl private
  else
    run_aws s3 cp /backup/db.sql.gz "${S3_PREFIX}/db.sql.gz" --acl private
    run_aws s3 cp /backup/uploads.tar.gz "${S3_PREFIX}/uploads.tar.gz" --acl private
  fi
fi

# Retain last 14 daily local backups
ls -1dt "${BACKUP_ROOT}"/*/ 2>/dev/null | tail -n +15 | xargs -r rm -rf

echo "Backup complete: ${TARGET_DIR}"
