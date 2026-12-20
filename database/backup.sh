#!/usr/bin/env bash
# Backs up the STMS PostgreSQL database to a compressed custom-format dump.
# Usage: ./database/backup.sh [output-file]
# Connection settings come from the standard PostgreSQL variables (PGHOST, PGPORT, PGUSER,
# PGPASSWORD, PGDATABASE); defaults match the local development setup.
set -euo pipefail
export PGHOST="${PGHOST:-localhost}" PGPORT="${PGPORT:-5432}" PGUSER="${PGUSER:-stms}" PGDATABASE="${PGDATABASE:-stms}"
OUT="${1:-stms-backup-$(date +%Y%m%d-%H%M%S).dump}"
pg_dump --format=custom --no-owner --file="$OUT"
echo "Backup written to $OUT"
