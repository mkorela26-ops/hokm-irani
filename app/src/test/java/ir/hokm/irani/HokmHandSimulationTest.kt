package ir.hokm.irani

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HokmHandSimulationTest {
    private val suits = listOf("♠", "♥", "♦", "♣")
    private val ranks = listOf("2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K", "A")

    private fun winnerOf(
        trick: List<Pair<Int, Card>>,
        trump: String,
        lead: String
    ): Int {
        var best = trick.first()
        trick.drop(1).forEach { candidate ->
            if (TrickRules.cardBeats(
                    candidate.second.suit, candidate.second.power,
                    best.second.suit, best.second.power, trump, lead
                )
            ) best = candidate
        }
        return best.first
    }

    @Test fun aCompleteHandConsumesAll52CardsAcrossExactly13Tricks() {
        val deck = DeckRules.createDeck(suits, ranks)
        val opening = DealRules.distribute(deck.take(20), 2)
        val remainder = DealRules.distribute(deck.drop(20), 2)
        val hands = opening.indices.map { (opening[it] + remainder[it]).toMutableList() }
        assertTrue(hands.all { it.size == 13 })

        val trump = "♠"
        val tricks = IntArray(2)
        val observed = mutableSetOf<Card>()
        var leader = 2

        repeat(13) {
            val trick = mutableListOf<Pair<Int, Card>>()
            var lead = ""
            repeat(4) {
                val player = (leader + it) % 4
                val legalIndices = TrickRules.legalCardIndices(hands[player].map { card -> card.suit }, lead.ifEmpty { null })
                val card = hands[player].removeAt(legalIndices.first())
                if (lead.isEmpty()) lead = card.suit
                assertTrue("A card must be played only once", observed.add(card))
                trick.add(player to card)
            }
            val winner = winnerOf(trick, trump, lead)
            tricks[winner % 2]++
            leader = winner
        }

        assertEquals(52, observed.size)
        assertTrue(hands.all { it.isEmpty() })
        assertEquals(13, tricks.sum())
        assertEquals(52, observed.size)
    }

    @Test fun completedHandScoreMustContainExactlyThirteenTricks() {
        assertEquals(0, HandRules.winningTeam(7, 6))
        assertEquals(1, HandRules.winningTeam(5, 8))
        assertTrue(HandRules.isKot(13, 0))
        assertTrue(HandRules.isKot(0, 13))
    }
}
