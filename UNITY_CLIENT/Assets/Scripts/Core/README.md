# Core rules layer

This folder contains deterministic game rules in C#.

- HokmCard: stable unique id, suit and rank.
- HokmRules: standard deck, follow-suit legality, trick winner, hand winner and next Hakem.
- TrickPlay: immutable player/card pair for trick resolution.

The online backend must validate every move and remain the source of truth. Add Unity Test Framework edit-mode tests before connecting presentation or networking. Keep card view objects separate from HokmCard; never use GameObject positions or animation completion as game state.
