using System;

namespace HokmIrani.Core
{
    /// <summary>
    /// Client request envelope for a card-play command.
    /// This is a transport DTO, not proof of identity or authority.
    /// The server must authenticate the caller and validate every field again.
    /// </summary>
    [Serializable]
    public sealed class HokmPlayCommand
    {
        public string MatchId { get; }
        public string CommandId { get; }
        public string PlayerId { get; }
        public int PlayerSeat { get; }
        public long ExpectedRevision { get; }
        public string CardId { get; }

        public HokmPlayCommand(
            string matchId,
            string commandId,
            string playerId,
            int playerSeat,
            long expectedRevision,
            string cardId)
        {
            MatchId = matchId;
            CommandId = commandId;
            PlayerId = playerId;
            PlayerSeat = playerSeat;
            ExpectedRevision = expectedRevision;
            CardId = cardId;
        }

        public bool HasValidShape()
        {
            return !string.IsNullOrWhiteSpace(MatchId)
                && !string.IsNullOrWhiteSpace(CommandId)
                && !string.IsNullOrWhiteSpace(PlayerId)
                && PlayerSeat >= 0
                && PlayerSeat < HokmRules.PlayerCount
                && ExpectedRevision >= 0
                && !string.IsNullOrWhiteSpace(CardId);
        }
    }

    /// <summary>
    /// Stable rejection codes shared by client UI and server API.
    /// The server remains authoritative and may return additional transport errors.
    /// </summary>
    public enum HokmCommandRejection
    {
        None = 0,
        InvalidCommand,
        MatchNotFound,
        PlayerNotSeated,
        MatchNotActive,
        StaleRevision,
        DuplicateCommand,
        WrongTurn,
        CardNotOwned,
        MustFollowSuit,
        MatchAlreadyCompleted
    }

    [Serializable]
    public sealed class HokmCommandReceipt
    {
        public string CommandId { get; }
        public bool Accepted { get; }
        public HokmCommandRejection Rejection { get; }
        public long AuthoritativeRevision { get; }

        public HokmCommandReceipt(
            string commandId,
            bool accepted,
            HokmCommandRejection rejection,
            long authoritativeRevision)
        {
            CommandId = commandId;
            Accepted = accepted;
            Rejection = rejection;
            AuthoritativeRevision = authoritativeRevision;
        }
    }
}
