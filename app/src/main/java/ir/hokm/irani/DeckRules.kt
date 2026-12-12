package ir.hokm.irani

/** Builds the standard 52-card deck in a deterministic suit/rank order. */
internal object DeckRules {
    fun createDeck(suits: List<String>, ranks: List<String>): List<Card> {
        require(suits.size == 4) { "A standard deck must have four suits" }
        require(ranks.size == 13) { "A standard deck must have thirteen ranks" }
        require(suits.toSet().size == suits.size) { "Suits must be unique" }
        require(ranks.toSet().size == ranks.size) { "Ranks must be unique" }
        return suits.flatMap { suit ->
            ranks.mapIndexed { power, rank -> Card(suit, rank, power) }
        }
    }
}
