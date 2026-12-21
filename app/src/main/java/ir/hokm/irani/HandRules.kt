package ir.hokm.irani

/** Pure rules for completing a thirteen-trick hand and advancing the Hakem. */
internal object HandRules {
    fun winningTeam(teamZeroTricks: Int, teamOneTricks: Int): Int {
        require(teamZeroTricks in 0..13 && teamOneTricks in 0..13)
        require(teamZeroTricks + teamOneTricks == 13) { "A completed hand must contain thirteen tricks" }
        require(teamZeroTricks != teamOneTricks) { "Tricks cannot be equal in a completed hand" }
        return if (teamZeroTricks > teamOneTricks) 0 else 1
    }

    fun nextHakem(currentHakem: Int, winningTeam: Int): Int {
        require(currentHakem in 0..3)
        require(winningTeam in 0..1)
        return if (currentHakem % 2 == winningTeam) currentHakem else (currentHakem + 1) % 4
    }

    fun isKot(teamZeroTricks: Int, teamOneTricks: Int): Boolean {
        require(teamZeroTricks in 0..13 && teamOneTricks in 0..13)
        require(teamZeroTricks + teamOneTricks == 13) { "A completed hand must contain thirteen tricks" }
        return teamZeroTricks == 13 || teamOneTricks == 13
    }

    fun matchWinner(teamZeroHands: Int, teamOneHands: Int): Int {
        require(teamZeroHands >= 0 && teamOneHands >= 0)
        require(teamZeroHands != teamOneHands) { "A completed odd-length match cannot be tied" }
        return if (teamZeroHands > teamOneHands) 0 else 1
    }
}
