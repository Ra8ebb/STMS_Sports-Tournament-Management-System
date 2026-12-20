# REST API

Base path `/api`. JSON in and out. Dates `YYYY-MM-DD`, times `HH:MM`, timestamps ISO-8601.

## Authentication

1. `POST /api/auth/login` (or `/api/auth/register`) returns `{ token, expiresIn, user }`.
2. Send `Authorization: Bearer <token>` on every other call. Tokens last 8 hours (`STMS_JWT_LIFETIME_HOURS`).
3. **Public** (no token): register, login, `GET /api/tournaments`, `/api/tournaments/{id}`, `/rounds`, `/standings`, `/participants`, `GET /api/matches/{id}`, `/api/sports`, `/api/universities`, `/actuator/health`.

Each protected endpoint below lists the permission it needs (see the role–permission matrix in V2 migration / *Roles & permissions* page) and any ownership rule.

## Errors

Every error uses one shape:

```json
{ "timestamp": "2026-12-17T13:30:12Z", "status": 409, "error": "Conflict",
  "message": "The tournament is full (4 participants).", "path": "/api/tournaments/1/registrations/individual",
  "fieldErrors": {} }
```

| Status | Meaning |
|---|---|
| 400 | Malformed JSON, wrong type in a path/query parameter |
| 401 | Not logged in, invalid or expired token, wrong credentials |
| 403 | Missing permission, not the owner, suspended account |
| 404 | Unknown id |
| 409 | Business rule conflict (registration closed, duplicate, full, venue conflict, already answered, …) or concurrent modification |
| 422 | Invalid values (validation annotations or domain validation); `fieldErrors` names the fields |
| 500 | Unexpected error (logged; no internal details returned) |

## Endpoints (91)

### AccountManagement — AccountControl

| Method | Path | Who | Description |
|---|---|---|---|
| POST | `/auth/register` | public | `{fullName, email, password}` → 201 AuthResponse. Player role. |
| POST | `/auth/login` | public | `{email, password}` → AuthResponse; 401 wrong credentials; 403 suspended |
| GET | `/account/me` | user | Current user with roles, permissions, faculty, unread count |
| PUT | `/account/profile` | user | `{fullName, email}` (email unique) |
| PUT | `/account/password` | user | `{oldPassword, newPassword}` |
| GET | `/users?q=&limit=` | MANAGE_USERS | Search users |
| GET | `/users/lookup?email=` | user | Find a user by email (invitations) |
| GET | `/users/referees` | MANAGE_TOURNAMENTS | Active users with the Referee role |
| PUT | `/users/{id}/status` | MANAGE_USERS | `{status: ACTIVE\|SUSPENDED}` (not yourself) |
| POST / DELETE | `/users/{id}/roles/{roleId}` | MANAGE_USERS | Assign / remove a role (≥1 role kept) |
| GET | `/roles` | user | Roles with permissions |
| GET | `/permissions` | MANAGE_ROLES | All permissions |
| POST / DELETE | `/roles/{roleId}/permissions/{permissionId}` | MANAGE_ROLES | Grant / revoke |
| GET | `/notifications` | user | `{unread, notifications[{receivedAt, category, message, unread}]}` |
| POST | `/notifications/read` | user | Mark all as read |

### Administration — AdministrationControl

| Method | Path | Who | Description |
|---|---|---|---|
| GET | `/universities` | public | Universities with faculties and administrators |
| GET | `/universities/{id}` | user | One university |
| POST | `/universities` | MANAGE_UNIVERSITIES | `{name, location, firstFaculty?}` |
| PUT | `/universities/{id}` | global or own admin | `{name, location}` |
| DELETE | `/universities/{id}` | MANAGE_UNIVERSITIES | 409 if it hosts tournaments |
| POST | `/universities/{id}/faculties` | global or own admin | `{name}` |
| PUT / DELETE | `/universities/{id}/faculties/{facultyId}` | global or own admin | Rename / remove (409 if tournaments are limited to it) |
| GET | `/universities/{id}/members` | global or own admin | Affiliated participants |
| POST | `/universities/{id}/affiliations` | global or own admin | `{facultyId, email}` |
| DELETE | `/universities/{id}/affiliations/{userId}` | global or own admin | Remove affiliation |
| POST | `/universities/{id}/administrators` | global or own admin | `{email}` (assigns the role) |
| DELETE | `/universities/{id}/administrators/{userId}` | global or own admin | |
| GET | `/sports` | public | Sports |
| POST / PUT / DELETE | `/sports`, `/sports/{id}` | MANAGE_SPORTS | `{name, teamSize 1–30, rules}`; team size locked once used |
| GET | `/admin/statistics` | VIEW_STATISTICS | Counts by status |
| GET | `/reports`, `/reports/{id}` | GENERATE_REPORTS | Reports |
| POST | `/reports` | GENERATE_REPORTS | `{title, tournamentIds[]}` → report with collected statistics |
| GET | `/reports/{id}/pdf` | GENERATE_REPORTS | `application/pdf` attachment |

### TournamentManagement — TournamentControl

| Method | Path | Who | Description |
|---|---|---|---|
| GET | `/tournaments?q=&sport=&location=&date=&university=&facultyId=&format=&status=&page=&size=` | public | Paged search. `status`: empty (hides cancelled), `OPEN`, `ALL`, or a TournamentStatus |
| GET | `/tournaments/{id}` | public | Details + viewer state (registered, canManage) |
| GET | `/tournaments/{id}/participants` | public | Approved teams |
| GET | `/tournaments/managed` | MANAGE_TOURNAMENTS | Tournaments organized by the user (all with MANAGE_ALL_TOURNAMENTS) |
| POST | `/tournaments` | CREATE_TOURNAMENT | `{name, description, format, sportId, universityId, facultyId?, registrationOpenDate, registrationCloseDate, startDate, endDate, rules, maxParticipants, allowsOpenPlaces, pointsForWin?, pointsForDraw?, pointsForLoss?}` |
| PUT | `/tournaments/{id}` | organizer | Same body; format/sport/host/faculty immutable; only before fixtures |
| POST | `/tournaments/{id}/close-registration` · `/reopen-registration` · `/cancel` | organizer | Status changes (registered players notified) |
| POST | `/tournaments/{id}/announce` | organizer | `{message}` to all registered players |
| POST / DELETE | `/tournaments/{id}/venues/{venueId}` | organizer | Venues used by the tournament |
| POST | `/tournaments/{id}/registrations/individual` | REGISTER_FOR_TOURNAMENT | 201; 409 not open / not eligible / full / already registered |
| POST | `/tournaments/{id}/registrations/team` | captain | `{teamId}`; 409 with the failing rule |
| GET | `/tournaments/{id}/registrations` | organizer | All registrations |
| POST | `/tournaments/{id}/registrations/approve-all` | organizer | Approve every pending registration |
| GET | `/registrations/mine` | user | Own and own teams' registrations |
| POST | `/registrations/{id}/approve` · `/reject` | organizer | Before fixtures |
| POST | `/registrations/{id}/withdraw` | registrant / captain | While registration is open |
| GET | `/tournaments/{id}/team-formation` | organizer | Approved individuals without a team |
| POST | `/tournaments/{id}/team-formation` | organizer | Random formation → `{formedTeams, unplacedPlayers}` |

### TeamManagement — TeamControl

| Method | Path | Who | Description |
|---|---|---|---|
| GET | `/teams/mine` · `/teams/open?sportId=` · `/teams/{id}` | user | Lists and details |
| POST | `/teams` | MANAGE_TEAMS | `{name, sportId}` – creator becomes captain |
| PUT | `/teams/{id}/open-places` | captain | `{openPlaces}` |
| POST | `/teams/{id}/invitations` | captain | `{email}` – invited user notified |
| GET | `/invitations/mine` | user | |
| POST | `/invitations/{id}/accept` · `/decline` | invited user | |
| POST | `/teams/{id}/join` | MANAGE_TEAMS | Join through an open place |
| DELETE | `/teams/{id}/members/{userId}` | captain or the member | Remove / leave |
| DELETE | `/teams/{id}` | captain | Disband (409 if it has registrations or matches) |

### Scheduling — SchedulingControl

| Method | Path | Who | Description |
|---|---|---|---|
| GET | `/venues` | user | Venues |
| POST / PUT / DELETE | `/venues`, `/venues/{id}` | MANAGE_VENUES | `{name, location, venueType, available?}`; delete refused when used |
| PUT | `/venues/{id}/availability` | MANAGE_VENUES | `{available}` |
| GET | `/tournaments/{id}/rounds` | public | Rounds with matches (bracket / matchdays) |
| POST | `/tournaments/{id}/fixtures` | organizer | Generate fixtures (Knockout or League) |
| POST | `/tournaments/{id}/schedule` | organizer | `{venueId, startDate}` – schedules unscheduled matches without venue conflicts |

### MatchManagement — MatchControl

| Method | Path | Who | Description |
|---|---|---|---|
| GET | `/matches/{id}` | public | Match details |
| GET | `/matches/assigned` | user | Matches the user officiates |
| GET | `/matches/mine` | user | Matches of the user's teams |
| PUT | `/matches/{id}/schedule` | organizer | `{venueId, date, startTime, endTime}`; 409 on venue conflict |
| PUT | `/matches/{id}/status` | assigned referee (UPDATE_MATCH_STATUS) or organizer | `{status}` SCHEDULED→IN_PROGRESS→FINISHED, CANCELLED (league only) |
| POST | `/matches/{id}/referees` | organizer | `{userId}` (must hold the Referee role) |
| DELETE | `/matches/{id}/referees/{userId}` | organizer | Before a result exists |
| POST | `/matches/{id}/result` | assigned referee (SUBMIT_RESULTS) | `{firstTeamScore, secondTeamScore}`; 409 not finished / not referee; 422 invalid |
| PUT | `/matches/{id}/result` | referee or organizer (CORRECT_RESULTS) | Correct; 409 when the next knockout match already has a result |
| GET | `/tournaments/{id}/standings` | public | League table (empty list for knockout) |

## Example session (curl)

```bash
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"ali@stms.demo","password":"Stms@2026"}' | jq -r .token)
curl -s localhost:8080/api/matches/assigned -H "Authorization: Bearer $TOKEN" | jq '.[] | {id, label, status}'
curl -s localhost:8080/api/notifications -H "Authorization: Bearer $TOKEN" | jq .unread
```
