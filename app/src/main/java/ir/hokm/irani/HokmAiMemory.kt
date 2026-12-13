package ir.hokm.irani

/** Public-card memory shared by offline opponents for one hand. */
internal class HokmAiMemory {
    private val seen = LinkedHashSet<Card>()

    fun reset() = seen.clear()
    fun observe(card: Card) { seen.add(card) }
    fun hasSeen(card: Card): Boolean = card in seen

    fun unseenCount(suit: String, ownHand: List<Card>): Int {
        val known = seen.count { it.suit == suit } + ownHand.count { it.suit == suit }
        return (13 - known).coerceAtLeast(0)
    }

    fun leadScore(suit: String, ownHand: List<Card>): Int {
        val suited = ownHand.filter { it.suit == suit }
        if (suited.isEmpty()) return Int.MIN_VALUE
        val topPower = suited.maxOf { it.power }
        val highCards = suited.count { it.power >= 10 }
        return suited.size * 12 + highCards * 5 + topPower + unseenCount(suit, ownHand)
    }

    fun seenCount(): Int = seen.size
}
