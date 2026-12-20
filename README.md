# STMS — Sports Tournament Management System

**Organize university sports tournaments end to end: registration, teams, random team formation, venues, knockout brackets, league standings, referees, results, in-app notifications and PDF reports.**

STMS replaces WhatsApp groups, spreadsheets and paper forms with one web platform where universities and their faculties run Knockout and League competitions in Football (11-a-side and 5-a-side), Basketball, Volleyball, Tennis and Table Tennis.

Term project for **CSE232/CSE242 Advanced Software Engineering**, Faculty of Engineering, Ain Shams University — Fall 2026. The implementation follows the team's approved design: use-case scenarios, CRC cards and class diagram (second iteration, 20 entity classes), component diagram and client-object relation diagram ([original materials](docs/original-materials)).

![Home page with the live knockout bracket](docs/screenshots/01-home.png)

## Features

| Area | What users can do |
|---|---|
| Accounts & roles | Sign up, log in, edit profile, change password. Roles (Player, Tournament Organizer, Referee, University Administrator, System Administrator) grant permissions that administrators can edit. Suspended accounts are locked out immediately. |
| Universities | Register universities and faculties, affiliate participants with a faculty, appoint university administrators. |
| Discovery | Browse, search and filter tournaments by sport, university, location, date, format and status — no account needed. |
| Teams | Create a team (creator becomes captain), invite players by email, accept/decline invitations, join through open places, remove members, disband. |
| Registration | Register individually or as a team, with checks for registration period, eligibility (university/faculty), capacity, duplicates and team size (partial teams where allowed). Withdraw while registration is open. |
| Team formation | Organizers form teams **randomly** from approved individual registrants; leftover players are reported. |
| Fixtures & schedule | Knockout brackets (any number of teams, byes handled) and round-robin leagues; automatic scheduling at a venue that never double-books a slot; manual rescheduling with conflict detection. |
| Matches & results | Assign referees; referees start/finish matches and submit results; validated scores; corrections update the bracket or the standings. |
| Standings | League tables with configurable points; knockout winners advance automatically; champion determined at the end. |
| Notifications | In-app inbox for invitations, registrations, schedules, results, announcements (no email/SMS by design). |
| Administration | Platform statistics, user management, role–permission matrix, sports, reports exported as **PDF**. |

Out of scope by agreement with the instructor: skill-based team formation, team availability in scheduling, double elimination, email/SMS, payments, streaming, complaints.

## Technology

| Layer | Stack |
|---|---|
| Frontend | React 19, TypeScript, Vite, React Router, custom design system (CSS variables), lucide icons |
| Backend | Java 21, Spring Boot 3.5 (Web, Security, Data JPA/Hibernate, Validation), JWT (HS256), OpenPDF |
| Database | PostgreSQL 16, schema managed by Flyway migrations |
| Tests | JUnit 5 + AssertJ (domain), Spring Boot Test + MockMvc (API on H2 and PostgreSQL), Vitest + Testing Library, Playwright |
| Delivery | Docker Compose (PostgreSQL + backend + nginx), GitHub Actions CI |

## Architecture

```
Browser (React)  ──►  /api  ──►  Controllers (ApplicationControl)  ──►  Entities (Model)  ──►  PostgreSQL
Participant / Organizer /         AccountController, TournamentController,   User, Tournament, Match,     via the data interfaces
Referee / Administrator screens   ScheduleController, ResultController …     Team, Registration …         UserData, CompetitionData,
                                                                                                          OrganizationData
```

Business rules live in the entity classes, exactly as assigned by the CRC cards (e.g. `Tournament.registerUser()` performs the open/eligible/capacity/duplicate checks, `Match.recordResult()` creates the `Result`, `KnockoutTournament.processResult()` advances the winner). There are no service or repository layers, as required by the project's architecture rules. See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) and [docs/UML_IMPLEMENTATION_MAPPING.md](docs/UML_IMPLEMENTATION_MAPPING.md).

## Quick start

### Option A — Docker (one command)

```bash
cp .env.example .env          # edit passwords and STMS_JWT_SECRET
docker compose up --build
```

Open <http://localhost:8081>. With `STMS_DEMO_DATA=true` you can log in as any demo account below.

### Option B — run locally (Java 21, Node 20+, PostgreSQL 14+)

```bash
# 1. database
createuser -P stms            # password: stms (development only)
createdb -O stms stms

# 2. backend  (http://localhost:8080)
cd backend
STMS_DEMO_DATA=true ./mvnw spring-boot:run      # or: mvn spring-boot:run

# 3. frontend (http://localhost:5173)
cd frontend
npm install
npm run dev
```

Windows (PowerShell) commands and troubleshooting: [docs/INSTALLATION_AND_SETUP.md](docs/INSTALLATION_AND_SETUP.md) and [docs/RUNNING_THE_APPLICATION.md](docs/RUNNING_THE_APPLICATION.md).

### Demo accounts (only when `STMS_DEMO_DATA=true`)

Password for all: `Stms@2026`

| Role | Email |
|---|---|
| Player, captain of Engineering Eagles | `shahid@stms.demo` |
| Player | `omar@stms.demo` |
| Tournament Organizer | `abdelrahman@stms.demo` |
| Referee | `ali@stms.demo` |
| University Administrator (Ain Shams) | `abdelraouf@stms.demo` |
| System Administrator | `sally@stms.demo` |

## Tests

```bash
cd backend && mvn test                  # 63 tests: domain rules + API integration (H2, or PostgreSQL via STMS_TEST_DB_URL)
cd frontend && npm test                 # 10 component/unit tests
cd frontend && npx playwright test      # 12 browser end-to-end tests (needs backend with demo data + `npm run preview`)
```

Latest results: [docs/TEST_REPORT.md](docs/TEST_REPORT.md).

## Screenshots

| Tournament bracket | League standings |
|---|---|
| ![Bracket](docs/screenshots/03-tournament-bracket.png) | ![Standings](docs/screenshots/04-league-standings.png) |
| **Organizer control room** | **Referee match view** |
| ![Organizer](docs/screenshots/09-organizer-manage.png) | ![Referee](docs/screenshots/12-referee-match.png) |
| **Roles & permissions** | **Mobile** |
| ![Roles](docs/screenshots/14-admin-roles.png) | ![Mobile](docs/screenshots/18-mobile-tournament.png) |

## Project structure

```
backend/     Spring Boot API: model (20 entities + data interfaces), control (14 controllers), config, Flyway migrations, tests
frontend/    React app: pages per user group, reusable components, design tokens, unit + e2e tests
database/    Reference schema dump and backup/restore scripts
docs/        All project documentation, screenshots and the original UML/design materials
.github/     CI workflow (backend on PostgreSQL, frontend, Playwright end-to-end)
```

Full annotated tree: [docs/PROJECT_STRUCTURE.md](docs/PROJECT_STRUCTURE.md).

## Documentation

| Document | Contents |
|---|---|
| [Implementation plan](docs/IMPLEMENTATION_PLAN.md) | Analysis, stack, phases, risks |
| [Architecture](docs/ARCHITECTURE.md) · [Decisions](docs/ARCHITECTURE_DECISIONS.md) | Layers, components, request flow, ADRs |
| [Requirements traceability](docs/REQUIREMENTS_TRACEABILITY.md) | Every requirement → use case → class → code → test |
| [UML ↔ implementation](docs/UML_IMPLEMENTATION_MAPPING.md) | Classes, methods, associations, components, deviations |
| [Database design](docs/DATABASE_DESIGN.md) · [API](docs/API_DOCUMENTATION.md) | Schema, ERD, constraints; all 91 endpoints |
| [Design system](docs/DESIGN_SYSTEM.md) | Palette, type, tokens, components, accessibility |
| [Testing strategy](docs/TESTING_STRATEGY.md) · [Test report](docs/TEST_REPORT.md) | What is tested and the actual results |
| [Installation](docs/INSTALLATION_AND_SETUP.md) · [Running](docs/RUNNING_THE_APPLICATION.md) · [Deployment](docs/DEPLOYMENT_GUIDE.md) | Setup on Windows/macOS/Linux, operation, hosting |
| [Additional features](docs/ADDITIONAL_FEATURES.md) · [Progress](docs/PROJECT_PROGRESS.md) · [Publishing on GitHub](docs/GITHUB_PUBLISHING.md) | Extras, checklist, repository setup |

## Contributors

Team 2 — CSE232 Advanced Software Engineering, Fall 2026. Add the team members' names and student IDs here before publishing.

## License

No license has been chosen yet. Until one is added, all rights are reserved by the authors; add a `LICENSE` file (for example MIT) if the team wants others to reuse the code.
