using System;
using System.Collections.Generic;

namespace HokmIrani.Core
{
    public enum PlayRejection
    {
        None = 0,
        HandAlreadyCompleted,
        WrongPlayerTurn,
        CardNotInHand,
        MustFollowSuit
    }

    public readonly struct PlayResult
    {
        public bool Accepted { get; }
        public PlayRejection Rejection { get; }
        public bool TrickCompleted { get; }
        public bool HandCompleted { get; }
        public int PlayerWhoPlayed { get; }
        public int NextPlayer { get; }
        public int TrickWinner { get; }
        public int WinningTeam { get; }
        public int TeamZeroTricks { get; }
        public int TeamOneTricks { get; }
        public int CompletedTricks { get; }

        internal PlayResult(
            bool accepted, PlayRejection rejection, bool trickCompleted,
            bool handCompleted, int playerWhoPlayed, int nextPlayer,
            int trickWinner, int winningTeam, int teamZeroTricks,
            int teamOneTricks, int completedTricks)
        {
            Accepted = accepted;
            Rejection = rejection;
            TrickCompleted = trickCompleted;
            HandCompleted = handCompleted;
            PlayerWhoPlayed = playerWhoPlayed;
            NextPlayer = nextPlayer;
            TrickWinner = trickWinner;
            WinningTeam = winningTeam;
            TeamZeroTricks = teamZeroTricks;
            TeamOneTricks = teamOneTricks;
            CompletedTricks = completedTricks;
        }
    }

    /// <summary>
    /// Deterministic client-side hand state. Online servers must independently
    /// validate every command and remain the source of truth.
    /// Seats 0 and 2 form team 0; seats 1 and 3 form team 1.
    /// </summary>
    public sealed class HokmHandEngine
    {
        private readonly List<HokmCard>[] hands;
        private readonly List<TrickPlay> currentTrick = new List<TrickPlay>(HokmRules.PlayerCount);
        private readonly HokmCard[] lastCompletedTrick = new HokmCard[HokmRules.PlayerCount];
        private readonly bool[] hasLastCompletedTrick = new bool[HokmRules.PlayerCount];

        public CardSuit TrumpSuit { get; }
        public int CurrentPlayer { get; private set; }
        public int CompletedTricks { get; private set; }
        public int TeamZeroTricks { get; private set; }
        public int TeamOneTricks { get; private set; }
        public bool IsCompleted { get; private set; }
        public int WinningTeam { get; private set; } = -1;
        public int CardsInCurrentTrick => currentTrick.Count;

        public HokmHandEngine(
            IReadOnlyList<IReadOnlyList<HokmCard>> dealtHands,
            CardSuit trumpSuit,
            int firstPlayer)
        {
            if (dealtHands == null) throw new ArgumentNullException(nameof(dealtHands));
            if (!Enum.IsDefined(typeof(CardSuit), trumpSuit))
                throw new ArgumentOutOfRangeException(nameof(trumpSuit));
            if (firstPlayer < 0 || firstPlayer >= HokmRules.PlayerCount)
                throw new ArgumentOutOfRangeException(nameof(firstPlayer));
            if (dealtHands.Count != HokmRules.PlayerCount)
                throw new ArgumentException("Exactly four hands are required.", nameof(dealtHands));

            var allIds = new HashSet<string>(StringComparer.Ordinal);
            var seenFaces = new bool[4, 15];
            hands = new List<HokmCard>[HokmRules.PlayerCount];
            for (int player = 0; player < HokmRules.PlayerCount; player++)
            {
                if (dealtHands[player] == null ||
                    dealtHands[player].Count != HokmRules.CardsPerPlayer)
                    throw new ArgumentException("Every player must receive exactly 13 cards.", nameof(dealtHands));

                hands[player] = new List<HokmCard>(HokmRules.CardsPerPlayer);
                for (int i = 0; i < dealtHands[player].Count; i++)
                {
                    HokmCard card = dealtHands[player][i];
                    if (string.IsNullOrWhiteSpace(card.Id) ||
                        !Enum.IsDefined(typeof(CardSuit), card.Suit) ||
                        card.Rank < 2 || card.Rank > 14 ||
                        !allIds.Add(card.Id) || seenFaces[(int)card.Suit, card.Rank])
                        throw new ArgumentException("The deal contains an invalid or duplicate card.", nameof(dealtHands));
                    seenFaces[(int)card.Suit, card.Rank] = true;
                    hands[player].Add(card);
                }
            }

            TrumpSuit = trumpSuit;
            CurrentPlayer = firstPlayer;
        }

        public IReadOnlyList<HokmCard> GetHand(int playerIndex)
        {
            ValidatePlayerIndex(playerIndex);
            return Array.AsReadOnly(hands[playerIndex].ToArray());
        }

        public IReadOnlyList<TrickPlay> GetCurrentTrick()
        {
            return currentTrick.ToArray();
        }

        public IReadOnlyList<HokmCard> GetLastCompletedTrick()
        {
            if (CompletedTricks == 0) return Array.Empty<HokmCard>();
            var copy = new HokmCard[HokmRules.PlayerCount];
            Array.Copy(lastCompletedTrick, copy, copy.Length);
            return Array.AsReadOnly(copy);
        }

        public IReadOnlyList<int> GetLegalCardIndices(int playerIndex)
        {
            ValidatePlayerIndex(playerIndex);
            CardSuit? leadSuit = currentTrick.Count == 0
                ? (CardSuit?)null
                : currentTrick[0].Card.Suit;
            return HokmRules.GetLegalCardIndices(hands[playerIndex], leadSuit);
        }

        public PlayResult PlayCard(int playerIndex, string cardId)
        {
            if (IsCompleted)
                return Reject(PlayRejection.HandAlreadyCompleted, playerIndex);
            if (playerIndex != CurrentPlayer)
                return Reject(PlayRejection.WrongPlayerTurn, playerIndex);
            if (string.IsNullOrWhiteSpace(cardId))
                return Reject(PlayRejection.CardNotInHand, playerIndex);

            int cardIndex = -1;
            for (int i = 0; i < hands[playerIndex].Count; i++)
                if (string.Equals(hands[playerIndex][i].Id, cardId, StringComparison.Ordinal))
                {
                    cardIndex = i;
                    break;
                }
            if (cardIndex < 0)
                return Reject(PlayRejection.CardNotInHand, playerIndex);

            CardSuit? leadSuit = currentTrick.Count == 0
                ? (CardSuit?)null
                : currentTrick[0].Card.Suit;
            if (!HokmRules.CanPlayCard(hands[playerIndex], cardIndex, leadSuit))
                return Reject(PlayRejection.MustFollowSuit, playerIndex);

            HokmCard playedCard = hands[playerIndex][cardIndex];
            hands[playerIndex].RemoveAt(cardIndex);
            currentTrick.Add(new TrickPlay(playerIndex, playedCard));

            if (currentTrick.Count < HokmRules.PlayerCount)
            {
                CurrentPlayer = (CurrentPlayer + 1) % HokmRules.PlayerCount;
                return AcceptedResult(false, false, playerIndex, -1);
            }

            int winningPlayIndex = HokmRules.GetWinningPlayIndex(currentTrick, TrumpSuit);
            int trickWinner = currentTrick[winningPlayIndex].PlayerIndex;
            for (int i = 0; i < HokmRules.PlayerCount; i++)
                lastCompletedTrick[i] = currentTrick[i].Card;
            CompletedTricks++;
            if (trickWinner % 2 == 0) TeamZeroTricks++;
            else TeamOneTricks++;

            currentTrick.Clear();
            bool handCompleted = CompletedTricks == HokmRules.TricksPerHand;
            CurrentPlayer = trickWinner;
            if (handCompleted)
            {
                WinningTeam = HokmRules.GetWinningTeam(TeamZeroTricks, TeamOneTricks);
                IsCompleted = true;
            }
            else
            {
                CurrentPlayer = trickWinner;
            }

            return AcceptedResult(true, handCompleted, playerIndex, trickWinner);
        }

        private PlayResult Reject(PlayRejection reason, int playerIndex)
        {
            return new PlayResult(false, reason, false, IsCompleted,
                playerIndex, CurrentPlayer, -1, WinningTeam,
                TeamZeroTricks, TeamOneTricks, CompletedTricks);
        }

        private PlayResult AcceptedResult(
            bool trickCompleted, bool handCompleted, int playerIndex, int trickWinner)
        {
            return new PlayResult(true, PlayRejection.None, trickCompleted,
                handCompleted, playerIndex, CurrentPlayer, trickWinner, WinningTeam,
                TeamZeroTricks, TeamOneTricks, CompletedTricks);
        }

        private static void ValidatePlayerIndex(int playerIndex)
        {
            if (playerIndex < 0 || playerIndex >= HokmRules.PlayerCount)
                throw new ArgumentOutOfRangeException(nameof(playerIndex));
        }
    }
}
