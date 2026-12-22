# RAMOBO Builder Plan v1.1

**Product:** RAMOBO — Multi-Tenant CBC School Management SaaS  
**Market:** Private schools in Kenya  
**Repository:** `braxton0054/RAMBO`  
**Domain:** `https://mtandaolabs.com` — single main domain, no school subdomains  
**Backend:** Java 25 (Eclipse Temurin LTS) + Spring Boot 4.2.x + Maven 3.10.3  
**Database:** PostgreSQL  
**Auth:** Self-hosted Keycloak (OAuth 2.0 / OpenID Connect)  
**Clients:** React + TypeScript web, Capacitor Android, Tauri Windows — built together  
**Deployment:** Native Ubuntu VPS with systemd + Caddy + HTTPS (no Docker)  
**Status:** Locked build plan — all decisions resolved

---

## 1. Locked Decisions

1. **Product name:** RAMOBO is the product brand. The repository and local folder remain `RAMBO`.
2. **School registration:** Schools submit a registration request; Super Admin approves it before the three-month trial starts. Super Admin can also create/invite a school directly.
3. **Trial eligibility:** One trial per verified school. Duplicate detection uses normalized school name, domain, phone and email; ambiguous cases require Super Admin review.
4. **Data retention after expiry:** School data is retained while the account exists. After 24 months expired, the school receives notice and an export window before archival/deletion under the privacy policy.
5. **Receipts during expiry:** Generating, viewing, printing and downloading receipts is blocked for all school users and parents while expired. Receipt history is preserved and restored on renewal.
6. **School fee PayPal:** Each school connects its own PayPal Business account. Support is enabled per school after account/currency verification. Store provider currency, original amount, KES amount and captured rate; never pool school funds.
7. **Class teacher:** Exactly one responsible class teacher per class-stream at a time. Temporary replacement is an audited reassignment that preserves historical records.
8. **Result approval:** Every formally submitted assessment requires Headteacher or authorised academic approver approval before publication. Term report cards require final approval before publication.
9. **School terms:** Default Kenyan three-term calendar template; each school can configure its own number of terms and dates.
10. **Messaging channels:** Initial release supports in-app notifications and email. SMS and WhatsApp are later extensions.
11. **Optional modules:** Core school management is in the base plan. Optional modules (boarding, transport, library, meals, custom services) are priced separately by Super Admin and may be bundled or discounted per school.
12. **Deployment:** No Docker anywhere in development, testing or production. All services run natively on Ubuntu with systemd, Caddy reverse proxy and HTTPS.
13. **Domain and tenancy routing:** The platform uses the single main domain `https://mtandaolabs.com` for platform pages, school portals, parents and learners. No per-school subdomains are used. The active school is determined from the authenticated user's authorised school memberships and server-side validation; public school pages use a server-resolved path such as `/schools/<slug>`.
14. **Build all clients together:** The web application, Android application and Windows desktop application are developed together from Phase 0/1 against shared API contracts, types, auth, business rules, offline sync and release pipeline. No client is postponed until the backend is finished.
15. **Download center:** The public web application homepage at `https://mtandaolabs.com` provides the official downloads for the Windows installer (`.exe`) and Android app (`.apk`). Download links point to the latest signed release artifacts with version and release notes.
16. **Automatic background sync:** Web, Android and Windows clients automatically sync queued local changes in the background when connectivity returns, in addition to manual "Sync Now". Users see pending count, last sync time, errors and conflicts.
17. **Automatic background updates:** Web, Android and Windows clients check for updates automatically in the background. Updates are signed and verified before install: Tauri updater for Windows, signed APK/in-app update flow for Android, service worker asset update for web. Active work is never interrupted; the user is prompted when an install/restart is required.

---

## 2. Architecture Baseline

- **Repository layout:** Backend (`/backend`), shared web/TS packages (API client, types, design system, sync engine), web app (React + TypeScript), Android app (Capacitor wrapper around shared React app), Windows app (Tauri wrapper around shared React/desktop app), deployment scripts and docs.
- **Backend:** Modular monolith in Spring Boot 4, REST API, Flyway migrations, OpenAPI documentation.
- **Tenancy:** Shared database/schema with `school_id` on every school-owned table, composite tenant-aware foreign keys, PostgreSQL Row-Level Security, and server-side tenant resolution from authenticated membership plus a server-validated active school selection.
- **Identity:** Keycloak OIDC; MFA required for Super Admin; permission-code authorization enforced at API level; shared auth flow across web, Android and Windows.
- **Financial integrity:** Append-only ledger, reversal corrections, idempotent payment callbacks, transactional allocation.
- **Offline sync:** Shared sync engine with operation UUID, school/user/device/record IDs, operation type, base version, payload and status; server revalidation, idempotency, conflict reporting and incremental cursors; automatic background sync plus manual sync.
- **Updates and distribution:** Web homepage download center for Windows `.exe` and Android `.apk`; signed release artifacts; background update checks, download and install; web service worker updates.
- **Files:** S3-compatible object storage (Contabo); private buckets, signed access, type/size validation.
- **Observability:** Structured logs, health checks, metrics, audit logs for sensitive actions, automated encrypted backups tested with restore drills.
- **CI/CD:** GitHub Actions matrix building and testing backend, web, Android and Windows together on every change, plus release artifact publishing.

---

## 3. Builder Phases

### Phase 0 — Foundation Design & Cross-Client Lock
**Deliverables**
- Final ERD and Flyway migration plan covering all catalogue tables.
- Tenant model, RLS policies, composite FK standards and permission-code matrix.
- REST API conventions, error envelope, pagination/filtering/versioning standards.
- Shared TypeScript contracts, design tokens and RAMOBO brand system for all clients.
- Offline sync protocol, background sync design, device registration/revocation design.
- Update architecture: signing keys (Android keystore, Tauri updater key), release channels, artifact storage and web download center rules.
- Monorepo structure, CI matrix and native development setup (PostgreSQL, Keycloak, Java 25, Maven 3.10.3, Node, Android SDK, Tauri/Rust toolchain).

**Exit criteria**
- Schema, API style, permissions, sync/update protocol and wireframes approved.
- Backend, web, Android and Windows shells all build in CI from the same repository.

### Phase 1 — Backend Foundation & Shared Client Shells
**Deliverables**
- Modular Spring Boot structure, shared kernel, Flyway baseline, PostgreSQL, Keycloak OIDC, Spring Security.
- Tenant context filter from authenticated membership and validated school selection; RLS.
- Shared TypeScript API client/types package; shared auth and sync-engine skeleton.
- Buildable React web shell, Capacitor Android shell and Tauri Windows shell using RAMOBO branding.
- Cross-tenant integration test harness on local PostgreSQL; health, OpenAPI and CI matrix.
- Version/update-check endpoint and release metadata skeleton.

**Exit criteria**
- Automated tests prove tenant A cannot read/write tenant B data.
- Web, Android and Windows shells build successfully in CI and talk to the shared auth/API layer.

### Phase 2 — Platform & SaaS Core Across All Clients
**Deliverables**
- Super Admin and Platform Support access with mandatory MFA for Super Admin.
- School registration, approval, onboarding, profiles, branding, settings, module activation on the main domain (no per-school subdomains).
- School users, invitations, roles, permission codes, suspension/deactivation and audit logs.
- Subscription plans, configurable monthly/quarterly/annual prices, plan modules, discounts, trials, renewals and expiry reminders.
- Restricted-mode policy enforced at API level.
- Cash activation keys and subscription payments (M-Pesa, PayPal, cash).
- Public web homepage with official Windows (`.exe`) and Android (`.apk`) download center (artifacts become available from Phase 7 release pipeline).
- Sign-in, account switching and basic dashboards on web, Android and Windows.

**Exit criteria**
- Acceptance criterion F passes end-to-end.
- All three clients authenticate through the shared backend and respect restricted mode.

### Phase 3 — School Setup, Staff, Admissions & Learners Across Clients
**Deliverables**
- Academic years, configurable terms/calendar, classes, streams, learning areas, CBC strands/sub-strands.
- Staff profiles, class-teacher assignment (single active responsible teacher per stream), subject-teacher assignments with history.
- Admissions, document upload, review/accept/waitlist/reject, conversion to learner.
- Learner profiles, admission numbers, photos, documents, health notes, consents, enrolments, promotion/repetition/transfer/leaver history.
- Guardians, learner-guardian links, per-child guardian permissions, KEMIS-ready exports.
- Web: full administration and admissions screens.
- Windows: admissions, learner registration and learner management screens with offline-ready local storage.
- Android: teacher class lists and parent/learner profile views with offline cache.

**Exit criteria**
- Acceptance criteria B and C pass.
- Same records created/edited on one client sync correctly to all three clients.

### Phase 4 — Fees, Payments & Receipts Across Clients
**Deliverables**
- Fee accounts, fee items, structures, charges, credits, adjustments, bursaries/waivers, opening arrears; append-only ledger.
- Bursar bank/cash payment recording and reconciliation.
- One parent payment covering multiple children with multiple allocations.
- School-owned M-Pesa Daraja and PayPal integrations with encrypted credentials, server-side verification and idempotent callbacks.
- Unmatched, partial, overpaid, reversed and duplicate payment handling.
- Receipt numbering, storage and expiry restrictions.
- Web: bursar finance administration and parent portal payment flow.
- Windows: fee structures, payment recording, receipts, statements, printing and offline fee operations.
- Android: parent fee balances, payment initiation, payment history and notices.

**Exit criteria**
- Acceptance criterion E passes.
- Ledger invariants, duplicate callback and multi-child allocation tests pass; client sync keeps financial records append-only.

### Phase 5 — Academic Operations & Communication Across Clients
**Deliverables**
- Attendance, CBC assessments (EE/ME/AE/BE, sub-levels, scores, comments, bulk entry, Excel import, history).
- Result workflow: draft → validate → class teacher submit → approver approve/return → publish.
- Report cards, termly reports, KNEC CBA export preparation.
- Timetables, periods, rooms, conflict detection; schemes of work, lesson plans, homework and resources.
- Announcements, in-app and email notifications with delivery status; offline drafts.
- Web: full academic, timetable, communication, parent and learner portals.
- Android: teacher attendance and assessment entry, parent/learner views, notices, push notification foundation.
- Windows: attendance, assessment drafts, report cards and printing.

**Exit criteria**
- Acceptance criterion D passes.
- Published results cannot be silently overwritten; offline drafts from Android/Windows submit safely to the same workflow.

### Phase 6 — Shared Offline Sync, Background Sync & Conflicts
**Deliverables**
- Shared sync engine: operation queue, idempotency, incremental cursors, retry/backoff, resumable upload and conflict review.
- Web: service worker + IndexedDB offline scopes and automatic background sync.
- Android: encrypted SQLite, WorkManager/background sync, device registration/revocation.
- Windows: encrypted SQLite, background sync worker, device registration/revocation.
- Conflict rules per domain (financial append-only, attendance/assessment review, learner field-level, timetable server-authoritative, messages/report cards drafts).
- UI for last sync time, pending count, errors, conflicts and manual Sync Now.

**Exit criteria**
- Acceptance criterion G passes on web, Android and Windows.
- Queued changes survive restart, retry without duplication, and revoked devices stop syncing.

### Phase 7 — Automatic Updates & Download Distribution
**Deliverables**
- Public web homepage download center live at `https://mtandaolabs.com` with latest Windows `.exe` installer and Android `.apk`, checksums, version and release notes.
- Signed release pipeline: Tauri Windows installer/updater artifacts and signed Android APK artifacts published from CI.
- Web background updates via service worker (new asset detection and apply on reload).
- Android in-app/background update checker and signed APK install/update flow.
- Windows Tauri background updater: check, download, verify signature, install in background, prompt restart when needed.
- Staged release channels (staging/production), version metadata endpoint, rollback procedure, update audit/status reporting.

**Exit criteria**
- Installing from the main-domain homepage delivers the current release on both Windows and Android.
- Each client detects, downloads and applies a newer background update without interrupting active work.
- Unsigned or mismatched artifacts are rejected.

### Phase 8 — Optional School Modules Across Clients
**Deliverables**
- Boarding, transport, library, meals/feeding and school-defined services.
- Per-school enable/disable, module permissions, module pricing, configuration and reporting.
- Web, Android and Windows access according to role/module enablement.
- Historical data preserved on disable; module sync and update behavior verified.

**Exit criteria**
- Enabling/disabling modules never deletes records; module pricing and permissions work across all clients.

### Phase 9 — Testing, Hardening, Deployment & Go-Live
**Deliverables**
- Full test matrix: multi-tenant isolation, auth, permissions, guardian restrictions, multi-child payments, duplicate callbacks, reversals, subscription expiry, activation keys, teacher assignment, result approval, receipt restrictions, offline sync, conflicts, interrupted sync, background updates, large datasets, file security, backup restore.
- Security review, load testing, monitoring, encrypted off-site PostgreSQL backups and restore drills.
- Native Ubuntu VPS deployment: PostgreSQL, Keycloak, Java backend, static web build, download artifacts, object storage, Caddy reverse proxy, systemd units, HTTPS certificates, firewall.
- CI/CD release pipeline for backend, web, Android and Windows; versioned release notes.
- Pilot school onboarding, feedback fixes, production launch at `https://mtandaolabs.com`.

**Exit criteria**
- Production readiness checklist and restore drill signed off.
- Pilot school workflows and background sync/update flows succeed in production across web, Android and Windows.
