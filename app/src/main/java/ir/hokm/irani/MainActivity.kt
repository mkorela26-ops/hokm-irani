package ir.hokm.irani

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val green = Color.rgb(18, 59, 43)
    private val gold = Color.rgb(194, 139, 53)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showHome()
    }

    private fun base(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(20, 24, 20, 24)
        setBackgroundColor(green)
        layoutParams = LinearLayout.LayoutParams(-1, -1)
    }

    private fun title(text: String, size: Float): TextView = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        setPadding(8, 12, 8, 12)
    }

    private fun button(text: String, action: () -> Unit): Button = Button(this).apply {
        this.text = text
        textSize = 17f
        setTextColor(Color.WHITE)
        setBackgroundColor(gold)
        isAllCaps = false
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 8, 0, 8) }
    }

    private fun seat(name: String, detail: String): TextView = TextView(this).apply {
        text = "$name\n$detail"
        textSize = 15f
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        setPadding(12, 10, 12, 10)
        setBackgroundColor(Color.rgb(31, 83, 61))
    }

    private fun showHome() {
        val root = base()
        root.addView(title("حکم ایرانی", 34f))
        root.addView(title("بازی ایرانی، دورهمی دوستانه", 18f))
        root.addView(button("شروع بازی حکم") { showSetup() })
        root.addView(button("بازی شلم") {
            Toast.makeText(this, "بخش شلم در نسخه بعدی فعال می‌شود.", Toast.LENGTH_LONG).show()
        })
        root.addView(title("نسخه آزمایشی اولیه", 14f))
        setContentView(root)
    }

    private fun showSetup() {
        val root = base()
        root.addView(title("انتخاب مسابقه حکم", 27f))
        root.addView(button("مسابقه سه‌دست") { showTable(3) })
        root.addView(button("مسابقه هفت‌دست") { showTable(7) })
        root.addView(button("بازگشت") { showHome() })
        setContentView(root)
    }

    private fun showTable(rounds: Int) {
        val root = base()
        root.addView(title("میز حکم ایرانی", 25f))
        root.addView(title("مسابقه $rounds دور کامل", 15f))

        root.addView(seat("بازیکن روبه‌رو", "هم‌تیمی شما"))
        val middleSeats = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 14, 0, 14)
        }
        middleSeats.addView(seat("حریف چپ", "۱۳ کارت"), LinearLayout.LayoutParams(0, -2, 1f))
        middleSeats.addView(seat("حریف راست", "۱۳ کارت"), LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(middleSeats)

        val center = TextView(this).apply {
            text = "زمین بازی\n\nکارت‌های بازی‌شده اینجا نمایش داده می‌شوند"
            textSize = 17f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(12, 22, 12, 22)
            setBackgroundColor(Color.rgb(24, 75, 53))
        }
        root.addView(center, LinearLayout.LayoutParams(-1, 0, 1f))

        root.addView(seat("شما", "دست شما · ۱۳ کارت"))
        val cards = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 10, 0, 10)
        }
        listOf("A♠", "K♥", "Q♦", "J♣", "10♠").forEach { card ->
            val cardView = TextView(this).apply {
                text = card
                textSize = 17f
                setTextColor(if (card.contains("♥") || card.contains("♦")) Color.RED else Color.BLACK)
                gravity = Gravity.CENTER
                setBackgroundColor(Color.WHITE)
                setPadding(8, 12, 8, 12)
            }
            cards.addView(cardView, LinearLayout.LayoutParams(0, -2, 1f).apply {
                setMargins(3, 0, 3, 0)
            })
        }
        root.addView(cards)
        root.addView(button("بازگشت به انتخاب مسابقه") { showSetup() })
        root.addView(title("نمایش آزمایشی میز؛ کارت‌ها هنوز قابل بازی نیستند.", 12f))
        setContentView(root)
    }
}
