# RAMOBO

**Smarter Schools. Better Management.**  
Multi-tenant CBC school management SaaS for private schools in Kenya, served on a single
main domain: **https://mtandaolabs.com** (no school subdomains).

## Repository layout

| Path | Purpose |
| --- | --- |
| `backend/` | Java 25 LTS (Eclipse Temurin) + Spring Boot 4.2.1 modular monolith, PostgreSQL, Flyway, RLS |
| `packages/shared/` | Shared TypeScript contracts, API client and brand constants |
| `web/` | React + TypeScript + Vite web application, PWA service worker, homepage download center |
| `android/` | Capacitor 9 Android shell wrapping the shared React application |
| `windows/` | Tauri 2 Windows desktop shell wrapping the shared React application |
| `PLAN/` | SRS, locked builder plan and brand assets |
| `docs/` | Static GitHub Pages project page (https://braxton0054.github.io/RAMBO/) |
| `.github/workflows/ci.yml` | Native CI matrix for backend, web, Android and Windows (no Docker) |

## Platform stack

- Java: Eclipse Temurin 25.0.5.1 LTS (`/usr/lib/jvm/temurin-25-jdk-amd64`)
- Spring Boot 4.2.1, Maven 3.10.3 (`backend/mvnw`)
- PostgreSQL 16 with Flyway migrations and Row-Level Security
- Node 24+ for Capacitor 9 (web works on Node 22+), pnpm 9.15.0
- Android SDK platform 37.0 / build-tools 37.0.0
- Rust stable + Tauri 2 for Windows
- Native Ubuntu VPS deployment with systemd + Caddy + HTTPS. No Docker anywhere.

## Backend

```bash
export JAVA_HOME=/usr/lib/jvm/temurin-25-jdk-amd64
cd backend
./mvnw test
./mvnw spring-boot:run
```

Defaults: API on `http://localhost:8081` (port 8080 is used by code-server on this host),
database `ramobo` on `127.0.0.1:5432`. Configure with `SERVER_PORT`, `DB_URL`,
`DB_USERNAME`, `DB_PASSWORD`.

The integration tests use `ramobo_test` on local PostgreSQL. Start PostgreSQL and create the
role/database once:

```bash
sudo -u postgres psql -c "CREATE ROLE ramobo LOGIN PASSWORD 'ramobo_dev_password';"
sudo -u postgres createdb -O ramobo ramobo
sudo -u postgres createdb -O ramobo ramobo_test
```

### Implemented backend capabilities

- Flyway migrations `V1__platform_tenancy.sql` and `V2__saas_core.sql`: schools,
  memberships, learners, users, bearer sessions, plans, subscriptions, app releases, audit logs.
- PostgreSQL Row-Level Security with transaction-local `app.current_school_id` and
  `app.current_user_id`; verified by cross-tenant integration tests.
- Public APIs: plans, school registration, public school page by slug, releases and
  `GET /api/app/version` for auto-update checks.
- Authentication: `POST /api/auth/login` issues a 7-day opaque bearer token (SHA-256 hashed
  in `auth_sessions`), `GET /api/auth/me`, `POST /api/auth/logout`.
- Platform console APIs: summary, list/view schools, approve (starts the 3-month trial),
  reject, suspend and reactivate. Only `SUPER_ADMIN` can mutate; `PLATFORM_SUPPORT` is read-only.
- School workspace APIs: school profile, dashboard, learner register and learner creation,
  protected by active school membership and tenant RLS.
- CBC academic structure APIs: academic years and terms, classes and streams, learning areas,
  all tenant-scoped and restricted to school administrators for writes.
- Guardian APIs: guardian directory, guardian creation and learner-guardian links with
  relationship, primary-guardian and pickup permissions.
- First super admin is bootstrapped from `BOOTSTRAP_ADMIN_EMAIL` / `BOOTSTRAP_ADMIN_PASSWORD`
  environment variables; no credentials are stored in the repository.

## Web app

```bash
pnpm install
pnpm --filter @ramobo/web build     # typecheck + production bundle in web/dist
pnpm --filter @ramobo/web dev       # http://localhost:5173 with /api proxy to :8081
```

Implemented views: marketing homepage with pricing and download center, school registration,
central sign in, platform console, school workspace with learner register, CBC academics
(years, terms, classes, streams, learning areas), guardians, and public school pages at
`/schools/<slug>`. A service worker (`web/public/sw.js`) keeps the shell fresh.

## Android app

Native project lives in `android/android` (Capacitor 9). Capacitor 9 requires Node 24+.

```bash
export PATH=/root/.nvm/versions/node/v26.13.1/bin:$PATH
pnpm install
pnpm --filter @ramobo/web build
cd android && pnpm exec cap sync android
cd android
export ANDROID_HOME=/opt/android-sdk
./gradlew assembleDebug
# APK: android/android/app/build/outputs/apk/debug/app-debug.apk
```

The Android shell loads the shared web app and points API calls at
`https://mtandaolabs.com` when running natively.

## Windows app

Tauri 2 project lives in `windows/src-tauri`; the web UI is the shared React build.

```bash
pnpm --filter @ramobo/windows check   # cargo check on Linux with Tauri system libraries
pnpm --filter @ramobo/windows build   # builds the NSIS .exe installer on Windows
```

On this Linux host the Tauri system libraries (`libwebkit2gtk-4.1-dev`, `libgtk-3-dev`,
`librsvg2-dev`, `patchelf`, `libayatana-appindicator3-dev`) are installed. The Windows CI job
builds the `.exe` installer on `windows-latest`.

## Domain, deployment and downloads

- Main domain: **https://mtandaolabs.com**; `www.mtandaolabs.com` redirects to the apex.
- Caddy site: `/etc/caddy/sites/ramobo.caddy`
  - Serves the built web app from `/var/www/ramobo/app` with SPA fallback.
  - Reverse-proxies `/api/*` and `/actuator/*` to `127.0.0.1:8081`.
  - Serves `/downloads/*` from `/var/www/ramobo/downloads`.
- Backend systemd unit: `ramobo.service`, environment in `/etc/ramobo/ramobo.env`.
- Local deployment credentials for the initial platform administrator are stored only on the
  server in `/root/.ramobo-admin-credentials` (mode `600`).

## CI and automatic releases

`.github/workflows/ci.yml` runs four native jobs on every push and pull request:

1. Backend on Ubuntu with native PostgreSQL service (no containers), running `./mvnw clean verify`.
2. Web build and typecheck.
3. Signed Android release APK build with Capacitor sync.
4. Windows NSIS `.exe` build with Tauri 2.

On every push to `main`, after all four jobs pass, a `publish` job creates/updates the
GitHub Release `latest` with `ramobo-android.apk`, `ramobo-windows-setup.exe` and
`ramobo-web.tar.gz`.

The VPS runs `ramobo-release-sync.timer` every five minutes. It downloads the latest
release assets, updates the download center files and the `app_releases` metadata, and
deploys the web build to `/var/www/ramobo/app` with `rsync --delete`. Pushing to `main`
therefore updates the live web app, the Android APK and the Windows installer
automatically, with no manual upload step.
