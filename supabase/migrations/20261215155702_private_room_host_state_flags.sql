-- Expose only room-local host/start state to authenticated room members.
-- This lets guests wait without being offered the host-only start action.
create or replace function game_private.get_private_room(
  p_room_code text,
  p_user_id uuid
) returns jsonb
language sql
security definer
set search_path = ''
as $$
  select jsonb_build_object(
    'match_id', m.id,
    'room_code', m.room_code,
    'status', m.status,
    'match_length', m.match_length,
    'player_count', (select count(*) from game_private.match_players mp where mp.match_id = m.id),
    'is_host', m.created_by = p_user_id,
    'match_started', exists (
      select 1 from game_private.match_states ms where ms.match_id = m.id
    ),
    'players', coalesce((
      select jsonb_agg(jsonb_build_object(
        'seat', mp.seat,
        'display_name', mp.display_name_snapshot,
        'team', mp.team,
        'player_kind', mp.player_kind
      ) order by mp.seat)
      from game_private.match_players mp where mp.match_id = m.id
    ), '[]'::jsonb)
  )
  from game_private.matches m
  where m.room_code = upper(trim(p_room_code))
    and m.status in ('waiting', 'active')
    and exists (
      select 1 from game_private.match_players member
      where member.match_id = m.id
        and member.user_id = p_user_id
        and member.player_kind = 'human'
    );
$$;

create or replace function public.get_private_room(
  p_room_code text,
  p_user_id uuid
) returns jsonb
language sql
security definer
set search_path = ''
as $function$
  select game_private.get_private_room(p_room_code, p_user_id);
$function$;

revoke all on function game_private.get_private_room(text, uuid)
  from public, anon, authenticated;
grant execute on function game_private.get_private_room(text, uuid) to service_role;
revoke all on function public.get_private_room(text, uuid)
  from public, anon, authenticated;
grant execute on function public.get_private_room(text, uuid) to service_role;
