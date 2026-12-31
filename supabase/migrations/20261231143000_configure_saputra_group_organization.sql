alter table public.profiles
    add column if not exists organization_id uuid;

update public.profiles
set organization_id = '00000000-0000-4000-8000-000000000001'::uuid
where organization_id is null;
