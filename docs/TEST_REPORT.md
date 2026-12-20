# Test Report

**Date:** 17 December 2026 · **Build:** delivery version 1.0.0 · **Run from:** a clean export of the repository (`git archive`, i.e. exactly the files in the ZIP), dependencies installed from scratch (`./mvnw`, `npm ci`).

**Environment:** Linux x86-64, OpenJDK 21.0.13, Maven 3.9.11 (wrapper), Node.js 22.23, PostgreSQL 16.15, Google Chrome for Testing 158, Playwright 1.66.

## Summary

| Suite | Tool | Database | Tests | Passed | Failed |
|---|---|---|---|---|---|
| Backend domain + API | JUnit 5 / MockMvc | **PostgreSQL 16** | 63 | 63 | 0 |
| Backend domain + API | JUnit 5 / MockMvc | H2 (PostgreSQL mode) | 63 | 63 | 0 |
| Frontend unit/component | Vitest | — | 10 | 10 | 0 |
| End-to-end (desktop + mobile) | Playwright + Chrome | PostgreSQL 16, demo data | 12 | 12 | 0 |
| TypeScript type check | `tsc` | — | 25 files | ✓ | — |
| Production builds | `./mvnw package`, `vite build` | — | 2 | ✓ | — |
| Visual check | screenshot script, 20 pages, 3 viewports | PostgreSQL 16 | 20 | 0 px horizontal overflow, 0 console errors | — |

**Total automated tests: 85 — all passing.**

## Backend (PostgreSQL run)

| Test class | Tests | Time | Covers |
|---|---|---|---|
| `model.competition.KnockoutTournamentTest` | 15 | 13.7 s | brackets for 2, 3, 4, 5, 6, 7, 8, 11, 16 teams; advancement; champion; correction; refused correction; invalid scores; preconditions |
| `model.competition.LeagueTournamentTest` | 11 | 8.1 s | round robin for 2, 3, 4, 5, 6, 9 teams; draw points; custom points; correction; champion; cancelled match |
| `model.competition.RegistrationRulesTest` | 13 | 5.9 s | exceptions 1–5, 7, 11, 13; capacity counting; eligibility; validation |
| `model.competition.SchedulingAndTeamTest` | 6 | 7.7 s | exception 8 venue conflict; rescheduling; schedule generation; teams; invitations (exception 6) |
| `model.user.UserTest` | 6 | 0.8 s | BCrypt, suspension (exception 12), roles/permissions, notifications, universities |
| `api.TournamentWorkflowApiTest` | 3 | 6.3 s | normal scenario steps 1–31 over HTTP; league scenario; registration exceptions |
| `api.SecurityAndAdministrationApiTest` | 8 | 13.8 s | 400/401/403/404/409/422, profile, suspension, roles, university admin scope, sports/venues, teams |
| `api.DemoDataSeederApiTest` | 1 | 3.6 s | demo data replays the scenario consistently |

(Times include BCrypt hashing, which is deliberately slow.)

## End-to-end (Playwright)

| # | Project | Scenario | Result |
|---|---|---|---|
| 1 | desktop | Guest browses, filters by sport, opens the knockout bracket | ✓ 2.1 s |
| 2 | desktop | Sign up → not eligible → university admin affiliates → individual registration → notification → withdrawal | ✓ 5.6 s |
| 3 | desktop | Captain creates a doubles team, invites a player, the player accepts | ✓ 3.4 s |
| 4 | desktop | Organizer gets a date-validation error, creates a league, assigns a venue | ✓ 2.9 s |
| 5 | desktop | Referee starts, finishes the final, is warned about a draw, submits 2–1; tournament completed with champion | ✓ 2.3 s |
| 6 | desktop | Administrator generates a report and downloads the PDF | ✓ 2.0 s |
| 7 | desktop | Player is denied administration pages | ✓ 1.1 s |
| 8 | desktop | Wrong password rejected; administrator suspends an account; suspended login rejected | ✓ 2.7 s |
| 9–11 | mobile (Pixel 7) | No horizontal overflow on home, browse, login | ✓ |
| 12 | mobile | Navigation drawer opens and navigates | ✓ |

## Defects found by testing and fixed

| Defect | Found by | Fix |
|---|---|---|
| Registrations created inside a managed tournament returned without an id (JPA `merge` cascaded a copy) | API test | Save managed aggregates by flushing instead of merging (`Jpa*Data.save`) |
| Correcting a semi-final did not replace the finalist (private method called on a lazy proxy) | API test | `Match.replaceTeam` made public so the proxy delegates |
| Knockout rules (no draw, no cancellation, labels) skipped when the tournament was a lazy proxy (`instanceof` false) | Visual review of screenshots | Polymorphic `Tournament.isKnockout()`; `Hibernate.unproxy` for casts; regression assertions added and verified to fail without the fix |
| Every POST through the frontend proxy rejected with 403 (CORS saw the forwarded Origin) | Playwright | Vite and nginx proxies drop the `Origin` header (same-origin) |
| Places double-counted after team formation (6 of 4) | Demo-data smoke test | Individuals already placed in a formed team no longer count |
| Formed team names too long, layout issues on phones, tertiary text contrast 4.4:1 | Visual review / contrast computation | Shorter names, container queries, vertical bracket on phones, `--ink-3` darkened to 5.6:1 |

## Not executed

* Docker images were **not built** (no Docker daemon in the build environment); `docker-compose.yml` was validated with `docker compose config`. Build them with `docker compose up --build`.
* The GitHub Actions workflow was not run (nothing was pushed); its steps are the same commands executed above.
* No load, penetration or dependency-vulnerability tests (see TESTING_STRATEGY.md §5).

## Reproduce

See TESTING_STRATEGY.md §4.
