-- RAMOBO Phase 3: CBC academic structure, guardians and learner-guardian links.
-- Every table is school-owned and protected by Row-Level Security.

-- Composite tenant keys so child rows cannot point at another school's parent.
alter table learners add constraint learners_school_id_id_key unique (school_id, id);
alter table school_memberships add constraint school_memberships_school_id_id_key unique (school_id, id);

create table academic_years (
    id uuid primary key default gen_random_uuid(),
    school_id uuid not null references schools (id) on delete cascade,
    name text not null,
    starts_on date not null,
    ends_on date not null,
    status text not null default 'OPEN' check (status in ('OPEN', 'CLOSED')),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    unique (school_id, name),
    check (ends_on >= starts_on)
);

alter table academic_years add constraint academic_years_school_id_id_key unique (school_id, id);

create table terms (
    id uuid primary key default gen_random_uuid(),
    school_id uuid not null references schools (id) on delete cascade,
    academic_year_id uuid not null,
    name text not null,
    sequence integer not null check (sequence between 1 and 6),
    starts_on date not null,
    ends_on date not null,
    status text not null default 'OPEN' check (status in ('OPEN', 'CLOSED')),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    unique (school_id, academic_year_id, sequence),
    foreign key (school_id, academic_year_id) references academic_years (school_id, id) on delete cascade,
    check (ends_on >= starts_on)
);

create table school_classes (
    id uuid primary key default gen_random_uuid(),
    school_id uuid not null references schools (id) on delete cascade,
    name text not null,
    level text,
    sort_order integer not null default 0,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    unique (school_id, name)
);

alter table school_classes add constraint school_classes_school_id_id_key unique (school_id, id);

create table streams (
    id uuid primary key default gen_random_uuid(),
    school_id uuid not null references schools (id) on delete cascade,
    class_id uuid not null,
    name text not null,
    class_teacher_membership_id uuid,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    unique (school_id, class_id, name),
    foreign key (school_id, class_id) references school_classes (school_id, id) on delete cascade,
    foreign key (school_id, class_teacher_membership_id)
        references school_memberships (school_id, id) on delete set null
);

create table learning_areas (
    id uuid primary key default gen_random_uuid(),
    school_id uuid not null references schools (id) on delete cascade,
    code text not null,
    name text not null,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    unique (school_id, code)
);

create table guardians (
    id uuid primary key default gen_random_uuid(),
    school_id uuid not null references schools (id) on delete cascade,
    first_name text not null,
    last_name text not null,
    phone text,
    email text,
    relationship text not null default 'GUARDIAN'
        check (relationship in ('MOTHER', 'FATHER', 'GUARDIAN', 'SIBLING', 'OTHER')),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

alter table guardians add constraint guardians_school_id_id_key unique (school_id, id);

create table learner_guardians (
    id uuid primary key default gen_random_uuid(),
    school_id uuid not null references schools (id) on delete cascade,
    learner_id uuid not null,
    guardian_id uuid not null,
    relationship text not null default 'GUARDIAN',
    is_primary boolean not null default false,
    can_pickup boolean not null default true,
    created_at timestamptz not null default now(),
    unique (school_id, learner_id, guardian_id),
    foreign key (school_id, learner_id) references learners (school_id, id) on delete cascade,
    foreign key (school_id, guardian_id) references guardians (school_id, id) on delete cascade
);

create index idx_academic_years_school on academic_years (school_id);
create index idx_terms_school_year on terms (school_id, academic_year_id);
create index idx_school_classes_school on school_classes (school_id);
create index idx_streams_school_class on streams (school_id, class_id);
create index idx_learning_areas_school on learning_areas (school_id);
create index idx_guardians_school on guardians (school_id);
create index idx_learner_guardians_school_learner on learner_guardians (school_id, learner_id);
create index idx_learner_guardians_school_guardian on learner_guardians (school_id, guardian_id);

alter table academic_years enable row level security;
alter table academic_years force row level security;
create policy academic_years_tenant_isolation on academic_years
    using (school_id = app_current_school_id())
    with check (school_id = app_current_school_id());

alter table terms enable row level security;
alter table terms force row level security;
create policy terms_tenant_isolation on terms
    using (school_id = app_current_school_id())
    with check (school_id = app_current_school_id());

alter table school_classes enable row level security;
alter table school_classes force row level security;
create policy school_classes_tenant_isolation on school_classes
    using (school_id = app_current_school_id())
    with check (school_id = app_current_school_id());

alter table streams enable row level security;
alter table streams force row level security;
create policy streams_tenant_isolation on streams
    using (school_id = app_current_school_id())
    with check (school_id = app_current_school_id());

alter table learning_areas enable row level security;
alter table learning_areas force row level security;
create policy learning_areas_tenant_isolation on learning_areas
    using (school_id = app_current_school_id())
    with check (school_id = app_current_school_id());

alter table guardians enable row level security;
alter table guardians force row level security;
create policy guardians_tenant_isolation on guardians
    using (school_id = app_current_school_id())
    with check (school_id = app_current_school_id());

alter table learner_guardians enable row level security;
alter table learner_guardians force row level security;
create policy learner_guardians_tenant_isolation on learner_guardians
    using (school_id = app_current_school_id())
    with check (school_id = app_current_school_id());
