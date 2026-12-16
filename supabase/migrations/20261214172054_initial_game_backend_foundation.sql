create schema if not exists game_private;

revoke all on schema game_private from public, anon, authenticated;
grant usage on schema game_private to service_role;

alter default privileges in schema game_private
  revoke all on tables from public, anon, authenticated;
alter default privileges in schema game_private
  grant all on tables to service_role;

create table game_private.profiles (
  user_id uuid primary key references auth.users(id) on delete cascade,
  display_name text not null default 'بازیکن',
  avatar_key text,
  player_level integer not null default 1 check (player_level >= 1),
  experience bigint not null default 0 check (experience >= 0),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table game_private.matches (
  id uuid primary key default gen_random_uuid(),
  room_code text unique,
  game_mode text not null check (game_mode in ('friendly','private','random','league','tournament','ai')),
  match_length smallint not null check (match_length in (3,7)),
  status text not null default 'waiting' check (status in ('waiting','active','completed','cancelled')),
  current_hand smallint not null default 1 check (current_hand between 1 and 7),
  revision bigint not null default 0 check (revision >= 0),
  created_by uuid references auth.users(id) on delete set null,
  winner_team smallint check (winner_team in (0,1)),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  completed_at timestamptz,
  check (current_hand <= match_length)
);

create index matches_status_created_idx on game_private.matches(status, created_at desc);
create index matches_creator_created_idx on game_private.matches(created_by, created_at desc);

create table game_private.match_players (
  match_id uuid not null references game_private.matches(id) on delete cascade,
  seat smallint not null check (seat between 0 and 3),
  user_id uuid references auth.users(id) on delete set null,
  player_kind text not null check (player_kind in ('human','ai')),
  bot_key text,
  team smallint not null check (team in (0,1)),
  display_name_snapshot text not null,
  joined_at timestamptz not null default now(),
  primary key (match_id, seat),
  check (
    (player_kind = 'human' and user_id is not null and bot_key is null)
    or
    (player_kind = 'ai' and user_id is null and bot_key is not null)
  )
);

create unique index match_players_one_human_per_match_idx
  on game_private.match_players(match_id, user_id) where user_id is not null;
create index match_players_user_joined_idx
  on game_private.match_players(user_id, joined_at desc) where user_id is not null;

create table game_private.match_states (
  match_id uuid primary key references game_private.matches(id) on delete cascade,
  revision bigint not null default 0 check (revision >= 0),
  state jsonb not null check (jsonb_typeof(state) = 'object'),
  updated_at timestamptz not null default now()
);

create table game_private.match_commands (
  match_id uuid not null references game_private.matches(id) on delete cascade,
  command_id uuid not null,
  player_id uuid not null references auth.users(id) on delete cascade,
  expected_revision bigint not null check (expected_revision >= 0),
  applied_revision bigint check (applied_revision >= 0),
  outcome jsonb not null default '{}'::jsonb check (jsonb_typeof(outcome) = 'object'),
  created_at timestamptz not null default now(),
  primary key (match_id, command_id)
);
create index match_commands_player_created_idx on game_private.match_commands(player_id, created_at desc);

create table game_private.wallet_accounts (
  user_id uuid primary key references auth.users(id) on delete cascade,
  balance bigint not null default 0 check (balance >= 0),
  updated_at timestamptz not null default now()
);

create table game_private.wallet_ledger (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  amount bigint not null check (amount <> 0),
  reason text not null check (reason in ('ad_reward','match_win','purchase','refund','admin_adjustment','other')),
  source_id text,
  idempotency_key text not null,
  created_at timestamptz not null default now(),
  unique (user_id, idempotency_key)
);
create index wallet_ledger_user_created_idx on game_private.wallet_ledger(user_id, created_at desc);

create table game_private.ad_reward_claims (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  provider text not null,
  provider_event_id text not null,
  reward_amount integer not null default 50 check (reward_amount > 0),
  status text not null default 'pending' check (status in ('pending','verified','rejected')),
  verified_at timestamptz,
  created_at timestamptz not null default now(),
  unique (provider, provider_event_id)
);
create index ad_reward_claims_user_created_idx on game_private.ad_reward_claims(user_id, created_at desc);

alter table game_private.profiles enable row level security;
alter table game_private.matches enable row level security;
alter table game_private.match_players enable row level security;
alter table game_private.match_states enable row level security;
alter table game_private.match_commands enable row level security;
alter table game_private.wallet_accounts enable row level security;
alter table game_private.wallet_ledger enable row level security;
alter table game_private.ad_reward_claims enable row level security;

grant all on all tables in schema game_private to service_role;