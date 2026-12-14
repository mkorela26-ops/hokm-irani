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
        public void HandEngineRejectsOutOfTurnPlayWithoutChangingState()
        {
            var deal = HokmDealer.Deal(HokmRules.CreateStandardDeck(), 7u);
            var engine = new HokmHandEngine(deal, CardSuit.Spades, 0);
            string cardId = engine.GetHand(1)[0].Id;

            var result = engine.PlayCard(1, cardId);

            Assert.IsFalse(result.Accepted);
            Assert.AreEqual(PlayRejection.WrongPlayerTurn, result.Rejection);
            Assert.AreEqual(13, engine.GetHand(1).Count);
            Assert.AreEqual(0, engine.CompletedTricks);
            Assert.AreEqual(0, engine.CardsInCurrentTrick);
            Assert.AreEqual(0, engine.CurrentPlayer);
        }

        [Test]
        public void HandEngineCompletesThirteenTricksAndConsumesAllCards()
        {
            var deal = HokmDealer.Deal(HokmRules.CreateStandardDeck(), 20261214u);
            var engine = new HokmHandEngine(deal, CardSuit.Hearts, 0);
            int acceptedPlays = 0;

            while (!engine.IsCompleted)
            {
                int player = engine.CurrentPlayer;
                var legal = engine.GetLegalCardIndices(player);
                Assert.Greater(legal.Count, 0);
                string cardId = engine.GetHand(player)[legal[0]].Id;
                var result = engine.PlayCard(player, cardId);
                Assert.IsTrue(result.Accepted, result.Rejection.ToString());
                acceptedPlays++;
            }

            Assert.AreEqual(52, acceptedPlays);
            Assert.AreEqual(13, engine.CompletedTricks);
            Assert.AreEqual(0, engine.GetHand(0).Count);
            Assert.AreEqual(0, engine.GetHand(1).Count);
            Assert.AreEqual(0, engine.GetHand(2).Count);
            Assert.AreEqual(0, engine.GetHand(3).Count);
            Assert.AreEqual(13, engine.TeamZeroTricks + engine.TeamOneTricks);
            Assert.AreEqual(engine.WinningTeam, engine.TeamZeroTricks > engine.TeamOneTricks ? 0 : 1);
            Assert.IsTrue(engine.PlayCard(engine.CurrentPlayer, "not-a-card").Rejection ==
                PlayRejection.HandAlreadyCompleted);
        }

        [Test]
        public void HandEngineRejectsCardThatDoesNotFollowSuit()
        {
            var deck = HokmRules.CreateStandardDeck();
            var hands = new IReadOnlyList<HokmCard>[HokmRules.PlayerCount];
            var hand0 = new List<HokmCard>();
            var hand1 = new List<HokmCard>();
            var hand2 = new List<HokmCard>();
            var hand3 = new List<HokmCard>();

            // Give player 0 a club lead and player 1 both a club and a diamond.
            hand0.Add(new HokmCard("lead-club", CardSuit.Clubs, 2));
            hand1.Add(new HokmCard("follow-club", CardSuit.Clubs, 3));
            hand1.Add(new HokmCard("off-diamond", CardSuit.Diamonds, 2));
            var used = new HashSet<string> { "lead-club", "follow-club", "off-diamond" };
            var targets = new[] { hand0, hand1, hand2, hand3 };
            int target = 0;
            foreach (var card in deck)
            {
                if (!used.Add(card.Id)) continue;
                while (targets[target].Count >= 13) target++;
                targets[target].Add(card);
            }
            // Balance the deliberately seeded cards to exactly 13 per player.
            for (int p = 0; p < targets.Length; p++)
                while (targets[p].Count < 13)
                {
                    var candidate = deck[0];
                    if (used.Add(candidate.Id)) targets[p].Add(candidate);
                    else
                    {
                        bool found = false;
                        foreach (var c in deck)
                            if (used.Add(c.Id)) { targets[p].Add(c); found = true; break; }
                        if (!found) break;
                    }
                }

            hands[0] = hand0.AsReadOnly();
            hands[1] = hand1.AsReadOnly();
            hands[2] = hand2.AsReadOnly();
            hands[3] = hand3.AsReadOnly();
            var engine = new HokmHandEngine(hands, CardSuit.Spades, 0);

            Assert.IsTrue(engine.PlayCard(0, "lead-club").Accepted);
            var rejected = engine.PlayCard(1, "off-diamond");
            Assert.IsFalse(rejected.Accepted);
            Assert.AreEqual(PlayRejection.MustFollowSuit, rejected.Rejection);
            Assert.AreEqual(13, engine.GetHand(1).Count);
            Assert.AreEqual(1, engine.CardsInCurrentTrick);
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
