# Implementation Plan

## 1. Materials analysed

| Source | Authority (prompt §2.1) | Used for |
|---|---|---|
| `Term_Project_Requirements_CSE232.pdf` (instructor) | 1 – mandatory | Object-oriented implementation that must "function correctly"; any language/framework allowed; the document sections (use cases, CRC, class, client-object, component diagrams) define the design artefacts the code must honour. |
| `STMS_Project_Overview.txt` (team brief) | 2 – scope | Actors, 15 functional groups, 14-step workflow, two formats only, out-of-scope list, naming rules, and the architecture rule **"Actor → Interface → Controller → Database. No Service or Repository layers."** |
| `STMS_Use_Case_Scenarios.pdf` | 2 | 31-step normal scenario, 13 exception steps, notification list, people in the demo data. |
| `02_CRC_Second_Iteration` + `04_Class_Diagram_Second_Iteration` | 3 – final design | 20 entity classes, 92 methods, 27 associations + 5 compositions, 6 enumerations. |
| `05_Component_Diagram` | 3 | 4 presentation components, 6 control components (14 controllers), 3 model components, `STMSDatabase`; 10 interfaces. |
| `06_Client_Object_Relation` | 3 | Which object sends messages to which; `STMSApplication` as entry point. |
| `STMS_Consistency_Review`, `STMS_Noun_Extraction`, iteration-1 diagrams, captions | 4 | Confirmed the iteration-2 model is final; iteration 1 kept only for history. |

## 2. Understanding of the system

* **Problem:** universities organise faculty tournaments by hand (WhatsApp, Excel, paper forms), which causes duplicate registrations, scheduling conflicts and lost results.
* **Users:** Guest, Player, Team Captain (a player who created a team — not a role), Tournament Organizer, Referee, University Administrator, System Administrator. In the final design these are **roles with permissions**, not subclasses.
* **Core entities:** User, Role, Permission, University, Faculty, Sport, Venue, Tournament (Knockout/League), Round, Match, Result, Standing, Team, TeamInvitation, Registration (Individual/Team), Report.
* **Business rules (selection):** registration only inside the registration period; eligibility = active account affiliated with the host university (and faculty if the tournament is limited); capacity counted in places of one team; no duplicate registration (individually or via a team); team size = members + open places, open places only where the tournament allows them; random team formation only; two formats only; venue slots must not overlap; results only for finished matches by an assigned referee; no draw in knockout; corrections propagate; in-app notifications only; PDF-only reports.

## 3. Architecture (summary – details in ARCHITECTURE.md)

```
React SPA ──HTTP/JSON──► Spring Boot controllers ──► rich entity model ──► data interfaces ──► PostgreSQL
(4 user areas)            (14 controllers, 6 control     (20 classes, business      (UserData, CompetitionData,
                           components)                     rules in the entities)     OrganizationData = Model
                                                                                      components; JPA = DataStore)
```

## 4. Technology stack and justification

| Choice | Why |
|---|---|
| Java 21 + Spring Boot 3.5 | Client's preferred direction; mature validation, security, transactions; class diagram types map 1:1 to Java. |
| Spring Data JPA / Hibernate (EntityManager only) | Maps the class diagram (inheritance, compositions, associations) to tables while keeping business methods in the entities. No Spring Data *repositories*, to respect "no Repository layer". |
| PostgreSQL 16 + Flyway | Relational integrity (FKs, CHECKs, UNIQUE), reproducible schema through versioned migrations. |
| JWT bearer tokens (HS256) + BCrypt | Stateless, simple to deploy behind any host; passwords never stored in clear. |
| React + TypeScript + Vite | Component reuse across ~25 screens, type-safe API contract, fast builds. No UI kit: a small custom design system keeps the visual identity specific to the product. |
| OpenPDF | Small, LGPL/MPL PDF library for `Report.exportToPdf()`. |
| JUnit 5, MockMvc, Vitest, Playwright | One tool per test level (see TESTING_STRATEGY.md). |
| Docker Compose + nginx | One-command local stack; nginx serves the SPA and proxies `/api` (single origin). |

## 5. Database schema (summary – details in DATABASE_DESIGN.md)

23 tables. Single-table inheritance for `Tournament` (discriminator `format`) and `Registration` (`registration_type`). Compositions use `ON DELETE CASCADE`; every association with multiplicity 0..1/1 is a foreign key; many-to-many associations are join tables with composite primary keys.

## 6. Main API (summary – all 91 endpoints in API_DOCUMENTATION.md)

`/api/auth/*`, `/api/account/*`, `/api/users/*`, `/api/roles/*`, `/api/notifications`, `/api/universities/*`, `/api/sports`, `/api/venues`, `/api/tournaments/*` (browse, details, registrations, team-formation, fixtures, schedule, rounds, standings), `/api/teams/*`, `/api/invitations/*`, `/api/registrations/*`, `/api/matches/*` (status, referees, schedule, result), `/api/reports/*`, `/api/admin/statistics`.

## 7. GUI page structure (by presentation component)

| Component | Pages |
|---|---|
| ParticipantInterface | Home (live bracket), Browse tournaments, Tournament (overview/bracket/fixtures/standings/teams), Match, Log in, Sign up, Dashboard, My matches, Teams (mine/invitations/open), Team, My registrations, Notifications, Profile |
| OrganizerInterface | Run tournaments, New/Edit tournament, Tournament control room (registrations, team formation, venues, fixtures & schedule, settings/announce/cancel), Venues, Match (schedule, referees, status, result correction) |
| RefereeInterface | Assigned matches, Match (status, submit/correct result) |
| AdministratorInterface | Platform overview, Users, Roles & permissions, Universities, University (faculties, affiliations, administrators), Sports, Reports |

## 8. Authentication and authorization

Login returns a JWT (subject = user id, 8 h). Each request reloads the `User`; access checks call `User.hasPermission(permission)`, which asks each `Role` (CRC User R3). Ownership rules: organizers manage only their own tournaments (unless `MANAGE_ALL_TOURNAMENTS`), university administrators only their university, referees only matches they are assigned to, captains only their team.

## 9. Phases (as executed)

| Phase | Output |
|---|---|
| A Discovery | All PDFs, drawio files and briefs read; ambiguities listed (§11). |
| B Planning | This plan, ADRs, traceability matrix. |
| C Foundation | Maven/Vite projects, Flyway schema, security, data interfaces. |
| D–E Backend & GUI | 20 entities, 14 controllers, ~25 screens with design system. |
| F Integration | Same-origin proxy, error contract, demo data replaying the scenario. |
| G Testing | 63 backend, 10 frontend unit, 12 E2E tests (all passing). |
| H Refinement | Screenshot review at 3 viewports; fixed issues found (proxy `instanceof`, CORS through proxy, layout). |
| I–J Docs & delivery | This documentation, CI, Docker, ZIP. |

## 10. Testing and deployment strategy

See TESTING_STRATEGY.md and DEPLOYMENT_GUIDE.md.

## 11. Risks and ambiguities (and how they were resolved)

| Ambiguity | Resolution (documented, reversible) |
|---|---|
| Who is eligible when a tournament is not limited to a faculty? | Exception step 2 ("limited to Ain Shams University") ⇒ the player must be affiliated with the **host university**; if a faculty is set, with that faculty. |
| What does `maxParticipants` count? | Scenario: "maximum of 4 teams", filled by 2 team registrations + 10 individuals (2 formed teams) ⇒ capacity counts **places of one team**; individuals fill places in groups of the sport's team size. |
| When is a registration confirmation sent? | Steps 12/15 (on registration) and 18 (on confirmation of formed teams) ⇒ `sendConfirmation()` is sent on creation and on every status change. |
| How does the organizer "confirm" formed teams (step 18)? | Formed teams get a *pending* TeamRegistration; approving it is the confirmation and notifies the members. |
| Draws in a knockout? | Not allowed (single elimination needs a winner); referees record penalty winners with one extra goal (documented in the sport rules). |
| Can a knockout match be cancelled? | No – the bracket would stall; it can be rescheduled. League matches can be cancelled. |
| Where does `Tournament.matchesCriteria(location)` look? | Host university location and the locations of the tournament's venues. |
| Maven Central initially blocked in the build environment | Access was enabled by the client; the Java stack was kept. |
