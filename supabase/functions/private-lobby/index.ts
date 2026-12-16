// Private-room lobby: authenticated create/join/lookup only.
// Game state and card commands are deliberately not accepted here.
const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json; charset=utf-8",
};

function reply(status: number, body: Record<string, unknown>) {
  return new Response(JSON.stringify(body), { status, headers: corsHeaders });
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return reply(405, { error: "method_not_allowed" });

  const url = Deno.env.get("SUPABASE_URL");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  const authorization = req.headers.get("Authorization") ?? "";
  const token = authorization.match(/^Bearer\s+(.+)$/i)?.[1];
  if (!url || !anonKey || !serviceKey) return reply(503, { error: "server_not_configured" });
  if (!token) return reply(401, { error: "authentication_required" });

  let user: { id?: string };
  try {
    const authResponse = await fetch(`${url}/auth/v1/user`, {
      headers: { apikey: anonKey, Authorization: `Bearer ${token}` },
    });
    if (!authResponse.ok) return reply(401, { error: "invalid_session" });
    user = await authResponse.json();
    if (!user.id) return reply(401, { error: "invalid_session" });
  } catch {
    return reply(503, { error: "authentication_unavailable" });
  }

  let body: { action?: string; display_name?: string; match_length?: number; room_code?: string };
  try { body = await req.json(); } catch { return reply(400, { error: "invalid_json" }); }

  const action = body.action;
  const displayName = (body.display_name ?? "").replace(/[\u0000-\u001f\u007f]/g, "").trim().slice(0, 24) || "بازیکن";
  let rpc: string;
  let payload: Record<string, unknown>;

  if (action === "create") {
    const length = Number(body.match_length);
    if (length !== 3 && length !== 7) return reply(400, { error: "match_length_must_be_3_or_7" });
    rpc = "create_private_room";
    payload = { p_user_id: user.id, p_display_name: displayName, p_match_length: length };
  } else if (action === "join") {
    const code = (body.room_code ?? "").trim().toUpperCase();
    if (!/^[A-F0-9]{8}$/.test(code)) return reply(400, { error: "invalid_room_code" });
    rpc = "join_private_room";
    payload = { p_user_id: user.id, p_room_code: code, p_display_name: displayName };
  } else if (action === "lookup") {
    const code = (body.room_code ?? "").trim().toUpperCase();
    if (!/^[A-F0-9]{8}$/.test(code)) return reply(400, { error: "invalid_room_code" });
    rpc = "get_private_room";
    payload = { p_room_code: code, p_user_id: user.id };
  } else {
    return reply(400, { error: "unsupported_action" });
  }

  if (action === "join") {
    try {
      const rateLimitResponse = await fetch(`${url}/rest/v1/rpc/consume_private_room_join_attempt`, {
        method: "POST",
        headers: {
          apikey: serviceKey,
          Authorization: `Bearer ${serviceKey}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({ p_user_id: user.id }),
      });
      const allowed = await rateLimitResponse.json().catch(() => null);
      if (!rateLimitResponse.ok) return reply(503, { error: "room_rate_limit_unavailable" });
      if (allowed !== true) return reply(429, { error: "room_join_rate_limited" });
    } catch {
      return reply(503, { error: "room_rate_limit_unavailable" });
    }
  }

  try {
    const result = await fetch(`${url}/rest/v1/rpc/${rpc}`, {
      method: "POST",
      headers: {
        apikey: serviceKey,
        Authorization: `Bearer ${serviceKey}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify(payload),
    });
    const data = await result.json().catch(() => null);
    if (!result.ok) {
      const message = typeof data?.message === "string" ? data.message : "";
      const code = message.includes("room_not_found") ? "room_not_found"
        : message.includes("room_full") ? "room_full"
        : message.includes("room_not_joinable") ? "room_not_joinable"
        : message.includes("invalid_room_code") ? "invalid_room_code"
        : "room_operation_failed";
      const status = code === "room_not_found" ? 404 : code === "room_full" ? 409 : 400;
      return reply(status, { error: code });
    }
    if (action === "lookup" && data == null) return reply(404, { error: "room_not_found" });
    return reply(200, { ok: true, room: data });
  } catch {
    return reply(503, { error: "room_service_unavailable" });
  }
});
