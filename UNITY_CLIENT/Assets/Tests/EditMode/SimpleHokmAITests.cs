using System.Collections.Generic;
using NUnit.Framework;
using HokmIrani.Core;
using HokmIrani.AI;

namespace HokmIrani.Tests
{
    public sealed class SimpleHokmAITests
    {
        [Test]
        public void Lead_PrefersHighestNonTrumpOverTrump()
        {
            var hand = new List<HokmCard>
            {
                new HokmCard("clubs-ace", CardSuit.Clubs, 14),
                new HokmCard("hearts-king", CardSuit.Hearts, 13)
            };

            string chosen = SimpleHokmAI.ChooseCard(
                hand, new List<int> { 0, 1 }, CardSuit.Clubs,
                new List<TrickPlay>(), 0);

            Assert.AreEqual("hearts-king", chosen);
        }

        [Test]
        public void Follow_DiscardsLowestWhenPartnerIsWinning()
        {
            var hand = new List<HokmCard>
            {
                new HokmCard("hearts-two", CardSuit.Hearts, 2),
                new HokmCard("hearts-ace", CardSuit.Hearts, 14)
            };
            var trick = new List<TrickPlay>
            {
                new TrickPlay(0, new HokmCard("lead-king", CardSuit.Hearts, 13)),
                new TrickPlay(1, new HokmCard("opp-five", CardSuit.Hearts, 5))
            };

            string chosen = SimpleHokmAI.ChooseCard(
                hand, new List<int> { 0, 1 }, CardSuit.Spades, trick, 2);

            Assert.AreEqual("hearts-two", chosen);
        }

        [Test]
        public void Follow_UsesTrumpWhenVoidInLeadSuitAndOpponentIsWinning()
        {
            var hand = new List<HokmCard>
            {
                new HokmCard("clubs-four", CardSuit.Clubs, 4),
                new HokmCard("clubs-nine", CardSuit.Clubs, 9)
            };
            var trick = new List<TrickPlay>
            {
                new TrickPlay(0, new HokmCard("lead-five", CardSuit.Hearts, 5)),
                new TrickPlay(1, new HokmCard("opp-ace", CardSuit.Hearts, 14))
            };

            string chosen = SimpleHokmAI.ChooseCard(
                hand, new List<int> { 0, 1 }, CardSuit.Clubs, trick, 2);

            Assert.AreEqual("clubs-four", chosen);
        }
    }
}