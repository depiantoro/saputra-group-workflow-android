create table if not exists public.production_records (
    id uuid primary key,
    organization_id uuid not null,
    product_name text not null check (length(product_name) between 1 and 120),
    shift text not null check (shift in ('Pagi', 'Siang', 'Malam')),
    production_date date not null,
    target_quantity bigint not null check (target_quantity >= 0),
    output_quantity bigint not null check (output_quantity >= 0),
    reject_quantity bigint not null check (reject_quantity >= 0),
    material_usage text not null default '' check (length(material_usage) <= 1000),
    production_cost_rupiah bigint not null check (production_cost_rupiah >= 0),
    notes text not null default '' check (length(notes) <= 1000),
    created_by uuid not null,
    created_by_name text not null,
    created_at timestamptz not null default now()
);

create index if not exists production_records_org_date_idx
    on public.production_records (organization_id, production_date desc, created_at desc);

alter table public.production_records enable row level security;
revoke all on public.production_records from anon, authenticated;
grant all on public.production_records to service_role;

alter table public.finance_transactions
    add column if not exists created_by_name text not null default '';
