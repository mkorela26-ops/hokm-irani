using System;
using System.Collections.Generic;
using NUnit.Framework;
using HokmIrani.Core;

namespace HokmIrani.Tests
{
    public class HokmRulesTests
    {
        [Test]
        public void PlayCommandAcceptsCompleteWellFormedEnvelope()
        {
            var command = new HokmPlayCommand("match-1", "cmd-1", "player-1", 2, 17, "hearts-ace");
            Assert.IsTrue(command.HasValidShape());
        }

        [Test]
        public void PlayCommandRejectsMissingIdentityAndInvalidRevisionOrSeat()
        {
            Assert.IsFalse(new HokmPlayCommand("", "cmd", "player", 0, 0, "card").HasValidShape());
            Assert.IsFalse(new HokmPlayCommand("match", "", "player", 0, 0, "card").HasValidShape());
            Assert.IsFalse(new HokmPlayCommand("match", "cmd", "", 0, 0, "card").HasValidShape());
            Assert.IsFalse(new HokmPlayCommand("match", "cmd", "player", 4, 0, "card").HasValidShape());
            Assert.IsFalse(new HokmPlayCommand("match", "cmd", "player", 0, -1, "card").HasValidShape());
            Assert.IsFalse(new HokmPlayCommand("match", "cmd", "player", 0, 0, "").HasValidShape());
        }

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
        public void DealRejectsDuplicateSuitAndRankEvenWithDifferentIds()
        {
            var deck = new List<HokmCard>(HokmRules.CreateStandardDeck());
            deck[51] = new HokmCard("different-id-same-face", deck[0].Suit, deck[0].Rank);
            Assert.Throws<ArgumentException>(() => HokmDealer.Deal(deck, 5u));
        }

        [Test]
        public void HandEngineRejectsDuplicateSuitAndRankAcrossHands()
        {
            var original = HokmDealer.Deal(HokmRules.CreateStandardDeck(), 9u);
            var hands = new IReadOnlyList<HokmCard>[HokmRules.PlayerCount];
            var copies = new List<HokmCard>[HokmRules.PlayerCount];
            for (int p = 0; p < HokmRules.PlayerCount; p++)
                copies[p] = new List<HokmCard>(original[p]);

            var face = copies[0][0];
            copies[1][0] = new HokmCard("forged-" + face.Id, face.Suit, face.Rank);
            for (int p = 0; p < HokmRules.PlayerCount; p++)
                hands[p] = copies[p].AsReadOnly();

            Assert.Throws<ArgumentException>(() =>
                new HokmHandEngine(hands, CardSuit.Spades, 0));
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
            var hand0 = new List<HokmCard> { deck[0] }; // Clubs 2: lead
            var hand1 = new List<HokmCard> { deck[1], deck[13] }; // Clubs 3, Diamonds 2
            var hand2 = new List<HokmCard>();
            var hand3 = new List<HokmCard>();
            var targets = new[] { hand0, hand1, hand2, hand3 };
            var used = new HashSet<string> { deck[0].Id, deck[1].Id, deck[13].Id };
            int target = 0;

            foreach (var card in deck)
            {
                if (!used.Add(card.Id)) continue;
                while (target < targets.Length && targets[target].Count >= 13) target++;
                Assert.Less(target, targets.Length, "Unexpected extra card in test deal.");
                targets[target].Add(card);
            }

            for (int p = 0; p < targets.Length; p++)
                Assert.AreEqual(13, targets[p].Count);
            hands[0] = hand0.AsReadOnly();
            hands[1] = hand1.AsReadOnly();
            hands[2] = hand2.AsReadOnly();
            hands[3] = hand3.AsReadOnly();
            var engine = new HokmHandEngine(hands, CardSuit.Spades, 0);

            Assert.IsTrue(engine.PlayCard(0, deck[0].Id).Accepted);
            var rejected = engine.PlayCard(1, deck[13].Id);
            Assert.IsFalse(rejected.Accepted);
            Assert.AreEqual(PlayRejection.MustFollowSuit, rejected.Rejection);
            Assert.AreEqual(13, engine.GetHand(1).Count);
            Assert.AreEqual(1, engine.CardsInCurrentTrick);
        }

        [Test]
        public void MatchEngineRequiresEachHandToFinishBeforeStartingTheNext()
        {
            var match = new HokmMatchEngine(3, 0);
            var deal = HokmDealer.Deal(HokmRules.CreateStandardDeck(), 11u);
            Assert.Throws<InvalidOperationException>(() =>
                match.PlayCard(0, deal[0][0].Id));

            match.StartHand(deal, CardSuit.Hearts, 0);
            Assert.Throws<InvalidOperationException>(() =>
                match.StartHand(deal, CardSuit.Hearts, 0));
            Assert.AreEqual(0, match.CompletedHands);
        }

        [Test]
        public void ThreeHandMatchCompletesOnlyAfterThreeFullHands()
        {
            var match = new HokmMatchEngine(3, 0);

            for (int handNumber = 0; handNumber < 3; handNumber++)
            {
                var deal = HokmDealer.Deal(
                    HokmRules.CreateStandardDeck(), (uint)(100 + handNumber));
                match.StartHand(deal, (CardSuit)(handNumber % 4), match.CurrentHakem);

                while (!match.CurrentHand.IsCompleted)
                {
                    int player = match.CurrentHand.CurrentPlayer;
                    var legal = match.CurrentHand.GetLegalCardIndices(player);
                    Assert.Greater(legal.Count, 0);
                    string cardId = match.CurrentHand.GetHand(player)[legal[0]].Id;
                    var result = match.PlayCard(player, cardId);
                    Assert.IsTrue(result.Accepted);
                }

                Assert.AreEqual(handNumber + 1, match.CompletedHands);
                if (handNumber < 2) Assert.IsFalse(match.IsCompleted);
            }

            Assert.IsTrue(match.IsCompleted);
            Assert.AreEqual(3, match.CompletedHands);
            Assert.AreEqual(3, match.TeamZeroHandWins + match.TeamOneHandWins);
            Assert.AreEqual(match.WinningTeam,
                match.TeamZeroHandWins > match.TeamOneHandWins ? 0 : 1);
            Assert.Throws<InvalidOperationException>(() =>
                match.StartHand(HokmDealer.Deal(HokmRules.CreateStandardDeck(), 999u),
                    CardSuit.Spades, match.CurrentHakem));
        }

        [Test]
        public void SevenHandMatchCompletesOnlyAfterSevenFullHands()
        {
            var match = new HokmMatchEngine(7, 2);

            for (int handNumber = 0; handNumber < 7; handNumber++)
            {
                var deal = HokmDealer.Deal(
                    HokmRules.CreateStandardDeck(), (uint)(700 + handNumber));
                match.StartHand(deal, (CardSuit)(handNumber % 4), match.CurrentHakem);

                while (!match.CurrentHand.IsCompleted)
                {
                    int player = match.CurrentHand.CurrentPlayer;
                    var legal = match.CurrentHand.GetLegalCardIndices(player);
                    Assert.Greater(legal.Count, 0);
                    string cardId = match.CurrentHand.GetHand(player)[legal[0]].Id;
                    var result = match.PlayCard(player, cardId);
                    Assert.IsTrue(result.Accepted, result.Rejection.ToString());
                }

                Assert.AreEqual(handNumber + 1, match.CompletedHands);
                if (handNumber < 6) Assert.IsFalse(match.IsCompleted);
            }

            Assert.IsTrue(match.IsCompleted);
            Assert.AreEqual(7, match.CompletedHands);
            Assert.AreEqual(7, match.TeamZeroHandWins + match.TeamOneHandWins);
            Assert.AreEqual(match.WinningTeam,
                match.TeamZeroHandWins > match.TeamOneHandWins ? 0 : 1);
            Assert.Throws<InvalidOperationException>(() =>
                match.StartHand(HokmDealer.Deal(HokmRules.CreateStandardDeck(), 9999u),
                    CardSuit.Spades, match.CurrentHakem));
        }

        [Test]
        public void HakemStaysWhenTheirTeamWinsAndPassesClockwiseWhenTheirTeamLoses()
        {
            // Teams are seats 0+2 and 1+3. On a loss, the next seat belongs
            // to the opposing team; on a win, the current Hakem remains.
            Assert.AreEqual(0, HokmRules.GetNextHakem(0, 0));
            Assert.AreEqual(2, HokmRules.GetNextHakem(2, 0));
            Assert.AreEqual(1, HokmRules.GetNextHakem(0, 1));
            Assert.AreEqual(3, HokmRules.GetNextHakem(2, 1));
            Assert.AreEqual(2, HokmRules.GetNextHakem(1, 0));
            Assert.AreEqual(0, HokmRules.GetNextHakem(3, 0));
        }

        [Test]
        public void HakemTransitionRejectsInvalidSeatOrTeam()
        {
            Assert.Throws<ArgumentOutOfRangeException>(() => HokmRules.GetNextHakem(-1, 0));
            Assert.Throws<ArgumentOutOfRangeException>(() => HokmRules.GetNextHakem(4, 0));
            Assert.Throws<ArgumentOutOfRangeException>(() => HokmRules.GetNextHakem(0, -1));
            Assert.Throws<ArgumentOutOfRangeException>(() => HokmRules.GetNextHakem(0, 2));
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
