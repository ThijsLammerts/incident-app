# Ktor & Android Incident App

[![Kotlin]][kotlin-url]
[![Ktor]][ktor-url]
[![Kotlin Toolchain]][toolchain-url]

This project is a modern full-stack demo application (`ktor-android-incident-demo`) structured as a multi-module Kotlin project (Amper / Kotlin Toolchain) combining a Ktor backend server and a Compose Multiplatform client for Android, desktop and web.

### Project Modules

- **`client`**: Compose Multiplatform library (`[android, jvm, wasmJs]`) with the complete client app: screens, ViewModels, Navigation3, Koin, Ktor client and repositories, using the `shared` DTOs. Package: `incident.client.*`
  - `src/` – code for every platform; translated texts in `composeResources/values*/strings.xml`.
  - `src@android/` – MapLibre map with GPS, camera/photo picker with runtime permissions, DataStore.
  - `src@nonAndroid/` – shared by desktop and web: OpenStreetMap tile map, key-value storage.
  - `src@jvm/` (desktop: file dialog, `java.util.prefs`) and `src@wasmJs/` (web: file input, `localStorage`).
- **`android`**: Android app (`android/app`), a thin shell around `client`. Talks to the hosted server on Nodge (`https://incidenten-app.hosting.nodge.ai`). Package: `incident.android`
- **`desktop`**: Desktop app (`jvm/app`, Windows/macOS/Linux) around `client`. Talks to the hosted server on Nodge, or to `INCIDENT_SERVER_URL`. Package: `incident.desktop`
- **`web`**: Web app (`wasm-js/app`, Kotlin/Wasm in the browser) around `client`. On the development web server it talks to the hosted server on Nodge; `?server=…` picks another one. Package: `incident.web`
- **`shared`**: Kotlin Multiplatform library (`[jvm, android, wasmJs]`) containing shared domain models, Enums (`Priority`, `Status`, `Category`, `Role`), DTOs, and serialization contracts. Package: `incident.shared.*`
- **`server`**: Ktor backend service depending on `shared`. Implements JWT authentication, role-based authorization, Exposed ORM persistence, and REST endpoints. Package: `incident.server.*`

#### Platform differences

| | Android | Desktop | Web |
|:---|:---|:---|:---|
| Map | MapLibre (vector tiles, GPS) | OpenStreetMap tiles, no GPS | OpenStreetMap tiles, no GPS |
| Photos | camera + photo picker | file dialog | file input (kept in memory) |
| Token storage | DataStore | Java preferences | `localStorage` |
| Language | system language + settings shortcut | OS language | browser language |

---

### Highlights & Modern Tech Stack

- **Build System**: Built with the modern **Kotlin Toolchain** (powered by Amper) in a multi-module layout (`android`, `desktop`, `web`, `client`, `shared`, `server`).
- **Architecture**: `embeddedServer(Netty)` pattern with explicit, type-safe `Dependencies` passing and isolated test doubles.
- **Ktor 3.6**: Modern typed authentication API (`jwt<User>`) with direct `User` principals and declarative roles (`withRoles`, `authenticateWith`).
- **Security & Authorization**: Hierarchical Role-Based Access Control (RBAC), fine-grained Resource Ownership checks (ABAC), and endpoint rate limiting (`RateLimit`).
- **HTTP Standards & Observability**: Structured request logging (`CallLogging`), standard `HEAD` support (`AutoHeadResponse`), and typed exception mapping (`StatusPages`).
- **Persistence**: **JetBrains Exposed** ORM with automated demo data seeding on H2 (in-memory or file-based).
- **Serialization**: Native JSON handling via `kotlinx.serialization` with shared DTOs in `shared`.
- **Interactive API Testing**: Ready-to-use HTTP requests in `server/test/http-requests/` for direct execution via IntelliJ IDEA's HTTP Client.
- **Clients**: one Compose Multiplatform UI (`client`) running as Android, desktop and web (Kotlin/Wasm) app, sharing its API contracts with the server via `shared`.

---

### Quick Start

This project uses the official Kotlin Toolchain wrapper (no Gradle installation required):

```bash
# Run automated tests across all modules
./kotlin test          # Linux / macOS
.\kotlin.bat test      # Windows

# Run the backend server (starts on http://localhost:8080)
./kotlin run -m server       # Linux / macOS
.\kotlin.bat run -m server   # Windows

# Run the client apps (all three use the hosted server on Nodge)
./kotlin run -m desktop                  # Desktop
INCIDENT_SERVER_URL=http://127.0.0.1:8080 ./kotlin run -m desktop   # Desktop with the local server
./kotlin run -m web --port 8081          # Web: open http://127.0.0.1:8081 for the Nodge server,
                                         # or http://127.0.0.1:8081/?server=http://127.0.0.1:8080 for the local server
./kotlin build -m android                # Android APK

# Run the live SSE incident dashboard
./kotlin run -m dashboard    # Linux / macOS
.\kotlin.bat run -m dashboard # Windows
```

---

### Configuration

**Server** (environment variables, see `server/resources/application.conf`):

| Variable | Default | Purpose |
|:---|:---|:---|
| `DEVELOPMENT` | `true` | Set to `false` in production: the server then refuses to start without a strong `JWT_SECRET` |
| `JWT_SECRET` | development value | Secret for signing tokens; at least 32 random characters in production |
| `LICENSE_PLATE_RETENTION_DAYS` | `30` | License plates (personal data) are removed this many days after an incident was resolved |
| `DATABASE_URL` | `jdbc:h2:file:./data/incidents;AUTO_SERVER=TRUE` | JDBC url; H2 and PostgreSQL are supported, e.g. `jdbc:postgresql://localhost:5432/incidents` |
| `DATABASE_USER` / `DATABASE_PASSWORD` | empty | Credentials of the database |
| `WEB_DIR` | empty | Folder with the built web app (`./kotlin build -m web -v release` → `build/tasks/_web_buildWasmJsAppWasmJsRelease`) to serve at `/`; empty serves only the API |
| `EXPOSED_LOG_LEVEL` | `INFO` | Set to `DEBUG` to log every SQL query with its values (local debugging only: the values include personal data) |
| `ANTHROPIC_API_KEY` | not set | Key for the Claude API (AI features below); without it those endpoints answer `503` and the rest works as usual |

By default the server stores its data in `data/incidents.mv.db` (H2). The schema is managed by Flyway, with migrations per database: every schema change is a new `V<n>__description.sql` in both `server/resources/db/migration/h2` and `.../postgresql`, together with the change of the Exposed table. The PostgreSQL tests only run when `POSTGRES_TEST_URL` (and `POSTGRES_TEST_USER`/`POSTGRES_TEST_PASSWORD`) point to an empty test database; otherwise they are skipped. Delete the `data/` folder to start again with only the demo data.

**Client apps**: the hosted server runs on Nodge at `https://incidenten-app.hosting.nodge.ai` (`ServerConfig.HOSTED_SERVER_URL`); on the free tier it sleeps when unused, and the first request wakes it in about half a minute. Its data is its own PostgreSQL database, separate from a local server's `data/` folder, and its AI features need `ANTHROPIC_API_KEY` as a secret runtime setting in the Nodge portal. Android reads the backend address from `server_url` in `android/res/values/config.xml` (the Nodge server; for a local server use `http://10.0.2.2:8080`, the host machine as seen from the emulator, or the computer's network address on a real phone). The desktop app uses the Nodge server, or the `INCIDENT_SERVER_URL` environment variable. The web app on the development web server (port 8081) calls the Nodge server; `?server=<url>` (e.g. `?server=http://127.0.0.1:8080` for the local server) in the address picks another server, but only on a page served from `localhost`/`127.0.0.1`, so a link can never send someone's password to a server of the link's choosing. Served from elsewhere, it calls the address it came from. The server allows the web app with CORS (every origin in development, see `Application.kt`). A server that serves the web app itself (`WEB_DIR`) makes the web app use that server's own address. The Nodge image includes the web app from `web/dist`, so on Nodge it runs at the server's own address (`https://incidenten-app.hosting.nodge.ai`). Nodge cannot build the web app itself (its build runner runs out of disk), so `web/dist` holds a build made locally: after changing the client or web code, commit, run `sh web/update-dist.sh` and commit `web/dist`, or Nodge keeps serving the previous web app.

**Sessions**: logging in returns a short-lived access token (1 hour) and a refresh token (30 days). The app sends the access token with every request; on a `401` it trades the refresh token at `POST /api/auth/refresh` for a new pair and repeats the request once. Changing the password invalidates all refresh tokens.

**Incident photos** are private: `GET /api/incidents/{id}/images/{file}` only serves them to the reporter and to officials (the app adds the token to image requests too). Photos can be added by the reporter, an official, or within 15 minutes after an anonymous report. Uploaded files that no incident refers to are removed periodically.

**Rate limits** per IP address: login and refresh 10/min, vehicle lookups 30/min, new reports 10/min, photo uploads 30/min. AI endpoints 20/min.

**Offline use** (all three apps): every app keeps a local copy of the incidents in a Room 3 database (SQLite): an app file on Android, `~/.incident-demo/incidents.db` on desktop, the browser's Origin Private File System on the web (`web/resources/sqlite-worker.js` with the SQLite Wasm build in `web/resources/sqlite`). When the server cannot be reached the app shows that copy, and new reports, edits, status/priority changes, deletions and photos are applied locally and queued (`client/src/core/offline`). As soon as the server answers again the queue is sent in order. Conflicts: before an offline change is sent the incident is fetched; if it was changed or deleted on the server in the meantime, the server wins and the app lists the changes that were not applied. Logging out removes the local copy (the app asks first when changes were not sent yet); another user logging in on the same device never sees or sends the previous user's data. User management and the profile still need a connection. On the web, only the API may be unreachable: loading the page itself needs the web server (no service worker), and the local database is used by one browser tab at a time.

**Client code layout** (`client/src`, package `incident.client`): one folder per feature, each with `data` (API, repository) and `ui` (screens, ViewModels, components): `auth` (login, registration), `users` (profile, user management), `incidents` (reporting, own reports, shared incident components such as the map), `management` (incident list, map and detail for officials), `statistics`, `ai`. Shared code lives in `core`: `network` (HTTP, session, `ApiResult`), `offline` (Room database and sync), `platform` (the `expect` declarations and platform interfaces), `designsystem` (theme, icons, generic components), `ui` (`BaseViewModel`) and `util`. `navigation`, `di` and `App.kt` tie it together. Platform code mirrors the same folders under `src@android`, `src@jvm`, `src@wasmJs` and `src@nonAndroid` (desktop and web).

**AI features** (officials and admins), with Claude Opus 5.5 through the official Anthropic Java SDK (`server/src/ai`); the apps never call Claude themselves:

- `GET /api/incidents/{id}/similar?language=nl` - incidents about the same problem. The server selects candidates (within 1 km or with the same license plate, reported within 180 days, the nearest 25) and Claude decides which are about the same problem and why. Shown automatically on the incident detail screen.
- `POST /api/statistics/analysis` - Claude writes an analysis of the current statistics (the same figures as the statistics screen). Started with a button on the statistics screen.
- `POST /api/statistics/incident-analysis` - Claude analyses the incidents themselves: recurring problems and hotspots, what the descriptions say, priorities that seem off, how open and overdue incidents are handled. Every incident is sent (at most the 5,000 most recent). Started with a second button on the statistics screen, below the first analysis.

Sent to Claude: category, status, description, report date, distance and license plate of the incidents; never the reporter (name, e-mail), photos or exact coordinates. For the statistics analysis only aggregate figures. For the incident analysis every incident with its category, priority, status, description, dates, overdue flag, license plate, whether it was anonymous and its number of photos, and its place rounded to 3 decimals (about 100 m); again never the reporter or the photos themselves. Answers are cached on the server until the incident, its candidates, the figures or the incidents change. A refused request falls back to another model server-side (`fallbacks: "default"`).

---

### Feature Modules (`server`)

| Module / Feature | Description |
|:---|:---|
| `incident.server.users.UsersModule` | Registration, user profile management, role inspection |
| `incident.server.auth.AuthModule` | Login and JWT token issuance |
| `incident.server.incidents.IncidentsModule` | Incident reporting, updates, status lifecycle, image upload management |

[kotlin-url]: https://kotlinlang.org
[ktor-url]: https://ktor.io
[toolchain-url]: https://kotlin-toolchain.org/dev/

[Kotlin]: https://img.shields.io/badge/Kotlin-2.5.0-blue.svg?logo=data:image/svg+xml;base64,PHN2ZyB2aWV3Qm94PSIwIDAgMjAuNTU0IDIwLjU0MyIgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvc3ZnIj48cmFkaWFsR3JhZGllbnQgaWQ9ImEiIGN4PSIyMi40MzIiIGN5PSIzLjQ5MyIgcj0iMjEuNjc5IiBncmFkaWVudFRyYW5zZm9ybT0ibWF0cml4KDEuMDg1NiAwIDAgMS4wODU2IC00LjQ4NDIgLTIuOTUxMSkiIGdyYWRpZW50VW5pdHM9InVzZXJTcGFjZU9uVXNlIj48c3RvcCBzdG9wLWNvbG9yPSIjZTQ0ODU3IiBvZmZzZXQ9Ii4wMDMiLz48c3RvcCBzdG9wLWNvbG9yPSIjYzcxMWUxIiBvZmZzZXQ9Ii40NjkiLz48c3RvcCBzdG9wLWNvbG9yPSIjN2Y1MmZmIiBvZmZzZXQ9IjEiLz48L3JhZGlhbEdyYWRpZW50PjxwYXRoIGQ9Im0yMC41NTQgMjAuNTQzaC0yMC41NTR2LTIwLjU0M2gyMC41NTRsLTEwLjQ4OSAxMC4xMTl6IiBmaWxsPSJ1cmwoI2EpIi8+PC9zdmc+
[Ktor]: https://img.shields.io/badge/Ktor-3.6.0-blue.svg?logo=data:image/svg+xml;base64,PHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHZpZXdCb3g9IjAgMCA0OCA0OCI+PGxpbmVhckdyYWRpZW50IGlkPSJnIiB4MT0iMSIgeTE9IjE3IiB4Mj0iMzEiIHkyPSI0NyIgZ3JhZGllbnRVbml0cz0idXNlclNwYWNlT25Vc2UiPjxzdG9wIG9mZnNldD0iMCIgc3RvcC1jb2xvcj0iIzZiNTdmZiIvPjxzdG9wIG9mZnNldD0iLjUiIHN0b3AtY29sb3I9IiNmZjQ1ZWQiLz48c3RvcCBvZmZzZXQ9IjEiIHN0b3AtY29sb3I9IiNkZDEyNjUiLz48L2xpbmVhckdyYWRpZW50PjxwYXRoIGQ9Im00OCAzMi0xNiAxNkwwIDE2IDE2IDAgNDggMzJ6IiBmaWxsPSJ1cmwoI2cpIi8+PHBhdGggZD0iTTMyIDE2SDE2djE2aDE2eiIgZmlsbD0iIzAwMCIvPjwvc3ZnPg==
[Kotlin Toolchain]: https://img.shields.io/badge/Kotlin_Toolchain-0.13-blue.svg?logo=data:image/svg+xml;base64,PHN2ZyB3aWR0aD0iNDAiIGhlaWdodD0iNDAiIHZpZXdCb3g9IjAgMCA0MCA0MCIgZmlsbD0ibm9uZSIgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvc3ZnIj4KPHBhdGggZD0iTTM2IDM2SDRMMjYuMjExNyA0SDM1Ljk3NzhMMzYgMzZaTTI2LjA2NjYgMTkuNjA4M0wyMS40NDM5IDI2LjI2ODFIMjYuMDY2NlYxOS42MDgzWiIgZmlsbD0idXJsKCNwYWludDBfbGluZWFyXzM3NzJfMTU0KSIvPgo8ZGVmcz4KPGxpbmVhckdyYWRpZW50IGlkPSJwYWludDBfbGluZWFyXzM3NzJfMTU0IiB4MT0iMTEuODcwMyIgeTE9IjExLjg3NzgiIHgyPSIzNi4yOTAzIiB5Mj0iMzYuMjg3MSIgZ3JhZGllbnRVbml0cz0idXNlclNwYWNlT25Vc2UiPgo8c3RvcCBvZmZzZXQ9IjAuMjEyMTciIHN0b3AtY29sb3I9IiMzQkVBNjIiLz4KPHN0b3Agb2Zmc2V0PSIwLjc1MjU0IiBzdG9wLWNvbG9yPSIjMDg3Q0ZBIi8+CjwvbGluZWFyR3JhZGllbnQ+CjwvZGVmcz4KPC9zdmc+Cg==
