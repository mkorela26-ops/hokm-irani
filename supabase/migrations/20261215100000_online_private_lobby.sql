-- Online private-room lobby foundation.
-- RPCs are callable only by the authenticated Edge Function's service-role client.
-- Realtime clients may publish Presence only after proving room membership.

create or replace function game_private.create_private_room(
  p_user_id uuid,
  p_display_name text,
  p_match_length smallint
) returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_match_id uuid;
  v_room_code text;
  v_name text;
begin
  if p_user_id is null then
    raise exception 'authentication_required' using errcode = '28000';
  end if;
  if p_match_length not in (3, 7) then
    raise exception 'invalid_match_length' using errcode = '22023';
  end if;

  v_name := left(regexp_replace(coalesce(trim(p_display_name), ''), '[[:cntrl:]]', '', 'g'), 24);
  if length(v_name) < 2 then v_name := 'بازیکن'; end if;

  insert into game_private.profiles(user_id, display_name)
  values (p_user_id, v_name)
  on conflict (user_id) do update
    set display_name = excluded.display_name, updated_at = now();

  loop
    v_room_code := upper(substr(md5(random()::text || clock_timestamp()::text), 1, 8));
    exit when not exists (
      select 1 from game_private.matches where room_code = v_room_code
    );
  end loop;

  insert into game_private.matches(room_code, game_mode, match_length, status, created_by)
  values (v_room_code, 'private', p_match_length, 'waiting', p_user_id)
  returning id into v_match_id;

  insert into game_private.match_players(
    match_id, seat, user_id, player_kind, bot_key, team, display_name_snapshot
  ) values (v_match_id, 0, p_user_id, 'human', null, 0, v_name);

  return jsonb_build_object(
    'match_id', v_match_id,
    'room_code', v_room_code,
    'status', 'waiting',
    'match_length', p_match_length,
    'seat', 0,
    'player_count', 1
  );
end;
$$;

create or replace function game_private.join_private_room(
  p_user_id uuid,
  p_room_code text,
  p_display_name text
) returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_match game_private.matches%rowtype;
  v_seat smallint;
  v_name text;
  v_count integer;
  v_status text;
begin
  if p_user_id is null then
    raise exception 'authentication_required' using errcode = '28000';
  end if;
  if p_room_code is null or upper(trim(p_room_code)) !~ '^[A-F0-9]{8}$' then
    raise exception 'invalid_room_code' using errcode = '22023';
  end if;

  select * into v_match
  from game_private.matches
  where room_code = upper(trim(p_room_code))
  for update;

  if not found then raise exception 'room_not_found' using errcode = 'P0002'; end if;
  if exists (
    select 1 from game_private.match_players
    where match_id = v_match.id and user_id = p_user_id
  ) then
    select seat into v_seat from game_private.match_players
    where match_id = v_match.id and user_id = p_user_id;
    select count(*) into v_count from game_private.match_players where match_id = v_match.id;
    return jsonb_build_object('match_id',v_match.id,'room_code',v_match.room_code,
      'status',v_match.status,'match_length',v_match.match_length,'seat',v_seat,'player_count',v_count);
  end if;

  if v_match.status <> 'waiting' then
    raise exception 'room_not_joinable' using errcode = '55000';
  end if;

  v_name := left(regexp_replace(coalesce(trim(p_display_name), ''), '[[:cntrl:]]', '', 'g'), 24);
  if length(v_name) < 2 then v_name := 'بازیکن'; end if;

  insert into game_private.profiles(user_id, display_name)
  values (p_user_id, v_name)
  on conflict (user_id) do update
    set display_name = excluded.display_name, updated_at = now();

  select candidate.seat into v_seat
  from generate_series(0, 3) as candidate(seat)
  where not exists (
    select 1 from game_private.match_players mp
    where mp.match_id = v_match.id and mp.seat = candidate.seat
  )
  order by candidate.seat
  limit 1;

  if v_seat is null then raise exception 'room_full' using errcode = '55000'; end if;

  insert into game_private.match_players(
    match_id, seat, user_id, player_kind, bot_key, team, display_name_snapshot
  ) values (
    v_match.id, v_seat, p_user_id, 'human', null,
    case when v_seat in (0, 2) then 0 else 1 end, v_name
  );

  select count(*) into v_count from game_private.match_players where match_id = v_match.id;
  v_status := case when v_count = 4 then 'active' else 'waiting' end;

  update game_private.matches
  set status = v_status, updated_at = now()
  where id = v_match.id;

  return jsonb_build_object(
    'match_id', v_match.id, 'room_code', v_match.room_code,
    'status', v_status, 'match_length', v_match.match_length,
    'seat', v_seat, 'player_count', v_count
  );
end;
$$;

create or replace function game_private.get_private_room(p_room_code text)
returns jsonb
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
    and m.status in ('waiting','active');
$$;

revoke all on function game_private.create_private_room(uuid,text,smallint) from public, anon, authenticated;
revoke all on function game_private.join_private_room(uuid,text,text) from public, anon, authenticated;
revoke all on function game_private.get_private_room(text) from public, anon, authenticated;
grant execute on function game_private.create_private_room(uuid,text,smallint) to service_role;
grant execute on function game_private.join_private_room(uuid,text,text) to service_role;
grant execute on function game_private.get_private_room(text) to service_role;

-- Narrow helper: reveals only whether the current authenticated user belongs to the
-- match encoded in the Realtime topic. No table access is granted to the client.
create or replace function game_private.is_current_user_match_member()
returns boolean
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
  v_topic text;
  v_match_id uuid;
begin
  if auth.uid() is null then return false; end if;
  v_topic := realtime.topic();
  if v_topic !~ '^match:[0-9a-fA-F-]{36}$' then return false; end if;
  v_match_id := substring(v_topic from 7)::uuid;
  return exists (
    select 1 from game_private.match_players mp
    where mp.match_id = v_match_id
      and mp.user_id = auth.uid()
      and mp.player_kind = 'human'
  );
exception when invalid_text_representation then
  return false;
end;
$$;

grant usage on schema game_private to authenticated;
revoke all on function game_private.is_current_user_match_member() from public, anon;
grant execute on function game_private.is_current_user_match_member() to authenticated;

drop policy if exists "hokm_match_members_read_presence" on realtime.messages;
create policy "hokm_match_members_read_presence"
on realtime.messages for select to authenticated
using (
  extension = 'presence'
  and game_private.is_current_user_match_member()
);

drop policy if exists "hokm_match_members_write_presence" on realtime.messages;
create policy "hokm_match_members_write_presence"
on realtime.messages for insert to authenticated
with check (
  extension = 'presence'
  and game_private.is_current_user_match_member()
);
 then
    raise exception 'invalid_room_code' using errcode = '22023';
  end if;

  select * into v_match
  from game_private.matches
  where room_code = upper(trim(p_room_code))
  for update;

  if not found then raise exception 'room_not_found' using errcode = 'P0002'; end if;
  if v_match.status <> 'waiting' then
    raise exception 'room_not_joinable' using errcode = '55000';
  end if;

  if exists (
    select 1 from game_private.match_players
    where match_id = v_match.id and user_id = p_user_id
  ) then
    select seat into v_seat from game_private.match_players
    where match_id = v_match.id and user_id = p_user_id;
    select count(*) into v_count from game_private.match_players where match_id = v_match.id;
    return jsonb_build_object('match_id',v_match.id,'room_code',v_match.room_code,
      'status',v_match.status,'match_length',v_match.match_length,'seat',v_seat,'player_count',v_count);
  end if;

  v_name := left(regexp_replace(coalesce(trim(p_display_name), ''), '[[:cntrl:]]', '', 'g'), 24);
  if length(v_name) < 2 then v_name := 'بازیکن'; end if;

  insert into game_private.profiles(user_id, display_name)
  values (p_user_id, v_name)
  on conflict (user_id) do update
    set display_name = excluded.display_name, updated_at = now();

  select candidate.seat into v_seat
  from generate_series(0, 3) as candidate(seat)
  where not exists (
    select 1 from game_private.match_players mp
    where mp.match_id = v_match.id and mp.seat = candidate.seat
  )
  order by candidate.seat
  limit 1;

  if v_seat is null then raise exception 'room_full' using errcode = '55000'; end if;

  insert into game_private.match_players(
    match_id, seat, user_id, player_kind, bot_key, team, display_name_snapshot
  ) values (
    v_match.id, v_seat, p_user_id, 'human', null,
    case when v_seat in (0, 2) then 0 else 1 end, v_name
  );

  select count(*) into v_count from game_private.match_players where match_id = v_match.id;
  v_status := case when v_count = 4 then 'active' else 'waiting' end;

  update game_private.matches
  set status = v_status, updated_at = now()
  where id = v_match.id;

  return jsonb_build_object(
    'match_id', v_match.id, 'room_code', v_match.room_code,
    'status', v_status, 'match_length', v_match.match_length,
    'seat', v_seat, 'player_count', v_count
  );
end;
$$;

create or replace function game_private.get_private_room(p_room_code text)
returns jsonb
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
    and m.status in ('waiting','active');
$$;

revoke all on function game_private.create_private_room(uuid,text,smallint) from public, anon, authenticated;
revoke all on function game_private.join_private_room(uuid,text,text) from public, anon, authenticated;
revoke all on function game_private.get_private_room(text) from public, anon, authenticated;
grant execute on function game_private.create_private_room(uuid,text,smallint) to service_role;
grant execute on function game_private.join_private_room(uuid,text,text) to service_role;
grant execute on function game_private.get_private_room(text) to service_role;

-- Narrow helper: reveals only whether the current authenticated user belongs to the
-- match encoded in the Realtime topic. No table access is granted to the client.
create or replace function game_private.is_current_user_match_member()
returns boolean
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
  v_topic text;
  v_match_id uuid;
begin
  if auth.uid() is null then return false; end if;
  v_topic := realtime.topic();
  if v_topic !~ '^match:[0-9a-fA-F-]{36}$' then return false; end if;
  v_match_id := substring(v_topic from 7)::uuid;
  return exists (
    select 1 from game_private.match_players mp
    where mp.match_id = v_match_id
      and mp.user_id = auth.uid()
      and mp.player_kind = 'human'
  );
exception when invalid_text_representation then
  return false;
end;
$$;

grant usage on schema game_private to authenticated;
revoke all on function game_private.is_current_user_match_member() from public, anon;
grant execute on function game_private.is_current_user_match_member() to authenticated;

drop policy if exists "hokm_match_members_read_presence" on realtime.messages;
create policy "hokm_match_members_read_presence"
on realtime.messages for select to authenticated
using (
  extension = 'presence'
  and game_private.is_current_user_match_member()
);

drop policy if exists "hokm_match_members_write_presence" on realtime.messages;
create policy "hokm_match_members_write_presence"
on realtime.messages for insert to authenticated
with check (
  extension = 'presence'
  and game_private.is_current_user_match_member()
);
 then
    raise exception 'invalid_room_code' using errcode = '22023';
  end if;

  select * into v_match
  from game_private.matches
  where room_code = upper(trim(p_room_code))
  for update;

  if not found then raise exception 'room_not_found' using errcode = 'P0002'; end if;
  if v_match.status <> 'waiting' then
    raise exception 'room_not_joinable' using errcode = '55000';
  end if;

  if exists (
    select 1 from game_private.match_players
    where match_id = v_match.id and user_id = p_user_id
  ) then
    select seat into v_seat from game_private.match_players
    where match_id = v_match.id and user_id = p_user_id;
    select count(*) into v_count from game_private.match_players where match_id = v_match.id;
    return jsonb_build_object('match_id',v_match.id,'room_code',v_match.room_code,
      'status',v_match.status,'match_length',v_match.match_length,'seat',v_seat,'player_count',v_count);
  end if;

  v_name := left(regexp_replace(coalesce(trim(p_display_name), ''), '[[:cntrl:]]', '', 'g'), 24);
  if length(v_name) < 2 then v_name := 'بازیکن'; end if;

  insert into game_private.profiles(user_id, display_name)
  values (p_user_id, v_name)
  on conflict (user_id) do update
    set display_name = excluded.display_name, updated_at = now();

  select candidate.seat into v_seat
  from generate_series(0, 3) as candidate(seat)
  where not exists (
    select 1 from game_private.match_players mp
    where mp.match_id = v_match.id and mp.seat = candidate.seat
  )
  order by candidate.seat
  limit 1;

  if v_seat is null then raise exception 'room_full' using errcode = '55000'; end if;

  insert into game_private.match_players(
    match_id, seat, user_id, player_kind, bot_key, team, display_name_snapshot
  ) values (
    v_match.id, v_seat, p_user_id, 'human', null,
    case when v_seat in (0, 2) then 0 else 1 end, v_name
  );

  select count(*) into v_count from game_private.match_players where match_id = v_match.id;
  v_status := case when v_count = 4 then 'active' else 'waiting' end;

  update game_private.matches
  set status = v_status, updated_at = now()
  where id = v_match.id;

  return jsonb_build_object(
    'match_id', v_match.id, 'room_code', v_match.room_code,
    'status', v_status, 'match_length', v_match.match_length,
    'seat', v_seat, 'player_count', v_count
  );
end;
$$;

create or replace function game_private.get_private_room(p_room_code text)
returns jsonb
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
    and m.status in ('waiting','active');
$$;

revoke all on function game_private.create_private_room(uuid,text,smallint) from public, anon, authenticated;
revoke all on function game_private.join_private_room(uuid,text,text) from public, anon, authenticated;
revoke all on function game_private.get_private_room(text) from public, anon, authenticated;
grant execute on function game_private.create_private_room(uuid,text,smallint) to service_role;
grant execute on function game_private.join_private_room(uuid,text,text) to service_role;
grant execute on function game_private.get_private_room(text) to service_role;

-- Narrow helper: reveals only whether the current authenticated user belongs to the
-- match encoded in the Realtime topic. No table access is granted to the client.
create or replace function game_private.is_current_user_match_member()
returns boolean
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
  v_topic text;
  v_match_id uuid;
begin
  if auth.uid() is null then return false; end if;
  v_topic := realtime.topic();
  if v_topic !~ '^match:[0-9a-fA-F-]{36}$' then return false; end if;
  v_match_id := substring(v_topic from 7)::uuid;
  return exists (
    select 1 from game_private.match_players mp
    where mp.match_id = v_match_id
      and mp.user_id = auth.uid()
      and mp.player_kind = 'human'
  );
exception when invalid_text_representation then
  return false;
end;
$$;

grant usage on schema game_private to authenticated;
revoke all on function game_private.is_current_user_match_member() from public, anon;
grant execute on function game_private.is_current_user_match_member() to authenticated;

drop policy if exists "hokm_match_members_read_presence" on realtime.messages;
create policy "hokm_match_members_read_presence"
on realtime.messages for select to authenticated
using (
  extension = 'presence'
  and game_private.is_current_user_match_member()
);

drop policy if exists "hokm_match_members_write_presence" on realtime.messages;
create policy "hokm_match_members_write_presence"
on realtime.messages for insert to authenticated
with check (
  extension = 'presence'
  and game_private.is_current_user_match_member()
);
 then
    raise exception 'invalid_room_code' using errcode = '22023';
  end if;

  select * into v_match
  from game_private.matches
  where room_code = upper(trim(p_room_code))
  for update;

  if not found then raise exception 'room_not_found' using errcode = 'P0002'; end if;
  if v_match.status <> 'waiting' then
    raise exception 'room_not_joinable' using errcode = '55000';
  end if;

  if exists (
    select 1 from game_private.match_players
    where match_id = v_match.id and user_id = p_user_id
  ) then
    select seat into v_seat from game_private.match_players
    where match_id = v_match.id and user_id = p_user_id;
    select count(*) into v_count from game_private.match_players where match_id = v_match.id;
    return jsonb_build_object('match_id',v_match.id,'room_code',v_match.room_code,
      'status',v_match.status,'match_length',v_match.match_length,'seat',v_seat,'player_count',v_count);
  end if;

  v_name := left(regexp_replace(coalesce(trim(p_display_name), ''), '[[:cntrl:]]', '', 'g'), 24);
  if length(v_name) < 2 then v_name := 'بازیکن'; end if;

  insert into game_private.profiles(user_id, display_name)
  values (p_user_id, v_name)
  on conflict (user_id) do update
    set display_name = excluded.display_name, updated_at = now();

  select candidate.seat into v_seat
  from generate_series(0, 3) as candidate(seat)
  where not exists (
    select 1 from game_private.match_players mp
    where mp.match_id = v_match.id and mp.seat = candidate.seat
  )
  order by candidate.seat
  limit 1;

  if v_seat is null then raise exception 'room_full' using errcode = '55000'; end if;

  insert into game_private.match_players(
    match_id, seat, user_id, player_kind, bot_key, team, display_name_snapshot
  ) values (
    v_match.id, v_seat, p_user_id, 'human', null,
    case when v_seat in (0, 2) then 0 else 1 end, v_name
  );

  select count(*) into v_count from game_private.match_players where match_id = v_match.id;
  v_status := case when v_count = 4 then 'active' else 'waiting' end;

  update game_private.matches
  set status = v_status, updated_at = now()
  where id = v_match.id;

  return jsonb_build_object(
    'match_id', v_match.id, 'room_code', v_match.room_code,
    'status', v_status, 'match_length', v_match.match_length,
    'seat', v_seat, 'player_count', v_count
  );
end;
$$;

create or replace function game_private.get_private_room(p_room_code text)
returns jsonb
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
    and m.status in ('waiting','active');
$$;

revoke all on function game_private.create_private_room(uuid,text,smallint) from public, anon, authenticated;
revoke all on function game_private.join_private_room(uuid,text,text) from public, anon, authenticated;
revoke all on function game_private.get_private_room(text) from public, anon, authenticated;
grant execute on function game_private.create_private_room(uuid,text,smallint) to service_role;
grant execute on function game_private.join_private_room(uuid,text,text) to service_role;
grant execute on function game_private.get_private_room(text) to service_role;

-- Narrow helper: reveals only whether the current authenticated user belongs to the
-- match encoded in the Realtime topic. No table access is granted to the client.
create or replace function game_private.is_current_user_match_member()
returns boolean
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
  v_topic text;
  v_match_id uuid;
begin
  if auth.uid() is null then return false; end if;
  v_topic := realtime.topic();
  if v_topic !~ '^match:[0-9a-fA-F-]{36}$' then return false; end if;
  v_match_id := substring(v_topic from 7)::uuid;
  return exists (
    select 1 from game_private.match_players mp
    where mp.match_id = v_match_id
      and mp.user_id = auth.uid()
      and mp.player_kind = 'human'
  );
exception when invalid_text_representation then
  return false;
end;
$$;

grant usage on schema game_private to authenticated;
revoke all on function game_private.is_current_user_match_member() from public, anon;
grant execute on function game_private.is_current_user_match_member() to authenticated;

drop policy if exists "hokm_match_members_read_presence" on realtime.messages;
create policy "hokm_match_members_read_presence"
on realtime.messages for select to authenticated
using (
  extension = 'presence'
  and game_private.is_current_user_match_member()
);

drop policy if exists "hokm_match_members_write_presence" on realtime.messages;
create policy "hokm_match_members_write_presence"
on realtime.messages for insert to authenticated
with check (
  extension = 'presence'
  and game_private.is_current_user_match_member()
);
