using System;
using System.Collections.Generic;
using System.Linq;

namespace HokmIrani.Core
{
    public readonly struct TrickPlay
    {
        public int PlayerIndex { get; }
        public HokmCard Card { get; }

        public TrickPlay(int playerIndex, HokmCard card)
        {
            if (playerIndex < 0 || playerIndex > 3)
                throw new ArgumentOutOfRangeException(nameof(playerIndex));
            PlayerIndex = playerIndex;
            Card = card;
        }
    }

    /// <summary>
    /// Pure deterministic rules. In online play the backend remains authoritative;
    /// this client implementation is for validation, presentation and parity tests.
    /// </summary>
    public static class HokmRules
    {
        public const int PlayerCount = 4;
        public const int CardsPerPlayer = 13;
        public const int TricksPerHand = 13;
        public const int DeckSize = 52;

        private static bool IsValidSuit(CardSuit suit) =>
            Enum.IsDefined(typeof(CardSuit), suit);

        private static void ValidateCard(HokmCard card)
        {
            if (string.IsNullOrWhiteSpace(card.Id))
                throw new ArgumentException("Every played card must have an id.");
            if (!IsValidSuit(card.Suit))
                throw new ArgumentException("A played card has an invalid suit.");
            if (card.Rank < 2 || card.Rank > 14)
                throw new ArgumentException("A played card has an invalid rank.");
        }

        public static IReadOnlyList<HokmCard> CreateStandardDeck()
        {
            var cards = new List<HokmCard>(DeckSize);
            foreach (CardSuit suit in Enum.GetValues(typeof(CardSuit)))
                for (int rank = 2; rank <= 14; rank++)
                    cards.Add(new HokmCard($"{(int)suit}-{rank}", suit, rank));
            return cards;
        }

        public static bool IsValidMatchLength(int completeHands) =>
            completeHands == 3 || completeHands == 7;

        public static IReadOnlyList<int> GetLegalCardIndices(
            IReadOnlyList<HokmCard> hand, CardSuit? leadSuit)
        {
            if (hand == null) throw new ArgumentNullException(nameof(hand));
            if (leadSuit.HasValue && !IsValidSuit(leadSuit.Value))
                throw new ArgumentOutOfRangeException(nameof(leadSuit));

            if (!leadSuit.HasValue)
                return Enumerable.Range(0, hand.Count).ToArray();

            bool canFollow = false;
            for (int i = 0; i < hand.Count; i++)
                if (hand[i].Suit == leadSuit.Value) { canFollow = true; break; }

            var legal = new List<int>(hand.Count);
            for (int i = 0; i < hand.Count; i++)
                if (!canFollow || hand[i].Suit == leadSuit.Value) legal.Add(i);
            return legal;
        }

        public static bool CanPlayCard(
            IReadOnlyList<HokmCard> hand, int cardIndex, CardSuit? leadSuit)
        {
            if (hand == null || cardIndex < 0 || cardIndex >= hand.Count) return false;
            var legal = GetLegalCardIndices(hand, leadSuit);
            for (int i = 0; i < legal.Count; i++)
                if (legal[i] == cardIndex) return true;
            return false;
        }

        public static int GetWinningPlayIndex(
            IReadOnlyList<TrickPlay> plays, CardSuit trumpSuit)
        {
            if (plays == null) throw new ArgumentNullException(nameof(plays));
            if (plays.Count != PlayerCount)
                throw new ArgumentException("A completed trick must contain exactly four plays.", nameof(plays));
            if (!IsValidSuit(trumpSuit))
                throw new ArgumentOutOfRangeException(nameof(trumpSuit));

            var playerSeen = new bool[PlayerCount];
            var cardIds = new HashSet<string>(StringComparer.Ordinal);
            var cardFaces = new bool[4, 15];
            for (int i = 0; i < plays.Count; i++)
            {
                var play = plays[i];
                ValidateCard(play.Card);
                if (playerSeen[play.PlayerIndex])
                    throw new ArgumentException("A player cannot play twice in one trick.", nameof(plays));
                playerSeen[play.PlayerIndex] = true;

                int expectedPlayer = (plays[0].PlayerIndex + i) % PlayerCount;
                if (play.PlayerIndex != expectedPlayer)
                    throw new ArgumentException("Plays must follow clockwise turn order.", nameof(plays));
                if (!cardIds.Add(play.Card.Id))
                    throw new ArgumentException("A card cannot be played twice in one trick.", nameof(plays));
                if (cardFaces[(int)play.Card.Suit, play.Card.Rank])
                    throw new ArgumentException("A card face cannot be played twice in one trick.", nameof(plays));
                cardFaces[(int)play.Card.Suit, play.Card.Rank] = true;
            }

            CardSuit leadSuit = plays[0].Card.Suit;
            int winner = 0;
            for (int i = 1; i < plays.Count; i++)
                if (Beats(plays[i].Card, plays[winner].Card, trumpSuit, leadSuit))
                    winner = i;
            return winner;
        }

        public static bool Beats(
            HokmCard candidate, HokmCard current, CardSuit trumpSuit, CardSuit leadSuit)
        {
            if (!IsValidSuit(trumpSuit)) throw new ArgumentOutOfRangeException(nameof(trumpSuit));
            if (!IsValidSuit(leadSuit)) throw new ArgumentOutOfRangeException(nameof(leadSuit));
            ValidateCard(candidate);
            ValidateCard(current);

            bool candidateTrump = candidate.Suit == trumpSuit;
            bool currentTrump = current.Suit == trumpSuit;
            if (candidateTrump != currentTrump) return candidateTrump;
            if (candidate.Suit == current.Suit) return candidate.Rank > current.Rank;
            return candidate.Suit == leadSuit;
        }

        public static int GetWinningTeam(int teamZeroTricks, int teamOneTricks)
        {
            if (teamZeroTricks < 0 || teamOneTricks < 0 ||
                teamZeroTricks + teamOneTricks != TricksPerHand)
                throw new ArgumentException("A completed hand must total exactly 13 tricks.");
            return teamZeroTricks > teamOneTricks ? 0 : 1;
        }

        public static int GetNextHakem(int currentHakem, int winningTeam)
        {
            if (currentHakem < 0 || currentHakem >= PlayerCount)
                throw new ArgumentOutOfRangeException(nameof(currentHakem));
            if (winningTeam != 0 && winningTeam != 1)
                throw new ArgumentOutOfRangeException(nameof(winningTeam));
            return currentHakem % 2 == winningTeam ? currentHakem : (currentHakem + 1) % PlayerCount;
        }
    }
}
