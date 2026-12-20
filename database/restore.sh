#!/usr/bin/env bash
# Restores an STMS backup made by backup.sh into an EMPTY database.
# Usage: ./database/restore.sh stms-backup-YYYYMMDD-HHMMSS.dump
# Stop the backend first. To restore over existing data, recreate the database:
#   dropdb stms && createdb -O stms stms
set -euo pipefail
if [ $# -ne 1 ]; then echo "Usage: $0 <backup-file>"; exit 1; fi
export PGHOST="${PGHOST:-localhost}" PGPORT="${PGPORT:-5432}" PGUSER="${PGUSER:-stms}" PGDATABASE="${PGDATABASE:-stms}"
pg_restore --no-owner --exit-on-error --dbname="$PGDATABASE" "$1"
echo "Restored $1 into $PGDATABASE"
