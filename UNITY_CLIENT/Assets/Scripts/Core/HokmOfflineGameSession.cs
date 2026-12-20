 #nullable enable
using System;
using System.Collections.Generic;
using HokmIrani.AI;

namespace HokmIrani.Core
{
    public enum HokmOfflineSessionStatus
    {
        AwaitingTrumpSelection = 0,
        Playing = 1,
        HandComplete = 2,
        MatchComplete = 3
    }

    /// <summary>
    /// Orchestrates a complete local 4-seat match: one human and three AI players.
    /// This is an offline client session; it must never be used as online authority.
    /// </summary>
    public sealed class HokmOfflineGameSession
    {
        private readonly HokmMatchEngine match;
        private IReadOnlyList<IReadOnlyList<HokmCard>> pendingHands = Array.Empty<IReadOnlyList<HokmCard>>();
        private uint nextDealSeed;

        public int HumanSeat { get; }
        public HokmOfflineSessionStatus Status { get; private set; }
        public HokmMatchEngine Match => match;
        public HokmHandEngine CurrentHand => match.CurrentHand;
        public int CurrentPlayer => Status == HokmOfflineSessionStatus.AwaitingTrumpSelection
            ? -1
            : match.CurrentHand.CurrentPlayer;
        public bool IsHumanTurn =>
            Status == HokmOfflineSessionStatus.Playing && CurrentPlayer == HumanSeat;
        public bool IsCompleted => Status == HokmOfflineSessionStatus.MatchComplete;
        public PlayResult LastPlayResult { get; private set; }
        public int LastCompletedHandWinningTeam { get; private set; } = -1;

        public HokmOfflineGameSession(
            int completeHands,
            int humanSeat,
            int initialHakem,
            uint seed)
        {
            if (humanSeat < 0 || humanSeat >= HokmRules.PlayerCount)
                throw new ArgumentOutOfRangeException(nameof(humanSeat));

            HumanSeat = humanSeat;
            nextDealSeed = seed == 0 ? 0x6D2B79F5u : seed;
            match = new HokmMatchEngine(completeHands, initialHakem);
            PrepareNextHand();
        }

        public IReadOnlyList<HokmCard> GetHumanHand()
        {
            if (Status == HokmOfflineSessionStatus.AwaitingTrumpSelection)
                return pendingHands[HumanSeat];
            return match.CurrentHand.GetHand(HumanSeat);
        }

        public IReadOnlyList<TrickPlay> GetCurrentTrick()
        {
            if (Status == HokmOfflineSessionStatus.AwaitingTrumpSelection)
                return Array.Empty<TrickPlay>();
            return match.CurrentHand.GetCurrentTrick();
        }

        public PlayResult PlayHumanCard(string cardId)
        {
            EnsurePlaying();
            if (match.CurrentHand.CurrentPlayer != HumanSeat)
                throw new InvalidOperationException("It is not the human player's turn.");

            return ApplyCard(HumanSeat, cardId);
        }

        /// <summary>Plays exactly one AI turn. The caller controls pacing/animation.</summary>
        public PlayResult AdvanceAiTurn()
        {
            EnsurePlaying();
            int seat = match.CurrentHand.CurrentPlayer;
            if (seat == HumanSeat)
                throw new InvalidOperationException("It is the human player's turn.");

            IReadOnlyList<HokmCard> hand = match.CurrentHand.GetHand(seat);
            IReadOnlyList<int> legal = match.CurrentHand.GetLegalCardIndices(seat);
            string cardId = SimpleHokmAI.ChooseCard(
                hand, legal, match.CurrentHand.TrumpSuit,
                match.CurrentHand.GetCurrentTrick(), seat);

            if (string.IsNullOrEmpty(cardId))
                throw new InvalidOperationException("AI could not select a legal card.");

            return ApplyCard(seat, cardId);
        }

        public void ChooseTrump(CardSuit trumpSuit)
        {
            if (Status != HokmOfflineSessionStatus.AwaitingTrumpSelection)
                throw new InvalidOperationException("Trump selection is not currently available.");
            if (match.CurrentHakem != HumanSeat)
                throw new InvalidOperationException("Only the human hakem can choose trump here.");

            StartPreparedHand(trumpSuit);
        }

        /// <summary>
        /// Continues after the completed hand has been displayed by the presentation layer.
        /// If the next hakem is AI, its trump is selected automatically.
        /// </summary>
        public void ContinueAfterHand()
        {
            if (Status != HokmOfflineSessionStatus.HandComplete)
                throw new InvalidOperationException("The current hand has not completed.");
            PrepareNextHand();
        }

        private PlayResult ApplyCard(int seat, string cardId)
        {
            PlayResult result = match.PlayCard(seat, cardId);
            LastPlayResult = result;
            if (!result.Accepted)
                return result;

            if (result.HandCompleted)
            {
                LastCompletedHandWinningTeam = result.WinningTeam;
                Status = match.IsCompleted
                    ? HokmOfflineSessionStatus.MatchComplete
                    : HokmOfflineSessionStatus.HandComplete;
            }
            return result;
        }

        private void PrepareNextHand()
        {
            if (match.IsCompleted)
                throw new InvalidOperationException("The match is already complete.");

            pendingHands = HokmDealer.Deal(
                HokmRules.CreateStandardDeck(), nextDealSeed);
            unchecked { nextDealSeed += 0x9E3779B9u; }
            if (nextDealSeed == 0) nextDealSeed = 0x6D2B79F5u;

            if (match.CurrentHakem == HumanSeat)
            {
                Status = HokmOfflineSessionStatus.AwaitingTrumpSelection;
                return;
            }

            StartPreparedHand(ChooseAiTrump(pendingHands[match.CurrentHakem]));
        }

        private void StartPreparedHand(CardSuit trumpSuit)
        {
            match.StartHand(pendingHands, trumpSuit, match.CurrentHakem);
            pendingHands = Array.Empty<IReadOnlyList<HokmCard>>();
            Status = HokmOfflineSessionStatus.Playing;
        }

        private static CardSuit ChooseAiTrump(IReadOnlyList<HokmCard> hakemHand)
        {
            var counts = new int[4];
            var rankTotals = new int[4];
            for (int i = 0; i < hakemHand.Count; i++)
            {
                int suit = (int)hakemHand[i].Suit;
                counts[suit]++;
                rankTotals[suit] += hakemHand[i].Rank;
            }

            int bestSuit = 0;
            for (int suit = 1; suit < counts.Length; suit++)
            {
                if (counts[suit] > counts[bestSuit] ||
                    (counts[suit] == counts[bestSuit] && rankTotals[suit] > rankTotals[bestSuit]))
                    bestSuit = suit;
            }
            return (CardSuit)bestSuit;
        }

        private void EnsurePlaying()
        {
            if (Status != HokmOfflineSessionStatus.Playing)
                throw new InvalidOperationException("The session is not currently accepting card plays.");
        }
    }
}
