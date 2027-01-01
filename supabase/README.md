# Supabase account activation

The Android app calls `create-user` with the signed-in access token. The function verifies the caller's `profiles.role` and creates only `KARYAWAN` or `SUPERVISOR` users. The temporary password is returned once and is not stored or logged. First-login password changes go through `change-password`.

The `20261231143000_configure_saputra_group_organization.sql` migration assigns the Saputra Group organization ID to existing profiles that do not have one. The account activation function uses the same ID when the caller's profile and Auth metadata are both unset.

Before deploying:

1. Apply the migration with `supabase db push`.
2. Set `SUPABASE_SERVICE_ROLE_KEY` as a Supabase Function secret. Never put it in Android configuration or commit it.
3. Set `GEMINI_API_KEY` for the AI summary function. The optional `GEMINI_MODEL` secret defaults to `gemini-2.0-flash`.
4. Deploy the functions: `create-user`, `change-password`, and `ringkas-laporan`.
5. Ensure the project Functions runtime provides `SUPABASE_URL` and `SUPABASE_ANON_KEY` as well as the service-role secret.

Both functions validate the caller token against Supabase Auth; the service-role key is used only server-side for authorization checks and writes.
