package ir.hokm.irani

import org.junit.Assert.*
import org.junit.Test

class HokmAiMemoryTest {
    @Test fun remembersObservedCardsWithoutDuplicates() {
        val memory = HokmAiMemory()
        val ace = Card("♠", "A", 12)
        memory.observe(ace); memory.observe(ace)
        assertTrue(memory.hasSeen(ace))
        assertEquals(1, memory.seenCount())
        assertFalse(memory.hasSeen(Card("♥", "A", 12)))
    }

    @Test fun unseenCountExcludesSeenCardsAndOwnHand() {
        val memory = HokmAiMemory()
        memory.observe(Card("♥", "A", 12))
        val hand = listOf(Card("♥", "K", 11), Card("♠", "2", 0))
        assertEquals(11, memory.unseenCount("♥", hand))
    }

    @Test fun resetStartsFreshHandMemory() {
        val memory = HokmAiMemory()
        val card = Card("♦", "2", 0)
        memory.observe(card); memory.reset()
        assertEquals(0, memory.seenCount())
        assertFalse(memory.hasSeen(card))
    }

    @Test fun longHighCardSuitGetsHigherLeadScore() {
        val memory = HokmAiMemory()
        val hand = listOf(Card("♠","A",12), Card("♠","K",11), Card("♠","5",3),
            Card("♥","Q",10), Card("♦","4",2))
        assertTrue(memory.leadScore("♠", hand) > memory.leadScore("♥", hand))
    }
}
