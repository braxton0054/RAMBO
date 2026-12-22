# CBC School Management SaaS
## Software Requirements Specification (SRS)
**Version:** 0.1 – Initial requirements baseline  
**Date:** December 2026  
**Status:** Draft for review  
**Target market:** Private schools in Kenya  
**Product model:** Multi-tenant Software as a Service (SaaS)

---

## 1. Purpose

This document defines the functional and non-functional requirements for a cloud-based CBC School Management SaaS serving private schools in Kenya. The platform will provide school administration, academic management, fee management, parent communication, subscription management and optional school-service modules.

The system will be developed by one developer. The implementation must therefore be modular, prioritised and deliverable in stages. The first production release should focus on a reliable web application and core school workflows. Android and Windows applications will use the same backend. iOS is deferred.

## 2. Product goals

1. Give each school a secure, independent digital workspace on one shared platform.
2. Support schools of different sizes without a fixed hardcoded learner limit.
3. Support configurable school structures, academic years, terms, classes, multiple streams and learning areas.
4. Make the assigned class teacher accountable for entering and submitting class results.
5. Allow parents to view their children's information and pay fees directly to the school's own payment accounts.
6. Support school-specific optional modules, so schools only enable services they provide.
7. Support subscription trials, configurable plans, billing and restricted access after expiry.
8. Provide controlled offline working and reliable synchronization.
9. Keep historical academic and financial records intact.

## 3. Scope

### 3.1 In scope

- SaaS school registration, onboarding, trials, plans and subscriptions.
- School-specific branding and tenant isolation on the shared main domain (`https://mtandaolabs.com`), with no per-school subdomains.
- User accounts, authentication, roles, permissions and audit logs.
- Admissions, learner records, guardians and enrolments.
- Academic years, terms, grades/classes, streams and learning areas.
- Class-teacher and subject-teacher assignments.
- Attendance, assessments, CBC rubrics and report cards.
- Fee structures, invoices/charges, bursaries, payments, arrears and receipts.
- Parent portal and parent fee payments.
- School-specific M-Pesa Daraja and PayPal integrations.
- Cash and bank payment recording by authorised school staff.
- Messaging, notices and reports.
- Timetables, schemes of work, lesson plans and homework in phased releases.
- Optional modules such as boarding, transport, library and school-defined services.
- Web, Android and Windows clients sharing one backend.
- Web application homepage download center for the Windows `.exe` installer and Android `.apk` application.
- Offline data access, queued changes and synchronization.
- Backup, restore, security, audit and operational monitoring.

### 3.2 Out of scope for the initial release

- iOS application.
- Payroll.
- eTIMS integration.
- The platform collecting and pooling schools' fee payments into one account.
- Automatic submission to external KNEC systems unless a supported official integration is separately confirmed. The system may prepare exports for authorised staff.
- A separate application/backend deployment for every school.

## 4. Users and roles

A user may have more than one role where the school authorises it. Permissions must be configurable within safe platform boundaries.

| Role | Main responsibilities |
|---|---|
| SaaS Super Admin | Manage schools, trials, plans, prices, subscriptions, activation keys, platform settings and authorised support access |
| School Administrator | Configure the school, users, academic structure, school services, branding and operational settings |
| Headteacher | Oversee school operations, review/approve results, view authorised reports and manage academic oversight |
| Bursar | Configure fees, issue charges, record/reconcile payments, manage bursaries and view financial reports |
| Class Teacher | Manage assigned class/stream, attendance, enter and submit class results, comments and class records |
| Subject Teacher | Access assigned learning areas/classes and, where enabled, submit marks or assessment contributions to the class teacher |
| Office Staff | Perform explicitly granted administrative tasks |
| Parent/Guardian | View only linked children, balances, receipts, notices, attendance and published results; pay fees |
| Learner | View permitted timetable, attendance, homework and published results/report cards |
| Platform Support | Time-limited, audited access only when authorised |

The system must enforce least-privilege access. A parent must never see another parent's learner records. A teacher must not automatically see every class or stream.

## 5. Tenant model and school onboarding

### 5.1 Multi-tenancy

- The platform shall run one shared application and backend for multiple schools.
- Each school shall have a unique tenant identifier.
- Every school-owned record shall be associated with a tenant.
- Tenant identity shall be derived and validated by the server from the authenticated session and the user's authorised school memberships; the server validates any selected school ID against those memberships.
- Client-supplied tenant identifiers shall not be trusted as the sole basis for access.
- APIs, database access and background jobs shall enforce tenant boundaries.
- Automated tests shall attempt cross-tenant access and confirm it is denied.

### 5.2 School homepage and domain

- The platform shall use one main domain, `https://mtandaolabs.com`, for platform information, registration, central login and all school portals.
- Per-school subdomains shall not be used.
- Public school information and branding shall be available on the main domain through a server-resolved school path (for example `/schools/<slug>`); after sign-in, users switch between their authorised schools without changing domain.
- School branding shall include school name, logo, colours, contact details and permitted public notices/information.
- The hostname shall never be used as proof of tenant identity; authentication, active school selection and tenant authorization remain mandatory.

### 5.3 Registration and approval

The exact self-registration/approval policy remains to be confirmed. The system design shall support both:
- a school submitting a registration request for Super Admin approval; and
- an administrator creating/inviting a school from the Super Admin dashboard.

The free-trial start event must be explicit and recorded. The current business rule is that each new school receives a three-month free trial from the date it joins the platform.

## 6. SaaS subscriptions and billing

### 6.1 Plans and pricing

- Subscription charging shall be per school, not per learner.
- There shall be no fixed maximum learner count imposed as a product rule.
- The platform shall support monthly, quarterly (every three months) and annual billing.
- The Super Admin shall configure prices and plan features through the dashboard.
- Prices, billing periods and optional-module prices shall not be hardcoded.
- The Super Admin shall be able to create, edit, enable and disable plans.
- The Super Admin may assign school-specific discounts or negotiated prices.
- Changes to a plan's price shall not silently alter an already-paid subscription period. New pricing shall normally apply at renewal unless an authorised change is recorded and communicated.
- The platform shall record trial start/end, subscription start/end, payment status, plan, price snapshot and renewal history.

### 6.2 Subscription payment methods

The platform shall support:
1. M-Pesa for SaaS subscription payments.
2. PayPal for SaaS subscription payments.
3. Cash, verified manually by the platform team.

For M-Pesa and PayPal, activation/renewal shall occur only after trusted server-side payment confirmation. A browser redirect or client success message is not proof of payment.

For cash:
- Super Admin records/ verifies the cash payment.
- Super Admin generates a secure activation key.
- The key is tied to one school and a defined plan/period.
- Keys are single-use, expire where configured, and can be revoked.
- Redemption, issuer, school, date, period and status are audited.

### 6.3 Expired subscription restricted mode

When a trial or paid subscription expires and is not renewed:
- School Administrator, Headteacher and Bursar accounts remain able to sign in.
- Those users may add new student records and record fee payments.
- They may not edit existing records or ordinary school settings.
- They may not access reports.
- They may not generate, print or download payment receipts.
- Teacher, learner and parent accounts become inactive until the subscription is renewed.
- Restricted screens and blocked actions shall show a clear subscription-expired message and upgrade instructions.
- Existing school data shall be retained.
- On successful renewal, normal permissions shall be restored without losing historical records.

**Implementation note:** The exact distinction between adding a new student and editing an existing student must be enforced at API level, not only by hiding interface controls.

### 6.4 Expiry reminders

The platform should support configurable notifications before expiry. Suggested defaults are 7 days and 3 days before expiry, plus a notice on the expiry date. Final channels and timing can be configured.

## 7. School users, authentication and authorization

- The system shall support secure sign-in and password reset.
- Keycloak is the planned identity provider.
- Multi-factor authentication shall be required for SaaS Super Admin accounts and may be required for school privileged accounts.
- Each user shall be linked to the relevant school tenant(s) and role assignments.
- School administrators shall be able to invite, activate, suspend and deactivate school users according to their permissions.
- Parent accounts shall be linked to guardianship relationships and specific learners.
- Learner accounts shall be enabled according to school policy and applicable age/consent requirements.
- Session expiry, account lockout/rate limiting and secure credential storage shall be implemented.
- Role and permission changes shall be audited.

## 8. Admissions and learner records

The system shall:
- Capture prospective learner applications and configurable admission fields.
- Support document uploads subject to file type and size limits.
- Allow authorised staff to review, accept, reject or waitlist applications.
- Convert an accepted application into a learner record without duplicate entry.
- Assign a unique school admission number.
- Store learner identity and contact details, guardian relationships, enrolment status and relevant school records.
- Support learner photos and ID-card information.
- Store sensitive health information only where necessary, with tightly restricted access.
- Keep learner history when a learner changes class, stream, school status or leaves.
- Support authorised exports, including formats needed for KEMIS where applicable.
- Prevent duplicate learner records using configurable matching checks and human review.

## 9. Academic structure

### 9.1 Academic calendar

Each school shall configure:
- Academic years.
- Terms and term dates.
- Opening/closing dates and relevant school calendar events.
- Whether the school uses three terms or another configured structure, while the initial Kenyan school template may default to three terms.

### 9.2 Classes and streams

- A school shall create any number of classes/grades it requires.
- A class/grade may contain multiple streams.
- Examples include Grade 5 East, Grade 5 West and Grade 5 North.
- Streams shall be configurable per academic year.
- Learner enrolment shall identify the academic year, class and stream.
- Stream changes shall preserve the learner's historical placement.
- The system shall support promotion, repetition, transfers and leavers without overwriting past academic records.

### 9.3 Learning areas

- Schools shall configure learning areas/subjects for relevant classes and academic years.
- CBC strands and sub-strands shall be configurable and versioned where curriculum changes.
- The system shall not assume every school offers an identical set of learning areas.

### 9.4 Teacher assignments

The system shall distinguish:
- class/stream;
- responsible class teacher;
- learning area/subject;
- subject-teacher allocation;
- academic year.

A subject-teacher assignment shall link a teacher to a specific academic year, class, stream and learning area. This shall support:
- one teacher teaching multiple learning areas;
- one teacher teaching the same learning area in multiple streams;
- different teachers teaching the same learning area in different streams;
- multiple teachers contributing to a class where the school permits it.

Each class-stream shall have one designated responsible class teacher for the relevant period. The system should support a documented temporary replacement or co-class-teacher arrangement if the school enables it.

Changing an assignment shall not change historical marks, attendance, or report cards.

## 10. Attendance

- Authorised class teachers shall mark attendance for their assigned class/stream.
- Schools may grant attendance permissions to other authorised staff.
- Attendance shall support present, absent, late and other school-configured statuses.
- Attendance entries shall record date, learner, class/stream, user and timestamp.
- Corrections shall preserve the original value and audit history.
- Parents shall see attendance for their linked children according to school publication settings.
- Offline attendance entries shall be queued and synchronized safely.

## 11. Assessment and results

### 11.1 Responsibility and workflow

The assigned class teacher is responsible for entering and submitting the final results for their class/stream.

Workflow:
1. School configures assessment periods and learning areas.
2. Class teacher opens their assigned class/stream.
3. Class teacher selects an assessment and learning area.
4. Class teacher enters learner results and relevant comments.
5. Results are saved as drafts.
6. Class teacher validates and submits the class results.
7. Headteacher or authorised academic administrator reviews and approves or returns them for correction.
8. Approved results are published to parents and learners according to school settings.

Subject teachers may supply marks or assessment contributions if the school enables this workflow. The class teacher remains accountable for the final entry and submission.

### 11.2 Assessment capabilities

- Support tests, projects, practical activities, assignments and school-defined assessment types.
- Support CBC rubric levels such as EE, ME, AE and BE, with configurable sub-levels where used.
- Support competency/qualitative comments as well as numerical marks where appropriate.
- Support bulk entry, draft saving and authorised spreadsheet import.
- Validate scores against the configured maximum and assessment rules.
- Keep version history and identify who entered or changed each result.
- Corrections after submission/approval shall require permission and a reason.
- Published results shall not be silently overwritten.
- Support termly report cards and teacher comments.
- Prepare KNEC school-based assessment exports where applicable; external submission remains an authorised staff task unless an official integration is separately implemented.

### 11.3 Access

- Teachers shall access only assigned classes/learning areas unless explicitly granted additional access.
- Class teachers shall access the results for their assigned class/stream.
- Headteachers and authorised academic administrators shall have oversight access.
- Parents and learners shall see only published results for linked learners.

## 12. Fees and school payments

### 12.1 Fee setup and billing

- The bursar shall configure fee structures by academic year, class, term and applicable service.
- Fee structures may include tuition and optional charges such as transport, boarding, meals, trips or other school-defined items.
- Fee changes shall not rewrite previously issued invoices.
- Changes after invoicing shall be recorded as adjustments.
- One-off charges shall be supported.
- Learner class changes shall not erase earlier charges.
- Arrears shall carry forward according to school policy.
- Overpayments shall remain as learner credit or be allocated to later charges.
- Bursaries, scholarships, discounts and approved waivers shall be recorded separately with author, date and reason.

### 12.2 Balance calculation

The standard balance calculation shall be:

**Opening arrears + current charges + adjustments − confirmed payments − bursaries/credits = outstanding balance.**

The financial ledger shall be append-only or correction-by-reversal. A payment must never be silently overwritten or deleted.

### 12.3 School-owned payment accounts

Each school shall connect and manage its own:
- M-Pesa Paybill or Till and Daraja credentials;
- PayPal business account.

Parent fee payments shall settle directly to the school's own account. The SaaS platform shall facilitate the payment, receive verified provider notifications and record/reconcile the transaction. It shall not pool school fee collections into a common platform account.

The platform shall:
- securely store provider credentials;
- verify callbacks/webhooks server-side;
- use idempotency controls to prevent duplicate payments;
- match payments to the correct school and learner;
- handle unmatched, underpaid, overpaid, reversed and duplicate transactions;
- maintain transaction references and reconciliation status;
- never treat a client-side payment screen as proof of payment.

### 12.4 Parent payment experience

A parent shall:
1. Sign in and select a linked child.
2. View current charges, arrears, credits and payment history.
3. Choose an available payment method.
4. Initiate M-Pesa or PayPal payment.
5. See a pending state until server-side confirmation.
6. See the updated balance after successful allocation.
7. Access the system-generated receipt after confirmed payment and while the school subscription permits receipt access.

### 12.5 Other payment channels

The bursar shall be able to record and reconcile bank transfers and cash payments received by the school. These are school fee payments, separate from the SaaS subscription cash activation-key process.

### 12.6 Receipts

- Generate a uniquely numbered receipt after a confirmed and allocated payment.
- Allow authorised staff and linked parents to view/download receipts when subscription status and permissions allow.
- Under the agreed expired-subscription policy, receipt generation, printing and downloading are blocked while the school is in restricted mode.
- Preserve receipt records and payment ledger history.

## 13. Parent and learner portals

### Parent portal

Parents/guardians shall be able to:
- view only linked children;
- view learner profile information permitted by the school;
- view fee balances, charges and payment history;
- initiate fee payments through the school's connected payment accounts;
- view/download available receipts;
- view published attendance, results and report cards;
- receive school notices and permitted messages;
- view homework and school information where enabled.

### Learner portal

Where enabled by the school, learners shall be able to:
- view their timetable;
- view homework and learning materials;
- view attendance;
- view published results and report cards;
- receive permitted notices.

Learner access shall be controlled by school policy and applicable consent/age requirements.

## 14. Optional school-service modules

The platform shall support optional modules. Schools shall enable only services they offer. Initial examples:
- Boarding/house management.
- Transport/routes/vehicles.
- Library/catalogue and borrowing.
- Meals or feeding programmes.
- School-defined additional services.

A module shall have:
- an enable/disable setting per school;
- its own permissions;
- configurable school-specific data;
- optional subscription pricing controlled by the Super Admin;
- clear dependencies on core learner, class, guardian and fee records.

Disabling a module shall not delete its historical records. The platform should allow additional modules to be added without redesigning the tenant model.

## 15. Communications and notices

- Authorised staff shall create school notices and announcements.
- Notices may target the whole school, selected classes/streams, parents, teachers or learners according to permissions.
- Support in-app notifications and email in the initial design.
- Push notifications may be added for Android.
- Delivery status should be recorded where the provider supports it.
- Messages composed offline shall remain drafts until connectivity returns.
- The platform shall not claim a message was delivered until delivery is confirmed by the relevant channel.

## 16. Timetables, teaching resources and homework

In phased releases, the system shall support:
- class and teacher timetables;
- room/resource allocation where used;
- conflict detection for teacher, class and room overlaps;
- schemes of work;
- lesson plans;
- homework and assignment posting;
- file attachments and learning materials;
- parent/learner visibility according to school permissions.

## 17. Reports and exports

Authorised users shall access reports according to role and subscription status. Reports may include:
- enrolment and learner lists;
- class/stream lists;
- attendance summaries;
- assessment and competency summaries;
- report cards;
- fee balances, arrears, collections and reconciliation;
- bursary/waiver records;
- optional module reports;
- audit and user activity reports.

Reports shall support appropriate filtering and export/printing. Under expired subscription restricted mode, school reports are unavailable.

## 18. Offline operation and synchronization

### 18.1 Principle

PostgreSQL on the server is authoritative. Offline clients keep limited, permission-scoped local data and queue changes until connectivity returns.

### 18.2 Planned local storage

- Web: service worker and IndexedDB.
- Android: encrypted SQLite/local database.
- Windows desktop: encrypted SQLite/local database.

### 18.3 Offline-capable workflows

Subject to user role and downloaded permissions:
- view recently synchronized learner/class lists;
- mark attendance;
- draft assessment scores and comments;
- view downloaded timetables, schemes and learning materials;
- draft report cards;
- prepare admissions or learner-record edits where permitted.

### 18.4 Online-only or server-confirmed workflows

- M-Pesa STK Push and payment confirmation;
- PayPal checkout and confirmation;
- final financial reconciliation;
- subscription activation/renewal and activation-key validation;
- account recovery and new-device registration;
- external KNEC submission;
- message delivery;
- final publication of results/report cards by default.

### 18.5 Synchronization controls

- Each queued operation shall have a unique operation ID, record ID, user, device, tenant, base version and timestamp.
- Server shall revalidate tenant, role and record permissions.
- Idempotency shall prevent duplicate processing.
- Sync shall support incremental downloads, pagination, retry with backoff and resumable uploads.
- Conflicts shall be returned explicitly and resolved according to record type.
- Financial transactions shall use append-only events and reconciliation, never last-write-wins.
- Attendance and assessment conflicts shall be visible for authorised review.
- Timetable and class-allocation changes shall use server-approved versions.
- Users shall see last sync time, pending count, errors and conflicts.
- Revoked devices shall lose access when they next connect; the design shall minimise cached sensitive data.

### 18.6 Automatic background synchronization and updates

- Web, Android and Windows clients shall automatically synchronize queued local changes in the background when connectivity is available, in addition to manual "Sync Now".
- Background synchronization shall respect device power/data constraints where supported and report pending count, last sync time, errors and conflicts.
- The web application homepage at `https://mtandaolabs.com` shall provide official download links for the Windows installer (`.exe`) and Android application (`.apk`), with version and release notes.
- Web, Android and Windows clients shall check for, download and apply updates automatically in the background where permitted.
- Updates shall be signed and verified before installation: Tauri updater for Windows, signed APK/in-app update flow for Android, and service worker asset updates for web.
- Background updates shall not interrupt active work; clients shall prompt the user when an install or restart is required and report version/update status.

## 19. School expenses

A later release may provide expense recording and categorisation, supporting authorised users to record school spending and compare it with fee collections. Payroll is excluded from the initial scope.

## 20. Non-functional requirements

### 20.1 Security and privacy

- All network traffic shall use HTTPS/TLS.
- Passwords and provider secrets shall never be stored in source code or plain text.
- Payment credentials shall be encrypted and access-restricted.
- Enforce tenant isolation and role-based authorization at API and database layers.
- Keep audit logs for privileged actions, financial changes, assessment changes, user management and support access.
- Minimise collection and local caching of sensitive learner/health data.
- Support user/device deactivation and session revocation.
- Apply secure file upload validation, malware scanning where available, size limits and private storage.
- Design data handling to support applicable Kenyan data-protection obligations. Obtain appropriate legal/privacy review before production.

### 20.2 Performance and scalability

- No fixed product-level learner cap shall be hardcoded.
- Capacity shall be validated through load testing and scaled according to actual infrastructure.
- Common pages should target a load time under three seconds on a typical supported connection, subject to device and network conditions.
- Use pagination, indexing, background jobs and bounded queries for large schools.
- Avoid downloading all school records to a client device.

### 20.3 Availability and recovery

- Target 99% service availability as an initial operational objective.
- Perform automated encrypted backups.
- Store backups separately from the live server.
- Test restoration periodically.
- Monitor server health, database capacity, storage, failed jobs and payment callback processing.
- Define recovery point and recovery time objectives before production launch.

### 20.4 Usability and accessibility

- Interfaces shall be responsive and usable on common Android phones and desktop browsers.
- Teacher mark-entry and attendance workflows shall minimise repetitive navigation.
- Use clear pending, successful, failed and conflict states.
- Provide understandable validation messages.
- Support printing of key school documents and reports when permitted.

### 20.5 Maintainability

- Use modular backend domains and documented APIs.
- Keep business rules in the backend rather than duplicating them across clients.
- Use database migrations and version control.
- Separate development, staging and production environments.
- Include automated tests for tenant isolation, permissions, payments, subscription restrictions, academic workflows and synchronization.

## 21. Planned technology baseline

| Layer | Planned technology |
|---|---|
| Backend | Java 25 and Spring Boot 4.x (verify compatibility at implementation start) |
| Web frontend | React and TypeScript |
| Android | React application packaged with Capacitor |
| Windows desktop | React application packaged with Tauri |
| Database | PostgreSQL |
| Authentication | Self-hosted Keycloak |
| Local offline data | IndexedDB on web; SQLite on Android and Windows |
| Deployment | Native Ubuntu VPS with systemd, Caddy reverse proxy and HTTPS (no Docker) |
| Distribution and updates | Web homepage download center for Windows `.exe` and Android `.apk`; signed background auto-updates and service worker updates |
| Payments | Safaricom Daraja per school; PayPal per school; separate SaaS subscription payment workflows |
| Notifications | In-app/email initially; push notifications in a later stage |

Technology versions must be checked for stable releases and compatibility before implementation. The architecture should avoid coupling core business logic to a particular client.

## 22. Acceptance criteria for critical workflows

### A. Tenant isolation
- A user from School A cannot retrieve, modify or infer School B records through UI, API, exports, files or synchronization.
- Automated tests cover cross-tenant identifiers and manipulated requests.

### B. Class and stream setup
- An administrator can create multiple streams under one grade for an academic year.
- Learners can be assigned to a stream.
- Historical enrolments remain available after promotion or transfer.

### C. Teacher assignment
- An administrator can assign a class teacher to a specific class/stream and subject teachers to specific class/stream/learning-area combinations.
- A teacher sees only authorised assignments.
- Assignment changes do not rewrite past records.

### D. Results workflow
- The assigned class teacher can enter and submit marks for their class/stream.
- Subject-teacher contributions are possible only when enabled.
- An authorised academic approver can approve or return submitted results.
- Parents and learners see only published results for linked learners.
- All changes are auditable.

### E. Parent fee payment
- Parent can initiate payment for a linked learner using that school's configured payment account.
- Payment remains pending until verified provider confirmation.
- A confirmed payment is allocated once, even if callbacks are repeated.
- The payment settles to the school's own account.
- The correct learner balance and receipt update after successful allocation.

### F. SaaS subscription
- Super Admin can change plan prices without code changes.
- Trial begins from the recorded school-joining date.
- M-Pesa/PayPal subscription payments activate only after verified confirmation.
- Cash activation key is single-use and school-bound.
- Expired school remains in the defined restricted mode.
- Renewal restores normal access without losing records.

### G. Offline synchronization
- A queued change survives app restart.
- Retrying the same operation does not duplicate it.
- Conflicts are visible and resolvable.
- Financial records are never silently overwritten.
- A revoked device cannot continue syncing after the server receives the revocation.

## 23. Phased implementation recommendation

Because this is a solo-developed product, keep the scope disciplined while building the web, Android and Windows clients together against the same backend, contracts and release pipeline from Phase 1; do not postpone Android or Windows until the backend is finished.

### Phase 0 – Detailed design
- Confirm remaining business rules.
- Complete database model and tenant strategy.
- Define API contracts and permissions matrix.
- Create UI wireframes for critical workflows.
- Establish development, test and production environments.

### Phase 1 – Secure web MVP
- Tenant onboarding and school branding on the main domain.
- Buildable web, Android and Windows client shells sharing auth and API contracts; web homepage download center structure.
- Authentication, roles and audit.
- School setup, academic years, classes, streams and teacher assignments.
- Admissions and learner records.
- Fee structures, manual payments, ledger and receipts.
- Subscription management and restricted mode.
- Basic parent portal.
- School-specific payment integrations after secure account onboarding.

### Phase 2 – Academic operations
- Class-teacher attendance and result entry.
- Approval and publication.
- CBC assessment and report cards.
- Parent notices and learner portal.
- Timetables and homework.

### Phase 3 – Android and offline
- Android parent/teacher workflows.
- Local encrypted data and sync queues.
- Conflict handling and device management.
- Push notifications.

### Phase 4 – Windows and optional modules
- Windows desktop workflows and offline sync.
- Boarding, transport, library and other optional modules.
- Expenses and advanced reports.

### Phase 5 – Scale and future platforms
- Performance/load testing and operational improvements.
- Custom domains.
- iOS application.
- Additional integrations only after requirements and official API access are verified.

## 24. Open decisions requiring owner confirmation

The following are intentionally not assumed as final:

1. **School registration:** self-service registration with immediate trial, or Super Admin approval before trial activation.
2. **Trial eligibility:** whether a school can receive only one trial, and how duplicate school registrations are detected.
3. **Data retention after expiry:** how long school data remains stored if a subscription is not renewed, and whether eventual deletion/export is offered.
4. **Receipt access during expiry:** current rule blocks generating, printing and downloading receipts while expired; confirm whether parents also lose access to previously generated receipts during this period.
5. **School fee PayPal settlement:** confirm supported PayPal account/currency/country configuration and payment flow before committing to production integration.
6. **Class-teacher arrangement:** whether each class-stream must have exactly one class teacher or may have co-class teachers/temporary replacements.
7. **Result approval:** whether the headteacher approves every assessment or only final term results/report cards.
8. **School terms:** whether to enforce three terms or allow each school to configure its academic calendar.
9. **Messaging channels:** whether SMS/WhatsApp are required in the first release or can follow email/in-app notifications.
10. **Optional-module charging:** whether some modules are included in base plans and others are priced separately.

## 25. Glossary

| Term | Meaning |
|---|---|
| Tenant | One school's isolated workspace and data boundary |
| SaaS Super Admin | Operator of the overall platform |
| Class/Grade | Academic level, such as Grade 5 |
| Stream | A subdivision of a class, such as Grade 5 East |
| Class teacher | Teacher accountable for a particular class/stream |
| Learning area | Subject or CBC learning area |
| Subject-teacher assignment | Teacher allocation to a learning area in a particular class/stream/year |
| Restricted mode | Limited school access after subscription expiry |
| Idempotency | Processing the same request repeatedly without creating duplicate effects |
| Offline queue | Local record of changes waiting to synchronize |
| Daraja | Safaricom's M-Pesa integration platform |

---

**Document note:** This is an initial SRS baseline derived from the current project decisions. Open decisions must be resolved before the corresponding features are treated as implementation-ready. It is not a substitute for legal, security or payment-provider integration review.
