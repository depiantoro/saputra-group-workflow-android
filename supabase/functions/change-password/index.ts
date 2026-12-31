const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

function requiredEnv(name: string): string {
  const value = Deno.env.get(name);
  if (!value) throw new Error(`Missing server configuration: ${name}`);
  return value;
}

Deno.serve(async (request) => {
  if (request.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (request.method !== "POST") return jsonResponse({ error: "Method not allowed." }, 405);

  const authorization = request.headers.get("Authorization");
  const bearer = authorization?.match(/^Bearer\s+(.+)$/i)?.[1];
  if (!bearer) return jsonResponse({ error: "Login diperlukan." }, 401);

  try {
    const baseUrl = requiredEnv("SUPABASE_URL");
    const anonKey = requiredEnv("SUPABASE_ANON_KEY");
    const serviceKey = requiredEnv("SUPABASE_SERVICE_ROLE_KEY");
    const authUserResponse = await fetch(`${baseUrl}/auth/v1/user`, {
      headers: { apikey: anonKey, Authorization: `Bearer ${bearer}` },
    });
    if (!authUserResponse.ok) return jsonResponse({ error: "Sesi login tidak valid." }, 401);
    const authUser = await authUserResponse.json();

    const serviceHeaders = {
      apikey: serviceKey,
      Authorization: `Bearer ${serviceKey}`,
      "Content-Type": "application/json",
    };
    const profileUrl = new URL(`${baseUrl}/rest/v1/profiles`);
    profileUrl.search = new URLSearchParams({
      select: "must_change_password",
      id: `eq.${authUser.id}`,
      limit: "1",
    }).toString();
    const profileResponse = await fetch(profileUrl, { headers: serviceHeaders });
    if (!profileResponse.ok) return jsonResponse({ error: "Status profil tidak dapat diperiksa." }, 500);
    const profiles = await profileResponse.json();
    if (!profiles[0]?.must_change_password) {
      return jsonResponse({ error: "Akun tidak memerlukan perubahan password paksa." }, 403);
    }

    let payload: { new_password?: unknown };
    try {
      payload = await request.json();
    } catch {
      return jsonResponse({ error: "Format permintaan tidak valid." }, 400);
    }
    const newPassword = typeof payload.new_password === "string" ? payload.new_password : "";
    if (newPassword.length < 12 || newPassword.length > 128) {
      return jsonResponse({ error: "Password baru harus berisi 12–128 karakter." }, 400);
    }

    const passwordResponse = await fetch(`${baseUrl}/auth/v1/admin/users/${authUser.id}`, {
      method: "PUT",
      headers: serviceHeaders,
      body: JSON.stringify({ password: newPassword }),
    });
    if (!passwordResponse.ok) return jsonResponse({ error: "Password baru ditolak oleh layanan Auth." }, 400);

    const updateProfileUrl = new URL(`${baseUrl}/rest/v1/profiles`);
    updateProfileUrl.search = new URLSearchParams({ id: `eq.${authUser.id}` }).toString();
    const updateProfileResponse = await fetch(updateProfileUrl, {
      method: "PATCH",
      headers: { ...serviceHeaders, Prefer: "return=representation" },
      body: JSON.stringify({ must_change_password: false }),
    });
    if (!updateProfileResponse.ok || (await updateProfileResponse.json()).length === 0) {
      return jsonResponse({ error: "Password berubah, tetapi status profil belum tersimpan. Coba kirim kembali." }, 500);
    }

    return jsonResponse({ ok: true });
  } catch {
    return jsonResponse({ error: "Layanan penggantian password gagal diproses." }, 500);
  }
});
