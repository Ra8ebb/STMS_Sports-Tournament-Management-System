# Installation and Setup (new laptop)

Two ways to run STMS. **Docker** needs only Docker Desktop. **Local** needs Java, Node.js and PostgreSQL and is better for development.

## 1. Required software

| Software | Version | Needed for | Check |
|---|---|---|---|
| Git | any recent | cloning | `git --version` |
| Java JDK | **21** (Temurin recommended) | backend | `java -version` |
| Maven | not required — use the included wrapper `mvnw` / `mvnw.cmd` (downloads Maven 3.9.11) | backend build | `./mvnw -v` |
| Node.js | **20 or 22 LTS** (includes npm) | frontend | `node -v`, `npm -v` |
| PostgreSQL | **14–16** | database | `psql --version` |
| Docker Desktop | 4.x (optional) | one-command stack | `docker compose version` |
| Google Chrome or Edge | current | using the app; Playwright | — |

## 2. Windows 10/11

1. **Git:** install from <https://git-scm.com/download/win> (defaults are fine).
2. **Java 21:** install *Eclipse Temurin 21 (MSI)* from <https://adoptium.net>. Tick **"Set JAVA_HOME"** and **"Add to PATH"** in the installer. Open a *new* PowerShell and run `java -version` → `openjdk version "21…"`.
3. **Node.js:** install the LTS MSI from <https://nodejs.org>. New PowerShell: `node -v`.
4. **PostgreSQL 16:** install from <https://www.postgresql.org/download/windows/> (EDB installer). Remember the password you give the `postgres` superuser; keep port **5432**. Add `C:\Program Files\PostgreSQL\16\bin` to *PATH* (System → Environment Variables) so `psql` works in PowerShell.
5. **Docker (optional):** install Docker Desktop with the WSL 2 backend, then restart.

If PowerShell refuses to run scripts (`npm` / `mvnw` errors about execution policy), run once:
```powershell
Set-ExecutionPolicy -Scope CurrentUser RemoteSigned
```

## 3. macOS / Linux differences

* macOS: `brew install --cask temurin@21`, `brew install node@22 postgresql@16`, `brew services start postgresql@16`.
* Ubuntu/Debian: `sudo apt install openjdk-21-jdk nodejs npm postgresql` (or Node from NodeSource for v22), `sudo systemctl start postgresql`.
* Use `./mvnw` instead of `mvnw.cmd`, and `export VAR=value` instead of `$env:VAR="value"`.

## 4. Get the code

```bash
git clone https://github.com/<your-account>/stms-sports-tournament-management.git
cd stms-sports-tournament-management
```
(or extract `PROJECT_DELIVERY.zip` and open the extracted `stms` folder).

## 5. Option A — Docker

```powershell
copy .env.example .env          # macOS/Linux: cp .env.example .env
notepad .env                    # set POSTGRES_PASSWORD, STMS_DB_PASSWORD (same value) and STMS_JWT_SECRET
docker compose up --build
```
Open <http://localhost:8081>. First build takes a few minutes (downloads dependencies). Stop with `Ctrl+C`; remove everything including data with `docker compose down -v`.

## 6. Option B — local development

### 6.1 Create the database (once)

Windows PowerShell:
```powershell
psql -U postgres -c "CREATE ROLE stms LOGIN PASSWORD 'stms';"
psql -U postgres -c "CREATE DATABASE stms OWNER stms;"
```
macOS/Linux:
```bash
sudo -u postgres psql -c "CREATE ROLE stms LOGIN PASSWORD 'stms';"     # macOS (brew): psql postgres -c …
sudo -u postgres psql -c "CREATE DATABASE stms OWNER stms;"
```
Tables are created automatically by Flyway when the backend starts.

### 6.2 Environment variables

The backend has development defaults for everything (database `stms`/`stms` on localhost). For demo data and a first administrator set:

Windows PowerShell (current window only):
```powershell
$env:STMS_DEMO_DATA="true"
$env:STMS_ADMIN_EMAIL="admin@example.com"
$env:STMS_ADMIN_PASSWORD="ChangeMe2026"
```
macOS/Linux:
```bash
export STMS_DEMO_DATA=true STMS_ADMIN_EMAIL=admin@example.com STMS_ADMIN_PASSWORD=ChangeMe2026
```
All variables are listed in `.env.example`.

### 6.3 Install dependencies and start

```powershell
# Terminal 1 – backend
cd backend
.\mvnw.cmd spring-boot:run          # macOS/Linux: ./mvnw spring-boot:run

# Terminal 2 – frontend
cd frontend
npm install
npm run dev
```

### 6.4 Verify

| Check | Expected |
|---|---|
| Backend log | `Started STMSApplication in … seconds` and, with demo data, `Demo data loaded.` |
| <http://localhost:8080/actuator/health> | `{"status":"UP"}` |
| <http://localhost:8080/api/sports> | JSON list of 8 sports |
| <http://localhost:5173> | STMS home page with the live bracket |
| Log in as `sally@stms.demo` / `Stms@2026` | Administrator navigation appears |

## 7. Common problems

| Symptom | Fix |
|---|---|
| `java: command not found` / wrong version | Install JDK 21, open a new terminal; on Windows check `JAVA_HOME` points to the JDK 21 folder. |
| `Connection to localhost:5432 refused` | PostgreSQL is not running: Windows → Services → *postgresql-x64-16* → Start; macOS `brew services start postgresql@16`; Linux `sudo systemctl start postgresql`. |
| `password authentication failed for user "stms"` | Re-create the role (6.1) or set `STMS_DB_USER` / `STMS_DB_PASSWORD` to your values. |
| `FATAL: database "stms" does not exist` | Run the `CREATE DATABASE` command in 6.1. |
| `Port 8080 already in use` | Stop the other program, or start with `$env:PORT="8090"` and set `STMS_API_URL=http://localhost:8090` before `npm run dev`. |
| `stms.jwt.secret … must be at least 32 characters` | Set `STMS_JWT_SECRET` to a longer value. |
| Frontend shows "The server cannot be reached" | Backend not running or on another port (see above). |
| Login works but lists are empty | Demo data is only loaded on an empty database with `STMS_DEMO_DATA=true`; recreate the database to reload it. |
| `npm install` fails behind a proxy | `npm config set proxy http://…` / `https-proxy`. |
| Flyway "checksum mismatch" after editing a migration | Never edit applied migrations; for a dev database drop and recreate it. |
