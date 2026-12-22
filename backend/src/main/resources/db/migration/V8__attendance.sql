-- RAMOBO Phase 5: daily attendance register.
create table attendance_records (
    id uuid primary key default gen_random_uuid(),
    school_id uuid not null references schools (id) on delete cascade,
    learner_id uuid not null,
    attendance_date date not null,
    status text not null check (status in ('PRESENT', 'ABSENT', 'LATE', 'EXCUSED')),
    note text,
    recorded_by uuid references users (id) on delete set null,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    unique (school_id, learner_id, attendance_date),
    foreign key (school_id, learner_id) references learners (school_id, id) on delete cascade
);

create index idx_attendance_school_date on attendance_records (school_id, attendance_date desc);
create index idx_attendance_school_learner on attendance_records (school_id, learner_id);

alter table attendance_records enable row level security;
alter table attendance_records force row level security;
create policy attendance_records_tenant_isolation on attendance_records
    using (school_id = app_current_school_id())
    with check (school_id = app_current_school_id());
