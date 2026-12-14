using System.Collections.Generic;
using NUnit.Framework;

namespace HokmIrani.UnityClient.Tests
{
    public sealed class HokmCardGameCoreTests
    {
        [Test]
        public void DeckContains52UniqueCards()
        {
            List<HokmCard> deck = HokmCardGameCore.CreateDeck();
            Assert.AreEqual(52, deck.Count);
            Assert.AreEqual(52, new HashSet<HokmCard>(deck).Count);
        }

        [Test]
        public void CardRejectsUnknownSuitAndOutOfRangeRank()
        {
            Assert.Throws<System.ArgumentOutOfRangeException>(
                () => new HokmCard((HokmSuit)99, 2));
            Assert.Throws<System.ArgumentOutOfRangeException>(
                () => new HokmCard(HokmSuit.Hearts, 15));
        }

        [Test]
        public void TrickAndLegalityRejectUnknownSuitValues()
        {
            var trick = new List<HokmCard>
            {
                new HokmCard(HokmSuit.Hearts, 2),
                new HokmCard(HokmSuit.Hearts, 3),
                new HokmCard(HokmSuit.Hearts, 4),
                new HokmCard(HokmSuit.Hearts, 5)
            };
            Assert.Throws<System.ArgumentOutOfRangeException>(
                () => HokmCardGameCore.FindTrickWinner(trick, (HokmSuit)99));
            Assert.Throws<System.ArgumentOutOfRangeException>(
                () => HokmCardGameCore.GetLegalCardIndices(trick, (HokmSuit)99));
        }

        [Test]
        public void TrickRejectsDuplicatePlayedCards()
        {
            var trick = new List<HokmCard>
            {
                new HokmCard(HokmSuit.Hearts, 10),
                new HokmCard(HokmSuit.Spades, 2),
                new HokmCard(HokmSuit.Hearts, 10),
                new HokmCard(HokmSuit.Clubs, 14)
            };
            Assert.Throws<System.ArgumentException>(
                () => HokmCardGameCore.FindTrickWinner(trick, HokmSuit.Diamonds));
        }


        [Test]
        public void PublicOperationsRejectDefaultInvalidCards()
        {
            var invalidDeck = HokmCardGameCore.CreateDeck();
            invalidDeck[0] = default(HokmCard);
            Assert.Throws<System.ArgumentOutOfRangeException>(
                () => HokmCardGameCore.Deal(invalidDeck));

            var invalidTrick = new List<HokmCard>
            {
                default(HokmCard),
                new HokmCard(HokmSuit.Hearts, 3),
                new HokmCard(HokmSuit.Spades, 4),
                new HokmCard(HokmSuit.Clubs, 5)
            };
            Assert.Throws<System.ArgumentOutOfRangeException>(
                () => HokmCardGameCore.FindTrickWinner(invalidTrick, HokmSuit.Diamonds));
            Assert.Throws<System.ArgumentOutOfRangeException>(
                () => HokmCardGameCore.GetLegalCardIndices(
                    new List<HokmCard> { default(HokmCard) }, null));
        }

        [Test]
        public void HandRejectsDuplicateCards()
        {
            var duplicateHand = new List<HokmCard>
            {
                new HokmCard(HokmSuit.Hearts, 10),
                new HokmCard(HokmSuit.Hearts, 10)
            };
            Assert.Throws<System.ArgumentException>(
                () => HokmCardGameCore.GetLegalCardIndices(duplicateHand, null));
        }

        [Test]
        public void SeededShuffleIsRepeatable()
        {
            List<HokmCard> first = HokmCardGameCore.CreateDeck();
            List<HokmCard> second = HokmCardGameCore.CreateDeck();
            HokmCardGameCore.Shuffle(first, 12345);
            HokmCardGameCore.Shuffle(second, 12345);
            CollectionAssert.AreEqual(first, second);
        }

        [Test]
        public void DealGivesThirteenCardsToEachPlayerWithoutLoss()
        {
            List<HokmCard> deck = HokmCardGameCore.CreateDeck();
            HokmCardGameCore.Shuffle(deck, 20261214);
            List<HokmCard>[] hands = HokmCardGameCore.Deal(deck);
            Assert.AreEqual(4, hands.Length);
            var all = new HashSet<HokmCard>();
            foreach (List<HokmCard> hand in hands)
            {
                Assert.AreEqual(13, hand.Count);
                foreach (HokmCard card in hand) Assert.IsTrue(all.Add(card));
            }
            Assert.AreEqual(52, all.Count);
        }


        [Test]
        public void DealCanStartAtAnySeatAndRejectsDuplicateDecks()
        {
            List<HokmCard> deck = HokmCardGameCore.CreateDeck();
            List<HokmCard>[] hands = HokmCardGameCore.Deal(deck, 2);
            Assert.AreEqual(deck[2], hands[0][0]);
            Assert.AreEqual(deck[6], hands[0][1]);
            Assert.AreEqual(deck[0], hands[2][0]);
            Assert.AreEqual(deck[1], hands[3][0]);
            Assert.AreEqual(13, hands[2].Count);
            var invalid = HokmCardGameCore.CreateDeck();
            invalid[1] = invalid[0];
            Assert.Throws<System.ArgumentException>(() => HokmCardGameCore.Deal(invalid));
        }

        [Test]
        public void PlayerMustFollowLeadSuitWhenPossible()
        {
            var hand = new List<HokmCard>
            {
                new HokmCard(HokmSuit.Hearts, 2),
                new HokmCard(HokmSuit.Spades, 14),
                new HokmCard(HokmSuit.Hearts, 13)
            };
            CollectionAssert.AreEqual(new[] { 0, 2 },
                HokmCardGameCore.GetLegalCardIndices(hand, HokmSuit.Hearts));
            CollectionAssert.AreEqual(new[] { 0, 1, 2 },
                HokmCardGameCore.GetLegalCardIndices(hand, null));
        }

        [Test]
        public void TrumpBeatsHigherOffSuitCard()
        {
            var trick = new List<HokmCard>
            {
                new HokmCard(HokmSuit.Hearts, 14),
                new HokmCard(HokmSuit.Clubs, 2),
                new HokmCard(HokmSuit.Spades, 3),
                new HokmCard(HokmSuit.Diamonds, 4)
            };
            Assert.AreEqual(3, HokmCardGameCore.FindTrickWinner(trick, HokmSuit.Diamonds));
        }

        [Test]
        public void HighestLeadSuitWinsWhenNoTrumpIsPlayed()
        {
            var trick = new List<HokmCard>
            {
                new HokmCard(HokmSuit.Hearts, 9),
                new HokmCard(HokmSuit.Spades, 14),
                new HokmCard(HokmSuit.Hearts, 13),
                new HokmCard(HokmSuit.Clubs, 14)
            };
            Assert.AreEqual(2, HokmCardGameCore.FindTrickWinner(trick, HokmSuit.Diamonds));
        }

        [Test]
        public void DealRejectsWrongDeckSizeAndInvalidStartingSeat()
        {
            Assert.Throws<System.ArgumentException>(
                () => HokmCardGameCore.Deal(new List<HokmCard>()));
            Assert.Throws<System.ArgumentOutOfRangeException>(
                () => HokmCardGameCore.Deal(HokmCardGameCore.CreateDeck(), -1));
            Assert.Throws<System.ArgumentOutOfRangeException>(
                () => HokmCardGameCore.Deal(HokmCardGameCore.CreateDeck(), 4));
        }

        [Test]
        public void HigherOffSuitCannotBeatLeadSuitWithoutTrump()
        {
            var trick = new List<HokmCard>
            {
                new HokmCard(HokmSuit.Hearts, 10),
                new HokmCard(HokmSuit.Spades, 14),
                new HokmCard(HokmSuit.Hearts, 11),
                new HokmCard(HokmSuit.Clubs, 14)
            };
            Assert.AreEqual(2, HokmCardGameCore.FindTrickWinner(trick, HokmSuit.Diamonds));
        }

        [Test]
        public void EmptyHandHasNoLegalCards()
        {
            CollectionAssert.IsEmpty(
                HokmCardGameCore.GetLegalCardIndices(new List<HokmCard>(), HokmSuit.Hearts));
        }

        [Test]
        public void PublicCardOperationsRejectNullCollections()
        {
            Assert.Throws<System.ArgumentNullException>(
                () => HokmCardGameCore.Shuffle(null, 1));
            Assert.Throws<System.ArgumentNullException>(
                () => HokmCardGameCore.Deal(null));
            Assert.Throws<System.ArgumentNullException>(
                () => HokmCardGameCore.FindTrickWinner(null, HokmSuit.Hearts));
            Assert.Throws<System.ArgumentNullException>(
                () => HokmCardGameCore.GetLegalCardIndices(null, null));
        }
    }
}
