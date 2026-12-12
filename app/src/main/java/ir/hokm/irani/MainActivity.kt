package ir.hokm.irani

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.HorizontalScrollView
import android.widget.TextView
import android.widget.Toast

private data class Card(val suit: String, val rank: String, val power: Int) {
    override fun toString() = rank + suit
}

class MainActivity : Activity() {
    private val green = Color.rgb(18, 59, 43)
    private val gold = Color.rgb(194, 139, 53)
    private val suits = listOf("♠", "♥", "♦", "♣")
    private val ranks = listOf("2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K", "A")
    private val hands = Array(4) { mutableListOf<Card>() }
    private val played = mutableListOf<Pair<Int, Card>>()
    private var remainingDeck = mutableListOf<Card>()
    private var trump = "♠"
    private var hakim = 0
    private var leadSuit = ""
    private var turn = 0
    private var tricks = IntArray(2)
    private var matchScore = IntArray(2)
    private val handHistory = mutableListOf<String>()
    private var handNumber = 1
    private var matchRounds = 3
    private var statusText = ""
    private val animationHandler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showHome()
    }

    private fun base(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(12, 16, 12, 16)
        setBackgroundColor(green)
        layoutParams = LinearLayout.LayoutParams(-1, -1)
    }

    private fun title(value: String, size: Float): TextView = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        setPadding(6, 8, 6, 8)
    }

    private fun button(value: String, action: () -> Unit): Button = Button(this).apply {
        text = value
        textSize = 16f
        setTextColor(Color.WHITE)
        setBackgroundColor(gold)
        isAllCaps = false
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 5, 0, 5) }
    }

    private fun showHome() {
        val page = base()
        page.addView(title("حکم ایرانی", 34f))
        page.addView(title("بازی ایرانی، دورهمی دوستانه", 18f))
        page.addView(button("شروع بازی حکم") { showSetup() })
        page.addView(button("بررسی وضعیت هوش مصنوعی") { checkBackend() })
        page.addView(button("راهنمای بازی") { showHelp() })
        page.addView(title("نسخه آزمایشی قابل بازی", 14f))
        setContentView(page)
    }

    private fun checkBackend() {
        BackendApi.checkAIStatus { message ->
            runOnUiThread {
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showHelp() {
        val message = "هدف بازی: تیم شما و هم‌تیمی باید تریک‌های بیشتری از حریف‌ها ببرید.\n\n" +
            "۱) حاکم پنج کارت اول را می‌بیند و خال حکم را انتخاب می‌کند.\n" +
            "۲) سپس کارت‌های باقی‌مانده پخش می‌شود تا هر نفر ۱۳ کارت داشته باشد.\n" +
            "۳) باید از خالِ شروع‌شده پیروی کنید؛ اگر آن خال را ندارید، هر کارتی می‌توانید بیندازید.\n" +
            "۴) بالاترین کارت از خال شروع یا بالاترین حکم، تریک را می‌برد.\n" +
            "۵) هر مسابقه شامل سه یا هفت دست کامل است."
        android.app.AlertDialog.Builder(this)
            .setTitle("راهنمای حکم ایرانی")
            .setMessage(message)
            .setPositiveButton("متوجه شدم", null)
            .show()
    }

    private fun showSetup() {
        val page = base()
        page.addView(title("انتخاب مسابقه حکم", 27f))
        page.addView(button("مسابقه سه‌دست") { matchRounds = 3; handNumber = 1; hakim = 0; tricks = IntArray(2); matchScore = IntArray(2); handHistory.clear(); chooseTrump() })
        page.addView(button("مسابقه هفت‌دست") { matchRounds = 7; handNumber = 1; hakim = 0; tricks = IntArray(2); matchScore = IntArray(2); chooseTrump() })
        page.addView(button("بازگشت") { showHome() })
        setContentView(page)
    }

    private fun chooseTrump() {
        prepareDeal()
        animateDeal(20, "پخش پنج کارت اول برای انتخاب حکم") {
            if (hakim != 0) {
                trump = chooseAiTrump(hakim)
                completeDeal()
                return@animateDeal
            }
            val page = base()
            page.addView(title("شما حاکم هستید؛ پنج کارت اول", 23f))
            page.addView(title(hands[0].joinToString("     ") { it.toString() }, 22f))
            page.addView(title("با توجه به کارت‌ها، خال حکم را انتخاب کن", 19f))
            suits.forEach { suit -> page.addView(button("حکم " + suit) { trump = suit; completeDeal() }) }
            page.addView(button("بازگشت") { showSetup() })
            setContentView(page)
        }
    }

    private fun animateDeal(cardCount: Int, caption: String, onComplete: () -> Unit) {
        val frame = FrameLayout(this).apply { setBackgroundColor(green) }
        val heading = title(caption, 22f)
        frame.addView(heading, FrameLayout.LayoutParams(-1, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        val seats = listOf("حریف روبه‌رو", "حریف راست", "شما", "حریف چپ")
        val seatViews = seats.mapIndexed { index, name ->
            val seat = title(name, 15f)
            val gravity = when (index) {
                0 -> Gravity.TOP or Gravity.CENTER_HORIZONTAL
                1 -> Gravity.CENTER_VERTICAL or Gravity.RIGHT
                2 -> Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                else -> Gravity.CENTER_VERTICAL or Gravity.LEFT
            }
            val params = FrameLayout.LayoutParams(-2, -2, gravity)
            params.setMargins(12, 48, 12, 48)
            frame.addView(seat, params)
            seat
        }
        val deck = title("🂠", 34f)
        deck.setTextColor(gold)
        frame.addView(deck, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        setContentView(frame)
        frame.post {
            val width = frame.width.toFloat()
            val height = frame.height.toFloat()
            var finished = 0
            repeat(cardCount) { index ->
                val recipient = (hakim + index) % 4
                val cardBack = TextView(this).apply {
                    text = "🂠"
                    textSize = 25f
                    gravity = Gravity.CENTER
                    setTextColor(Color.WHITE)
                    setBackgroundColor(Color.rgb(35, 75, 120))
                    setPadding(7, 9, 7, 9)
                    elevation = 8f
                }
                frame.addView(cardBack, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
                val dx = when (recipient) {
                    1 -> width * 0.30f
                    3 -> -width * 0.30f
                    else -> 0f
                }
                val dy = when (recipient) {
                    0 -> -height * 0.27f
                    2 -> height * 0.27f
                    else -> 0f
                }
                cardBack.alpha = 0.95f
                cardBack.animate()
                    .translationX(dx).translationY(dy)
                    .rotation(if (recipient % 2 == 0) 8f else -8f)
                    .scaleX(0.72f).scaleY(0.72f)
                    .setDuration(300)
                    .setStartDelay(index * 42L)
                    .withEndAction {
                        finished++
                        if (finished == cardCount) {
                            animationHandler.postDelayed({
                                seatViews.forEachIndexed { seatIndex, seat ->
                                    seat.text = seats[seatIndex] + " · " +
                                        if (seatIndex == 2) hands[0].size else hands[when (seatIndex) { 0 -> 2; 1 -> 1; 2 -> 0; else -> 3 }].size
                                }
                                onComplete()
                            }, 180L)
                        }
                    }
                    .start()
            }
        }
    }

    private fun prepareDeal() {
        hands.forEach { it.clear() }
        val deck = suits.flatMap { suit -> ranks.mapIndexed { i, rank -> Card(suit, rank, i) } }.shuffled()
        deck.take(20).forEachIndexed { index, card -> hands[(hakim + index) % 4].add(card) }
        remainingDeck = deck.drop(20).toMutableList()
    }

    private fun chooseAiTrump(player: Int): String {
        // Prefer a long suit, while giving extra weight to high cards that can control tricks.
        return suits.maxByOrNull { suit ->
            val suited = hands[player].filter { it.suit == suit }
            val topCardStrength = suited.fold(0) { total, card ->
                total + when (card.rank) {
                    "A" -> 12
                    "K" -> 8
                    "Q" -> 5
                    "J" -> 3
                    "10" -> 2
                    else -> 0
                }
            }
            suited.size * 15 + topCardStrength
        } ?: suits.first()
    }

    private fun completeDeal() {
        remainingDeck.forEachIndexed { index, card -> hands[(hakim + index) % 4].add(card) }
        remainingDeck.clear()
        hands.forEach { it.sortWith(compareBy<Card>({ suits.indexOf(it.suit) }, { it.power })) }
        played.clear()
        leadSuit = ""
        turn = hakim
        statusText = "خال حکم: " + trump
        animateDeal(32, "پخش کارت‌های باقی‌مانده") {
            renderTable()
            if (turn != 0) playCard(turn, chooseAiCard(turn))
        }
    }

    private fun legalCards(player: Int): List<Card> {
        val hand = hands[player]
        if (played.isEmpty()) return hand.toList()
        val matching = hand.filter { it.suit == leadSuit }
        return if (matching.isNotEmpty()) matching else hand.toList()
    }

    private fun playCard(player: Int, card: Card) {
        if (player != turn || card !in legalCards(player)) return
        hands[player].remove(card)
        if (played.isEmpty()) leadSuit = card.suit
        played.add(player to card)
        turn = (turn + 1) % 4
        animatePlayedCard(player, card) {
            if (played.size < 4) {
                if (turn != 0) {
                    playCard(turn, chooseAiCard(turn))
                } else renderTable()
                return@animatePlayedCard
            }
            val winner = trickWinner()
            if (winner == 0 || winner == 2) tricks[0]++ else tricks[1]++
            statusText = "برنده این تریک: " + playerName(winner)
            played.clear()
            leadSuit = ""
            turn = winner
            if (hands.all { it.isEmpty() }) {
                renderTable()
                finishHand()
                return@animatePlayedCard
            }
            renderTable()
            if (turn != 0) playCard(turn, chooseAiCard(turn))
        }
    }

    private fun animatePlayedCard(player: Int, card: Card, onComplete: () -> Unit) {
        val root = window.decorView as? ViewGroup
        if (root == null || root.width == 0 || root.height == 0) {
            onComplete()
            return
        }
        val flyingCard = TextView(this).apply {
            text = card.toString()
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(if (card.suit == "♥" || card.suit == "♦") Color.RED else Color.BLACK)
            setBackgroundColor(Color.WHITE)
            setPadding(16, 20, 16, 20)
            elevation = 24f
        }
        root.addView(flyingCard, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        flyingCard.post {
            val centerX = root.width / 2f
            val centerY = root.height / 2f
            val startX = when (player) {
                1 -> root.width * 0.34f
                3 -> -root.width * 0.34f
                else -> 0f
            }
            val startY = when (player) {
                0 -> root.height * 0.30f
                2 -> -root.height * 0.30f
                else -> 0f
            }
            flyingCard.translationX = startX
            flyingCard.translationY = startY
            flyingCard.scaleX = 0.82f
            flyingCard.scaleY = 0.82f
            flyingCard.animate()
                .translationX(0f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .rotation(if (player % 2 == 0) -5f else 5f)
                .setDuration(190L)
                .withEndAction {
                    root.removeView(flyingCard)
                    onComplete()
                }
                .start()
        }
    }

    private fun chooseAiCard(player: Int): Card {
        val choices = legalCards(player)
        if (played.isEmpty()) {
            val nonTrump = choices.filter { it.suit != trump }
            val candidates = nonTrump.ifEmpty { choices }
            val preferredSuit = candidates.groupBy { it.suit }
                .maxWithOrNull(compareBy<Map.Entry<String, List<Card>>>({ it.value.size }, { it.value.maxOf { card -> card.power } }))
                ?.key
            return candidates.filter { it.suit == preferredSuit }.minByOrNull { it.power }!!
        }
        val currentWinner = trickWinner()
        val partnerAlreadyWinning = currentWinner % 2 == player % 2
        val ranked = choices.map { card ->
            val winner = winnerOf(played + (player to card))
            val winsForTeam = winner % 2 == player % 2
            val trumpCost = if (card.suit == trump) 20 else 0
            Triple(card, winsForTeam, card.power + trumpCost) to (winner == currentWinner)
        }
        // If our partner is already winning, keep their card in control whenever possible.
        if (partnerAlreadyWinning) {
            val safeKeepers = ranked.filter { it.second }
            if (safeKeepers.isNotEmpty()) {
                return safeKeepers.minByOrNull { it.first.third }!!.first.first
            }
            return ranked.minByOrNull { it.first.third }!!.first.first
        }
        // If opponents are ahead, win with the cheapest card that can take the trick.
        return ranked.filter { it.first.second }
            .minByOrNull { it.first.third }?.first?.first
            ?: ranked.minByOrNull { it.first.third }!!.first.first
    }

    private fun winnerOf(cards: List<Pair<Int, Card>>): Int {
        var best = cards.first()
        cards.drop(1).forEach { candidate ->
            val c = candidate.second
            val b = best.second
            if (cardBeats(c, b)) best = candidate
        }
        return best.first
    }

    private fun cardBeats(candidate: Card, current: Card): Boolean =
        TrickRules.cardBeats(
            candidateSuit = candidate.suit,
            candidatePower = candidate.power,
            currentSuit = current.suit,
            currentPower = current.power,
            trumpSuit = trump,
            leadSuit = leadSuit
        )

    private fun trickWinner(): Int {
        var best = played[0]
        played.drop(1).forEach { candidate ->
            val c = candidate.second
            val b = best.second
            if (cardBeats(c, b)) best = candidate
        }
        return best.first
    }

    private fun playerName(player: Int): String = when (player) {
        0 -> "شما"
        1 -> "حریف راست"
        2 -> "هم‌تیمی"
        else -> "حریف چپ"
    }

    private fun finishHand() {
        val handWinner = if (tricks[0] > tricks[1]) 0 else 1
        matchScore[handWinner]++
        val handTrump = trump
        val handHakim = playerName(hakim)
        val kotLabel = if (tricks[0] == 13 || tricks[1] == 13) " · کوت" else ""
        handHistory.add("دست " + handNumber + " · حکم " + handTrump + " · حاکم " + handHakim +
            " · نتیجه " + tricks[0] + " - " + tricks[1] + kotLabel)
        val hakimTeam = hakim % 2
        if (handWinner != hakimTeam) hakim = (hakim + 1) % 4
        val isKot = tricks[0] == 13 || tricks[1] == 13
        val message = if (handWinner == 0) {
            if (isKot) "کوت! تیم شما هر ۱۳ تریک را برد!" else "تیم شما این دست را برد!"
        } else {
            if (isKot) "کوت! تیم حریف هر ۱۳ تریک را برد." else "تیم حریف این دست را برد."
        }
        Toast.makeText(this, message + " نتیجه دست: " + tricks[0] + " به " + tricks[1], Toast.LENGTH_LONG).show()
        val page = base()
        if (handNumber >= matchRounds) {
            val matchWinner = if (matchScore[0] > matchScore[1]) 0 else 1
            val finalMessage = if (matchWinner == 0) "تیم شما قهرمان مسابقه شد!" else "تیم حریف برنده مسابقه شد."
            page.addView(title("پایان مسابقه", 28f))
            page.addView(title(finalMessage + "\nنتیجه دست‌های برده‌شده: " + matchScore[0] + " - " + matchScore[1], 20f))
            page.addView(title(handHistory.joinToString("\n"), 15f))
            page.addView(button("مسابقه جدید") { showSetup() })
        } else {
            handNumber++
            tricks = IntArray(2)
            page.addView(title(message, 24f))
            page.addView(title("حاکم دست بعد: " + playerName(hakim), 18f))
            page.addView(title("دست " + handNumber + " از " + matchRounds, 18f))
            page.addView(title("نتیجه مسابقه: " + matchScore[0] + " - " + matchScore[1], 16f))
            page.addView(button("شروع دست بعدی") { chooseTrump() })
        }
        setContentView(page)
    }

    private fun renderTable() {
        val page = base()
        page.addView(title("میز حکم ایرانی", 25f))
        page.addView(title("دست " + handNumber + " از " + matchRounds + "  |  حکم " + trump, 15f))
        page.addView(title("حاکم: " + playerName(hakim) + "  |  نتیجه مسابقه: " + matchScore[0] + " - " + matchScore[1], 14f))
        page.addView(title("تریک‌های این دست: " + tricks.sum() + " از ۱۳", 13f))
        page.addView(title("بازیکن روبه‌رو · " + hands[2].size + " کارت", 15f))
        val sides = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        sides.addView(title("حریف چپ\n" + hands[3].size + " کارت", 14f), LinearLayout.LayoutParams(0, -2, 1f))
        sides.addView(title("حریف راست\n" + hands[1].size + " کارت", 14f), LinearLayout.LayoutParams(0, -2, 1f))
        page.addView(sides)
        val center = TextView(this).apply {
            val current = if (played.isEmpty()) "منتظر کارت اول..." else played.joinToString("     ") { playerName(it.first) + ": " + it.second }
            text = "زمین بازی\n" + current + "\n\nنتیجه دست‌ها: شما و هم‌تیمی " + tricks[0] + "  -  حریف‌ها " + tricks[1] + "\n" + statusText
            textSize = 17f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(8, 20, 8, 20)
            setBackgroundColor(Color.rgb(24, 75, 53))
        }
        page.addView(center, LinearLayout.LayoutParams(-1, 0, 1f))
        page.addView(title("شما · " + hands[0].size + " کارت", 16f))
        val scroll = HorizontalScrollView(this)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        hands[0].forEach { card ->
            val isLegal = card in legalCards(0)
            val cardView = TextView(this).apply {
                text = card.toString()
                textSize = 19f
                setTextColor(if (!isLegal) Color.LTGRAY else if (card.suit == "♥" || card.suit == "♦") Color.RED else Color.BLACK)
                gravity = Gravity.CENTER
                setBackgroundColor(if (isLegal) Color.WHITE else Color.rgb(115, 115, 115))
                setPadding(12, 14, 12, 14)
                alpha = if (isLegal) 1f else 0.55f
                isEnabled = isLegal && turn == 0
                setOnClickListener {
                    if (turn == 0 && card in legalCards(0)) playCard(0, card)
                }
            }
            row.addView(cardView, LinearLayout.LayoutParams(-2, -2).apply { setMargins(3, 0, 3, 0) })
        }
        scroll.addView(row)
        page.addView(scroll)
        page.addView(title("نوبت: " + playerName(turn), 14f))
        page.addView(button("بازگشت به انتخاب مسابقه") { showSetup() })
        setContentView(page)
    }
}