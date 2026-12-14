-- Server-authoritative Hokm engine for private four-player matches.
-- Full hands stay in the private schema; each client receives only its own cards.

create or replace function game_private.deal_private_hands(p_hakem smallint)
returns jsonb
language plpgsql volatile security definer set search_path = ''
as $$
declare
  v_hands jsonb := jsonb_build_object('0','[]'::jsonb,'1','[]'::jsonb,'2','[]'::jsonb,'3','[]'::jsonb);
  v_deck jsonb[];
  v_seat integer;
begin
  if p_hakem not between 0 and 3 then raise exception 'invalid_hakem' using errcode='22023'; end if;
  select array_agg(jsonb_build_object('suit',s.suit,'rank',r.rank,'power',r.ordinality-1) order by gen_random_uuid())
    into v_deck
  from unnest(array['♠','♥','♦','♣']::text[]) s(suit)
  cross join unnest(array['2','3','4','5','6','7','8','9','10','J','Q','K','A']::text[])
    with ordinality r(rank,ordinality);
  for i in 1..52 loop
    v_seat := mod(p_hakem+i-1,4);
    v_hands := jsonb_set(v_hands,array[v_seat::text],(v_hands->(v_seat::text))||jsonb_build_array(v_deck[i]),true);
  end loop;
  return v_hands;
end;
$$;

create or replace function game_private.apply_private_game_command(
  p_user_id uuid,
  p_match_id uuid,
  p_command_id uuid,
  p_expected_revision bigint,
  p_action text,
  p_payload jsonb default '{}'::jsonb
) returns jsonb
language plpgsql security definer set search_path = ''
as $$
declare
  v_match game_private.matches%rowtype;
  v_row game_private.match_states%rowtype;
  v_state jsonb;
  v_hands jsonb;
  v_hand jsonb;
  v_new_hand jsonb := '[]'::jsonb;
  v_played jsonb;
  v_tricks jsonb;
  v_score jsonb;
  v_history jsonb;
  v_card jsonb;
  v_item jsonb;
  v_best_card jsonb;
  v_best_seat integer;
  v_seat smallint;
  v_turn integer;
  v_team integer;
  v_winner integer;
  v_winner_team integer;
  v_hakem integer;
  v_next_hakem integer;
  v_hand_no integer;
  v_revision bigint;
  v_removed boolean := false;
  v_lead_suit text;
  v_trump text;
  v_candidate_wins boolean;
  v_outcome jsonb;
  v_count integer;
begin
  if p_user_id is null or p_match_id is null or p_command_id is null then
    raise exception 'required_command_fields_missing' using errcode='22023';
  end if;

  select * into v_match from game_private.matches where id=p_match_id for update;
  if not found then raise exception 'match_not_found' using errcode='P0002'; end if;

  select outcome into v_outcome from game_private.match_commands
  where match_id=p_match_id and command_id=p_command_id;
  if found then
    if not exists(select 1 from game_private.match_commands where match_id=p_match_id and command_id=p_command_id and player_id=p_user_id) then
      raise exception 'command_id_conflict' using errcode='23505';
    end if;
    return v_outcome;
  end if;

  if p_action='start' then
    if v_match.status <> 'active' then raise exception 'match_not_ready' using errcode='55000'; end if;
    if v_match.created_by is distinct from p_user_id then raise exception 'host_only' using errcode='42501'; end if;
    select count(*) into v_count from game_private.match_players where match_id=p_match_id and player_kind='human';
    if v_count <> 4 then raise exception 'four_players_required' using errcode='55000'; end if;
    if exists(select 1 from game_private.match_states where match_id=p_match_id) then
      return jsonb_build_object('ok',true,'already_started',true,'revision',v_match.revision);
    end if;
    v_state := jsonb_build_object(
      'phase','choose_trump','hand_no',1,'hakem',0,'trump',null,'lead_suit',null,'turn',0,
      'hands',game_private.deal_private_hands(0),'played','[]'::jsonb,
      'tricks',jsonb_build_array(0,0),'match_score',jsonb_build_array(0,0),'hand_history','[]'::jsonb
    );
    insert into game_private.match_states(match_id,revision,state) values(p_match_id,0,v_state);
    v_outcome := jsonb_build_object('ok',true,'already_started',false,'revision',0);
    insert into game_private.match_commands(match_id,command_id,player_id,expected_revision,applied_revision,outcome)
    values(p_match_id,p_command_id,p_user_id,coalesce(p_expected_revision,0),0,v_outcome);
    return v_outcome;
  end if;

  select seat into v_seat from game_private.match_players
  where match_id=p_match_id and user_id=p_user_id and player_kind='human';
  if v_seat is null then raise exception 'not_match_member' using errcode='42501'; end if;
  if v_match.status <> 'active' then raise exception 'match_not_active' using errcode='55000'; end if;

  select * into v_row from game_private.match_states where match_id=p_match_id for update;
  if not found then raise exception 'match_not_started' using errcode='55000'; end if;
  if v_row.revision <> p_expected_revision then raise exception 'revision_conflict' using errcode='40001'; end if;
  v_state := v_row.state;

  if p_action='choose_trump' then
    if v_state->>'phase' <> 'choose_trump' or (v_state->>'hakem')::integer <> v_seat then
      raise exception 'not_hakem_turn' using errcode='55000';
    end if;
    if coalesce(p_payload->>'trump','') not in ('♠','♥','♦','♣') then
      raise exception 'invalid_trump' using errcode='22023';
    end if;
    v_state := v_state || jsonb_build_object('phase','playing','trump',p_payload->>'trump','turn',v_seat);
  elsif p_action='play_card' then
    if v_state->>'phase' <> 'playing' then raise exception 'game_not_accepting_cards' using errcode='55000'; end if;
    v_turn := (v_state->>'turn')::integer;
    if v_turn <> v_seat then raise exception 'not_your_turn' using errcode='55000'; end if;
    v_hands := v_state->'hands';
    v_hand := v_hands->(v_seat::text);
    v_lead_suit := nullif(v_state->>'lead_suit','');
    v_trump := v_state->>'trump';

    select value into v_card from jsonb_array_elements(v_hand)
    where value->>'suit'=p_payload->>'suit' and value->>'rank'=p_payload->>'rank'
    limit 1;
    if v_card is null then raise exception 'card_not_in_hand' using errcode='22023'; end if;
    if v_lead_suit is not null and exists(select 1 from jsonb_array_elements(v_hand) c where c->>'suit'=v_lead_suit)
       and v_card->>'suit' <> v_lead_suit then
      raise exception 'must_follow_suit' using errcode='22023';
    end if;

    for v_item in select value from jsonb_array_elements(v_hand) loop
      if not v_removed and v_item=v_card then v_removed:=true;
      else v_new_hand:=v_new_hand||jsonb_build_array(v_item); end if;
    end loop;
    v_hands:=jsonb_set(v_hands,array[v_seat::text],v_new_hand,true);
    v_played:=coalesce(v_state->'played','[]'::jsonb);
    if jsonb_array_length(v_played)=0 then v_lead_suit:=v_card->>'suit'; end if;
    v_played:=v_played||jsonb_build_array(jsonb_build_object('seat',v_seat,'card',v_card));
    v_state:=v_state||jsonb_build_object('hands',v_hands,'played',v_played,'lead_suit',v_lead_suit);

    if jsonb_array_length(v_played)<4 then
      v_state:=v_state||jsonb_build_object('turn',mod(v_seat+1,4));
    else
      select (item->>'seat')::integer,item->'card' into v_best_seat,v_best_card
      from jsonb_array_elements(v_played) with ordinality e(item,ord) order by ord limit 1;

      for v_item in select value from jsonb_array_elements(v_played) with ordinality e(value,ord) where ord>1 order by ord loop
        v_card:=v_item->'card';
        v_candidate_wins:=false;
        if v_card->>'suit'=v_trump and v_best_card->>'suit'<>v_trump then
          v_candidate_wins:=true;
        elsif v_card->>'suit'<>v_trump and v_best_card->>'suit'=v_trump then
          v_candidate_wins:=false;
        elsif v_card->>'suit'=v_best_card->>'suit' then
          v_candidate_wins:=(v_card->>'power')::integer>(v_best_card->>'power')::integer;
        else
          v_candidate_wins:=v_card->>'suit'=v_lead_suit;
        end if;
        if v_candidate_wins then v_best_card:=v_card; v_best_seat:=(v_item->>'seat')::integer; end if;
      end loop;

      v_winner:=v_best_seat;
      v_team:=mod(v_winner,2);
      v_tricks:=v_state->'tricks';
      v_tricks:=jsonb_set(v_tricks,array[v_team::text],to_jsonb((v_tricks->>v_team::text)::integer+1),true);
      v_state:=v_state||jsonb_build_object('played','[]'::jsonb,'lead_suit',null,'turn',v_winner,'tricks',v_tricks);

      if (select bool_and(jsonb_array_length(v_hands->(seat_no::text))=0) from generate_series(0,3) as seats(seat_no)) then
        v_winner_team:=case when (v_tricks->>'0')::integer>(v_tricks->>'1')::integer then 0 else 1 end;
        v_score:=v_state->'match_score';
        v_score:=jsonb_set(v_score,array[v_winner_team::text],to_jsonb((v_score->>v_winner_team::text)::integer+1),true);
        v_hakem:=(v_state->>'hakem')::integer;
        v_hand_no:=(v_state->>'hand_no')::integer;
        v_history:=coalesce(v_state->'hand_history','[]'::jsonb)||jsonb_build_array(
          jsonb_build_object('hand_no',v_hand_no,'tricks',v_tricks,'winner_team',v_winner_team,'trump',v_trump,'hakem',v_hakem)
        );
        if v_hand_no>=v_match.match_length then
          v_winner_team:=case when (v_score->>'0')::integer>(v_score->>'1')::integer then 0 else 1 end;
          v_state:=v_state||jsonb_build_object('phase','completed','match_score',v_score,'hand_history',v_history,'winner_team',v_winner_team);
          update game_private.matches set status='completed',winner_team=v_winner_team,current_hand=v_hand_no,completed_at=now(),updated_at=now() where id=p_match_id;
        else
          v_next_hakem:=case when mod(v_hakem,2)=v_winner_team then v_hakem else mod(v_hakem+1,4) end;
          v_state:=v_state||jsonb_build_object(
            'phase','choose_trump','hand_no',v_hand_no+1,'hakem',v_next_hakem,'trump',null,'lead_suit',null,'turn',v_next_hakem,
            'hands',game_private.deal_private_hands(v_next_hakem),'played','[]'::jsonb,'tricks',jsonb_build_array(0,0),
            'match_score',v_score,'hand_history',v_history
          );
          update game_private.matches set current_hand=v_hand_no+1,updated_at=now() where id=p_match_id;
        end if;
      end if;
    end if;
  else
    raise exception 'unsupported_game_action' using errcode='22023';
  end if;

  update game_private.match_states set revision=revision+1,state=v_state,updated_at=now()
  where match_id=p_match_id returning revision into v_revision;
  update game_private.matches set revision=v_revision,updated_at=now() where id=p_match_id;
  v_outcome:=jsonb_build_object('ok',true,'revision',v_revision);
  insert into game_private.match_commands(match_id,command_id,player_id,expected_revision,applied_revision,outcome)
  values(p_match_id,p_command_id,p_user_id,p_expected_revision,v_revision,v_outcome);
  return v_outcome;
end;
$$;

create or replace function game_private.get_private_match_state(p_user_id uuid,p_match_id uuid)
returns jsonb
language plpgsql stable security definer set search_path = ''
as $$
declare
  v_seat smallint;
  v_state jsonb;
  v_revision bigint;
  v_hand jsonb;
  v_counts jsonb;
  v_phase text;
begin
  select seat into v_seat from game_private.match_players
  where match_id=p_match_id and user_id=p_user_id and player_kind='human';
  if v_seat is null then raise exception 'not_match_member' using errcode='42501'; end if;
  select revision,state into v_revision,v_state from game_private.match_states where match_id=p_match_id;
  if not found then raise exception 'match_not_started' using errcode='55000'; end if;
  v_phase:=v_state->>'phase';
  v_hand:=v_state->'hands'->(v_seat::text);
  if v_phase='choose_trump' then
    select coalesce(jsonb_agg(card order by ordinality),'[]'::jsonb) into v_hand
    from jsonb_array_elements(v_hand) with ordinality cards(card,ordinality) where ordinality<=5;
  end if;
  select jsonb_object_agg(seat_key,case when v_phase='choose_trump' then least(jsonb_array_length(hand_value),5) else jsonb_array_length(hand_value) end)
  into v_counts from jsonb_each(v_state->'hands') hands(seat_key,hand_value);
  return jsonb_build_object(
    'match_id',p_match_id,'revision',v_revision,'phase',v_phase,
    'hand_no',(v_state->>'hand_no')::integer,
    'match_length',(select match_length from game_private.matches where id=p_match_id),
    'hakem',(v_state->>'hakem')::integer,'trump',v_state->'trump',
    'lead_suit',v_state->'lead_suit','turn',(v_state->>'turn')::integer,
    'your_seat',v_seat,'hand',v_hand,'hand_counts',v_counts,
    'played',v_state->'played','tricks',v_state->'tricks',
    'match_score',v_state->'match_score','hand_history',v_state->'hand_history',
    'winner_team',v_state->'winner_team'
  );
end;
$$;

revoke all on function game_private.deal_private_hands(smallint) from public,anon,authenticated;
revoke all on function game_private.apply_private_game_command(uuid,uuid,uuid,bigint,text,jsonb) from public,anon,authenticated;
revoke all on function game_private.get_private_match_state(uuid,uuid) from public,anon,authenticated;
grant execute on function game_private.deal_private_hands(smallint) to service_role;
grant execute on function game_private.apply_private_game_command(uuid,uuid,uuid,bigint,text,jsonb) to service_role;
grant execute on function game_private.get_private_match_state(uuid,uuid) to service_role;
