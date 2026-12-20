# Database Design

* **DBMS:** PostgreSQL 16 (works on 14+). Tests also run on H2 in PostgreSQL mode.
* **Schema owner:** Flyway — `backend/src/main/resources/db/migration/V1__schema.sql` (structure) and `V2__reference_data.sql` (permissions, roles, sports). Hibernate only validates (`ddl-auto=validate`).
* **Reference dump:** `database/schema-reference.sql` (read-only).
* **Normalisation:** 3NF. Derived values (`played`, `points`, places used) are computed, not stored. Notification messages are a multi-valued attribute of User, stored in their own table.

## 1. Entity–relationship diagram

```mermaid
erDiagram
  USERS ||--o{ USER_ROLES : has
  ROLES ||--o{ USER_ROLES : "assigned to"
  ROLES ||--o{ ROLE_PERMISSIONS : grants
  PERMISSIONS ||--o{ ROLE_PERMISSIONS : "granted by"
  USERS ||--o{ USER_NOTIFICATIONS : keeps
  UNIVERSITIES ||--|{ FACULTIES : has
  FACULTIES |o--o{ USERS : "affiliates"
  UNIVERSITIES |o--o{ USERS : "administered by"
  SPORTS ||--o{ TEAMS : "played by"
  USERS |o--o{ TEAMS : captains
  TEAMS ||--o{ TEAM_MEMBERS : has
  USERS ||--o{ TEAM_MEMBERS : "member of"
  TEAMS ||--o{ TEAM_INVITATIONS : issues
  USERS ||--o{ TEAM_INVITATIONS : receives
  USERS ||--o{ TOURNAMENTS : organizes
  SPORTS ||--o{ TOURNAMENTS : "is of"
  UNIVERSITIES ||--o{ TOURNAMENTS : hosts
  FACULTIES |o--o{ TOURNAMENTS : "limits"
  TEAMS |o--o{ TOURNAMENTS : "wins"
  TOURNAMENTS ||--o{ TOURNAMENT_VENUES : uses
  VENUES ||--o{ TOURNAMENT_VENUES : "used by"
  TOURNAMENTS ||--o{ REGISTRATIONS : receives
  USERS |o--o{ REGISTRATIONS : "individual"
  TEAMS |o--o{ REGISTRATIONS : "team"
  TOURNAMENTS ||--o{ ROUNDS : "consists of"
  ROUNDS ||--|{ MATCHES : contains
  TEAMS |o--o{ MATCHES : "plays (first/second)"
  VENUES |o--o{ MATCHES : "hosts"
  MATCHES |o--o{ MATCHES : "feeds winner into"
  MATCHES ||--o{ MATCH_REFEREES : "officiated by"
  USERS ||--o{ MATCH_REFEREES : officiates
  MATCHES ||--o| RESULTS : has
  USERS ||--o{ RESULTS : submits
  TEAMS |o--o{ RESULTS : "winner"
  TOURNAMENTS ||--o{ STANDINGS : "ranks (league)"
  TEAMS ||--o{ STANDINGS : "belongs to"
  USERS ||--o{ REPORTS : generates
  REPORTS ||--|{ REPORT_TOURNAMENTS : covers
  TOURNAMENTS ||--o{ REPORT_TOURNAMENTS : "covered by"
```

## 2. Tables

| Table | Primary key | Main columns | Foreign keys (on delete) | Other constraints / indexes |
|---|---|---|---|---|
| permissions | permission_id | name, description | — | name UNIQUE |
| roles | role_id | name, description | — | name UNIQUE |
| role_permissions | (role_id, permission_id) | — | roles CASCADE, permissions CASCADE | — |
| universities | university_id | name, location | — | name UNIQUE |
| faculties | faculty_id | name | university_id → universities CASCADE | UNIQUE(university_id, name) |
| sports | sport_id | name, team_size, rules | — | name UNIQUE; team_size 1–30 |
| venues | venue_id | name, location, venue_type, is_available, version | — | — |
| users | user_id | full_name, email, password_hash, account_status, unread_notifications, version | affiliated_faculty_id → faculties SET NULL; administered_university_id → universities SET NULL | email UNIQUE; status ∈ {ACTIVE, SUSPENDED}; index on faculty |
| user_notifications | (user_id, position) | message | users CASCADE | — |
| user_roles | (user_id, role_id) | — | users CASCADE, roles | — |
| teams | team_id | name, open_places, formed_automatically, version | sport_id → sports; captain_id → users SET NULL | open_places ≥ 0; index on sport |
| team_members | (team_id, user_id) | — | teams CASCADE, users CASCADE | index on user |
| team_invitations | invitation_id | sent_at, status | team_id CASCADE, invited_user_id CASCADE | status ∈ {PENDING, ACCEPTED, DECLINED} |
| tournaments | tournament_id | format, name, description, 4 dates, rules, max_participants, allows_open_places, status, points_for_* (league), version | organizer_id, sport_id, host_university_id (NOT NULL); limited_to_faculty_id, champion_team_id (nullable) | format ∈ {KNOCKOUT, LEAGUE}; status CHECK; max 2–128; `ck_tournament_dates` (close ≥ open, start ≥ close, end ≥ start); indexes on status, organizer |
| tournament_venues | (tournament_id, venue_id) | — | tournaments CASCADE, venues | — |
| registrations | registration_id | registration_type, registration_date, status | tournament_id CASCADE; user_id; team_id | `ck_registration_kind`: INDIVIDUAL ⇒ user only, TEAM ⇒ team only; indexes on tournament, user, team |
| rounds | round_id | round_number, name | tournament_id CASCADE | UNIQUE(tournament_id, round_number) |
| matches | match_id | position, match_date, start_time, end_time, status, version | round_id CASCADE; first/second_team_id; venue_id; next_match_id → matches SET NULL | `ck_match_time` end > start; `ck_match_teams` teams differ; index (venue_id, match_date) for conflict checks |
| match_referees | (match_id, referee_id) | — | matches CASCADE, users | index on referee |
| results | result_id | first_team_score, second_team_score, submitted_at | match_id UNIQUE CASCADE; submitted_by_id; winner_team_id | scores 0–999 |
| standings | standing_id | wins, draws, losses, standing_rank | league_id → tournaments CASCADE; team_id | UNIQUE(league_id, team_id); counts ≥ 0 |
| reports | report_id | title, generated_at, content | generated_by_id | — |
| report_tournaments | (report_id, tournament_id) | — | reports CASCADE, tournaments CASCADE | — |

## 3. Inheritance

* `tournaments.format` = `KNOCKOUT` → `KnockoutTournament`, `LEAGUE` → `LeagueTournament`. The points columns are used only by leagues.
* `registrations.registration_type` = `INDIVIDUAL` / `TEAM`, enforced by `ck_registration_kind`.

## 4. Integrity, transactions and concurrency

* Every request runs in one transaction; a failing rule rolls back everything (e.g. a result that fails validation never leaves a half-updated bracket).
* **Capacity and duplicates:** the tournament row is locked (`SELECT … FOR UPDATE`) while a registration is checked and inserted.
* **Venue conflicts:** the venue row is locked while a match is scheduled; `Venue.isSlotFree()` then checks every match at that venue.
* **Lost updates:** `version` columns give optimistic locking; a conflict returns HTTP 409.
* **Deletion of referenced records:** compositions cascade (university → faculties, tournament → rounds → matches → results). Other references are protected: sports, venues, universities, teams and faculties in use cannot be deleted (409 with an explanation); venues can be marked unavailable instead.

## 5. Reference data and sample accounts

`V2__reference_data.sql` inserts 16 permissions, 5 roles (with their permissions, see the role matrix in the app) and 8 sports. **No accounts are created by migrations.** The first System Administrator is created from `STMS_ADMIN_EMAIL`/`STMS_ADMIN_PASSWORD`; demo accounts are created only with `STMS_DEMO_DATA=true` (see README).

## 6. Configuration

| Variable | Default (development) |
|---|---|
| `STMS_DB_URL` | `jdbc:postgresql://localhost:5432/stms` |
| `STMS_DB_USER` / `STMS_DB_PASSWORD` | `stms` / `stms` |
| `STMS_DB_POOL_SIZE` | 10 |

Create the database once:

```bash
# Linux/macOS (as a PostgreSQL superuser)
psql -U postgres -c "CREATE ROLE stms LOGIN PASSWORD 'stms';"
psql -U postgres -c "CREATE DATABASE stms OWNER stms;"
```

Windows: run the same two commands in *SQL Shell (psql)* or with `"C:\Program Files\PostgreSQL\16\bin\psql.exe" -U postgres -c "…"`.

## 7. Backup and restore

```bash
./database/backup.sh                          # writes stms-backup-YYYYMMDD-HHMMSS.dump
dropdb stms && createdb -O stms stms          # only to restore over an existing database
./database/restore.sh stms-backup-….dump
```

Windows: `.\database\backup.ps1`, then `pg_restore --no-owner -d stms file.dump`. The round trip was verified during delivery. With Docker: `docker compose exec db pg_dump -U stms -Fc stms > backup.dump`.
