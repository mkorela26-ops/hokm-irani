using System;
using System.Collections.Generic;

namespace HokmIrani.UnityClient
{
    public enum HokmSuit { Clubs, Diamonds, Hearts, Spades }

    public readonly struct HokmCard : IEquatable<HokmCard>
    {
        public HokmSuit Suit { get; }
        public int Rank { get; }

        public HokmCard(HokmSuit suit, int rank)
        {
            if (!Enum.IsDefined(typeof(HokmSuit), suit))
                throw new ArgumentOutOfRangeException(nameof(suit));
            if (rank < 2 || rank > 14) throw new ArgumentOutOfRangeException(nameof(rank));
            Suit = suit;
            Rank = rank;
        }

        public bool Equals(HokmCard other) => Suit == other.Suit && Rank == other.Rank;
        public override bool Equals(object obj) => obj is HokmCard other && Equals(other);
        public override int GetHashCode() => ((int)Suit * 397) ^ Rank;
        public override string ToString() => Suit + "-" + Rank;
    }

    /// <summary>Deterministic 52-card deck and four-player deal primitives.</summary>
    public static class HokmCardGameCore
    {
        public const int CardsPerPlayer = 13;
        public const int PlayerCount = 4;
        public const int DeckSize = 52;

        public static List<HokmCard> CreateDeck()
        {
            var deck = new List<HokmCard>(DeckSize);
            for (int suit = 0; suit < 4; suit++)
                for (int rank = 2; rank <= 14; rank++)
                    deck.Add(new HokmCard((HokmSuit)suit, rank));
            return deck;
        }

        public static void Shuffle(IList<HokmCard> cards, int seed)
        {
            if (cards == null) throw new ArgumentNullException(nameof(cards));
            var random = new Random(seed);
            for (int i = cards.Count - 1; i > 0; i--)
            {
                int j = random.Next(i + 1);
                HokmCard temp = cards[i];
                cards[i] = cards[j];
                cards[j] = temp;
            }
        }

        public static List<HokmCard>[] Deal(IList<HokmCard> shuffledDeck, int startingPlayer = 0)
        {
            if (shuffledDeck == null) throw new ArgumentNullException(nameof(shuffledDeck));
            if (shuffledDeck.Count != DeckSize)
                throw new ArgumentException("A Hokm deal requires exactly 52 cards.", nameof(shuffledDeck));
            if (startingPlayer < 0 || startingPlayer >= PlayerCount)
                throw new ArgumentOutOfRangeException(nameof(startingPlayer));
            var uniqueCards = new HashSet<HokmCard>();
            for (int i = 0; i < shuffledDeck.Count; i++)
            {
                ValidateCard(shuffledDeck[i], nameof(shuffledDeck));
                if (!uniqueCards.Add(shuffledDeck[i]))
                    throw new ArgumentException("A deck cannot contain duplicate cards.", nameof(shuffledDeck));
            }

            var hands = new List<HokmCard>[PlayerCount];
            for (int player = 0; player < PlayerCount; player++)
                hands[player] = new List<HokmCard>(CardsPerPlayer);

            for (int i = 0; i < shuffledDeck.Count; i++)
                hands[(startingPlayer + i) % PlayerCount].Add(shuffledDeck[i]);
            return hands;
        }

        /// <summary>Returns the index (0..3) of the winning play in a four-card trick.</summary>
        public static int FindTrickWinner(IList<HokmCard> plays, HokmSuit trump)
        {
            ValidateSuit(trump, nameof(trump));
            if (plays == null) throw new ArgumentNullException(nameof(plays));
            if (plays.Count != PlayerCount)
                throw new ArgumentException("A trick must contain exactly four cards.", nameof(plays));

            var playedCards = new HashSet<HokmCard>();
            for (int i = 0; i < plays.Count; i++)
            {
                ValidateCard(plays[i], nameof(plays));
                if (!playedCards.Add(plays[i]))
                    throw new ArgumentException("A trick cannot contain the same card more than once.", nameof(plays));
            }

            HokmSuit lead = plays[0].Suit;
            int winner = 0;
            for (int i = 1; i < plays.Count; i++)
                if (Beats(plays[i], plays[winner], lead, trump))
                    winner = i;
            return winner;
        }

        /// <summary>Returns legal hand indices: players must follow suit when possible.</summary>
        public static List<int> GetLegalCardIndices(IList<HokmCard> hand, HokmSuit? leadSuit)
        {
            if (leadSuit.HasValue) ValidateSuit(leadSuit.Value, nameof(leadSuit));
            if (hand == null) throw new ArgumentNullException(nameof(hand));
            var legal = new List<int>();
            var uniqueCards = new HashSet<HokmCard>();
            for (int i = 0; i < hand.Count; i++)
            {
                ValidateCard(hand[i], nameof(hand));
                if (!uniqueCards.Add(hand[i]))
                    throw new ArgumentException("A hand cannot contain the same card more than once.", nameof(hand));
            }
            bool hasLead = false;
            if (leadSuit.HasValue)
                for (int i = 0; i < hand.Count; i++)
                    if (hand[i].Suit == leadSuit.Value) { hasLead = true; break; }
            for (int i = 0; i < hand.Count; i++)
                if (!hasLead || hand[i].Suit == leadSuit.Value) legal.Add(i);
            return legal;
        }

        private static void ValidateSuit(HokmSuit suit, string parameterName)
        {
            if (!Enum.IsDefined(typeof(HokmSuit), suit))
                throw new ArgumentOutOfRangeException(parameterName);
        }

        // A default(HokmCard) bypasses the validating constructor, so every
        // public operation must validate card values at its boundary.
        private static void ValidateCard(HokmCard card, string parameterName)
        {
            ValidateSuit(card.Suit, parameterName);
            if (card.Rank < 2 || card.Rank > 14)
                throw new ArgumentOutOfRangeException(parameterName, "Card rank must be between 2 and 14.");
        }

        private static bool Beats(HokmCard candidate, HokmCard current,
            HokmSuit lead, HokmSuit trump)
        {
            bool candidateTrump = candidate.Suit == trump;
            bool currentTrump = current.Suit == trump;
            if (candidateTrump != currentTrump) return candidateTrump;
            if (candidate.Suit == current.Suit) return candidate.Rank > current.Rank;
            if (currentTrump) return false;
            return candidate.Suit == lead && current.Suit != lead;
        }
    }
}
