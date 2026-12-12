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

}
