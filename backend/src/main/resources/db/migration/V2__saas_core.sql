-- RAMOBO Phase 2 SaaS core: platform users, school registration, plans,
-- subscriptions, app releases and audit log. All schools remain on one domain.

create table users (
    id uuid primary key default gen_random_uuid(),
    email text not null,
    password_hash text not null,
    display_name text not null,
    platform_role text
        check (platform_role in ('SUPER_ADMIN', 'PLATFORM_SUPPORT')),
    status text not null default 'ACTIVE'
        check (status in ('ACTIVE', 'SUSPENDED')),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create unique index idx_users_email_lower on users (lower(email));

alter table schools
    drop constraint schools_status_check,
    add constraint schools_status_check
        check (status in ('PENDING', 'TRIAL', 'ACTIVE', 'RESTRICTED', 'SUSPENDED', 'ARCHIVED', 'REJECTED')),
    add column email text,
    add column phone text,
    add column county text,
    add column contact_person text,
    add column registration_number text,
    add column branding_color text not null default '#087E83',
    add column logo_url text,
    add column public_about text,
    add column trial_started_at timestamptz,
    add column trial_ends_at timestamptz,
    add column approved_at timestamptz;

alter table school_memberships
    add column user_id uuid references users (id) on delete cascade;

create unique index idx_school_memberships_school_user
    on school_memberships (school_id, user_id)
    where user_id is not null;

create or replace function app_current_school_id() returns uuid
    language sql stable
    as $$ select nullif(current_setting('app.current_school_id', true), '')::uuid $$;

create or replace function app_current_user_id() returns uuid
    language sql stable
    as $$ select nullif(current_setting('app.current_user_id', true), '')::uuid $$;

drop policy if exists school_memberships_tenant_isolation on school_memberships;
create policy school_memberships_tenant_isolation on school_memberships
    using (
        school_id = app_current_school_id()
        or (user_id is not null and user_id = app_current_user_id())
    )
    with check (school_id = app_current_school_id());

drop policy if exists learners_tenant_isolation on learners;
create policy learners_tenant_isolation on learners
    using (school_id = app_current_school_id())
    with check (school_id = app_current_school_id());

create table auth_sessions (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references users (id) on delete cascade,
    token_hash text not null unique,
    user_agent text,
    expires_at timestamptz not null,
    revoked_at timestamptz,
    created_at timestamptz not null default now()
);

create index idx_auth_sessions_user on auth_sessions (user_id);

create table plans (
    code text primary key,
    name text not null,
    description text not null,
    monthly_price_kes numeric(12, 2) not null check (monthly_price_kes >= 0),
    quarterly_price_kes numeric(12, 2) not null check (quarterly_price_kes >= 0),
    annual_price_kes numeric(12, 2) not null check (annual_price_kes >= 0),
    active boolean not null default true,
    sort_order integer not null default 0
);

create table school_subscriptions (
    id uuid primary key default gen_random_uuid(),
    school_id uuid not null references schools (id) on delete cascade,
    plan_code text not null references plans (code),
    status text not null default 'TRIAL'
        check (status in ('TRIAL', 'ACTIVE', 'EXPIRED', 'SUSPENDED', 'CANCELLED')),
    started_at timestamptz not null default now(),
    current_period_end timestamptz not null,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create unique index idx_school_subscriptions_active
    on school_subscriptions (school_id)
    where status in ('TRIAL', 'ACTIVE', 'SUSPENDED');

create table app_releases (
    id uuid primary key default gen_random_uuid(),
    platform text not null check (platform in ('WINDOWS', 'ANDROID', 'WEB')),
    channel text not null default 'STABLE' check (channel in ('STABLE', 'BETA')),
    version text not null,
    file_name text not null,
    url text not null,
    sha256 text,
    size_bytes bigint,
    release_notes text,
    available boolean not null default false,
    published_at timestamptz not null default now(),
    unique (platform, channel, version)
);

create table audit_logs (
    id bigserial primary key,
    actor_user_id uuid references users (id) on delete set null,
    school_id uuid references schools (id) on delete set null,
    action text not null,
    entity_type text,
    entity_id text,
    details jsonb not null default '{}'::jsonb,
    created_at timestamptz not null default now()
);

insert into plans (code, name, description, monthly_price_kes, quarterly_price_kes, annual_price_kes, sort_order) values
    ('STARTER', 'Starter', 'Core school management for small private schools: admissions, learners, staff, attendance, CBC assessments and report cards.', 3500, 10000, 38000, 1),
    ('STANDARD', 'Standard', 'Everything in Starter plus fees, M-Pesa and PayPal collections, bursar reconciliation, receipts and parent portal.', 6500, 18500, 70000, 2),
    ('PREMIUM', 'Premium', 'Everything in Standard plus advanced reporting, priority support and room for optional school modules.', 12000, 34000, 130000, 3);

insert into app_releases (platform, channel, version, file_name, url, release_notes, available) values
    ('WINDOWS', 'STABLE', '0.1.0', 'ramobo-windows-setup.exe', '/downloads/ramobo-windows-setup.exe', 'First RAMOBO Windows desktop build with automatic background sync and updates.', false),
    ('ANDROID', 'STABLE', '0.1.0', 'ramobo-android.apk', '/downloads/ramobo-android.apk', 'First RAMOBO Android build with automatic background sync and updates.', false),
    ('WEB', 'STABLE', '0.1.0', 'web', '/', 'RAMOBO web portal.', true);
