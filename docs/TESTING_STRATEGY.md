# Testing Strategy

## 1. Test pyramid

| Level | Tool | Location | What it proves | Count |
|---|---|---|---|---|
| Unit (domain) | JUnit 5 + AssertJ, no Spring, no DB | `backend/src/test/java/com/stms/model/**` | Business rules of the entity classes: registration checks, capacity, eligibility, team size, random formation, knockout brackets for 2–16 teams with byes, round robin for 2–9 teams, advancement, champion, corrections, venue conflicts, schedule generation, invitations, roles/permissions, password hashing, notifications | 51 |
| Integration + API | Spring Boot Test + MockMvc (real security filter chain, controllers, JPA, Flyway schema) | `backend/src/test/java/com/stms/api/**` | The whole normal scenario (steps 1–31) and exception scenarios over HTTP; status codes 400/401/403/404/409/422; error format; authorization and ownership; persistence; PDF generation; demo seeder | 12 |
| Frontend unit / component | Vitest + Testing Library (jsdom) | `frontend/src/**/*.test.ts(x)` | Formatting helpers, Scoreline, Bracket, StandingsTable rendering; login error and success; client-side form validation | 10 |
| End-to-end | Playwright (real Chrome) | `frontend/e2e/*.spec.ts` | Complete user workflows through GUI → API → PostgreSQL: browsing and filtering, sign-up → affiliation → registration → notification → withdrawal, team creation and invitation, tournament creation with validation, referee plays the final → champion, PDF report download, access control, suspension, responsive layout on a phone viewport | 12 |
| Regression | All of the above in CI | `.github/workflows/ci.yml` | Every push runs backend tests on PostgreSQL, frontend type check/tests/build and the Playwright suite | — |
| Visual | Playwright screenshot script | `frontend/scripts/screenshots.mjs` | 20 pages at desktop (1440), tablet (820) and phone (390) widths; reports horizontal overflow and console errors | 20 shots |

Total automated tests: **85**.

## 2. Databases used by the tests

* Default: H2 in PostgreSQL mode (in memory) — `mvn test` works on any machine with Java 21.
* Real PostgreSQL: set `STMS_TEST_DB_URL`, `STMS_TEST_DB_USER`, `STMS_TEST_DB_PASSWORD`. The CI does this; the delivery run did both.
* Each API test starts from a clean database: Flyway `clean` + `migrate` before every test, so tests are independent.
* The E2E tests run against the demo data set on a **fresh** database (they change data, e.g. they play the cup final).

## 3. Edge cases covered

| Edge case | Where |
|---|---|
| Empty / missing fields, invalid email, weak password | API `accounts`; FE `AuthPages.test` |
| Invalid formats (non-numeric id, bad dates) | API `errorCodes` (400) |
| Duplicate records (email, registration, university name, faculty name, sport name, invitation) | API + domain tests |
| Nonexistent ids | API 404 tests |
| Unauthorized / unauthenticated operations, other user's resources | API `errorCodes`, `teams`, `registrationExceptions`; E2E access test |
| Invalid state transitions (start a match without schedule, finish before start, result before finish, cancel knockout match, approve after fixtures, edit after fixtures) | Domain `resultPreconditions`, `fixturePreconditions`; API |
| Boundary values (capacity reached exactly, team size, scores 0/negative/999, points 0–10, max participants 2–128) | Domain `capacity`, `individualCapacity`, `invalidScores`, `pointsValidation`, `validateDetails` |
| Concurrency (simultaneous registrations, double booking) | Row locks + optimistic locking (see DATABASE_DESIGN §4); behaviour documented, not load-tested |
| Deletion of referenced records (sport, venue, university, team, faculty) | API `sportsAndVenues`, `universityAdministration`, `teams` |
| Corrections after the next round was played | Domain `correctionAfterNextMatchIsRefused` |
| Lazy-loading proxies hiding the tournament type | API regression assertions in `normalScenario` (verified to fail without the fix) |
| Network failure / server error in the GUI | `client.ts` maps fetch failures to a readable message; error toasts and retry buttons |
| Large datasets | Paged tournament search (size ≤ 100), notifications capped at 200 per user; no load test performed |

## 4. How to run

```bash
# Backend (from backend/)
./mvnw test                                    # Windows: mvnw.cmd test
STMS_TEST_DB_URL=jdbc:postgresql://localhost:5432/stms_test STMS_TEST_DB_USER=stms STMS_TEST_DB_PASSWORD=stms ./mvnw test

# Frontend (from frontend/)
npm test                                       # unit/component tests
npm run lint                                   # TypeScript type check

# End-to-end (fresh database, backend with demo data, frontend preview)
#   terminal 1: cd backend && STMS_DEMO_DATA=true ./mvnw spring-boot:run
#   terminal 2: cd frontend && npm run build && npm run preview
npx playwright install chromium                # first time only
npx playwright test                            # or CHROME_PATH=/path/to/chrome npx playwright test
```

Reports: `backend/target/surefire-reports/`, `frontend/playwright-report/index.html`.

## 5. Not covered (known limits)

* No load/performance test; no penetration test; no dependency-vulnerability scan was run in the build environment (run `./mvnw org.owasp:dependency-check-maven:check` and `npm audit` before publishing).
* Docker images were not built in the delivery environment (no Docker daemon available); the compose file was validated with `docker compose config`.
