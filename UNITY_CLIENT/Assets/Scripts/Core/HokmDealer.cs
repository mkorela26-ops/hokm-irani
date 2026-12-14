using System;
using System.Collections.Generic;

namespace HokmIrani.Core
{
    /// <summary>
    /// Deterministic 52-card deal. The same seed and ordered deck always produce
    /// the same hands, independent of System.Random implementation details.
    /// </summary>
    public static class HokmDealer
    {
        private const uint ZeroSeedReplacement = 0xA341316Cu;

        public static IReadOnlyList<IReadOnlyList<HokmCard>> Deal(
            IReadOnlyList<HokmCard> deck, uint seed)
        {
            if (deck == null) throw new ArgumentNullException(nameof(deck));
            if (deck.Count != HokmRules.DeckSize)
                throw new ArgumentException("A standard Hokm deal requires exactly 52 cards.", nameof(deck));

            var cards = new HokmCard[deck.Count];
            var ids = new HashSet<string>(StringComparer.Ordinal);
            var seenFaces = new bool[4, 15];
            for (int i = 0; i < deck.Count; i++)
            {
                var card = deck[i];
                if (string.IsNullOrWhiteSpace(card.Id) ||
                    !Enum.IsDefined(typeof(CardSuit), card.Suit) ||
                    card.Rank < 2 || card.Rank > 14)
                    throw new ArgumentException("The deck contains an invalid card.", nameof(deck));
                if (!ids.Add(card.Id))
                    throw new ArgumentException("The deck contains duplicate card ids.", nameof(deck));
                if (seenFaces[(int)card.Suit, card.Rank])
                    throw new ArgumentException("The deck contains a duplicate suit/rank card.", nameof(deck));
                seenFaces[(int)card.Suit, card.Rank] = true;
                cards[i] = card;
            }

            var random = new SeededRandom(seed == 0 ? ZeroSeedReplacement : seed);
            for (int i = cards.Length - 1; i > 0; i--)
            {
                int j = random.NextInt(i + 1);
                var temp = cards[i];
                cards[i] = cards[j];
                cards[j] = temp;
            }

            var hands = new IReadOnlyList<HokmCard>[HokmRules.PlayerCount];
            for (int player = 0; player < HokmRules.PlayerCount; player++)
            {
                var hand = new HokmCard[HokmRules.CardsPerPlayer];
                for (int cardIndex = 0; cardIndex < HokmRules.CardsPerPlayer; cardIndex++)
                    hand[cardIndex] = cards[player * HokmRules.CardsPerPlayer + cardIndex];
                hands[player] = Array.AsReadOnly(hand);
            }

            return Array.AsReadOnly(hands);
        }

        private struct SeededRandom
        {
            private uint state;

            public SeededRandom(uint seed)
            {
                state = seed;
            }

            private uint NextUInt()
            {
                uint value = state;
                value ^= value << 13;
                value ^= value >> 17;
                value ^= value << 5;
                state = value;
                return value;
            }

            public int NextInt(int maxExclusive)
            {
                if (maxExclusive <= 0)
                    throw new ArgumentOutOfRangeException(nameof(maxExclusive));

                uint bound = (uint)maxExclusive;
                uint threshold = unchecked(0u - bound) % bound;
                uint value;
                do { value = NextUInt(); } while (value < threshold);
                return (int)(value % bound);
            }
        }
    }
}
