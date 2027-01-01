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
    if (!authResponse.ok) {
      return jsonResponse({ error: "Sesi login tidak valid." }, 401);
    }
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
    if (
      !profile ||
      profile.is_active !== true ||
      !["OWNER", "ADMIN"].includes(String(profile.role).toUpperCase())
    ) {
      return jsonResponse({ error: "Fitur keuangan hanya tersedia untuk Owner/Admin." }, 403);
    }
    const organizationId =
      profile.organization_id ??
      user.user_metadata?.organization_id ??
      user.app_metadata?.organization_id;
    if (!organizationId) {
      return jsonResponse({ error: "Organisasi pengguna belum dikonfigurasi." }, 403);
    }

    const url = new URL(request.url);
    if (request.method === "GET") {
      const resource = url.searchParams.get("resource");
      const table = resource === "accounts"
        ? "employee_bank_accounts"
        : resource === "transactions"
        ? "finance_transactions"
        : null;
      if (!table) return jsonResponse({ error: "Jenis data tidak valid." }, 400);
      const offset = Number(url.searchParams.get("offset") ?? "0");
      if (
        resource === "transactions" &&
        (!Number.isSafeInteger(offset) || offset < 0 || offset > 10_000)
      ) {
        return jsonResponse({ error: "Nomor halaman laporan tidak valid." }, 400);
      }
      const from = url.searchParams.get("from");
      const through = url.searchParams.get("through");
      if (
        resource === "transactions" &&
        ((from !== null && Number.isNaN(Date.parse(from))) ||
          (through !== null && Number.isNaN(Date.parse(through))) ||
          (from !== null && through !== null && Date.parse(from) >= Date.parse(through)))
      ) {
        return jsonResponse({ error: "Rentang tanggal laporan tidak valid." }, 400);
      }
      const query: Record<string, string> = {
        select: "*",
        organization_id: `eq.${organizationId}`,
        order: resource === "accounts" ? "employee_name.asc" : "occurred_at.desc",
        limit: "500",
      };
      if (resource === "transactions") {
        query.offset = String(offset);
        if (from && through) {
          query.and = `(occurred_at.gte.${from},occurred_at.lt.${through})`;
        } else if (from) {
          query.occurred_at = `gte.${from}`;
        } else if (through) {
          query.occurred_at = `lt.${through}`;
        }
      }
      const dataUrl = new URL(`${baseUrl}/rest/v1/${table}`);
      dataUrl.search = new URLSearchParams(query).toString();
      const response = await fetch(dataUrl, { headers: serviceHeaders });
      if (!response.ok) {
        return jsonResponse({ error: "Data keuangan gagal dimuat." }, 502);
      }
      return jsonResponse({ data: await response.json() });
    }

    let payload: Record<string, unknown>;
    try {
      payload = await request.json();
    } catch {
      return jsonResponse({ error: "Format permintaan tidak valid." }, 400);
    }

    if (payload.action === "create_transaction") {
      const transactionType = payload.transaction_type;
      const transactionId = typeof payload.id === "string" ? payload.id : crypto.randomUUID();
      const category = typeof payload.category === "string" ? payload.category.trim() : "";
      const amount = payload.amount_rupiah;
      const description = typeof payload.description === "string" ? payload.description.trim() : "";
      const occurredAt = typeof payload.occurred_at === "string" ? payload.occurred_at : new Date().toISOString();
      if (
        !/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(transactionId) ||
        !["INCOME", "EXPENSE"].includes(String(transactionType)) ||
        category.length === 0 ||
        category.length > 100 ||
        !Number.isSafeInteger(amount) ||
        Number(amount) <= 0 ||
        description.length > 1000 ||
        Number.isNaN(Date.parse(occurredAt))
      ) {
        return jsonResponse({ error: "Data transaksi tidak valid." }, 400);
      }
      const response = await fetch(`${baseUrl}/rest/v1/finance_transactions?on_conflict=id`, {
        method: "POST",
        headers: {
          ...serviceHeaders,
          Prefer: "resolution=ignore-duplicates,return=representation",
        },
        body: JSON.stringify({
          id: transactionId,
          organization_id: organizationId,
          transaction_type: transactionType,
          category,
          amount_rupiah: amount,
          description,
          occurred_at: occurredAt,
          created_by: user.id,
          created_by_name: String(profile.full_name ?? ""),
        }),
      });
      if (!response.ok) {
        return jsonResponse({ error: "Transaksi tidak dapat disimpan." }, 502);
      }
      const rows = await response.json();
      return jsonResponse({ ok: true, data: rows[0] ?? null }, rows.length > 0 ? 201 : 200);
    }

    if (payload.action === "upsert_bank_account") {
      const employeeId = typeof payload.employee_id === "string" ? payload.employee_id.trim() : "";
      const employeeName = typeof payload.employee_name === "string" ? payload.employee_name.trim() : "";
      const bankName = typeof payload.bank_name === "string" ? payload.bank_name.trim() : "";
      const accountNumber = typeof payload.account_number === "string" ? payload.account_number.trim() : "";
      const accountHolder = typeof payload.account_holder === "string" ? payload.account_holder.trim() : "";
      if (
        !employeeId ||
        employeeId.length > 100 ||
        !employeeName ||
        employeeName.length > 200 ||
        !bankName ||
        bankName.length > 100 ||
        !/^[0-9 -]{4,40}$/.test(accountNumber) ||
        !accountHolder ||
        accountHolder.length > 200
      ) {
        return jsonResponse({ error: "Data rekening tidak valid." }, 400);
      }
      const accountUrl = new URL(`${baseUrl}/rest/v1/employee_bank_accounts`);
      accountUrl.searchParams.set("on_conflict", "organization_id,employee_id");
      const response = await fetch(accountUrl, {
        method: "POST",
        headers: {
          ...serviceHeaders,
          Prefer: "resolution=merge-duplicates,return=representation",
        },
        body: JSON.stringify({
          organization_id: organizationId,
          employee_id: employeeId,
          employee_name: employeeName,
          bank_name: bankName,
          account_number: accountNumber,
          account_holder: accountHolder,
          updated_by: user.id,
          updated_at: new Date().toISOString(),
        }),
      });
      if (!response.ok) {
        return jsonResponse({ error: "Rekening karyawan tidak dapat disimpan." }, 502);
      }
      return jsonResponse({ data: (await response.json())[0] }, 200);
    }

    return jsonResponse({ error: "Aksi tidak dikenali." }, 400);
  } catch (error) {
    const message = error instanceof Error ? error.message : "Permintaan gagal.";
    return jsonResponse({ error: message }, 500);
  }
});
