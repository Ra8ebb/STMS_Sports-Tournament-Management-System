# Project Structure

A guide for a second-year student who needs to find and change things. Type column: **S** source code, **C** configuration, **D** documentation, **T** tests, **B** build/deployment.

```
stms/
├── README.md                         D  Start here: what STMS is, quick start, demo accounts
├── .env.example                      C  Template of all environment variables (copy to .env; never commit .env)
├── .gitignore                        C  Keeps build output, dependencies and secrets out of Git
├── docker-compose.yml                B  PostgreSQL + backend + frontend in one command
├── .github/workflows/ci.yml          B  GitHub Actions: backend tests on PostgreSQL, frontend checks, Playwright
│
├── backend/                             Spring Boot REST API (Java 21)
│   ├── pom.xml                       B  Maven dependencies and build
│   ├── mvnw, mvnw.cmd, .mvn/         B  Maven wrapper (no Maven installation needed)
│   ├── Dockerfile                    B  Two-stage image (build with Maven, run on a JRE)
│   └── src/
│       ├── main/java/com/stms/
│       │   ├── STMSApplication.java  S  Application object (client-object diagram) – starts everything
│       │   ├── model/                S  MODEL subsystem: the 20 entity classes of the class diagram
│       │   │   ├── DomainException   S  Business-rule violation (→ HTTP 409/422)
│       │   │   ├── user/             S  UserModel: User, Role, Permission, AccountStatus,
│       │   │   │                        UserData (provided interface) + JpaUserData (implementation)
│       │   │   ├── organization/     S  OrganizationModel: University, Faculty, Sport, Venue,
│       │   │   │                        OrganizationData + JpaOrganizationData
│       │   │   └── competition/      S  CompetitionModel: Tournament (+Knockout/League), Round, Match,
│       │   │                            Result, Standing, Team, TeamInvitation, Registration
│       │   │                            (+Individual/Team), Report, 5 enums,
│       │   │                            CompetitionData + JpaCompetitionData
│       │   ├── control/              S  APPLICATIONCONTROL subsystem: one package per control component
│       │   │   ├── account/          S  AccountControl: AccountController, NotificationController
│       │   │   ├── administration/   S  AdministrationControl: University-, Sport-, ReportController
│       │   │   ├── tournament/       S  TournamentControl: Tournament-, Registration-, TeamFormationController
│       │   │   ├── team/             S  TeamControl: TeamController
│       │   │   ├── scheduling/       S  SchedulingControl: VenueController, ScheduleController
│       │   │   ├── match/            S  MatchControl: Match-, Result-, StandingController
│       │   │   └── support/          S  Shared control helpers: Views (JSON DTOs), CurrentUser
│       │   │                            (permission checks), Permissions (names), ApiExceptionHandler,
│       │   │                            NotFound/ForbiddenException
│       │   └── config/               S  SecurityConfig (JWT, CORS), TokenIssuer, AdminBootstrap
│       │                                (first admin), DemoDataSeeder (scenario demo data)
│       ├── main/resources/
│       │   ├── application.yml       C  All settings, each overridable by an environment variable
│       │   └── db/migration/         S  Flyway SQL: V1 schema, V2 roles/permissions/sports
│       └── test/                     T  JUnit tests
│           ├── java/com/stms/model/  T  Domain unit tests (no Spring, no DB) + Fixture builder
│           ├── java/com/stms/api/    T  HTTP-level integration tests with MockMvc
│           └── resources/application-test.yml  C  Test DB (H2 default, PostgreSQL via env vars)
│
├── frontend/                            React + TypeScript single-page application
│   ├── package.json, package-lock.json  B  Dependencies and scripts (dev, build, test, test:e2e)
│   ├── vite.config.ts                C  Dev server, /api proxy, Vitest settings
│   ├── tsconfig.json                 C  TypeScript strict settings
│   ├── index.html, public/           S  HTML shell, favicon
│   ├── nginx.conf, Dockerfile        B  Production web server (static files + /api proxy + security headers)
│   ├── playwright.config.ts          C  End-to-end test settings (desktop + mobile)
│   ├── e2e/                          T  Playwright browser tests of complete workflows
│   ├── scripts/screenshots.mjs       T  Captures screenshots of 20 pages for visual review
│   └── src/
│       ├── main.tsx, App.tsx         S  Entry point; routes grouped by the 4 presentation components
│       ├── api/                      S  client.ts (fetch + token + errors), types.ts (DTO types)
│       ├── auth/AuthContext.tsx      S  Logged-in user, permissions, login/logout
│       ├── hooks/                    S  useApi (loading data), useAction (buttons that change data)
│       ├── components/               S  Design-system parts (ui.tsx), sport parts (sport.tsx: Scoreline,
│       │                                Bracket, StandingsTable…), Feedback.tsx (dialogs, toasts,
│       │                                confirmations), Layout.tsx (shell, navigation, route guard)
│       ├── pages/                    S  Screens: Home, Tournaments, Tournament, Match, Auth, Participant,
│       │                                Team, Organizer (incl. Referee), Admin
│       ├── lib/format.ts             S  Date/time/label formatting
│       ├── styles/                   S  tokens.css (design tokens), app.css (component styles)
│       └── **/*.test.ts(x), test/    T  Vitest unit/component tests and setup
│
├── database/                            Database operations
│   ├── README.md                     D  How the schema is managed
│   ├── schema-reference.sql          D  pg_dump of the migrated schema (read-only reference)
│   └── backup.sh, backup.ps1, restore.sh  B  Backup/restore scripts
│
└── docs/                                Documentation
    ├── IMPLEMENTATION_PLAN.md        D  Analysis, stack, phases, risks and ambiguities
    ├── ARCHITECTURE.md               D  Layers, component mapping, request flow, cross-cutting concerns
    ├── ARCHITECTURE_DECISIONS.md     D  12 decision records
    ├── REQUIREMENTS_TRACEABILITY.md  D  Requirement → scenario → CRC → class → code → table → test
    ├── UML_IMPLEMENTATION_MAPPING.md D  Diagrams ↔ code, additions and justified deviations
    ├── DATABASE_DESIGN.md            D  ERD, tables, constraints, concurrency, backup
    ├── API_DOCUMENTATION.md          D  All 91 endpoints, auth, error format
    ├── DESIGN_SYSTEM.md              D  Palette, typography, components, accessibility
    ├── TESTING_STRATEGY.md           D  Test levels, edge cases, how to run
    ├── TEST_REPORT.md                D  Actual results of the delivery run
    ├── INSTALLATION_AND_SETUP.md     D  New-laptop setup (Windows/macOS/Linux)
    ├── RUNNING_THE_APPLICATION.md    D  Start/stop, URLs, demo walkthrough, troubleshooting
    ├── DEPLOYMENT_GUIDE.md           D  Hosting options and production checklist
    ├── ADDITIONAL_FEATURES.md        D  Extras beyond the requirements
    ├── PROJECT_PROGRESS.md           D  Phase checklist and final verification checklist
    ├── GITHUB_PUBLISHING.md          D  Repository name, description, topics, first push
    ├── PROJECT_STRUCTURE.md          D  This file
    ├── screenshots/                  D  20 screenshots used by the README and for review
    └── original-materials/           D  The supplied course and team materials, unmodified
                                         (UML .drawio files + PDFs, project overview, instructor requirements)
```

## Where to change things

| I want to… | Edit |
|---|---|
| Change a business rule (e.g. eligibility) | the entity method in `backend/.../model/...` (e.g. `Tournament.isEligible`) and its unit test |
| Add an API endpoint | the controller of the matching control component + a record in `Views` if a new response shape is needed |
| Add a database column | a new migration `V3__….sql` + the entity field (never edit V1/V2) |
| Change colours or fonts | `frontend/src/styles/tokens.css` |
| Add a page | a component in `frontend/src/pages/`, a route in `App.tsx`, a navigation item in `Layout.tsx` |
| Give a role a new right | the *Roles & permissions* page, or a migration for the default |
