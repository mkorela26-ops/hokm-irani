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
        setPadding(28, 32, 28, 32)
        setBackgroundColor(green)
        layoutParams = LinearLayout.LayoutParams(-1, -1)
    }

    private fun title(text: String, size: Float): TextView = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        setPadding(8, 14, 8, 14)
    }

    private fun button(text: String, action: () -> Unit): Button = Button(this).apply {
        this.text = text
        textSize = 18f
        setTextColor(Color.WHITE)
        setBackgroundColor(gold)
        isAllCaps = false
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 10, 0, 10) }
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
        root.addView(title("میز حکم ایرانی", 28f))
        root.addView(title("مسابقه $rounds دور کامل", 19f))
        root.addView(title("این نسخه فقط پوسته اولیه است؛ موتور کامل کارت‌ها هنوز پیاده‌سازی نشده.", 18f))
        root.addView(button("بازگشت به خانه") { showHome() })
        setContentView(root)
    }
}
