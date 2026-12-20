using System.Collections.Generic;
using HokmIrani.Core;

namespace HokmIrani.AI
{
    /// <summary>
    /// Lightweight heuristic AI for local play.
    /// Prefers: follow suit high, trump when partner is not winning, dump low otherwise.
    /// </summary>
    public static class SimpleHokmAI
    {
        public static string ChooseCard(
            IReadOnlyList<HokmCard> hand,
            IReadOnlyList<int> legalIndices,
            CardSuit trumpSuit,
            IReadOnlyList<TrickPlay> currentTrick,
            int mySeat)
        {
            if (hand == null || legalIndices == null || legalIndices.Count == 0)
                return null;

            if (legalIndices.Count == 1)
                return hand[legalIndices[0]].Id;

            CardSuit? leadSuit = currentTrick != null && currentTrick.Count > 0
                ? (CardSuit?)currentTrick[0].Card.Suit
                : null;

            if (!leadSuit.HasValue)
                return ChooseLead(hand, legalIndices, trumpSuit);

            return ChooseFollow(hand, legalIndices, trumpSuit, leadSuit.Value, currentTrick, mySeat);
        }

        private static string ChooseLead(
            IReadOnlyList<HokmCard> hand, IReadOnlyList<int> legal, CardSuit trump)
        {
            int bestIdx = legal[0];
            int bestScore = ScoreCard(hand[bestIdx], trump);

            for (int i = 1; i < legal.Count; i++)
            {
                int idx = legal[i];
                int score = ScoreCard(hand[idx], trump);
                if (score > bestScore)
                {
                    bestScore = score;
                    bestIdx = idx;
                }
            }
            return hand[bestIdx].Id;
        }

        private static string ChooseFollow(
            IReadOnlyList<HokmCard> hand,
            IReadOnlyList<int> legal,
            CardSuit trump,
            CardSuit lead,
            IReadOnlyList<TrickPlay> trick,
            int mySeat)
        {
            int winningPlay = 0;
            for (int i = 1; i < trick.Count; i++)
            {
                if (HokmRules.Beats(trick[i].Card, trick[winningPlay].Card, trump, lead))
                    winningPlay = i;
            }

            HokmCard currentWinner = trick[winningPlay].Card;
            int winnerSeat = trick[winningPlay].PlayerIndex;
            bool partnerWinning = (winnerSeat % 2) == (mySeat % 2);

            int bestBeater = -1;
            int bestBeaterRank = int.MaxValue;
            int lowestLegal = legal[0];
            int lowestRank = hand[lowestLegal].Rank;

            for (int i = 0; i < legal.Count; i++)
            {
                int idx = legal[i];
                HokmCard card = hand[idx];

                if (card.Rank < lowestRank)
                {
                    lowestRank = card.Rank;
                    lowestLegal = idx;
                }

                if (HokmRules.Beats(card, currentWinner, trump, lead) &&
                    card.Rank < bestBeaterRank)
                {
                    bestBeater = idx;
                    bestBeaterRank = card.Rank;
                }
            }

            if (partnerWinning)
                return hand[lowestLegal].Id;

            if (bestBeater >= 0)
                return hand[bestBeater].Id;

            return hand[lowestLegal].Id;
        }

        private static int ScoreCard(HokmCard card, CardSuit trump)
        {
            return card.Rank + (card.Suit == trump ? -50 : 0);
        }
    }
}