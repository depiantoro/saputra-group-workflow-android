const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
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
  if (request.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }
  if (request.method !== "GET" && request.method !== "POST") {
    return jsonResponse({ error: "Method not allowed." }, 405);
  }

  const bearer = request.headers
    .get("Authorization")
    ?.match(/^Bearer\s+(.+)$/i)?.[1];
  if (!bearer) return jsonResponse({ error: "Login diperlukan." }, 401);

  try {
    const baseUrl = requiredEnv("SUPABASE_URL");
    const anonKey = requiredEnv("SUPABASE_ANON_KEY");
    const serviceKey = requiredEnv("SUPABASE_SERVICE_ROLE_KEY");
    const authResponse = await fetch(`${baseUrl}/auth/v1/user`, {
      headers: { apikey: anonKey, Authorization: `Bearer ${bearer}` },
    });
    if (!authResponse.ok) return jsonResponse({ error: "Sesi login tidak valid." }, 401);
    const user = await authResponse.json();

    const profileUrl = new URL(`${baseUrl}/rest/v1/profiles`);
    profileUrl.search = new URLSearchParams({
      select: "full_name,role,organization_id,is_active",
      id: `eq.${user.id}`,
      limit: "1",
    }).toString();
    const serviceHeaders = {
      apikey: serviceKey,
      Authorization: `Bearer ${serviceKey}`,
      "Content-Type": "application/json",
    };
    const profileResponse = await fetch(profileUrl, { headers: serviceHeaders });
    if (!profileResponse.ok) {
      return jsonResponse({ error: "Profil pengguna tidak dapat diverifikasi." }, 403);
    }
    const profiles = await profileResponse.json();
    const profile = profiles[0];
    if (!profile || profile.is_active !== true) {
      return jsonResponse({ error: "Akun tidak aktif atau tidak memiliki profil." }, 403);
    }
    const organizationId =
      profile.organization_id ??
      user.user_metadata?.organization_id ??
      user.app_metadata?.organization_id;
    if (!organizationId) {
      return jsonResponse({ error: "Organisasi pengguna belum dikonfigurasi." }, 403);
    }

    if (request.method === "GET") {
      const rows: unknown[] = [];
      const pageSize = 500;
      const maximumRows = 10_000;
      for (let offset = 0; offset < maximumRows; offset += pageSize) {
        const dataUrl = new URL(`${baseUrl}/rest/v1/production_records`);
        const query: Record<string, string> = {
          select: "*",
          organization_id: `eq.${organizationId}`,
          order: "production_date.desc,created_at.desc",
          limit: String(pageSize),
        };
        if (!["OWNER", "ADMIN"].includes(String(profile.role).toUpperCase())) {
          query.created_by = `eq.${user.id}`;
        }
        dataUrl.search = new URLSearchParams(query).toString();
        const response = await fetch(dataUrl, {
          headers: {
            ...serviceHeaders,
            "Range-Unit": "items",
            Range: `${offset}-${offset + pageSize - 1}`,
          },
        });
        if (!response.ok) return jsonResponse({ error: "Catatan produksi gagal dimuat." }, 502);
        const page = await response.json();
        rows.push(...page);
        if (page.length < pageSize) return jsonResponse({ data: rows });
      }
      return jsonResponse({ error: "Terlalu banyak catatan untuk disinkronkan sekaligus." }, 413);
    }

    let payload: Record<string, unknown>;
    try {
      payload = await request.json();
    } catch {
      return jsonResponse({ error: "Format permintaan tidak valid." }, 400);
    }
    if (payload.action !== "create" || !payload.record || typeof payload.record !== "object") {
      return jsonResponse({ error: "Aksi tidak dikenali." }, 400);
    }
    const record = payload.record as Record<string, unknown>;
    const productName = typeof record.product_name === "string" ? record.product_name.trim() : "";
    const shift = record.shift;
    const productionDate = record.production_date;
    const materialUsage = typeof record.material_usage === "string" ? record.material_usage.trim() : "";
    const notes = typeof record.notes === "string" ? record.notes.trim() : "";
    const quantities = [
      record.target_quantity,
      record.output_quantity,
      record.reject_quantity,
      record.production_cost_rupiah,
    ];
    const parsedDate = typeof productionDate === "string"
      ? new Date(`${productionDate}T00:00:00.000Z`)
      : null;
    if (
      typeof record.id !== "string" ||
      !/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(record.id) ||
      productName.length === 0 ||
      productName.length > 120 ||
      !["Pagi", "Siang", "Malam"].includes(String(shift)) ||
      typeof productionDate !== "string" ||
      !/^\d{4}-\d{2}-\d{2}$/.test(productionDate) ||
      parsedDate === null ||
      Number.isNaN(parsedDate.getTime()) ||
      parsedDate.toISOString().slice(0, 10) !== productionDate ||
      quantities.some((value) => typeof value !== "number" || !Number.isSafeInteger(value) || value < 0) ||
      materialUsage.length > 1000 ||
      notes.length > 1000
    ) {
      return jsonResponse({ error: "Data produksi tidak valid." }, 400);
    }

    const response = await fetch(
      `${baseUrl}/rest/v1/production_records?on_conflict=id`,
      {
        method: "POST",
        headers: {
          ...serviceHeaders,
          Prefer: "resolution=ignore-duplicates,return=minimal",
        },
        body: JSON.stringify({
          id: record.id,
          organization_id: organizationId,
          product_name: productName,
          shift,
          production_date: productionDate,
          target_quantity: record.target_quantity,
          output_quantity: record.output_quantity,
          reject_quantity: record.reject_quantity,
          material_usage: materialUsage,
          production_cost_rupiah: record.production_cost_rupiah,
          notes,
          created_by: user.id,
          created_by_name: String(profile.full_name ?? ""),
        }),
      },
    );
    if (!response.ok) {
      return jsonResponse({ error: "Catatan produksi tidak dapat disimpan." }, 502);
    }
    return jsonResponse({ ok: true }, 201);
  } catch (error) {
    const message = error instanceof Error ? error.message : "Permintaan gagal.";
    return jsonResponse({ error: message }, 500);
  }
});
