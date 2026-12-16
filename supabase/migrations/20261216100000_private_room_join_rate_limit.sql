-- Limit invitation-code guessing against private rooms.
-- The Edge Function derives p_user_id from the verified Supabase session.
create table if not exists game_private.room_join_rate_limits (
  user_id uuid primary key references auth.users(id) on delete cascade,
  window_started_at timestamptz not null default now(),
  attempts integer not null default 0 check (attempts >= 0),
  blocked_until timestamptz
);

alter table game_private.room_join_rate_limits enable row level security;
revoke all on table game_private.room_join_rate_limits from public, anon, authenticated;

create or replace function game_private.consume_private_room_join_attempt(p_user_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_now timestamptz := now();
  v_row game_private.room_join_rate_limits%rowtype;
begin
  if p_user_id is null then
    raise exception 'authentication_required' using errcode = '28000';
  end if;

  insert into game_private.room_join_rate_limits(user_id)
  values (p_user_id)
  on conflict (user_id) do nothing;

  select * into v_row
  from game_private.room_join_rate_limits
  where user_id = p_user_id
  for update;

  if v_row.blocked_until is not null and v_row.blocked_until > v_now then
    return false;
  end if;

  if v_row.window_started_at <= v_now - interval '1 minute' then
    update game_private.room_join_rate_limits
    set window_started_at = v_now, attempts = 1, blocked_until = null
    where user_id = p_user_id;
    return true;
  end if;

  if v_row.attempts >= 8 then
    update game_private.room_join_rate_limits
    set blocked_until = v_now + interval '1 minute'
    where user_id = p_user_id;
    return false;
  end if;

  update game_private.room_join_rate_limits
  set attempts = attempts + 1
  where user_id = p_user_id;
  return true;
end;
$$;

create or replace function public.consume_private_room_join_attempt(p_user_id uuid)
returns boolean
language sql
security definer
set search_path = ''
as $function$
  select game_private.consume_private_room_join_attempt(p_user_id);
$function$;

revoke all on function game_private.consume_private_room_join_attempt(uuid)
  from public, anon, authenticated;
grant execute on function game_private.consume_private_room_join_attempt(uuid)
  to service_role;
revoke all on function public.consume_private_room_join_attempt(uuid)
  from public, anon, authenticated;
grant execute on function public.consume_private_room_join_attempt(uuid)
  to service_role;
