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

async function fetchRows(
  baseUrl: string,
  serviceKey: string,
  table: string,
  organizationId: string,
  select: string,
) {
  const url = new URL(`${baseUrl}/rest/v1/${table}`);
  url.search = new URLSearchParams({
    select,
    organization_id: `eq.${organizationId}`,
    limit: "500",
  }).toString();
  const response = await fetch(url, {
    headers: {
      apikey: serviceKey,
      Authorization: `Bearer ${serviceKey}`,
    },
  });
  if (!response.ok) {
    const text = await response.text();
    throw new Error(`Gagal membaca ${table}: ${text}`);
  }
  return await response.json();
}

Deno.serve(async (request) => {
  if (request.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }
  if (request.method !== "POST") {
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
    const geminiKey = requiredEnv("GEMINI_API_KEY");

    const authResponse = await fetch(`${baseUrl}/auth/v1/user`, {
      headers: { apikey: anonKey, Authorization: `Bearer ${bearer}` },
    });
    if (!authResponse.ok) {
      return jsonResponse({ error: "Sesi login tidak valid." }, 401);
    }
    const authUser = await authResponse.json();

    const profileUrl = new URL(`${baseUrl}/rest/v1/profiles`);
    profileUrl.search = new URLSearchParams({
      select: "role,organization_id",
      id: `eq.${authUser.id}`,
      limit: "1",
    }).toString();
    const profileResponse = await fetch(profileUrl, {
      headers: {
        apikey: serviceKey,
        Authorization: `Bearer ${serviceKey}`,
      },
    });
    if (!profileResponse.ok) {
      return jsonResponse({ error: "Profil pengguna tidak dapat diverifikasi." }, 403);
    }
    const profiles = await profileResponse.json();
    const profile = profiles[0];
    if (!profile) return jsonResponse({ error: "Profil pengguna tidak ditemukan." }, 403);

    const organizationId =
      profile.organization_id ??
      authUser.user_metadata?.organization_id ??
      authUser.app_metadata?.organization_id;
    if (!organizationId) {
      return jsonResponse({ error: "Organisasi pengguna belum dikonfigurasi." }, 403);
    }

    const tasks = await fetchRows(
      baseUrl,
      serviceKey,
      "tasks",
      organizationId,
      "id,title,status,priority,progress_percent,due_at,department_id",
    );
    const reports = await fetchRows(
      baseUrl,
      serviceKey,
      "reports",
      organizationId,
      "*",
    );

    const taskCounts = new Map<string, number>();
    for (const task of tasks) {
      const status = String(task.status ?? "UNKNOWN");
      taskCounts.set(status, (taskCounts.get(status) ?? 0) + 1);
    }
    const reportCounts = new Map<string, number>();
    for (const report of reports) {
      const status = String(report.status ?? "UNKNOWN");
      reportCounts.set(status, (reportCounts.get(status) ?? 0) + 1);
    }

    const prompt = [
      "Buat ringkasan operasional singkat dalam Bahasa Indonesia.",
      "Teks harus berupa paragraf ringkas, sebutkan fakta yang tersedia, dan berikan maksimal 3 rekomendasi tindakan.",
      "Jangan mengarang data.",
      `Tugas: total=${tasks.length}, status=${JSON.stringify(Object.fromEntries(taskCounts))}`,
      `Laporan: total=${reports.length}, status=${JSON.stringify(Object.fromEntries(reportCounts))}`,
    ].join("\n");

    const model = Deno.env.get("GEMINI_MODEL")?.trim() || "gemini-2.0-flash";
    const geminiResponse = await fetch(
      `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent?key=${encodeURIComponent(geminiKey)}`,
      {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          contents: [{ parts: [{ text: prompt }] }],
          generationConfig: {
            temperature: 0.2,
            maxOutputTokens: 300,
          },
        }),
      },
    );
    const geminiBody = await geminiResponse.json();
    if (!geminiResponse.ok) {
      const message = geminiBody.error?.message ?? "Gagal membuat ringkasan.";
      return jsonResponse({ error: message }, 502);
    }

    const summary = geminiBody.candidates?.[0]?.content?.parts
      ?.map((part: { text?: string }) => part.text ?? "")
      .join("")
      .trim();
    if (!summary) return jsonResponse({ error: "Ringkasan AI kosong." }, 502);

    return jsonResponse({ summary });
  } catch (error) {
    const message = error instanceof Error ? error.message : "Gagal membuat ringkasan.";
    return jsonResponse({ error: message }, 500);
  }
});
