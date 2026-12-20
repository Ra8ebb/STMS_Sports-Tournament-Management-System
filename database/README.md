# database/

The schema itself is **owned by Flyway migrations** in
`backend/src/main/resources/db/migration` and is created automatically when the backend starts:

| Migration | Contents |
|---|---|
| `V1__schema.sql` | 23 tables for the 20 entity classes (single-table inheritance for Tournament and Registration) plus join tables, keys, constraints and indexes |
| `V2__reference_data.sql` | 16 permissions, 5 roles with their permissions, 8 supported sports |

Files in this folder:

| File | Purpose |
|---|---|
| `schema-reference.sql` | Read-only `pg_dump --schema-only` of a migrated database, for reading and reviewing. Do not run it; let Flyway create the schema. |
| `backup.sh` / `backup.ps1` | Back up the database to a compressed dump (Linux/macOS / Windows). |
| `restore.sh` | Restore a dump into an empty database. |

Design, ERD and constraints: [../docs/DATABASE_DESIGN.md](../docs/DATABASE_DESIGN.md).
