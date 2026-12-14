// Server-authoritative private Hokm game commands.
// Auth identity is derived from the verified Supabase JWT; user IDs are never accepted from clients.
const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json; charset=utf-8",
};

function reply(status: number, body: Record<string, unknown>) {
  return new Response(JSON.stringify(body), { status, headers: corsHeaders });
}

const uuidPattern = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return reply(405, { error: "method_not_allowed" });

  const url = Deno.env.get("SUPABASE_URL");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  const token = req.headers.get("Authorization")?.match(/^Bearer\s+(.+)$/i)?.[1];
  if (!url || !anonKey || !serviceKey) return reply(503, { error: "server_not_configured" });
  if (!token) return reply(401, { error: "authentication_required" });

  let user: { id?: string };
  try {
    const auth = await fetch(\`\${url}/auth/v1/user\`, {
      headers: { apikey: anonKey, Authorization: \`Bearer \${token}\` },
    });
    if (!auth.ok) return reply(401, { error: "invalid_session" });
    user = await auth.json();
    if (!user.id) return reply(401, { error: "invalid_session" });
  } catch {
    return reply(503, { error: "authentication_unavailable" });
  }

  let body: {
    action?: string;
    match_id?: string;
    command_id?: string;
    expected_revision?: number;
    payload?: { trump?: string; suit?: string; rank?: string };
  };
  try { body = await req.json(); } catch { return reply(400, { error: "invalid_json" }); }

  const action = body.action;
  const matchId = body.match_id ?? "";
  if (!uuidPattern.test(matchId)) return reply(400, { error: "invalid_match_id" });

  const headers = {
    apikey: serviceKey,
    Authorization: \`Bearer \${serviceKey}\`,
    "Content-Type": "application/json",
  };

  async function rpc(name: string, args: Record<string, unknown>) {
    const response = await fetch(\`\${url}/rest/v1/rpc/\${name}\`, {
      method: "POST", headers, body: JSON.stringify(args),
    });
    const data = await response.json().catch(() => null);
    if (!response.ok) {
      const message = typeof data?.message === "string" ? data.message : "game_command_failed";
      throw Object.assign(new Error(message), { status: response.status });
    }
    return data;
  }

  if (action === "state") {
    try {
      const state = await rpc("get_private_match_state", { p_user_id: user.id, p_match_id: matchId });
      return reply(200, { ok: true, state });
    } catch (error) {
      const message = error instanceof Error ? error.message : "state_unavailable";
      const status = message.includes("not_match_member") ? 403
        : message.includes("match_not_started") ? 409 : 400;
      return reply(status, { error: status === 403 ? "not_match_member" : status === 409 ? "match_not_started" : "state_unavailable" });
    }
  }

  if (!["start", "choose_trump", "play_card"].includes(action ?? "")) {
    return reply(400, { error: "unsupported_action" });
  }
  if (!body.command_id || !uuidPattern.test(body.command_id)) return reply(400, { error: "invalid_command_id" });
  if (!Number.isSafeInteger(body.expected_revision) || (body.expected_revision ?? -1) < 0) {
    return reply(400, { error: "invalid_expected_revision" });
  }

  const payload = body.payload ?? {};
  if (action === "choose_trump" && !["♠", "♥", "♦", "♣"].includes(payload.trump ?? "")) {
    return reply(400, { error: "invalid_trump" });
  }
  if (action === "play_card") {
    if (!["♠", "♥", "♦", "♣"].includes(payload.suit ?? "")) return reply(400, { error: "invalid_suit" });
    if (!["2","3","4","5","6","7","8","9","10","J","Q","K","A"].includes(payload.rank ?? "")) {
      return reply(400, { error: "invalid_rank" });
    }
  }

  try {
    const command = await rpc("apply_private_game_command", {
      p_user_id: user.id,
      p_match_id: matchId,
      p_command_id: body.command_id,
      p_expected_revision: body.expected_revision,
      p_action: action,
      p_payload: payload,
    });
    const state = await rpc("get_private_match_state", { p_user_id: user.id, p_match_id: matchId });
    return reply(200, { ok: true, command, state });
  } catch (error) {
    const message = error instanceof Error ? error.message : "game_command_failed";
    const map: Array<[string, number, string]> = [
      ["revision_conflict", 409, "revision_conflict"],
      ["not_your_turn", 409, "not_your_turn"],
      ["not_hakem_turn", 409, "not_hakem_turn"],
      ["must_follow_suit", 422, "must_follow_suit"],
      ["card_not_in_hand", 422, "card_not_in_hand"],
      ["not_match_member", 403, "not_match_member"],
      ["host_only", 403, "host_only"],
      ["match_not_started", 409, "match_not_started"],
      ["match_not_active", 409, "match_not_active"],
      ["match_not_ready", 409, "match_not_ready"],
      ["game_not_accepting_cards", 409, "game_not_accepting_cards"],
      ["four_players_required", 409, "four_players_required"],
    ];
    const match = map.find(([key]) => message.includes(key));
    if (match) return reply(match[1], { error: match[2] });
    return reply(400, { error: "game_command_failed" });
  }
});
