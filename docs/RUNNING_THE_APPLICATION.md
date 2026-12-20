# Running the Application

## 1. Startup order

1. **PostgreSQL** (service must be running).
2. **Backend** — applies migrations, creates the first admin / demo data, listens on **8080**.
3. **Frontend** — dev server on **5173** (or preview on 4173, or nginx on 8081 in Docker), proxies `/api` to 8080.

## 2. Commands

| Mode | Backend | Frontend | Open |
|---|---|---|---|
| Development | `cd backend && ./mvnw spring-boot:run` (Windows `mvnw.cmd`) | `cd frontend && npm run dev` | <http://localhost:5173> |
| Production-like (local) | `cd backend && ./mvnw -DskipTests package && java -jar target/stms-backend.jar` | `cd frontend && npm run build && npm run preview` | <http://localhost:4173> |
| Docker | `docker compose up --build` (starts all three) | | <http://localhost:8081> |

Expected backend output (abridged):
```
Flyway ... Successfully applied 2 migrations to schema "public"
Tomcat started on port 8080 (http)
Started STMSApplication in 5.1 seconds
Demo data loaded. Log in with e.g. sally@stms.demo / Stms@2026     ← only with STMS_DEMO_DATA=true
```
Expected frontend output: `VITE … ready` and `Local: http://localhost:5173/`.

## 3. URLs and ports

| URL | What |
|---|---|
| <http://localhost:5173> | Web app (dev) |
| <http://localhost:8080/api/...> | REST API |
| <http://localhost:8080/actuator/health> | Health check (`UP` means the database connection works) |
| `localhost:5432` | PostgreSQL |

Database connection check: `psql -h localhost -U stms -d stms -c "select count(*) from sports;"` → 8.

## 4. Logging in

Demo accounts (password `Stms@2026`, only when demo data is loaded): `sally@stms.demo` (system admin), `abdelrahman@stms.demo` (organizer), `ali@stms.demo` (referee), `abdelraouf@stms.demo` (university admin), `shahid@stms.demo` (player/captain). The login page lists them and fills them in with one click.

Without demo data: log in with `STMS_ADMIN_EMAIL` / `STMS_ADMIN_PASSWORD`, create universities, give roles to registered users in *Users*.

## 5. A five-minute demonstration (follows the normal scenario)

1. As a guest, open **Browse tournaments**, filter by *Football 5-a-side* and open the **Ain Shams 5-a-side Cup** → *Bracket* tab.
2. Log in as **ali@stms.demo** → *Assigned matches* → open the **Final** → *Start match* → *Finish match* → enter 2 – 1 → *Submit result*. The tournament becomes *Completed* and the champion appears.
3. Log in as **shahid@stms.demo** → bell icon: the result and champion notifications.
4. Log in as **abdelrahman@stms.demo** → *Run tournaments* → **Ain Shams Volleyball Open** → *Registrations*: approve; try *Team formation*, *Venues*, *Settings → announcement*.
5. Log in as **sally@stms.demo** → *Platform overview*, *Roles & permissions*, *Reports* → generate and download a PDF.

## 6. Stopping and restarting

* Dev servers: `Ctrl+C` in each terminal; start again with the same commands. Data stays in PostgreSQL.
* Docker: `Ctrl+C` or `docker compose down` (keeps data); `docker compose down -v` deletes the database volume.
* Reset the demo: stop the backend, `dropdb stms && createdb -O stms stms`, start the backend with `STMS_DEMO_DATA=true`.

## 7. Troubleshooting

| Problem | Cause / fix |
|---|---|
| Backend exits with `Schema-validation: missing table` | Database belongs to another app or migrations failed — use an empty `stms` database. |
| `401` after some hours | The 8-hour token expired; log in again. |
| `403 You do not have permission …` | The account lacks the permission; give the role in *Users* or the permission in *Roles & permissions*. |
| `409 … changed by someone else` | Two people edited the same record; reload and repeat. |
| POST requests fail with 403 only when the frontend is hosted on another domain | Set `STMS_CORS_ORIGINS` to the frontend's origin, or serve both under one domain with a proxy (recommended). |
| Times look wrong | Server and browser use local dates; match times are wall-clock times at the venue. |
| Port 5173 busy | Vite picks the next free port and prints it. |

More setup issues: INSTALLATION_AND_SETUP.md §7.
