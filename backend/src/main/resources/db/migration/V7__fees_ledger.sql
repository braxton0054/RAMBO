-- RAMOBO Phase 4: fees, payments, allocations and receipts.
-- The money side is an append-only ledger: charges and payments are never
-- edited, only offset by new allocations or reversal records.

alter table schools add column receipt_seq integer not null default 0;

create table fee_items (
    id uuid primary key default gen_random_uuid(),
    school_id uuid not null references schools (id) on delete cascade,
    name text not null,
    amount numeric(12, 2) not null check (amount >= 0),
    active boolean not null default true,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    unique (school_id, name)
);

alter table fee_items add constraint fee_items_school_id_id_key unique (school_id, id);

create table fee_charges (
    id uuid primary key default gen_random_uuid(),
    school_id uuid not null references schools (id) on delete cascade,
    learner_id uuid not null,
    term_id uuid,
    fee_item_id uuid,
    description text not null,
    amount numeric(12, 2) not null check (amount > 0),
    created_by uuid references users (id) on delete set null,
    created_at timestamptz not null default now(),
    foreign key (school_id, learner_id) references learners (school_id, id) on delete cascade,
    foreign key (school_id, term_id) references terms (school_id, id) on delete set null,
    foreign key (school_id, fee_item_id) references fee_items (school_id, id) on delete set null
);

alter table fee_charges add constraint fee_charges_school_id_id_key unique (school_id, id);

create table payments (
    id uuid primary key default gen_random_uuid(),
    school_id uuid not null references schools (id) on delete cascade,
    learner_id uuid not null,
    amount numeric(12, 2) not null check (amount > 0),
    method text not null check (method in ('CASH', 'BANK', 'MPESA', 'PAYPAL', 'CHEQUE', 'OTHER')),
    reference text,
    received_by uuid references users (id) on delete set null,
    paid_at timestamptz not null default now(),
    created_at timestamptz not null default now(),
    foreign key (school_id, learner_id) references learners (school_id, id) on delete cascade
);

alter table payments add constraint payments_school_id_id_key unique (school_id, id);

create unique index idx_payments_school_reference
    on payments (school_id, reference)
    where reference is not null;

create table payment_allocations (
    id uuid primary key default gen_random_uuid(),
    school_id uuid not null references schools (id) on delete cascade,
    payment_id uuid not null,
    charge_id uuid not null,
    amount numeric(12, 2) not null check (amount > 0),
    created_at timestamptz not null default now(),
    unique (school_id, payment_id, charge_id),
    foreign key (school_id, payment_id) references payments (school_id, id) on delete cascade,
    foreign key (school_id, charge_id) references fee_charges (school_id, id) on delete cascade
);

create table receipts (
    id uuid primary key default gen_random_uuid(),
    school_id uuid not null references schools (id) on delete cascade,
    payment_id uuid not null,
    receipt_number text not null,
    issued_at timestamptz not null default now(),
    unique (school_id, receipt_number),
    unique (school_id, payment_id),
    foreign key (school_id, payment_id) references payments (school_id, id) on delete cascade
);

create index idx_fee_items_school on fee_items (school_id);
create index idx_fee_charges_school_learner on fee_charges (school_id, learner_id);
create index idx_payments_school_learner on payments (school_id, learner_id);
create index idx_payments_school_paid_at on payments (school_id, paid_at desc);
create index idx_payment_allocations_school_payment on payment_allocations (school_id, payment_id);
create index idx_payment_allocations_school_charge on payment_allocations (school_id, charge_id);
create index idx_receipts_school_payment on receipts (school_id, payment_id);

alter table fee_items enable row level security;
alter table fee_items force row level security;
create policy fee_items_tenant_isolation on fee_items
    using (school_id = app_current_school_id())
    with check (school_id = app_current_school_id());

alter table fee_charges enable row level security;
alter table fee_charges force row level security;
create policy fee_charges_tenant_isolation on fee_charges
    using (school_id = app_current_school_id())
    with check (school_id = app_current_school_id());

alter table payments enable row level security;
alter table payments force row level security;
create policy payments_tenant_isolation on payments
    using (school_id = app_current_school_id())
    with check (school_id = app_current_school_id());

alter table payment_allocations enable row level security;
alter table payment_allocations force row level security;
create policy payment_allocations_tenant_isolation on payment_allocations
    using (school_id = app_current_school_id())
    with check (school_id = app_current_school_id());

alter table receipts enable row level security;
alter table receipts force row level security;
create policy receipts_tenant_isolation on receipts
    using (school_id = app_current_school_id())
    with check (school_id = app_current_school_id());
