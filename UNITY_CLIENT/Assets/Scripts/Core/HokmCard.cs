#nullable enable
using System;
using UnityEngine;

namespace HokmIrani.Core
{
    public enum CardSuit { Clubs = 0, Diamonds = 1, Hearts = 2, Spades = 3 }

    // Rank values: 2..10, Jack=11, Queen=12, King=13, Ace=14.
    // Stable card ids prevent duplicate visual instances.
    [Serializable]
    public struct HokmCard : IEquatable<HokmCard>
    {
        [SerializeField] private string id;
        [SerializeField] private CardSuit suit;
        [SerializeField, Range(2, 14)] private int rank;

        public string Id => id;
        public CardSuit Suit => suit;
        public int Rank => rank;

        public HokmCard(string id, CardSuit suit, int rank)
        {
            if (string.IsNullOrWhiteSpace(id))
                throw new ArgumentException("Card id is required.", nameof(id));
            if (!Enum.IsDefined(typeof(CardSuit), suit))
                throw new ArgumentOutOfRangeException(nameof(suit));
            if (rank < 2 || rank > 14)
                throw new ArgumentOutOfRangeException(nameof(rank), "Rank must be 2..14.");
            this.id = id;
            this.suit = suit;
            this.rank = rank;
        }

        public bool Equals(HokmCard other) =>
            string.Equals(id, other.id, StringComparison.Ordinal);
        public override bool Equals(object? obj) => obj is HokmCard other && Equals(other);
        public override int GetHashCode() => id == null ? 0 : StringComparer.Ordinal.GetHashCode(id);
        public static bool operator ==(HokmCard left, HokmCard right) => left.Equals(right);
        public static bool operator !=(HokmCard left, HokmCard right) => !left.Equals(right);
    }
}
