using System;
using HokmIrani.Core;
using NUnit.Framework;

namespace HokmIrani.Tests
{
    public sealed class HokmOfflineGameSessionTests
    {
        [Test]
        public void HumanHakemMustChooseTrumpBeforeFirstCard()
        {
            var session = new HokmOfflineGameSession(3, 0, 0, 12345);

            Assert.AreEqual(HokmOfflineSessionStatus.AwaitingTrumpSelection, session.Status);
            Assert.AreEqual(13, session.GetHumanHand().Count);
            Assert.Throws<InvalidOperationException>(() => session.PlayHumanCard("0-14"));

            session.ChooseTrump(CardSuit.Spades);

            Assert.AreEqual(HokmOfflineSessionStatus.Playing, session.Status);
            Assert.IsTrue(session.IsHumanTurn);
            Assert.AreEqual(0, session.CurrentPlayer);
        }

        [Test]
        public void AiHakemSelectsTrumpAndBeginsWithHakem()
        {
            var session = new HokmOfflineGameSession(3, 0, 1, 12345);

            Assert.AreEqual(HokmOfflineSessionStatus.Playing, session.Status);
            Assert.AreEqual(1, session.CurrentPlayer);
            Assert.IsFalse(session.IsHumanTurn);
        }

        [Test]
        public void ThreeHandMatchCanBePlayedToCompletionByHumanAndAi()
        {
            var session = new HokmOfflineGameSession(3, 0, 0, 20261220u);
            int safety = 0;

            while (!session.IsCompleted && safety++ < 1000)
            {
                switch (session.Status)
                {
                    case HokmOfflineSessionStatus.AwaitingTrumpSelection:
                        session.ChooseTrump(CardSuit.Hearts);
                        break;

                    case HokmOfflineSessionStatus.Playing:
                        if (session.IsHumanTurn)
                        {
                            var hand = session.GetHumanHand();
                            var legal = session.CurrentHand.GetLegalCardIndices(session.HumanSeat);
                            Assert.Greater(legal.Count, 0);
                            session.PlayHumanCard(hand[legal[0]].Id);
                        }
                        else
                        {
                            PlayResult result = session.AdvanceAiTurn();
                            Assert.IsTrue(result.Accepted);
                        }
                        break;

                    case HokmOfflineSessionStatus.HandComplete:
                        session.ContinueAfterHand();
                        break;

                    default:
                        Assert.Fail("Unexpected session state: " + session.Status);
                        break;
                }
            }

            Assert.Less(safety, 1000, "The match did not finish within the safety limit.");
            Assert.AreEqual(HokmOfflineSessionStatus.MatchComplete, session.Status);
            Assert.AreEqual(3, session.Match.CompletedHands);
            Assert.AreEqual(3, session.Match.TeamZeroHandWins + session.Match.TeamOneHandWins);
            Assert.AreEqual(0, session.Match.TeamZeroHandWins == session.Match.TeamOneHandWins ? 0 : 1);
        }
    }
}
