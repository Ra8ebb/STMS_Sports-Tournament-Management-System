# Architecture Decision Records

Each record states the context, the decision, the alternatives considered and the consequences.

## ADR-01 — Java 21 / Spring Boot backend

* **Context:** The client prefers Java/Spring Boot; the instructor allows any object-oriented language.
* **Decision:** Spring Boot 3.5 on Java 21, built with Maven (wrapper included).
* **Alternatives:** Node/TypeScript (was evaluated when Maven Central was temporarily unreachable in the build environment; dropped once access was restored).
* **Consequences:** The class diagram's types (Integer, Boolean, Date, Time, String[*]) map directly to Java; the team can read and extend the code in the language of the course.

## ADR-02 — No service or repository layers; business logic in the entities

* **Context:** Project rule "Actor → Interface → Controller → Database. No Service or Repository layers." The CRC cards apply *responsibility-driven design*: "the owner of the data does the work".
* **Decision:** Controllers (control components) receive the request, check permissions, load entities through the **data interfaces** and call the entity methods from the class diagram. All business rules are in the entities (`Tournament.registerUser`, `Match.recordResult`, `KnockoutTournament.processResult`, …).
* **Alternatives:** Classic Controller → Service → Repository. Rejected: it contradicts the approved component diagram and would move the CRC responsibilities out of the entity classes (anaemic model).
* **Consequences:** The code reads like the CRC cards; domain rules are unit-testable without Spring or a database (51 domain tests).

## ADR-03 — Data interfaces instead of Spring Data repositories

* **Context:** The component diagram gives each Model component one provided data interface — `UserData`, `CompetitionData`, `OrganizationData` — and makes `STMSDatabase` provide `DataStore`.
* **Decision:** Each model package declares its interface and a package-private JPA implementation (`JpaUserData`, …) that uses the `EntityManager`. JPA/Hibernate + PostgreSQL realise `DataStore`.
* **Consequences:** Controllers depend on interfaces, exactly as in the diagram; there is no generic repository layer. Saving a managed aggregate only flushes, so new children (registrations, rounds, matches) are persisted by cascade with their ids.

## ADR-04 — Single-table inheritance for Tournament and Registration

* **Decision:** `tournaments.format` (KNOCKOUT/LEAGUE) and `registrations.registration_type` (INDIVIDUAL/TEAM) discriminators. League-only columns (points) are nullable; a CHECK constraint enforces that an individual registration has a user and a team registration has a team.
* **Alternatives:** Joined tables (more joins for every list), table-per-class (no polymorphic FKs).
* **Consequences:** Polymorphic queries are simple and fast; the rule "use polymorphism, not conditionals" is kept in Java (`generateFixtures()`/`processResult()` are abstract).
* **Lesson learned:** an entity reached through a lazy association can be a Hibernate proxy, which is never `instanceof KnockoutTournament`. The code therefore uses the polymorphic `isKnockout()` method or `Hibernate.unproxy`, and a regression test covers it.

## ADR-05 — Notifications stored on the User as text (no Notification class)

* **Context:** The instructor asked to remove `Notification`; the final model has `User.notifications: String[*]` and `unreadNotifications: Integer` (User R7).
* **Decision:** An ordered `@ElementCollection` (`user_notifications`); each message text starts with the date and category (`"2026-12-17 15:30 · Result · …"`), as the CRC card says. The newest `unreadNotifications` messages are unread. The list is capped at 200 messages per user.
* **Consequences:** Faithful to the final design; the API splits the text into date/category/message for display.

## ADR-06 — Stateless JWT authentication, permission checks through the domain

* **Decision:** Login issues an HS256 JWT (8 h). On every request the controller reloads the `User` and calls `User.hasPermission(Permission)` (asks each `Role`). Role changes and suspensions apply immediately.
* **Alternatives:** Server sessions with cookies (needs CSRF protection and sticky sessions); Spring authorities in the token (stale until expiry).
* **Consequences:** CSRF protection is unnecessary because no cookie carries credentials. The token is stored in `localStorage`, so XSS must be prevented: React escapes output, nginx sends a strict Content-Security-Policy.

## ADR-07 — Same-origin deployment through a reverse proxy

* **Decision:** In development Vite proxies `/api` to Spring Boot; in Docker nginx serves the SPA and proxies `/api`. Both drop the `Origin` header because the request is same-origin from the browser's view. CORS stays configurable (`STMS_CORS_ORIGINS`) for split hosting.
* **Discovered during testing:** without dropping `Origin`, every POST through the proxy was rejected with 403 by Spring's CORS filter.

## ADR-08 — Concurrency control

* **Decision:** Registrations, formation, fixtures and scheduling lock the tournament row (`PESSIMISTIC_WRITE`); scheduling also locks the venue row. Tournaments, matches, venues, teams and users carry `@Version` for optimistic locking; conflicts return HTTP 409 "changed by someone else".
* **Consequences:** Capacity and "no double booking" hold even under simultaneous requests.

## ADR-09 — Custom design system instead of a UI kit

* **Decision:** CSS custom properties (tokens.css) + a small component set (ui.tsx, sport.tsx, Feedback.tsx). Visual identity "chalk lines on a pitch, with a referee's card": pitch green, chalk off-white, card yellow accent; Barlow / Barlow Condensed bundled locally.
* **Alternatives:** Material UI / Bootstrap (generic look, heavier bundle).
* **Consequences:** ~33 kB CSS, consistent look, fonts work offline. See DESIGN_SYSTEM.md.

## ADR-10 — Flyway owns the schema; Hibernate validates

* **Decision:** `ddl-auto=validate`; versioned SQL migrations written in portable SQL so the same migrations run on PostgreSQL and on H2 (PostgreSQL mode) for fast tests.
* **Consequences:** Reproducible databases; any drift between entities and schema fails at start-up.

## ADR-11 — Demo data replays the scenario through the domain

* **Decision:** `DemoDataSeeder` (enabled by `STMS_DEMO_DATA=true`) creates the scenario's people, university, teams, registrations, formed teams, a knockout cup with played semi-finals, a league with a draw, open tournaments, a cancelled tournament and a report — using the same entity methods as the API.
* **Consequences:** Demo data can never violate business rules; seeding doubles as an integration test.

## ADR-12 — First administrator from environment variables

* **Decision:** No credentials in migrations or source. `AdminBootstrap` creates the first System Administrator from `STMS_ADMIN_EMAIL`/`STMS_ADMIN_PASSWORD` when none exists.
