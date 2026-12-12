package ir.hokm.irani

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrickRulesTest {
    private val trump = "♠"
    private val lead = "♥"

    @Test fun trumpBeatsHigherNonTrump() {
        assertTrue(TrickRules.cardBeats("♠", 0, "♥", 12, trump, lead))
    }

    @Test fun nonTrumpCannotBeatTrump() {
        assertFalse(TrickRules.cardBeats("♥", 12, "♠", 0, trump, lead))
    }

    @Test fun higherLeadSuitCardWins() {
        assertTrue(TrickRules.cardBeats("♥", 12, "♥", 10, trump, lead))
    }

    @Test fun lowerLeadSuitCardDoesNotWin() {
        assertFalse(TrickRules.cardBeats("♥", 3, "♥", 8, trump, lead))
    }

    @Test fun unrelatedNonTrumpCannotBeatLeadSuit() {
        assertFalse(TrickRules.cardBeats("♦", 12, "♥", 0, trump, lead))
    }

    @Test fun leadSuitBeatsUnrelatedNonTrumpEvenWithLowerRank() {
        assertTrue(TrickRules.cardBeats("♥", 0, "♦", 12, trump, lead))
    }

    @Test fun higherTrumpWinsAmongTrumps() {
        assertTrue(TrickRules.cardBeats("♠", 12, "♠", 4, trump, lead))
    }

    @Test fun lowerTrumpDoesNotWinAmongTrumps() {
        assertFalse(TrickRules.cardBeats("♠", 2, "♠", 11, trump, lead))
    }
    @Test fun everyHigherRankBeatsThePreviousRankInLeadSuit() {
        for (power in 1..12) {
            assertTrue(
                "rank power $power should beat ${power - 1}",
                TrickRules.cardBeats("♥", power, "♥", power - 1, trump, lead)
            )
        }
    }

    @Test fun equalRankDoesNotReplaceCurrentWinner() {
        assertFalse(TrickRules.cardBeats("♥", 7, "♥", 7, trump, lead))
    }


    @Test fun lowTrumpBeatsAceOfLeadSuit() {
        assertTrue(TrickRules.cardBeats("♠", 0, "♥", 12, trump, lead))
    }

    @Test fun higherOffSuitCannotBeatAnEarlierOffSuitCard() {
        assertFalse(TrickRules.cardBeats("♦", 12, "♣", 1, trump, lead))
    }

    @Test fun aceOfLeadSuitCannotBeatLowTrump() {
        assertFalse(TrickRules.cardBeats("♥", 12, "♠", 0, trump, lead))
    }

    @Test fun equalTrumpRankDoesNotReplaceCurrentWinner() {
        assertFalse(TrickRules.cardBeats("♠", 9, "♠", 9, trump, lead))
    }
    @Test fun playerMustFollowLeadSuitWhenAvailable() {
        val suits = listOf("♠", "♥", "♦", "♥", "♣")
        assertTrue(TrickRules.legalCardIndices(suits, "♥") == listOf(1, 3))
    }

    @Test fun playerMayPlayAnySuitWhenVoidInLeadSuit() {
        val suits = listOf("♠", "♦", "♣")
        assertTrue(TrickRules.legalCardIndices(suits, "♥") == listOf(0, 1, 2))
    }

    @Test fun openingPlayerMayLeadAnyCard() {
        val suits = listOf("♠", "♦", "♣")
        assertTrue(TrickRules.legalCardIndices(suits, null) == listOf(0, 1, 2))
    }

    @Test fun playerWithOnlyLeadSuitCardsMayPlayAllOfThem() {
        val suits = listOf("♥", "♥", "♥")
        assertTrue(TrickRules.legalCardIndices(suits, "♥") == listOf(0, 1, 2))
    }

    @Test fun playerWithOneLeadSuitCardMustPlayThatCard() {
        val suits = listOf("♠", "♦", "♥", "♣", "♦")
        assertTrue(TrickRules.legalCardIndices(suits, "♥") == listOf(2))
    }

    @Test fun emptyHandHasNoLegalCardIndices() {
        assertTrue(TrickRules.legalCardIndices(emptyList(), "♥").isEmpty())
    }

    @Test fun legalCardIndicesPreserveOriginalHandOrder() {
        val suits = listOf("♥", "♠", "♥", "♦", "♥")
        assertTrue(TrickRules.legalCardIndices(suits, "♥") == listOf(0, 2, 4))
    }


    @Test fun standardDeckContainsExactly52UniqueCards() {
        val deck = DeckRules.createDeck(
            listOf("♠", "♥", "♦", "♣"),
            listOf("2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K", "A")
        )
        assertTrue(deck.size == 52)
        assertTrue(deck.toSet().size == 52)
    }

    @Test fun standardDeckHasThirteenCardsPerSuit() {
        val deck = DeckRules.createDeck(
            listOf("♠", "♥", "♦", "♣"),
            listOf("2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K", "A")
        )
        assertTrue(deck.groupBy { it.suit }.values.all { it.size == 13 })
    }

    @Test fun standardDeckRanksIncreaseFromTwoToAce() {
        val deck = DeckRules.createDeck(
            listOf("♠", "♥", "♦", "♣"),
            listOf("2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K", "A")
        )
        assertTrue(deck.filter { it.suit == "♠" }.map { it.power } == (0..12).toList())
        assertTrue(deck.first { it.suit == "♠" && it.rank == "A" }.power == 12)
    }

    @Test fun deckFactoryRejectsIncorrectSuitCount() {
        var rejected = false
        try {
            DeckRules.createDeck(listOf("♠", "♥", "♦"), (2..14).map { it.toString() })
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }


    @Test fun openingDealGivesFiveCardsToEachPlayer() {
        val deck = DeckRules.createDeck(
            listOf("♠", "♥", "♦", "♣"),
            listOf("2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K", "A")
        )
        val hands = DealRules.distribute(deck.take(20), 2)
        assertTrue(hands.map { it.size } == listOf(5, 5, 5, 5))
    }

    @Test fun remainingDealGivesEightCardsToEachPlayer() {
        val deck = DeckRules.createDeck(
            listOf("♠", "♥", "♦", "♣"),
            listOf("2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K", "A")
        )
        val hands = DealRules.distribute(deck.drop(20), 1)
        assertTrue(hands.map { it.size } == listOf(8, 8, 8, 8))
    }

    @Test fun twoDealStagesProduceFourCompleteThirteenCardHands() {
        val deck = DeckRules.createDeck(
            listOf("♠", "♥", "♦", "♣"),
            listOf("2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K", "A")
        )
        val opening = DealRules.distribute(deck.take(20), 3)
        val remaining = DealRules.distribute(deck.drop(20), 3)
        val complete = opening.indices.map { opening[it] + remaining[it] }
        assertTrue(complete.all { it.size == 13 })
        assertTrue(complete.flatten().toSet().size == 52)
    }

    @Test fun distributionStartsWithSelectedHakemAndMovesClockwise() {
        val deck = DeckRules.createDeck(
            listOf("♠", "♥", "♦", "♣"),
            listOf("2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K", "A")
        )
        val hands = DealRules.distribute(deck.take(4), 2)
        assertTrue(hands[2].single() == deck[0])
        assertTrue(hands[3].single() == deck[1])
        assertTrue(hands[0].single() == deck[2])
        assertTrue(hands[1].single() == deck[3])
    }

    @Test fun distributionRejectsDuplicateCards() {
        val card = Card("♠", "A", 12)
        var rejected = false
        try {
            DealRules.distribute(listOf(card, card, Card("♥", "A", 12), Card("♦", "A", 12)), 0)
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }


    @Test fun completedHandWinnerMatchesTrickMajority() {
        assertTrue(HandRules.winningTeam(7, 6) == 0)
        assertTrue(HandRules.winningTeam(4, 9) == 1)
    }

    @Test fun hakemRemainsWhenHakemTeamWins() {
        for (hakem in 0..3) {
            assertTrue(HandRules.nextHakem(hakem, hakem % 2) == hakem)
        }
    }

    @Test fun hakemMovesClockwiseWhenOpposingTeamWins() {
        for (hakem in 0..3) {
            assertTrue(HandRules.nextHakem(hakem, 1 - (hakem % 2)) == (hakem + 1) % 4)
        }
    }

    @Test fun kotRequiresAllThirteenTricksForOneTeam() {
        assertTrue(HandRules.isKot(13, 0))
        assertTrue(HandRules.isKot(0, 13))
        assertFalse(HandRules.isKot(12, 1))
    }

    @Test fun matchWinnerUsesCompletedHandScore() {
        assertTrue(HandRules.matchWinner(2, 1) == 0)
        assertTrue(HandRules.matchWinner(3, 4) == 1)
    }


    @Test fun dealRejectsBatchThatCannotBeDividedEvenly() {
        var rejected = false
        try {
            DealRules.distribute(listOf(Card("♠", "A", 12)), 0)
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }

    @Test fun dealRejectsStartingPlayerOutsideTable() {
        var rejected = false
        try {
            DealRules.distribute(emptyList(), 4)
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }

    @Test fun dealRejectsInvalidPlayerCount() {
        var rejected = false
        try {
            DealRules.distribute(emptyList(), 0, 1)
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }

    @Test fun deckFactoryRejectsDuplicateSuits() {
        var rejected = false
        try {
            DeckRules.createDeck(
                listOf("♠", "♠", "♦", "♣"),
                listOf("2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K", "A")
            )
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }

    @Test fun deckFactoryRejectsDuplicateRanks() {
        var rejected = false
        try {
            DeckRules.createDeck(
                listOf("♠", "♥", "♦", "♣"),
                listOf("2", "2", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K", "A")
            )
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }

    @Test fun completedHandRejectsTrickTotalsOtherThanThirteen() {
        var rejected = false
        try {
            HandRules.winningTeam(6, 6)
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }

    @Test fun completedHandRejectsOutOfRangeTrickCounts() {
        var rejected = false
        try {
            HandRules.isKot(14, -1)
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }

    @Test fun nextHakemRejectsInvalidPlayerAndTeamIndices() {
        var invalidPlayerRejected = false
        var invalidTeamRejected = false
        try {
            HandRules.nextHakem(4, 0)
        } catch (_: IllegalArgumentException) {
            invalidPlayerRejected = true
        }
        try {
            HandRules.nextHakem(0, 2)
        } catch (_: IllegalArgumentException) {
            invalidTeamRejected = true
        }
        assertTrue(invalidPlayerRejected)
        assertTrue(invalidTeamRejected)
    }

    @Test fun matchWinnerRejectsTiedOrNegativeScores() {
        var tieRejected = false
        var negativeRejected = false
        try {
            HandRules.matchWinner(2, 2)
        } catch (_: IllegalArgumentException) {
            tieRejected = true
        }
        try {
            HandRules.matchWinner(-1, 3)
        } catch (_: IllegalArgumentException) {
            negativeRejected = true
        }
        assertTrue(tieRejected)
        assertTrue(negativeRejected)
    }


    @Test fun threeAndSevenHandMatchesResolveEveryPossibleNonTiedScore() {
        for (teamZero in 0..3) {
            for (teamOne in 0..3) {
                if (teamZero + teamOne == 3) {
                    assertTrue(
                        HandRules.matchWinner(teamZero, teamOne) == if (teamZero > teamOne) 0 else 1
                    )
                }
            }
        }
        for (teamZero in 0..7) {
            for (teamOne in 0..7) {
                if (teamZero + teamOne == 7) {
                    assertTrue(
                        HandRules.matchWinner(teamZero, teamOne) == if (teamZero > teamOne) 0 else 1
                    )
                }
            }
        }
    }

}
