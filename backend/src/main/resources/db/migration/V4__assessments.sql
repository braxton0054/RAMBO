-- RAMOBO Phase 5: CBC assessments, results and the approval workflow
-- draft -> submitted -> approved -> published. School-owned and RLS protected.

alter table terms add constraint terms_school_id_id_key unique (school_id, id);
alter table streams add constraint streams_school_id_id_key unique (school_id, id);
alter table learning_areas add constraint learning_areas_school_id_id_key unique (school_id, id);

create table assessments (
    id uuid primary key default gen_random_uuid(),
    school_id uuid not null references schools (id) on delete cascade,
    term_id uuid not null,
    class_id uuid not null,
    stream_id uuid,
    learning_area_id uuid not null,
    name text not null,
    assessment_type text not null default 'FORMATIVE'
        check (assessment_type in ('FORMATIVE', 'SUMMATIVE', 'CAT', 'EXAM', 'PROJECT')),
    max_score numeric(6, 2) not null default 100 check (max_score > 0),
    status text not null default 'DRAFT'
        check (status in ('DRAFT', 'SUBMITTED', 'APPROVED', 'PUBLISHED')),
    created_by uuid references users (id) on delete set null,
    submitted_at timestamptz,
    approved_by uuid references users (id) on delete set null,
    approved_at timestamptz,
    published_at timestamptz,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    foreign key (school_id, term_id) references terms (school_id, id) on delete cascade,
    foreign key (school_id, class_id) references school_classes (school_id, id) on delete cascade,
    foreign key (school_id, stream_id) references streams (school_id, id) on delete set null,
    foreign key (school_id, learning_area_id) references learning_areas (school_id, id) on delete cascade
);

alter table assessments add constraint assessments_school_id_id_key unique (school_id, id);

create table assessment_results (
    id uuid primary key default gen_random_uuid(),
    school_id uuid not null references schools (id) on delete cascade,
    assessment_id uuid not null,
    learner_id uuid not null,
    score numeric(6, 2) check (score >= 0),
    level text check (level in ('EE', 'ME', 'AE', 'BE')),
    comment text,
    recorded_by uuid references users (id) on delete set null,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    unique (school_id, assessment_id, learner_id),
    foreign key (school_id, assessment_id) references assessments (school_id, id) on delete cascade,
    foreign key (school_id, learner_id) references learners (school_id, id) on delete cascade
);

create index idx_assessments_school_term on assessments (school_id, term_id);
create index idx_assessments_school_class on assessments (school_id, class_id);
create index idx_assessment_results_school_assessment on assessment_results (school_id, assessment_id);
create index idx_assessment_results_school_learner on assessment_results (school_id, learner_id);

alter table assessments enable row level security;
alter table assessments force row level security;
create policy assessments_tenant_isolation on assessments
    using (school_id = app_current_school_id())
    with check (school_id = app_current_school_id());

alter table assessment_results enable row level security;
alter table assessment_results force row level security;
create policy assessment_results_tenant_isolation on assessment_results
    using (school_id = app_current_school_id())
    with check (school_id = app_current_school_id());
