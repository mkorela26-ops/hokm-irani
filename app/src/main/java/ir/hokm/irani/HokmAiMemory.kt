package ir.hokm.irani

/**
 * Public-card memory shared by offline opponents for one hand.
 *
 * Only cards that have been played publicly (i.e. observed via [observe])
 * are recorded. Cards in opponents' hands are never inferred or guessed.
 */
internal class HokmAiMemory {
    private val seen = LinkedHashSet<Card>()

    fun reset() = seen.clear()

    fun observe(card: Card) {
        seen.add(card)
    }

    /**
     * Removes a previously observed card after a play is rolled back.
     */
    fun unobserve(card: Card) {
        seen.remove(card)
    }

    fun hasSeen(card: Card): Boolean = card in seen

    fun unseenCount(suit: String, ownHand: List<Card>): Int {
        // Avoid double‑counting cards that are both in the AI's hand and already observed.
        val known = (seen.filter { it.suit == suit } + ownHand.filter { it.suit == suit })
            .toSet()
            .size
        return (13 - known).coerceAtLeast(0)
    }

    /**
     * Counts higher cards of this suit that have not appeared publicly
     * and are not in this AI's own hand.
     */
    fun unseenHigherCount(
        suit: String,
        power: Int,
        ownHand: List<Card>
    ): Int {
        val own = ownHand.asSequence()
            .filter { it.suit == suit }
            .map { it.power }
            .toHashSet()

        val publiclySeen = seen.asSequence()
            .filter { it.suit == suit }
            .map { it.power }
            .toHashSet()

        return (power + 1..12).count {
            it !in own && it !in publiclySeen
        }
    }

    fun leadScore(suit: String, ownHand: List<Card>): Int {
        val suited = ownHand.filter { it.suit == suit }
        if (suited.isEmpty()) return Int.MIN_VALUE

        val topPower = suited.maxOf { it.power }
        val highCards = suited.count { it.power >= 10 }
        val higherUnseen = unseenHigherCount(
            suit,
            topPower,
            ownHand
        )

        val controlBonus =
            (12 - higherUnseen).coerceAtLeast(0) * 2

        return suited.size * 12 +
            highCards * 5 +
            topPower +
            controlBonus
    }

    fun seenCount(): Int = seen.size
}
