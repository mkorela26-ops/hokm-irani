package ir.hokm.irani

/** Deals a batch clockwise, beginning with the selected player. */
internal object DealRules {
    fun distribute(cards: List<Card>, startingPlayer: Int, playerCount: Int = 4): List<List<Card>> {
        require(playerCount > 1) { "At least two players are required" }
        require(startingPlayer in 0 until playerCount) { "Starting player is outside the table" }
        require(cards.size % playerCount == 0) { "Cards must divide evenly between players" }
        require(cards.toSet().size == cards.size) { "A deal batch cannot contain duplicate cards" }
        val hands = List(playerCount) { mutableListOf<Card>() }
        cards.forEachIndexed { index, card ->
            hands[(startingPlayer + index) % playerCount].add(card)
        }
        return hands.map { it.toList() }
    }
}
