package ir.hokm.irani

/**
 * Deterministic trick comparison for Hokm.
 * Rank power is ordered 2..A as 0..12.
 */
internal object TrickRules {
    fun cardBeats(
        candidateSuit: String,
        candidatePower: Int,
        currentSuit: String,
        currentPower: Int,
        trumpSuit: String,
        leadSuit: String
    ): Boolean {
        if (candidateSuit == trumpSuit && currentSuit != trumpSuit) return true
        if (candidateSuit != trumpSuit && currentSuit == trumpSuit) return false
        if (candidateSuit == currentSuit) {
            if (candidateSuit != trumpSuit && candidateSuit != leadSuit) return false
            return candidatePower > currentPower
        }
        return candidateSuit == leadSuit
    }
    
    /** Returns the indices of cards that may legally be played for the current lead suit. */
    fun legalCardIndices(cardSuits: List<String>, leadSuit: String?): List<Int> {
        if (leadSuit.isNullOrEmpty()) return cardSuits.indices.toList()
        val hasLeadSuit = cardSuits.any { it == leadSuit }
        return cardSuits.indices.filter { !hasLeadSuit || cardSuits[it] == leadSuit }
    }
}
