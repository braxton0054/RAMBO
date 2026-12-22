-- RAMOBO Phase 1 foundation: platform schools and tenant-isolated core tables.
-- Tenant isolation is enforced with PostgreSQL Row-Level Security using the
-- transaction-local setting app.current_school_id.

create table schools (
    id uuid primary key default gen_random_uuid(),
    slug text not null unique
        check (slug ~ '^[a-z0-9]+(?:-[a-z0-9]+)*$'),
    name text not null,
    status text not null default 'PENDING'
        check (status in ('PENDING', 'TRIAL', 'ACTIVE', 'RESTRICTED', 'SUSPENDED', 'ARCHIVED')),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create table school_memberships (
    id uuid primary key default gen_random_uuid(),
    school_id uuid not null references schools (id) on delete cascade,
    subject text not null,
    email text,
    display_name text not null,
    role_code text not null,
    status text not null default 'ACTIVE'
        check (status in ('INVITED', 'ACTIVE', 'SUSPENDED', 'DEACTIVATED')),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    unique (school_id, subject)
);

create table learners (
    id uuid primary key default gen_random_uuid(),
    school_id uuid not null references schools (id) on delete cascade,
    admission_number text not null,
    first_name text not null,
    last_name text not null,
    status text not null default 'ACTIVE'
        check (status in ('ACTIVE', 'TRANSFERRED', 'LEFT', 'GRADUATED')),
    version integer not null default 1,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    unique (school_id, admission_number)
);

create index idx_school_memberships_school on school_memberships (school_id);
create index idx_school_memberships_subject on school_memberships (subject);
create index idx_learners_school on learners (school_id);

alter table school_memberships enable row level security;
alter table school_memberships force row level security;
create policy school_memberships_tenant_isolation on school_memberships
    using (school_id = nullif(current_setting('app.current_school_id', true), '')::uuid)
    with check (school_id = nullif(current_setting('app.current_school_id', true), '')::uuid);

alter table learners enable row level security;
alter table learners force row level security;
create policy learners_tenant_isolation on learners
    using (school_id = nullif(current_setting('app.current_school_id', true), '')::uuid)
    with check (school_id = nullif(current_setting('app.current_school_id', true), '')::uuid);
