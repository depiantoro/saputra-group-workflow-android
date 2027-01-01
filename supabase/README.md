# Supabase account activation

The Android app calls `create-user` with the signed-in access token. The function verifies the caller's `profiles.role` and creates only `KARYAWAN` or `SUPERVISOR` users. The temporary password is returned once and is not stored or logged. First-login password changes go through `change-password`.

The `20261231143000_configure_saputra_group_organization.sql` migration assigns the Saputra Group organization ID to existing profiles that do not have one. The account activation function uses the same ID when the caller's profile and Auth metadata are both unset.

Before deploying:

1. Apply the migration with `supabase db push`.
2. Set `SUPABASE_SERVICE_ROLE_KEY` as a Supabase Function secret. Never put it in Android configuration or commit it.
3. Set `GEMINI_API_KEY` for the AI summary function. The optional `GEMINI_MODEL` secret defaults to `gemini-2.0-flash`.
4. Apply migrations with `supabase db push` and deploy the functions with `supabase functions deploy <function-name>`: `create-user`, `change-password`, `ringkas-laporan`, `finance`, and `production`.
5. Ensure the project Functions runtime provides `SUPABASE_URL` and `SUPABASE_ANON_KEY` as well as the service-role secret.

The `finance` Edge Function checks the authenticated profile's active status, role, and organization before exposing financial transactions or employee bank details. Its backing tables deny direct access to `anon` and `authenticated` roles; only the Edge Function's service role accesses them.

The `production` Edge Function accepts records from active organization users and scopes reads/writes to their profile organization. Its table is also service-role-only; apply the production migration and deploy the function before enabling production sync.

Both functions validate the caller token against Supabase Auth; the service-role key is used only server-side for authorization checks and writes.
