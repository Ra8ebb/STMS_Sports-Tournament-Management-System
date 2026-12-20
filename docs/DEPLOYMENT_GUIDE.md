# Deployment Guide

> **Status:** STMS has **not** been deployed to a public host as part of this delivery. Everything
> below was prepared and the configuration files are included, but online availability must be
> set up and verified by the team with their own hosting accounts. Local execution (and the
> Docker Compose stack) is what was run and tested.

## 1. What needs hosting

| Part | Artifact | Requirements |
|---|---|---|
| Database | PostgreSQL 14+ | ~100 MB is plenty for a university season |
| Backend | `backend/Dockerfile` or `stms-backend.jar` (Java 21) | 512 MB RAM, env vars below, `/actuator/health` for health checks |
| Frontend | `frontend/Dockerfile` (nginx) or the static `frontend/dist` folder | Any static host; `/api` proxied to the backend, or `VITE_API_BASE_URL` + CORS |

## 2. Production configuration

| Variable | Production value |
|---|---|
| `STMS_DB_URL`, `STMS_DB_USER`, `STMS_DB_PASSWORD` | Managed database credentials (JDBC URL: `jdbc:postgresql://host:5432/db?sslmode=require`) |
| `STMS_JWT_SECRET` | `openssl rand -base64 48` — unique, kept in the host's secret store |
| `STMS_ADMIN_EMAIL`, `STMS_ADMIN_PASSWORD` | First administrator; change the password after the first login |
| `STMS_DEMO_DATA` | `false` |
| `STMS_CORS_ORIGINS` | The frontend's origin when it is on another domain (e.g. `https://stms.example.com`) |
| `PORT` | Set by most platforms automatically |
| Frontend build: `VITE_API_BASE_URL` | Backend URL when not proxied; `VITE_SHOW_DEMO_ACCOUNTS=false` |

## 3. Option 1 — one virtual machine with Docker Compose (simplest, single origin)

Any VM (university server, DigitalOcean, AWS Lightsail, Azure VM) with Docker:

```bash
git clone <repo> stms && cd stms
cp .env.example .env && nano .env           # strong passwords, STMS_DEMO_DATA=false
docker compose up -d --build
```
Put a TLS-terminating reverse proxy in front of port 8081 (Caddy is the easiest: `stms.example.com { reverse_proxy localhost:8081 }` gives automatic HTTPS). Close ports 5432 and 8080 in the firewall (compose binds them to 127.0.0.1 only). Back up with `docker compose exec db pg_dump -U stms -Fc stms > backup.dump` (cron daily).

## 4. Option 2 — managed platforms (split hosting)

| Part | Example platforms | Notes |
|---|---|---|
| Database | Neon, Supabase, Render PostgreSQL, Railway, Azure Database for PostgreSQL | Copy the connection details into the backend variables |
| Backend | Render (Docker web service), Railway, Fly.io, Azure App Service (Java 21) | Root/context `backend/`, Dockerfile build, health check path `/actuator/health` |
| Frontend | Vercel, Netlify, Cloudflare Pages, Render static site | Root `frontend/`, build `npm ci && npx vite build`, output `dist`, SPA fallback to `index.html` |

Steps (Render backend + Vercel frontend as an example):
1. Create the database; note host, database, user, password.
2. Backend web service from the repository, root directory `backend`, environment variables from §2, `STMS_CORS_ORIGINS=https://<your-frontend>.vercel.app`.
3. Frontend project with root `frontend`, environment `VITE_API_BASE_URL=https://<your-backend>.onrender.com`, `VITE_SHOW_DEMO_ACCOUNTS=false`; add an SPA rewrite (`/(.*)` → `/index.html`).
4. Open the frontend, log in with the admin account, register the first university.
5. Verify: `https://<backend>/actuator/health` returns `UP`; registration, login and a PDF download work from the public URL.

Alternatively keep one origin on the platform by routing `/api/*` of the frontend domain to the backend (Vercel/Netlify rewrites) — then CORS is not needed and the proxy must drop the `Origin` header or `STMS_CORS_ORIGINS` must contain the frontend origin.

## 5. Security checklist

- [ ] HTTPS everywhere (tokens travel in the `Authorization` header).
- [ ] New random `STMS_JWT_SECRET`; database password not reused.
- [ ] `STMS_DEMO_DATA=false`; demo accounts not present.
- [ ] Database not publicly reachable, or reachable only with TLS and a strong password.
- [ ] nginx security headers kept (CSP, frame denial, nosniff) — see `frontend/nginx.conf`.
- [ ] Dependency checks: `npm audit`, `./mvnw org.owasp:dependency-check-maven:check`.
- [ ] Daily database backups tested with a restore.

## 6. Logs and monitoring

* Backend logs to standard output (visible in `docker compose logs backend` or the platform's log viewer). Unexpected errors are logged with stack traces; clients only receive a generic message.
* Health endpoint for uptime monitors: `/actuator/health`.
* Database: enable the provider's slow-query log; the schema has indexes for the frequent lookups.

## 7. Updating

Pull the new version and rebuild (`docker compose up -d --build`). Flyway applies new migrations automatically on start-up; never edit an already-applied migration — add `V3__….sql` instead.
