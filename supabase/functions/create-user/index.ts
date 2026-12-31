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
      select: "role,organization_id,is_active",
      id: `eq.${authUser.id}`,
      limit: "1",
    }).toString();
    let callerResponse = await fetch(profileUrl, { headers: serviceHeaders });
    if (!callerResponse.ok) {
      profileUrl.search = new URLSearchParams({
        select: "role,is_active",
        id: `eq.${authUser.id}`,
        limit: "1",
      }).toString();
      callerResponse = await fetch(profileUrl, { headers: serviceHeaders });
    }
    if (!callerResponse.ok) return jsonResponse({ error: "Profil pemanggil tidak dapat diverifikasi." }, 403);
    const callerProfiles = await callerResponse.json();
    const caller = callerProfiles[0];
    if (!caller || caller.is_active !== true || !["OWNER", "ADMIN"].includes(String(caller.role).toUpperCase())) {
      return jsonResponse({ error: "Hanya Owner/Admin yang boleh mengaktifkan akun." }, 403);
    }

    let payload: {
      employee_id?: unknown;
      full_name?: unknown;
      email?: unknown;
      role?: unknown;
      department_id?: unknown;
    };
    try {
      payload = await request.json();
    } catch {
      return jsonResponse({ error: "Format permintaan tidak valid." }, 400);
    }

    const employeeId = typeof payload.employee_id === "string" ? payload.employee_id.trim() : "";
    const fullName = typeof payload.full_name === "string" ? payload.full_name.trim() : "";
    const email = typeof payload.email === "string" ? payload.email.trim().toLowerCase() : "";
    const role = typeof payload.role === "string" ? payload.role.toUpperCase() : "";
    const departmentId = typeof payload.department_id === "string" ? payload.department_id : null;
    if (!employeeId || employeeId.length > 100 || !fullName || fullName.length > 200) {
      return jsonResponse({ error: "Data karyawan tidak lengkap atau terlalu panjang." }, 400);
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) || email.length > 254) {
      return jsonResponse({ error: "Alamat email tidak valid." }, 400);
    }
    if (!["KARYAWAN", "SUPERVISOR"].includes(role)) {
      return jsonResponse({ error: "Peran akun tidak diizinkan." }, 400);
    }
    const organizationId =
      caller.organization_id ??
      authUser.user_metadata?.organization_id ??
      authUser.app_metadata?.organization_id;
    if (!organizationId) {
      return jsonResponse({ error: "Organisasi pemanggil belum dikonfigurasi." }, 403);
    }

    const linkedUrl = new URL(`${baseUrl}/rest/v1/profiles`);
    linkedUrl.search = new URLSearchParams({
      select: "id",
      employee_id: `eq.${employeeId}`,
      limit: "1",
    }).toString();
    const linkedResponse = await fetch(linkedUrl, { headers: serviceHeaders });
    if (!linkedResponse.ok) return jsonResponse({ error: "Status akun karyawan tidak dapat diperiksa." }, 500);
    if ((await linkedResponse.json()).length > 0) {
      return jsonResponse({ error: "Karyawan ini sudah terhubung ke akun." }, 409);
    }

    const randomBytes = crypto.getRandomValues(new Uint8Array(24));
    const encoded = btoa(String.fromCharCode(...randomBytes))
      .replaceAll("+", "-")
      .replaceAll("/", "_")
      .replaceAll("=", "");
    const temporaryPassword = `Sg-${encoded}`;

    const createUserResponse = await fetch(`${baseUrl}/auth/v1/admin/users`, {
      method: "POST",
      headers: serviceHeaders,
      body: JSON.stringify({
        email,
        password: temporaryPassword,
        email_confirm: true,
        user_metadata: {
          full_name: fullName,
          organization_id: organizationId,
          department_id: departmentId,
          employee_id: employeeId,
          role,
          is_active: true,
          must_change_password: true,
        },
      }),
    });
    const createdUser = await createUserResponse.json();
    if (!createUserResponse.ok) {
      const message = String(createdUser.msg ?? createdUser.message ?? "").toLowerCase();
      return jsonResponse({
        error: message.includes("already") ? "Email sudah digunakan akun lain." : "Akun Auth gagal dibuat.",
      }, 400);
    }

    const profileResponse = await fetch(
      `${baseUrl}/rest/v1/profiles?on_conflict=id`,
      {
        method: "POST",
        headers: {
          ...serviceHeaders,
          Prefer: "resolution=merge-duplicates,return=minimal",
        },
        body: JSON.stringify({
          id: createdUser.id,
          organization_id: organizationId,
          full_name: fullName,
          role,
          department_id: departmentId,
          employee_id: employeeId,
          is_active: true,
          must_change_password: true,
        }),
      },
    );
    if (!profileResponse.ok) {
      await fetch(`${baseUrl}/auth/v1/admin/users/${createdUser.id}`, {
        method: "DELETE",
        headers: serviceHeaders,
      });
      return jsonResponse({ error: "Profil akun gagal dibuat; akun Auth dibatalkan." }, 500);
    }

    return jsonResponse({ user_id: createdUser.id, temporary_password: temporaryPassword });
  } catch {
    return jsonResponse({ error: "Layanan aktivasi akun gagal diproses." }, 500);
  }
});
