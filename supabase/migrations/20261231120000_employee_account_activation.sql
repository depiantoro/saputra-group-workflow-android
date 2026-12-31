alter table public.profiles
    add column if not exists organization_id uuid,
    add column if not exists employee_id text,
    add column if not exists must_change_password boolean not null default false;

create unique index if not exists profiles_employee_id_unique
    on public.profiles (employee_id)
    where employee_id is not null;
