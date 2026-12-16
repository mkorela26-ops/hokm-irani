using System;
using System.Collections.Generic;

namespace HokmIrani.Core
{
    /// <summary>
    /// Runs a match of exactly three or seven complete hands.
    /// The caller supplies each newly dealt hand, trump suit and opening player.
    /// Online match state and results must still be validated by the backend.
    /// </summary>
    public sealed class HokmMatchEngine
    {
        public int TargetHands { get; }
        public int CompletedHands { get; private set; }
        public int TeamZeroHandWins { get; private set; }
        public int TeamOneHandWins { get; private set; }
        public int CurrentHakem { get; private set; }
        public bool IsCompleted { get; private set; }
        public int WinningTeam { get; private set; } = -1;
        public HokmHandEngine CurrentHand { get; private set; } = null!;

        public HokmMatchEngine(int completeHands, int initialHakem)
        {
            if (!HokmRules.IsValidMatchLength(completeHands))
                throw new ArgumentOutOfRangeException(nameof(completeHands),
                    "A match must contain exactly 3 or 7 complete hands.");
            if (initialHakem < 0 || initialHakem >= HokmRules.PlayerCount)
                throw new ArgumentOutOfRangeException(nameof(initialHakem));

            TargetHands = completeHands;
            CurrentHakem = initialHakem;
        }

        public void StartHand(
            IReadOnlyList<IReadOnlyList<HokmCard>> dealtHands,
            CardSuit trumpSuit,
            int firstPlayer)
        {
            if (IsCompleted)
                throw new InvalidOperationException("The match is already completed.");
            if (CurrentHand != null && !CurrentHand.IsCompleted)
                throw new InvalidOperationException("The current hand must finish before another hand starts.");
            if (CompletedHands >= TargetHands)
                throw new InvalidOperationException("The configured number of hands has already been played.");

            CurrentHand = new HokmHandEngine(dealtHands, trumpSuit, firstPlayer);
        }

        public PlayResult PlayCard(int playerIndex, string cardId)
        {
            if (CurrentHand == null)
                throw new InvalidOperationException("Start the first hand before playing a card.");
            if (IsCompleted)
                return CurrentHand.PlayCard(playerIndex, cardId);

            PlayResult result = CurrentHand.PlayCard(playerIndex, cardId);
            if (!result.Accepted || !result.HandCompleted)
                return result;

            CompletedHands++;
            if (result.WinningTeam == 0) TeamZeroHandWins++;
            else if (result.WinningTeam == 1) TeamOneHandWins++;
            else throw new InvalidOperationException("Completed hand did not report a valid winning team.");

            CurrentHakem = HokmRules.GetNextHakem(CurrentHakem, result.WinningTeam);

            if (CompletedHands == TargetHands)
            {
                if (TeamZeroHandWins == TeamOneHandWins)
                    throw new InvalidOperationException("An odd-length match cannot end tied.");
                WinningTeam = TeamZeroHandWins > TeamOneHandWins ? 0 : 1;
                IsCompleted = true;
            }

            return result;
        }
    }
}
