-- PostgREST-facing RPC wrappers. The private implementation schema remains unexposed.
-- Only service_role may execute these wrappers; clients must go through the authenticated Edge Function.
create or replace function public.apply_private_game_command(
  p_user_id uuid,
  p_match_id uuid,
  p_command_id uuid,
  p_expected_revision bigint,
  p_action text,
  p_payload jsonb default '{}'::jsonb
) returns jsonb
language sql
security definer
set search_path = ''
as $function$
  select game_private.apply_private_game_command(
    p_user_id, p_match_id, p_command_id, p_expected_revision, p_action, p_payload
  );
$function$;

create or replace function public.get_private_match_state(
  p_user_id uuid,
  p_match_id uuid
) returns jsonb
language sql
stable
security definer
set search_path = ''
as $function$
  select game_private.get_private_match_state(p_user_id, p_match_id);
$function$;

revoke all on function public.apply_private_game_command(uuid, uuid, uuid, bigint, text, jsonb)
  from public, anon, authenticated;
revoke all on function public.get_private_match_state(uuid, uuid)
  from public, anon, authenticated;

grant execute on function public.apply_private_game_command(uuid, uuid, uuid, bigint, text, jsonb)
  to service_role;
grant execute on function public.get_private_match_state(uuid, uuid)
  to service_role;
