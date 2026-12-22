# RAMOBO Builder Plan v1.0

**Product:** RAMOBO — Multi-Tenant CBC School Management SaaS  
**Market:** Private schools in Kenya  
**Repository:** `braxton0054/RAMBO`  
**Backend:** Java 25 (Eclipse Temurin LTS) + Spring Boot 4.2.x + Maven 3.10.3  
**Database:** PostgreSQL  
**Auth:** Self-hosted Keycloak (OAuth 2.0 / OpenID Connect)  
**Clients:** React + TypeScript web, Capacitor Android, Tauri Windows  
**Domain:** `https://mtandaolabs.com` — single main domain, no school subdomains  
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

---

## 2. Architecture Baseline

- **Backend:** Modular monolith in Spring Boot 4, REST API, Flyway migrations, OpenAPI documentation.
- **Tenancy:** Shared database/schema with `school_id` on every school-owned table, composite tenant-aware foreign keys, PostgreSQL Row-Level Security, and server-side tenant resolution from authenticated membership plus a server-validated active school selection.
- **Identity:** Keycloak OIDC; MFA required for Super Admin; permission-code authorization enforced at API level.
- **Financial integrity:** Append-only ledger, reversal corrections, idempotent payment callbacks, transactional allocation.
- **Offline sync:** Operation UUID, school/user/device/record IDs, operation type, base version, payload, status; server revalidation, idempotency, conflict reporting and incremental cursors.
- **Files:** S3-compatible object storage (Contabo); private buckets, signed access, type/size validation.
- **Observability:** Structured logs, health checks, metrics, audit logs for sensitive actions, automated encrypted backups tested with restore drills.
- **CI/CD:** GitHub Actions for Maven tests, web build, client checks, migrations validation and deployment scripts.

---

## 3. Builder Phases

### Phase 0 — Foundation Design Lock
**Deliverables**
- Final ERD and Flyway migration plan covering all catalogue tables.
- Tenant model, RLS policies and composite FK standards.
- Permission-code matrix for all roles.
- REST API conventions, error envelope, pagination/filtering/versioning standards.
- Wireframes for Super Admin, school admin, teacher, bursar, parent and learner critical workflows.
- Native development setup: PostgreSQL, Keycloak, object storage client, Java 25, Maven 3.10.3, Node toolchain.

**Exit criteria**
- Schema, API style, permission matrix and wireframes approved.
- Local PostgreSQL/Keycloak connectivity proven from the backend.

### Phase 1 — Backend Foundation
**Deliverables**
- Modular Spring Boot project structure and shared kernel (errors, auditing, pagination, IDs).
- Flyway baseline migration and PostgreSQL connection setup.
- Keycloak OIDC integration, Spring Security, JWT validation, role/permission translation.
- Tenant context filter from authenticated membership and validated school selection; RLS session context.
- Cross-tenant integration test harness using local PostgreSQL.
- Health, readiness, OpenAPI and CI pipeline.

**Exit criteria**
- Automated tests prove tenant A cannot read/write tenant B data.
- Context starts cleanly and auth-protected endpoint flow works.

### Phase 2 — Platform & SaaS Core
**Deliverables**
- Super Admin and Platform Support access with mandatory MFA for Super Admin.
- School registration, approval, onboarding, profiles, branding, settings and module activation on the main domain (no per-school subdomains).
- School users, invitations, roles, permission codes, suspension/deactivation and audit logs.
- Subscription plans, configurable monthly/quarterly/annual prices, plan modules, discounts, trials, renewals and expiry reminders.
- Restricted-mode policy enforced at API level (new learner + fee payment allowed for admin/headteacher/bursar; other actions blocked; teachers/parents/learners inactive).
- Cash activation keys: hashed storage, school binding, plan/period binding, single use, expiry, revocation, audit.
- Subscription payments: M-Pesa, PayPal and cash verification flows.

**Exit criteria**
- Acceptance criterion F passes end-to-end.
- Activation keys and restricted-mode API tests pass.

### Phase 3 — School Setup, Staff, Admissions & Learners
**Deliverables**
- Academic years, configurable terms/calendar, classes, streams, learning areas, CBC strands/sub-strands.
- Staff profiles, class-teacher assignment (single active responsible teacher per stream), subject-teacher assignments with history.
- Admissions applications, configurable fields, document upload, review/accept/waitlist/reject, conversion to learner.
- Learner profiles, admission numbers, photos, documents, health notes, consents, enrolments, promotion/repetition/transfer/leaver history.
- Guardians, learner-guardian links, per-child guardian permissions.
- Exports including KEMIS-ready formats and duplicate-learner review.

**Exit criteria**
- Acceptance criteria B and C pass.
- Historical placements remain intact after promotion/transfer/assignment changes.

### Phase 4 — Fees, Payments & Receipts
**Deliverables**
- Fee accounts, fee items, structures, charges, credits, adjustments, bursaries/waivers, opening arrears.
- Bursar bank/cash payment recording and reconciliation.
- One parent payment covering multiple children with multiple allocations; allocation total never exceeds confirmed payment.
- School-owned M-Pesa Daraja (Paybill/Till) and PayPal integrations; encrypted credentials; server-side verification; idempotent callbacks.
- Unmatched, partial, overpaid, reversed and duplicate payment handling.
- Receipt numbering, storage, viewing/printing rules and expiry restrictions.
- Separated SaaS subscription and school fee payment workflows.

**Exit criteria**
- Acceptance criterion E passes.
- Ledger invariants, duplicate callback and multi-child allocation tests pass.

### Phase 5 — Academic Operations & Communication
**Deliverables**
- Daily/class/stream attendance with statuses, corrections history, parent visibility, offline-ready payloads.
- CBC assessment setup, EE/ME/AE/BE with configurable sub-levels, numerical scores, comments, bulk entry, Excel import, version history.
- Result workflow: draft → validate → class teacher submit → approver approve/return → publish.
- Report cards, termly reports, KNEC CBA export preparation.
- Timetables, periods, rooms, conflict detection; schemes of work, lesson plans, homework and resources.
- Announcements, in-app and email notifications with delivery status; offline drafts.

**Exit criteria**
- Acceptance criterion D passes.
- Published results cannot be silently overwritten; corrections require permission and reason.

### Phase 6 — Web Application
**Deliverables**
- React + TypeScript app with RAMOBO teal brand system and responsive enterprise UI.
- Portals for Super Admin, School Admin, Headteacher, Bursar, Teacher, Parent and Learner.
- All administration, admissions, academics, attendance, assessments, fees, reports, notifications, audit and optional-module views.
- Printing/export flows.
- Service worker + IndexedDB offline scopes and durable sync queue.

**Exit criteria**
- Core end-to-end school workflows work in browser.
- Offline attendance/assessment drafts survive reload and sync without duplication.

### Phase 7 — Android Application
**Deliverables**
- React + TypeScript packaged with Capacitor; Android SDK build.
- Sign-in, teacher dashboard/class lists/attendance/assessment entry/results, parent dashboard/multiple children/fees/payments/notices.
- Encrypted local SQLite storage, sync queue, retry/backoff, conflict review, device registration/revocation.
- Push notification foundation.

**Exit criteria**
- Acceptance criterion G passes on Android.
- Offline changes survive app restart and revoked devices stop syncing after server revocation.

### Phase 8 — Windows Desktop Application
**Deliverables**
- React + TypeScript packaged with Tauri.
- Admissions, learner/staff management, fee structures, payment recording, receipts, statements, reports, printing, attendance, assessment drafts.
- Encrypted SQLite offline storage and sync.
- Installer packaging and updates.

**Exit criteria**
- Windows workflows complete against the shared backend.
- Offline sync and printing verified on Windows.

### Phase 9 — Optional School Modules
**Deliverables**
- Boarding, transport, library, meals/feeding and school-defined services.
- Per-school enable/disable, module permissions, module pricing, configuration and reporting.
- Historical data preserved on disable.

**Exit criteria**
- Enabling/disabling modules never deletes records; module pricing and permissions work.

### Phase 10 — Testing, Hardening, Deployment & Go-Live
**Deliverables**
- Full test matrix: multi-tenant isolation, auth, permissions, guardian restrictions, multi-child payments, duplicate callbacks, reversals, subscription expiry, activation keys, teacher assignment, result approval, receipt restrictions, offline sync, conflicts, large datasets, file security, backup restore.
- Security review, load testing, monitoring, encrypted off-site PostgreSQL backups and restore drills.
- Native Ubuntu VPS deployment: PostgreSQL, Keycloak, Java backend, static web build, object storage, Caddy reverse proxy, systemd units, HTTPS certificates, firewall.
- Pilot school onboarding, feedback fixes and production launch.
- GitHub Pages landing page updated for RAMOBO.

**Exit criteria**
- Production readiness checklist signed off.
- Restore drill passes.
- Pilot school core workflows succeed in production.
