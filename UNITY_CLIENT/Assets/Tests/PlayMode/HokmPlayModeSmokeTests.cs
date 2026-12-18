using System.Collections;
using System.Collections.Generic;
using NUnit.Framework;
using UnityEngine.TestTools;
using HokmIrani.Core;

namespace HokmIrani.Tests
{
    /// <summary>
    /// Runtime smoke tests for the Unity player build pipeline.
    /// These validate that the runtime assembly and Unity Test Framework
    /// execute together; deterministic rule coverage remains in EditMode tests.
    /// </summary>
    public class HokmPlayModeSmokeTests
    {
        [UnityTest]
        public IEnumerator StandardDeckDealsFourThirteenCardHands()
        {
            yield return null;

            var deck = HokmRules.CreateStandardDeck();
            Assert.AreEqual(52, deck.Count);

            var hands = HokmDealer.Deal(deck, 20261219u);
            var ids = new HashSet<string>();

            Assert.AreEqual(4, hands.Count);
            for (int player = 0; player < 4; player++)
            {
                Assert.AreEqual(13, hands[player].Count);
                foreach (var card in hands[player])
                    Assert.IsTrue(ids.Add(card.Id), "Duplicate dealt card: " + card.Id);
            }

            Assert.AreEqual(52, ids.Count);
        }

        [UnityTest]
        public IEnumerator CompleteHandConsumesAllCardsInThirteenTricks()
        {
            yield return null;

            var deal = HokmDealer.Deal(HokmRules.CreateStandardDeck(), 601219u);
            var hand = new HokmHandEngine(deal, CardSuit.Hearts, 0);
            int acceptedPlays = 0;

            while (!hand.IsCompleted)
            {
                int player = hand.CurrentPlayer;
                var legal = hand.GetLegalCardIndices(player);
                Assert.Greater(legal.Count, 0);

                var result = hand.PlayCard(player, hand.GetHand(player)[legal[0]].Id);
                Assert.IsTrue(result.Accepted, result.Rejection.ToString());
                acceptedPlays++;
                yield return null;
            }

            Assert.AreEqual(52, acceptedPlays);
            Assert.AreEqual(13, hand.CompletedTricks);
            for (int player = 0; player < 4; player++)
                Assert.AreEqual(0, hand.GetHand(player).Count);
            Assert.AreEqual(13, hand.TeamZeroTricks + hand.TeamOneTricks);
        }

        [UnityTest]
        public IEnumerator ThreeHandMatchEndsOnlyAfterThreeCompleteHands()
        {
            yield return null;

            var match = new HokmMatchEngine(3, 0);
            for (int handNumber = 0; handNumber < 3; handNumber++)
            {
                var deal = HokmDealer.Deal(
                    HokmRules.CreateStandardDeck(), (uint)(9000 + handNumber));
                match.StartHand(deal, (CardSuit)(handNumber % 4), match.CurrentHakem);

                while (!match.CurrentHand.IsCompleted)
                {
                    int player = match.CurrentHand.CurrentPlayer;
                    var legal = match.CurrentHand.GetLegalCardIndices(player);
                    Assert.Greater(legal.Count, 0);

                    var result = match.PlayCard(
                        player, match.CurrentHand.GetHand(player)[legal[0]].Id);
                    Assert.IsTrue(result.Accepted, result.Rejection.ToString());
                    yield return null;
                }

                Assert.AreEqual(handNumber + 1, match.CompletedHands);
                if (handNumber < 2)
                    Assert.IsFalse(match.IsCompleted);
            }

            Assert.IsTrue(match.IsCompleted);
            Assert.AreEqual(3, match.CompletedHands);
            Assert.AreEqual(3, match.TeamZeroHandWins + match.TeamOneHandWins);
            Assert.That(match.WinningTeam, Is.EqualTo(0).Or.EqualTo(1));
        }
    }
}
