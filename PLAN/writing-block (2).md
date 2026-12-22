# RAMOBO
## COMPLETE SCHOOL MANAGEMENT SAAS PROJECT PLAN

**Product Name:** RAMOBO  
**Product Type:** Multi-Tenant School Management SaaS  
**Target Market:** Private Schools in Kenya  
**Design Style:** Premium Enterprise Software  
**Tagline:** Smarter Schools. Better Management.

==================================================
1. BRAND IDENTITY
==================================================

Product Name: RAMOBO

Brand Colours:
- Primary Teal: #087E83
- Deep Teal: #075E63
- White: #FFFFFF
- Background: #F4F9F8
- Dark Text: #15343B
- Border: #DCE8E6

Design Requirements:
- Premium enterprise appearance.
- Clean dashboards.
- Responsive layouts.
- Consistent branding across all applications.
- Professional reports and printable documents.
- Accessible colours and typography.

The same identity must be used across the website, Android application and Windows desktop application.

==================================================
2. SYSTEM OVERVIEW
==================================================

RAMOBO is a multi-tenant school management platform.

It will serve multiple independent schools using one shared backend and database.

The system will consist of:

1. Web Application.
2. Android Application.
3. Windows Desktop Application.
4. Shared Java Backend.
5. Shared PostgreSQL Database.
6. Central Super Admin Dashboard.
7. School-specific portals and dashboards.

All three applications must be developed together as part of the same project from the first phase, sharing API contracts, authentication, business rules, types, offline sync and release/update pipeline. No client is postponed until the backend is complete.

They must share:
- Authentication.
- Database.
- APIs.
- Business logic.
- User permissions.
- School configurations.
- Financial records.
- Offline synchronisation.

iOS is deferred.

==================================================
3. TECHNOLOGY STACK
==================================================

BACKEND:
- Java 25.
- Spring Boot 4.x.
- REST APIs.
- Maven.
- Flyway database migrations.

WEB:
- React.
- TypeScript.
- Responsive design.

ANDROID:
- React.
- TypeScript.
- Capacitor.
- Android SDK.

WINDOWS DESKTOP:
- React.
- TypeScript.
- Tauri.

DATABASE:
- PostgreSQL.

AUTHENTICATION:
- Keycloak.
- OAuth 2.0.
- OpenID Connect.

OFFLINE STORAGE:
- IndexedDB for web.
- SQLite for Android.
- SQLite for Windows.

FILE STORAGE:
- Contabo S3-compatible object storage.

DEPLOYMENT:
- Native Ubuntu VPS.
- systemd services.
- Caddy HTTPS reverse proxy.
- No Docker.

All technology versions must be checked for compatibility before implementation.

==================================================
4. MULTI-TENANT ARCHITECTURE
==================================================

Every school operates independently inside RAMOBO.

All schools are accessed through the single main domain:

https://mtandaolabs.com

There are no per-school subdomains. School context is established after
sign-in from the user's authorised school memberships, or through a
server-resolved school path for public school pages.

Each school receives:
- Unique school account.
- School logo.
- School name.
- School colours.
- Contact details.
- School-specific settings.
- Independent users and permissions.
- Independent financial records.
- Independent academic records.

All schools share the same application deployment and backend.

Strict tenant isolation is mandatory.

A school must never access another school's:
- Learners.
- Teachers.
- Guardians.
- Payments.
- Results.
- Documents.
- Reports.
- Settings.

The backend must determine the active school from the authenticated membership and server-side validation of the selected school. Never trust a school ID supplied by the client alone.

==================================================
5. SCHOOL SUBSCRIPTIONS
==================================================

Each school pays for its subscription independently.

Billing periods:
- Monthly.
- Quarterly.
- Annually.

Each new school receives a free three-month trial beginning on its joining date.

The Super Admin controls:
- Subscription plans.
- Monthly prices.
- Quarterly prices.
- Annual prices.
- Optional module prices.
- School-specific discounts.
- Negotiated prices.
- Trial management.
- Renewals.
- Expiry.
- Payment verification.

Prices must never be hardcoded.

Payment methods:

1. M-Pesa.
2. PayPal.
3. Cash.

CASH ACTIVATION:

1. School pays RAMOBO manually.
2. Platform team verifies the payment.
3. Platform team generates a secure activation key.
4. Key is sent to the school.
5. School redeems the key.
6. Subscription activates or renews.

Activation keys must:
- Be single-use.
- Be tied to a specific school.
- Be tied to a subscription period.
- Have expiry dates.
- Have unused, used, expired and revoked statuses.
- Store a hash rather than the original key.

M-Pesa and PayPal payments must be verified server-side before activation.

Price changes normally apply at renewal. Preserve the price paid for an existing subscription period.

==================================================
6. EXPIRED SUBSCRIPTION RESTRICTIONS
==================================================

When a school's subscription expires:

The following users may still log in:
- School Administrator.
- Headteacher.
- Bursar.

They may:
- Add new learners.
- Record fee payments.

They may not:
- Edit existing records.
- Edit normal school settings.
- View reports.
- Generate receipts.
- View receipts.
- Print receipts.
- Download receipts.

The following users become inactive:
- Teachers.
- Parents.
- Learners.

All school data remains preserved.

After successful renewal, normal access is restored.

==================================================
7. SCHOOL FEES AND PAYMENTS
==================================================

Each school connects its own payment accounts.

Supported:
- M-Pesa Paybill.
- M-Pesa Till.
- Daraja API credentials.
- School-owned PayPal business account.

School fee payments go directly to the individual school's account.

RAMOBO must never pool school fee collections into a central platform account.

Parent payment features:
- View fee balances.
- View charges.
- View payment history.
- Initiate M-Pesa payments.
- Initiate PayPal payments.
- Pay for multiple children.
- View receipts when subscription access permits.

ONE PARENT PAYING FOR MULTIPLE CHILDREN:

A parent can make one payment covering several children.

The database must support:
- One payment transaction.
- Multiple learner fee accounts.
- Multiple payment allocations.
- Allocation amounts for each child.
- Consolidated payment information.

The total allocated amount must never exceed the confirmed payment amount.

Payment processing must support:
- Duplicate callback protection.
- Payment verification.
- Unmatched payments.
- Partial payments.
- Overpayments.
- Reversals.
- Refunds.
- Reconciliation.

Bursars can separately record verified bank and cash payments.

SaaS subscription payments and school fee payments must remain separate.

==================================================
8. ACADEMIC STRUCTURE
==================================================

Each school can configure:

- Academic years.
- Terms.
- Classes.
- Grades.
- Streams.
- Learning areas.
- Subjects.
- CBC strands.
- CBC sub-strands.

A class may have multiple streams.

Example:

Grade 5
- Grade 5 East.
- Grade 5 West.
- Grade 5 North.

Schools can create, rename and archive streams.

Learner enrolment must preserve historical academic placement.

The system must support:
- Promotion.
- Repetition.
- Transfers.
- Leavers.
- Historical enrolments.

Three terms may be provided as the default calendar, but schools can configure their own academic calendars.

==================================================
9. TEACHERS AND ASSIGNMENTS
==================================================

CLASS TEACHERS:

Each class stream has exactly ONE responsible class teacher at a time.

The class teacher is responsible for final student marks entry and submission.

SUBJECT TEACHERS:

The system supports:
- One teacher teaching several subjects.
- One teacher teaching the same subject in different streams.
- Different teachers teaching the same subject in different streams.
- Multiple subject teachers contributing where enabled.

Teacher assignments must preserve historical records.

Teachers should only access their authorised classes, streams and learning areas.

==================================================
10. CBC ASSESSMENTS AND RESULTS
==================================================

The assessment system must support:

- EE.
- ME.
- AE.
- BE.
- Configurable sub-levels.
- Numerical scores.
- Qualitative comments.
- Tests.
- Projects.
- Practical assessments.
- Assignments.
- Learning area comments.

RESULT WORKFLOW:

1. Class teacher selects assigned class and stream.
2. Selects learning area and assessment.
3. Enters learner marks.
4. Saves draft.
5. Validates results.
6. Submits final class results.
7. Headteacher or authorised academic administrator reviews.
8. Results are approved or returned.
9. Approved results are published.
10. Parents and learners view published results according to permissions.

The system must support:
- Bulk mark entry.
- Excel imports.
- Drafts.
- Validation.
- Corrections with reasons.
- Result version history.
- Report cards.
- Termly reporting.
- KNEC CBA export preparation.

No automatic KNEC integration is assumed without confirmed official API access.

==================================================
11. LEARNERS AND ADMISSIONS
==================================================

Features:
- Online admissions.
- Application forms.
- Admission numbers.
- Learner profiles.
- Learner photographs.
- Documents.
- Class enrolment.
- Promotion.
- Transfers.
- Repetition.
- Leaving records.
- Learner ID cards.
- QR codes.

No fixed maximum number of learners per school.

The platform must scale as schools grow.

==================================================
12. PARENTS AND GUARDIANS
==================================================

A learner may have multiple guardians.

One guardian may be connected to multiple learners.

Different guardians may have different permissions for the same child.

Example permissions:
- View results.
- View attendance.
- View fee balance.
- Make payments.
- View notices.
- Receive notifications.
- Access learner documents where authorised.

Permissions must be configured separately for each guardian-child relationship.

The parent dashboard must support switching between multiple children.

==================================================
13. STAFF AND USERS
==================================================

Suggested roles:

PLATFORM:
- Super Admin.
- Platform Support.

SCHOOL:
- School Administrator.
- Headteacher.
- Bursar.
- Teacher.
- Parent/Guardian.
- Learner.
- Librarian.
- Transport Staff.
- Boarding Staff.

Use permission codes rather than relying only on role names.

All sensitive activities must be audited.

==================================================
14. ATTENDANCE
==================================================

Features:
- Daily attendance.
- Class attendance.
- Stream attendance.
- Present.
- Absent.
- Late.
- Excused.
- Attendance corrections.
- Attendance history.
- Parent attendance view.
- Attendance reports.

Offline attendance must be supported with conflict detection.

==================================================
15. OPTIONAL SCHOOL SERVICES
==================================================

Each school enables only the services it offers.

Possible modules:

1. Boarding.
2. Transport.
3. Library.
4. Meals and feeding.
5. Other configurable school services.

Each module must have:
- Enable/disable settings.
- Module permissions.
- School-specific configuration.
- Optional pricing.
- Historical records.

Disabling a module must never delete historical data.

The Super Admin controls optional module pricing.

==================================================
16. OTHER SYSTEM MODULES
==================================================

ADMISSIONS:
- Applications.
- Admission approval.
- Admission documents.

TIMETABLE:
- Class timetables.
- Teacher timetables.
- Room assignments.
- Conflict detection.

LESSON MANAGEMENT:
- Schemes of work.
- Lesson plans.
- Homework.
- Learning resources.

COMMUNICATION:
- Announcements.
- In-app notifications.
- Email notifications.
- Push notifications later.

DOCUMENTS:
- Learner documents.
- Staff documents.
- School documents.
- Secure object storage.

ID CARDS:
- Learner cards.
- Staff cards.
- School logo.
- Photograph.
- Admission/staff number.
- QR code.

REPORTS:
- Attendance reports.
- Financial reports.
- Academic reports.
- Learner reports.
- Staff reports.
- Export and printing.

EXPENSES:
- School expense records may be added.
- Payroll is out of scope.

==================================================
17. OFFLINE SYNCHRONISATION
==================================================

Offline functionality is required for all three applications.

WEB:
- Service worker.
- IndexedDB.

ANDROID:
- SQLite.

WINDOWS:
- SQLite.

PostgreSQL remains the authoritative server database.

Offline operations must contain:
- Operation UUID.
- School ID.
- User ID.
- Device ID.
- Record ID.
- Operation type.
- Client timestamp.
- Base server version.
- Payload.
- Synchronisation status.

Synchronisation must support:
- Durable operation queues.
- Idempotency.
- Incremental downloads.
- Retry and backoff.
- Conflict detection.
- Manual Sync Now.
- Failed operation review.
- Last successful sync time.
- Device registration and revocation.

CONFLICT RULES:

Financial records:
- Never use last-write-wins.
- Use append-only ledger events.

Attendance:
- Preserve history.
- Review conflicting edits.

Assessment results:
- Version control.
- Review concurrent edits.

Learner records:
- Detect stale versions.
- Resolve field-level conflicts.

Timetables:
- Server-approved version is authoritative.

Report cards:
- Offline drafts.
- Server approval and publication.

Messages:
- Offline drafts.
- Delivery after online confirmation.

A lost offline device cannot be remotely wiped until it reconnects. This limitation must be documented.

BACKGROUND SYNCHRONISATION:
- Clients synchronise queued operations automatically in the background when online.
- Manual Sync Now remains available.
- Background sync respects device power/data constraints where supported and reports pending count, last sync time, errors and conflicts.

AUTOMATIC UPDATES:
- The web homepage hosts official Windows .exe and Android .apk downloads with version and release notes.
- Web, Android and Windows clients check for updates automatically in the background.
- Updates are signed and verified before installation.
- Windows uses Tauri updater; Android uses signed APK/in-app update flow; web uses service worker asset updates.
- Active work is never interrupted; the user is prompted when install/restart is required.

==================================================
18. DATABASE DESIGN
==================================================

DATABASE:
PostgreSQL.

PRIMARY KEYS:
UUID.

TENANT RULE:
Every school-owned table must have school_id directly or through an enforced tenant-aware relationship.

COMMON FIELDS:
- id.
- school_id.
- created_at.
- updated_at.
- created_by.
- updated_by.
- version where required.

CORE TABLES:

PLATFORM AND TENANCY:
- schools
- school_domains
- school_profiles
- school_settings
- school_modules
- users
- school_users
- school_roles
- permissions
- role_permissions
- school_user_roles
- platform_staff
- platform_roles
- platform_user_roles

SUBSCRIPTIONS:
- subscription_plans
- subscription_plan_prices
- subscription_plan_modules
- school_subscriptions
- school_subscription_modules
- school_discounts
- subscription_payments
- cash_activation_keys
- platform_payment_events

ACADEMICS:
- academic_years
- terms
- school_classes
- class_streams
- learning_areas
- class_learning_areas
- cbc_strands
- cbc_sub_strands

LEARNERS:
- learners
- learner_enrolments
- guardians
- learner_guardians
- guardian_permissions
- admission_applications
- learner_documents
- learner_health_notes
- consent_records

STAFF:
- staff_profiles
- class_teacher_assignments
- subject_teacher_assignments

TIMETABLE:
- rooms
- timetable_periods
- timetable_entries

ATTENDANCE:
- attendance_sessions
- attendance_records
- attendance_change_history

ASSESSMENTS:
- assessment_types
- assessment_periods
- assessments
- assessment_results
- assessment_result_history
- result_submissions
- report_cards
- report_card_learning_areas
- knec_export_batches

FEES:
- fee_accounts
- fee_items
- fee_structures
- fee_structure_items
- fee_charges
- fee_credits
- school_payment_accounts
- fee_payments
- payment_allocations
- fee_receipts
- bank_cash_payment_records
- financial_adjustments
- payment_provider_events

OPTIONAL SERVICES:
- boarding_houses
- boarding_rooms
- boarding_beds
- boarding_allocations
- boarding_events
- transport_routes
- transport_vehicles
- transport_stops
- transport_assignments
- transport_attendance
- library_items
- library_copies
- library_loans
- library_reservations
- library_fines
- meal_plans
- meal_services
- meal_attendance
- meal_charges
- service_catalogue
- school_service_configurations

COMMUNICATION:
- announcements
- notifications
- message_threads
- messages

FILES AND OPERATIONS:
- stored_files
- school_audit_logs
- platform_audit_logs
- registered_devices
- sync_operations
- sync_cursors
- webhook_events

DATABASE RELATIONSHIP RULES:

1. One school has many learners.
2. One school has many users.
3. One class has many streams.
4. One learner has many historical enrolments.
5. One learner may have many guardians.
6. One guardian may have many learners.
7. Guardian permissions belong to the specific guardian-child relationship.
8. One class stream has one active responsible class teacher.
9. A teacher may have multiple subject assignments.
10. One payment may have many allocations.
11. One parent payment may cover multiple children.
12. One assessment has many learner results.
13. One school has one or more subscription periods over time.

DATABASE INTEGRITY:

- Use foreign keys.
- Use composite tenant-aware foreign keys.
- Use unique constraints.
- Use check constraints.
- Use database indexes.
- Use PostgreSQL Row-Level Security.
- Use transactions for financial operations.
- Keep immutable financial history.
- Never trust client-supplied tenant identity.

This is the logical table catalogue. Each table's final physical column definitions, types, constraints and indexes must be implemented and tested through Flyway migrations before production.

==================================================
19. SECURITY
==================================================

Security requirements:

- Keycloak authentication.
- Role-based and permission-based access.
- Strict tenant isolation.
- Encrypted provider credentials.
- Secure file access.
- HTTPS.
- Database backups.
- Audit logs.
- Device registration.
- Device revocation.
- Session management.
- Secure activation keys.
- Payment callback verification.
- Protection against duplicate transactions.
- Restricted access to sensitive learner health information.

Platform Support access to school data must be authorised, time-bound and audited.

==================================================
20. WEB APPLICATION
==================================================

The web application is the main administration platform.

It must include:
- Super Admin dashboard.
- School dashboard.
- School configuration.
- Admissions.
- Learners.
- Guardians.
- Staff.
- Academics.
- Attendance.
- CBC assessments.
- Fees.
- Reports.
- Optional services.
- Parent portal.
- Learner portal.
- Notifications.
- Audit views.
- Offline synchronisation.
- Public homepage with official download center for Windows (.exe) and Android (.apk) applications.
- Automatic background update checks and service worker updates.

==================================================
21. ANDROID APPLICATION
==================================================

The Android application must be included in the initial system architecture.

It must share the same backend and database.

Initial workflows:
- Sign in.
- Teacher dashboard.
- Class lists.
- Attendance.
- Assessment entry.
- Results viewing.
- Parent dashboard.
- Multiple children.
- Fee balances.
- Payment initiation.
- Notices.
- Notifications.
- Offline access.
- Synchronisation.

- Background automatic synchronisation.
- Automatic background update checks and signed APK/in-app updates.

Use secure Android storage and SQLite for offline data.

==================================================
22. WINDOWS DESKTOP APPLICATION
==================================================

The Windows application must also be included in the initial architecture.

Initial workflows:
- Admissions.
- Learner registration.
- Learner management.
- Staff management.
- Fee structures.
- Payment recording.
- Receipts when permitted.
- Statements.
- Reports.
- Printing.
- Attendance.
- Assessment drafts.
- Offline operations.
- Synchronisation.

- .exe installer distributed from the web homepage download center.
- Automatic background update checks, signed downloads and background installation via Tauri updater.
- Background automatic synchronisation.

Use Tauri and SQLite.

The desktop application must connect to the same backend as web and Android.

==================================================
23. IMPLEMENTATION ROADMAP
==================================================

All client applications are built together from the start and remain buildable in CI throughout the project.

STAGE 1: FOUNDATION + CLIENT SHELLS
- Finalise database design.
- Establish repository with backend, shared TS packages, web, Android and Windows.
- Configure Java and Spring Boot.
- Configure PostgreSQL.
- Configure Keycloak.
- Configure native services (systemd + Caddy reverse proxy).
- Establish API conventions, shared types, auth flow, offline sync protocol and update/version framework.
- Implement tenant isolation.
- Establish automated testing and CI matrix building all three clients.

STAGE 2: PLATFORM FOUNDATION (ALL CLIENTS CONNECTED)
- Super Admin.
- School registration and onboarding on main domain https://mtandaolabs.com.
- School profiles and branding (no per-school subdomains).
- User management.
- Roles and permissions.
- Subscription plans.
- Free trials.
- Activation keys.
- Web homepage download center for Windows .exe and Android .apk.
- Sign-in and basic dashboards on web, Android and Windows.

STAGE 3: SCHOOL MANAGEMENT (WEB + WINDOWS + ANDROID)
- Academic years, terms, classes, streams.
- Learners, guardians, admissions, staff, teacher assignments.
- Web admin workflows; Windows admissions/learner management; Android class lists and profiles.

STAGE 4: FINANCIAL MANAGEMENT (WEB + WINDOWS + ANDROID)
- Fee structures, charges, fee accounts, payments, multiple-child allocations.
- M-Pesa integration, PayPal integration, bank and cash recording, reconciliation, receipts.
- Subscription expiry restrictions.
- Web bursar/parent flows; Windows finance/printing; Android parent balances and payments.

STAGE 5: ACADEMIC MANAGEMENT (WEB + ANDROID + WINDOWS)
- Attendance, timetables, CBC assessments, class teacher workflows, approval, report cards, KNEC exports.
- Web full academic and learner/parent portals; Android teacher/parent workflows; Windows academic drafts, reports and printing.

STAGE 6: AUTOMATIC SYNC, UPDATES & DISTRIBUTION
- Shared offline sync engine across web, Android and Windows.
- Automatic background synchronisation, retry/backoff and conflict handling.
- Signed release pipeline and web homepage downloads.
- Automatic background updates for web, Android and Windows.

STAGE 7: OPTIONAL MODULES (ALL CLIENTS)
- Boarding, transport, library, meals, extensible services.
- Per-school enable/disable, module permissions, pricing and historical preservation.

STAGE 8: TESTING, HARDENING, DEPLOYMENT & GO-LIVE
- Tenant isolation testing, payment testing, security testing, offline testing, update testing, performance testing, backup restoration.
- Pilot schools.
- Production deployment at https://mtandaolabs.com.

All three client applications remain part of the project throughout development. Do not complete the backend and forget Android or Windows.

==================================================
24. TESTING REQUIREMENTS
==================================================

Test:
- Multi-school isolation.
- Authentication.
- Permissions.
- Guardian-child restrictions.
- Multiple-child payments.
- Duplicate payment callbacks.
- Payment reversals.
- Subscription expiry.
- Activation keys.
- Class teacher assignment.
- Result approval.
- Receipt restrictions.
- Offline synchronisation.
- Conflict resolution.
- Interrupted sync.
- Large datasets.
- File security.
- Web, Android and Windows workflows.
- Backup restoration.

==================================================
25. FINAL PROJECT PRINCIPLES
==================================================

RAMOBO must be:

1. Multi-tenant.
2. Secure.
3. Scalable.
4. Modular.
5. Offline-capable.
6. Financially traceable.
7. CBC-focused.
8. Compatible across web, Android and Windows.
9. Configurable for different schools.
10. Designed for long-term expansion.

There must be no hardcoded learner limit.

There must be no pooling of school fee payments.

There must be one responsible class teacher per class stream.

There must be support for multiple guardians and different guardian permissions.

There must be support for one parent paying fees for multiple children.

There must be strict receipt restrictions after subscription expiry.

There must be one shared backend and database for all three applications.

END OF RAMOBO PROJECT PLAN
