-- PostgREST-facing wrappers for the authenticated private-lobby Edge Function.
-- The game_private schema stays private; service_role is the only role allowed to call these.
create or replace function public.create_private_room(
  p_user_id uuid,
  p_display_name text,
  p_match_length smallint
) returns jsonb
language sql
security definer
set search_path = ''
as $function$
  select game_private.create_private_room(p_user_id, p_display_name, p_match_length);
$function$;

create or replace function public.join_private_room(
  p_user_id uuid,
  p_room_code text,
  p_display_name text
) returns jsonb
language sql
security definer
set search_path = ''
as $function$
  select game_private.join_private_room(p_user_id, p_room_code, p_display_name);
$function$;

create or replace function public.get_private_room(
  p_room_code text
) returns jsonb
language sql
security definer
set search_path = ''
as $function$
  select game_private.get_private_room(p_room_code);
$function$;

revoke all on function public.create_private_room(uuid, text, smallint)
  from public, anon, authenticated;
revoke all on function public.join_private_room(uuid, text, text)
  from public, anon, authenticated;
revoke all on function public.get_private_room(text)
  from public, anon, authenticated;

grant execute on function public.create_private_room(uuid, text, smallint) to service_role;
grant execute on function public.join_private_room(uuid, text, text) to service_role;
grant execute on function public.get_private_room(text) to service_role;
