# Architecture

## 1. Layers (component diagram → code)

```mermaid
flowchart LR
  subgraph Presentation["Presentation (React SPA)"]
    P[ParticipantInterface]
    O[OrganizerInterface]
    R[RefereeInterface]
    A[AdministratorInterface]
  end
  subgraph Control["ApplicationControl (Spring controllers)"]
    AC[AccountControl]
    ADC[AdministrationControl]
    TC[TournamentControl]
    TMC[TeamControl]
    SC[SchedulingControl]
    MC[MatchControl]
  end
  subgraph Model["Model (entities + data interfaces)"]
    UM[UserModel / UserData]
    CM[CompetitionModel / CompetitionData]
    OM[OrganizationModel / OrganizationData]
  end
  DB[(STMSDatabase<br/>PostgreSQL)]
  P --> AC & TC & TMC & MC
  O --> AC & TC & SC & MC
  R --> AC & MC
  A --> AC & ADC
  AC --> UM
  ADC --> OM & CM & UM
  TC --> CM & UM
  TMC --> CM & UM
  SC --> OM & CM & UM
  MC --> CM & UM
  UM & CM & OM -->|DataStore: JPA| DB
```

Every dependency points right, as in the diagram. There are no service or repository layers (project rule).

| Diagram element | Code |
|---|---|
| ParticipantInterface | `frontend/src/pages/{HomePage,TournamentsPage,TournamentPage,AuthPages,ParticipantPages,TeamPages,MatchPage}.tsx` |
| OrganizerInterface | `frontend/src/pages/OrganizerPages.tsx` (+ `MatchPage` management panels) |
| RefereeInterface | `OfficiatePage` in `OrganizerPages.tsx` + `MatchPage` status/result panels |
| AdministratorInterface | `frontend/src/pages/AdminPages.tsx` |
| AccountControl | `control/account/AccountController`, `NotificationController` |
| AdministrationControl | `control/administration/UniversityController`, `SportController`, `ReportController` |
| TournamentControl | `control/tournament/TournamentController`, `RegistrationController`, `TeamFormationController` |
| TeamControl | `control/team/TeamController` |
| SchedulingControl | `control/scheduling/VenueController`, `ScheduleController` |
| MatchControl | `control/match/MatchController`, `ResultController`, `StandingController` |
| UserModel → UserData | `model/user/*` (User, Role, Permission, `UserData`, `JpaUserData`) |
| CompetitionModel → CompetitionData | `model/competition/*` (14 classes, `CompetitionData`, `JpaCompetitionData`) |
| OrganizationModel → OrganizationData | `model/organization/*` (University, Faculty, Sport, Venue, `OrganizationData`, `JpaOrganizationData`) |
| STMSDatabase → DataStore | PostgreSQL through JPA/Hibernate; schema by Flyway |
| STMSApplication (client-object diagram) | `com.stms.STMSApplication` |

## 2. Request flow example — Submit Match Result

```mermaid
sequenceDiagram
  actor Referee
  participant UI as RefereeInterface (MatchPage)
  participant RC as ResultController
  participant UD as UserData
  participant CD as CompetitionData
  participant M as Match
  participant Res as Result
  participant Rd as Round
  participant T as KnockoutTournament
  Referee->>UI: enter 3 – 1, Submit result
  UI->>RC: POST /api/matches/{id}/result
  RC->>UD: load User, hasPermission(SUBMIT_RESULTS)
  RC->>CD: findMatch(id)
  RC->>M: recordResult(referee, 3, 1)
  M->>Res: «create», validateScores(), determineWinner()
  M->>M: notifyTeams("Result · …")
  M->>Rd: reportFinishedMatch(match)
  Rd->>T: processResult(match)
  T->>Rd: advanceWinner(match)
  Rd->>M: passWinnerToNext() → next.acceptTeam(winner)
  T->>T: checkFinalAndSetChampion()
  RC->>CD: saveTournament (flush in one transaction)
  RC-->>UI: 200 MatchView
  UI-->>Referee: "Result recorded. Both teams have been notified."
```

The same chain implements CRC "acting out" §7 of the second-iteration description.

## 3. Cross-cutting concerns

| Concern | Implementation |
|---|---|
| Transactions | `@Transactional` on each controller: one request = one transaction; any exception rolls back everything. |
| Validation | Bean Validation on request records (format, required, ranges) + domain validation in entities (business rules). |
| Errors | `ApiExceptionHandler` maps `DomainException` (422 invalid / 409 conflict), `NotFoundException` (404), `ForbiddenException` (403), authentication (401), malformed input (400), lock conflicts (409), unexpected (500, logged, no stack trace to clients) into `{timestamp,status,error,message,path,fieldErrors}`. |
| Security | Spring Security resource server (JWT HS256), BCrypt (cost 10), stateless sessions, permission checks via `User.hasPermission`, ownership checks per resource. |
| Concurrency | Pessimistic locks on tournament/venue for registration and scheduling; `@Version` optimistic locks on mutable aggregates. |
| Persistence | Hibernate `ddl-auto=validate`, Flyway migrations, `open-in-view=false`, batch fetching. |
| Notifications | Entity methods call `User.receiveNotification()` at the moment the event happens (in the same transaction). |
| Observability | Spring Boot Actuator `/actuator/health`; structured log on unexpected errors. |

## 4. Frontend structure

* `api/` — typed client (`client.ts`) and DTO types mirroring `Views.java`.
* `auth/AuthContext` — current user, permissions (`can()`), login/logout, token refresh of the unread counter.
* `components/` — design-system primitives (`ui.tsx`), sport components (`sport.tsx`: Scoreline, MatchRow, Bracket, StandingsTable, TournamentList), dialogs/toasts/confirmations (`Feedback.tsx`), app shell (`Layout.tsx` with role-aware navigation and `RequireAuth`).
* `hooks/` — `useApi` (load/reload/error) and `useAction` (mutations with busy state, toasts and field errors).
* `pages/` — screens grouped by presentation component.
* Every visible action calls the API; there is no mock data in the application.

## 5. Deployment view

```
             ┌────────────────── docker compose ──────────────────┐
Browser ───► │ frontend (nginx :80) ──/api──► backend (:8080) ──► db (PostgreSQL :5432) │
             └────────────────────────────────────────────────────┘
```

See DEPLOYMENT_GUIDE.md for cloud hosting.
