# Publishing on GitHub

## Repository settings

| Field | Value |
|---|---|
| Suggested name | `stms-sports-tournament-management` |
| Short description (≤ 350 chars) | University sports tournament platform: registration, random team formation, knockout brackets, league standings, venue scheduling without conflicts, referees, results, in-app notifications and PDF reports. Java 21 · Spring Boot · PostgreSQL · React + TypeScript. |
| Website | the deployed frontend URL, once deployed |
| Topics | `spring-boot` `java` `react` `typescript` `postgresql` `tournament-management` `sports` `knockout` `round-robin` `software-engineering` `uml` `university-project` |
| Social preview image | `docs/screenshots/01-home.png` (Settings → General → Social preview) |

## First push

The ZIP already contains a clean repository layout (no `node_modules`, `target`, `dist`, `.env` or other secrets).

```bash
cd stms
git init -b main
git add .
git commit -m "STMS: Sports Tournament Management System"
git remote add origin https://github.com/<account>/stms-sports-tournament-management.git
git push -u origin main
```

Before pushing:

1. Fill in the **Contributors** section of `README.md` (team names and IDs).
2. Decide on a **license** and add a `LICENSE` file (GitHub → Add file → Create new file → name it `LICENSE` → *Choose a license template*). Without one, others may not reuse the code.
3. Decide whether `docs/original-materials/` (course deliverables, instructor PDF) should be public; remove it or make the repository private if your course forbids publishing it.
4. Check that `git status` shows no `.env` file.

## After pushing

* **Actions** tab: the CI workflow builds the backend (tests on PostgreSQL), the frontend (type check, unit tests, build) and runs the Playwright end-to-end suite.
* Add a branch protection rule on `main` requiring the CI checks to pass.
* Pin the repository on your profile; the README renders the screenshots.
