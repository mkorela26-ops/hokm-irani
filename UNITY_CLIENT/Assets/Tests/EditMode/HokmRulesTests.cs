using System;
using System.Collections.Generic;
using NUnit.Framework;
using HokmIrani.Core;

namespace HokmIrani.Tests
{
    public class HokmRulesTests
    {
        [Test]
        public void StandardDeckContains52UniqueCards()
        {
            var deck = HokmRules.CreateStandardDeck();
            Assert.AreEqual(52, deck.Count);
            var ids = new HashSet<string>();
            foreach (var card in deck) ids.Add(card.Id);
            Assert.AreEqual(52, ids.Count);
        }

        [Test]
        public void MustFollowLeadSuitWhenPossible()
        {
            var hand = new List<HokmCard>
            {
                new HokmCard("h-2", CardSuit.Hearts, 2),
                new HokmCard("s-a", CardSuit.Spades, 14),
                new HokmCard("c-8", CardSuit.Clubs, 8)
            };
            CollectionAssert.AreEqual(new[] { 0 }, HokmRules.GetLegalCardIndices(hand, CardSuit.Hearts));
            Assert.IsFalse(HokmRules.CanPlayCard(hand, 1, CardSuit.Hearts));
        }

        [Test]
        public void AnyCardIsLegalWhenPlayerCannotFollow()
        {
            var hand = new List<HokmCard>
            {
                new HokmCard("s-2", CardSuit.Spades, 2),
                new HokmCard("c-a", CardSuit.Clubs, 14)
            };
            CollectionAssert.AreEqual(new[] { 0, 1 }, HokmRules.GetLegalCardIndices(hand, CardSuit.Hearts));
        }

        [Test]
        public void TrumpBeatsHigherNonTrump()
        {
            var plays = new List<TrickPlay>
            {
                new TrickPlay(0, new HokmCard("h-a", CardSuit.Hearts, 14)),
                new TrickPlay(1, new HokmCard("s-2", CardSuit.Spades, 2)),
                new TrickPlay(2, new HokmCard("h-k", CardSuit.Hearts, 13)),
                new TrickPlay(3, new HokmCard("c-a", CardSuit.Clubs, 14))
            };
            Assert.AreEqual(1, HokmRules.GetWinningPlayIndex(plays, CardSuit.Spades));
        }

        [Test]
        public void RejectsPlaysOutOfTurn()
        {
            var plays = new List<TrickPlay>
            {
                new TrickPlay(0, new HokmCard("h-a", CardSuit.Hearts, 14)),
                new TrickPlay(2, new HokmCard("s-2", CardSuit.Spades, 2)),
                new TrickPlay(1, new HokmCard("h-k", CardSuit.Hearts, 13)),
                new TrickPlay(3, new HokmCard("c-a", CardSuit.Clubs, 14))
            };
            Assert.Throws<ArgumentException>(() =>
                HokmRules.GetWinningPlayIndex(plays, CardSuit.Spades));
        }

        [Test]
        public void RejectsDuplicateCardInTrick()
        {
            var card = new HokmCard("h-a", CardSuit.Hearts, 14);
            var plays = new List<TrickPlay>
            {
                new TrickPlay(0, card),
                new TrickPlay(1, card),
                new TrickPlay(2, new HokmCard("h-k", CardSuit.Hearts, 13)),
                new TrickPlay(3, new HokmCard("c-a", CardSuit.Clubs, 14))
            };
            Assert.Throws<ArgumentException>(() =>
                HokmRules.GetWinningPlayIndex(plays, CardSuit.Spades));
        }

        [Test]
        public void SeededDealIsReproducible()
        {
            var deck = HokmRules.CreateStandardDeck();
            var first = HokmDealer.Deal(deck, 123456u);
            var second = HokmDealer.Deal(deck, 123456u);

            Assert.AreEqual(HokmRules.PlayerCount, first.Count);
            for (int player = 0; player < HokmRules.PlayerCount; player++)
            {
                Assert.AreEqual(HokmRules.CardsPerPlayer, first[player].Count);
                CollectionAssert.AreEqual(first[player], second[player]);
            }
        }

        [Test]
        public void SeededDealDistributesEveryCardExactlyOnce()
        {
            var hands = HokmDealer.Deal(HokmRules.CreateStandardDeck(), 42u);
            var ids = new HashSet<string>();

            for (int player = 0; player < HokmRules.PlayerCount; player++)
            {
                Assert.AreEqual(HokmRules.CardsPerPlayer, hands[player].Count);
                foreach (var card in hands[player])
                    Assert.IsTrue(ids.Add(card.Id), "Duplicate dealt card: " + card.Id);
            }

            Assert.AreEqual(HokmRules.DeckSize, ids.Count);
        }

        [Test]
        public void DealRejectsDeckWithDuplicateCards()
        {
            var deck = new List<HokmCard>(HokmRules.CreateStandardDeck());
            deck[51] = deck[0];
            Assert.Throws<ArgumentException>(() => HokmDealer.Deal(deck, 1u));
        }

        [Test]
        public void MatchLengthMeansThreeOrSevenCompleteHands()
        {
            Assert.IsTrue(HokmRules.IsValidMatchLength(3));
            Assert.IsTrue(HokmRules.IsValidMatchLength(7));
            Assert.IsFalse(HokmRules.IsValidMatchLength(13));
        }
    }
}
