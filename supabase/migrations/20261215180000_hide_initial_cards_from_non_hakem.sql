-- During the choose_trump phase only the Hakem has received the initial five cards.
-- Other seats receive an empty hand until trump selection is complete.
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
  v_hakem integer;
begin
  select seat into v_seat from game_private.match_players
  where match_id=p_match_id and user_id=p_user_id and player_kind='human';
  if v_seat is null then raise exception 'not_match_member' using errcode='42501'; end if;
  select revision,state into v_revision,v_state from game_private.match_states where match_id=p_match_id;
  if not found then raise exception 'match_not_started' using errcode='55000'; end if;
  v_phase:=v_state->>'phase';
  v_hakem:=(v_state->>'hakem')::integer;
  v_hand:=v_state->'hands'->(v_seat::text);

  if v_phase='choose_trump' then
    if v_seat <> v_hakem then
      v_hand:='[]'::jsonb;
    else
      select coalesce(jsonb_agg(card order by ordinality),'[]'::jsonb) into v_hand
      from jsonb_array_elements(v_hand) with ordinality cards(card,ordinality)
      where ordinality<=5;
    end if;
  end if;

  select jsonb_object_agg(
    seat_key,
    case
      when v_phase='choose_trump' and seat_key::integer <> v_hakem then 0
      when v_phase='choose_trump' then least(jsonb_array_length(hand_value),5)
      else jsonb_array_length(hand_value)
    end
  ) into v_counts
  from jsonb_each(v_state->'hands') hands(seat_key,hand_value);

  return jsonb_build_object(
    'match_id',p_match_id,'revision',v_revision,'phase',v_phase,
    'hand_no',(v_state->>'hand_no')::integer,
    'match_length',(select match_length from game_private.matches where id=p_match_id),
    'hakem',v_hakem,'trump',v_state->'trump',
    'lead_suit',v_state->'lead_suit','turn',(v_state->>'turn')::integer,
    'your_seat',v_seat,'hand',v_hand,'hand_counts',v_counts,
    'played',v_state->'played','tricks',v_state->'tricks',
    'match_score',v_state->'match_score','hand_history',v_state->'hand_history',
    'winner_team',v_state->'winner_team'
  );
end;
$$;
