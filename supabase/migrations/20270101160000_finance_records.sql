create table if not exists public.finance_transactions (
    id uuid primary key default gen_random_uuid(),
    organization_id uuid not null,
    transaction_type text not null check (transaction_type in ('INCOME', 'EXPENSE')),
    category text not null check (length(category) between 1 and 100),
    amount_rupiah bigint not null check (amount_rupiah > 0),
    description text not null default '',
    occurred_at timestamptz not null default now(),
    created_by uuid not null,
    created_at timestamptz not null default now()
);

create index if not exists finance_transactions_org_date_idx
    on public.finance_transactions (organization_id, occurred_at desc);

create table if not exists public.employee_bank_accounts (
    id uuid primary key default gen_random_uuid(),
    organization_id uuid not null,
    employee_id text not null,
    employee_name text not null,
    bank_name text not null,
    account_number text not null,
    account_holder text not null,
    updated_by uuid not null,
    updated_at timestamptz not null default now(),
    unique (organization_id, employee_id)
);

alter table public.finance_transactions enable row level security;
alter table public.employee_bank_accounts enable row level security;

revoke all on public.finance_transactions from anon, authenticated;
revoke all on public.employee_bank_accounts from anon, authenticated;
grant all on public.finance_transactions to service_role;
grant all on public.employee_bank_accounts to service_role;
