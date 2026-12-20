# Project Progress

## Phases

- [x] **A – Discovery:** instructor requirements PDF, project overview, use-case scenarios, noun extraction, CRC cards and class diagrams (both iterations), component diagram, client-object relation diagram, consistency review, captions — all read.
- [x] **B – Planning:** IMPLEMENTATION_PLAN, ARCHITECTURE_DECISIONS, REQUIREMENTS_TRACEABILITY.
- [x] **C – Foundation:** Maven + wrapper, Vite, Flyway schema (23 tables) and reference data, security, data interfaces.
- [x] **D – GUI:** design system and ~25 screens for the four user groups, responsive.
- [x] **E – Backend:** 20 entities with all 92 class-diagram methods, 14 controllers, 91 endpoints, validation, authorization, PDF reports.
- [x] **F – Integration:** same-origin proxy, uniform error contract, demo data replaying the scenario.
- [x] **G – Testing:** 63 backend tests (H2 + PostgreSQL), 10 frontend unit tests, 12 Playwright E2E tests — all passing.
- [x] **H – Refinement:** screenshot review at 1440/820/390 px; 6 defects found and fixed (see TEST_REPORT).
- [x] **I – Documentation:** all documents listed in the README.
- [x] **J – Delivery:** clean export verified, `PROJECT_DELIVERY.zip` created and checked.

## Final verification checklist

- [x] All supplied requirements were reviewed.
- [x] All mandatory features were implemented (15 functional groups, see traceability matrix).
- [x] UML consistency was checked (script check: 92/92 methods; associations mapped one by one).
- [x] Frontend is functional (every button calls the API; no mock data).
- [x] Backend is functional.
- [x] Database integration works (PostgreSQL 16, Flyway).
- [x] Data persistence was verified (API tests read back what they wrote; E2E across page reloads and accounts).
- [x] Important workflows were tested (normal scenario 1–31, exceptions 1–13).
- [x] Input validation works (client and server; 422 with field errors).
- [x] Error handling was tested (400/401/403/404/409/422 paths).
- [x] Responsive design was inspected (screenshots + mobile E2E).
- [x] Build commands were executed (`./mvnw package`, `npm run build`) from a clean checkout.
- [x] Available automated tests were executed (85, all passing).
- [x] Documentation matches the actual code.
- [x] GitHub repository structure is clean (only tracked sources; checked with `git ls-files`).
- [x] No secrets are included (only `.env.example` with placeholders; demo password documented as demo-only).
- [x] Installation instructions were checked (commands executed on Linux; Windows commands written but **not executed** on Windows).
- [x] Local running instructions were checked.
- [x] Deployment instructions are documented (**not** deployed online; Docker images not built – no Docker daemon in the build environment).
- [x] ZIP archive was created and validated.

## Open items for the team

- Add team names and student IDs to the README *Contributors* section.
- Choose a license.
- Build and run the Docker stack once on a machine with Docker (`docker compose up --build`).
- Deploy online if required, following DEPLOYMENT_GUIDE.md.
- Try the Windows setup instructions on one team member's laptop.
