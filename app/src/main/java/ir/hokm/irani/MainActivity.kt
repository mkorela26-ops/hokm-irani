package ir.hokm.irani

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.HorizontalScrollView
import android.widget.ScrollView
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject

internal data class Card(val suit: String, val rank: String, val power: Int) {
    override fun toString() = rank + suit
}


private class RoomPreviewView(
    context: android.content.Context,
    private val style: Int,
    private val selected: Boolean,
    onSelect: () -> Unit
) : android.widget.TextView(context) {
    private val names = arrayOf("قهوه‌خانه سنتی", "شاه‌نشین قاجاری", "حیاط خانه قدیمی", "بازار ایرانی", "کاروانسرای کویری", "خانه روستایی", "باغ ایرانی", "خانه جنوبی", "خانه خشتی", "کلبه شمالی")
    init {
        val density = resources.displayMetrics.density
        text = names[style.coerceIn(0, 9)] + "\n\nورود به فضای سه‌بعدی"
        gravity = Gravity.CENTER
        textSize = 15f
        setTextColor(Color.rgb(255, 232, 190))
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        isClickable = true
        isFocusable = true
        contentDescription = "انتخاب " + names[style.coerceIn(0, 9)]
        background = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.rgb(43, 25, 55), Color.rgb(19, 17, 29))
        ).apply {
            cornerRadius = 14f * density
            setStroke(
                ((if (selected) 3.5f else 1.2f) * density).toInt(),
                if (selected) Color.rgb(255, 211, 105) else Color.argb(190, 160, 126, 91)
            )
        }
        setPadding((8f*density).toInt(), (8f*density).toInt(), (8f*density).toInt(), (8f*density).toInt())
        setOnClickListener { onSelect() }
    }
}

private class MotionCardView(context: android.content.Context, private val card: Card) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val deckStyle = context.getSharedPreferences("hokm_game_settings", android.content.Context.MODE_PRIVATE).getInt("deck_style", 0).coerceIn(0, 2)

    private fun fill(canvas: Canvas, color: Int) { paint.style = Paint.Style.FILL; paint.color = color }
    private fun oval(canvas: Canvas, x: Float, y: Float, rx: Float, ry: Float, color: Int) {
        fill(canvas, color); canvas.drawOval(RectF(x-rx, y-ry, x+rx, y+ry), paint)
    }
    private fun path(canvas: Canvas, color: Int, vararg points: Float) {
        fill(canvas, color)
        val shape = android.graphics.Path()
        shape.moveTo(points[0], points[1])
        var i = 2
        while (i + 1 < points.size) { shape.lineTo(points[i], points[i+1]); i += 2 }
        shape.close()
        canvas.drawPath(shape, paint)
    }
    private fun portrait(canvas: Canvas, box: RectF, rank: String, ink: Int) {
        val w = box.width(); val h = box.height()
        val cx = box.centerX()
        val atlas = RoyalFaceAtlas.get(context)
        if (atlas != null) {
            val faceIndex = when (rank) { "K" -> 0; "Q" -> 1; else -> 2 }
            val source = android.graphics.Rect(
                faceIndex * atlas.width / 3, 0,
                (faceIndex + 1) * atlas.width / 3, atlas.height
            )
            fill(canvas, Color.WHITE)
            canvas.drawBitmap(atlas, source, box, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = maxOf(1f, w * .012f)
            paint.color = Color.rgb(190, 145, 67)
            canvas.drawRoundRect(box, w * .025f, w * .025f, paint)
            paint.style = Paint.Style.FILL
            return
        }
        val skin = Color.rgb(218, 164, 119)
        val shadowSkin = Color.rgb(153, 94, 67)
        val hair = if (rank == "Q") Color.rgb(39, 27, 31) else Color.rgb(48, 30, 24)
        val robe = when (rank) {
            "K" -> Color.rgb(34, 65, 103)
            "Q" -> Color.rgb(111, 42, 75)
            else -> Color.rgb(47, 91, 69)
        }
        // Rich textile background and double engraved frame.
        fill(canvas, if (deckStyle == 1) Color.rgb(24, 25, 29) else if (deckStyle == 2) Color.rgb(220, 229, 211) else Color.rgb(235, 215, 174)); canvas.drawRoundRect(box, w*.055f, w*.055f, paint)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = w*.012f; paint.color = if (deckStyle == 2) Color.rgb(61, 105, 78) else Color.rgb(150, 94, 48)
        canvas.drawRoundRect(RectF(box.left+w*.025f,box.top+h*.018f,box.right-w*.025f,box.bottom-h*.018f),w*.045f,w*.045f,paint)
        paint.style = Paint.Style.FILL
        for (i in 0..4) {
            val yy = box.top + h*(.12f+i*.17f)
            fill(canvas, if(i%2==0) Color.argb(35, android.graphics.Color.red(ink), android.graphics.Color.green(ink), android.graphics.Color.blue(ink)) else Color.argb(22,120,70,30))
            canvas.drawCircle(box.left+w*.08f, yy, w*.025f, paint)
            canvas.drawCircle(box.right-w*.08f, yy, w*.025f, paint)
        }
        // Shoulders and embroidered royal robe.
        path(canvas, robe, cx-w*.43f,box.bottom-h*.10f,cx-w*.37f,box.top+h*.69f,cx-w*.19f,box.top+h*.59f,cx+w*.19f,box.top+h*.59f,cx+w*.37f,box.top+h*.69f,cx+w*.43f,box.bottom-h*.10f)
        fill(canvas, Color.rgb(207, 165, 91))
        canvas.drawRoundRect(RectF(cx-w*.055f,box.top+h*.61f,cx+w*.055f,box.bottom-h*.10f),w*.025f,w*.025f,paint)
        for(i in 0..3) {
            val yy=box.top+h*(.72f+i*.065f)
            fill(canvas, Color.rgb(226,190,119))
            canvas.drawCircle(cx-w*.25f,yy,w*.018f,paint); canvas.drawCircle(cx+w*.25f,yy,w*.018f,paint)
        }
        // Neck, ears and face.
        fill(canvas, shadowSkin); canvas.drawRect(cx-w*.10f,box.top+h*.48f,cx+w*.10f,box.top+h*.66f,paint)
        oval(canvas,cx-w*.235f,box.top+h*.37f,w*.055f,h*.09f,shadowSkin)
        oval(canvas,cx+w*.235f,box.top+h*.37f,w*.055f,h*.09f,shadowSkin)
        oval(canvas,cx,box.top+h*.37f,w*.205f,h*.285f,skin)
        // Hair and headwear differ by court character.
        if(rank=="Q") {
            oval(canvas,cx,box.top+h*.20f,w*.245f,h*.15f,hair)
            path(canvas,hair,cx-w*.22f,box.top+h*.30f,cx-w*.27f,box.top+h*.59f,cx-w*.17f,box.top+h*.65f,cx-w*.13f,box.top+h*.40f)
            path(canvas,hair,cx+w*.22f,box.top+h*.30f,cx+w*.27f,box.top+h*.59f,cx+w*.17f,box.top+h*.65f,cx+w*.13f,box.top+h*.40f)
            fill(canvas,Color.rgb(190,145,67))
            canvas.drawArc(RectF(cx-w*.24f,box.top+h*.07f,cx+w*.24f,box.top+h*.35f),180f,180f,false,paint.apply { style=Paint.Style.STROKE; strokeWidth=w*.035f })
            paint.style=Paint.Style.FILL
            for(i in -2..2) canvas.drawCircle(cx+i*w*.065f,box.top+h*.12f,w*.018f,paint)
        } else {
            oval(canvas,cx,box.top+h*.20f,w*.235f,h*.14f,hair)
            path(canvas,hair,cx-w*.22f,box.top+h*.22f,cx-w*.23f,box.top+h*.47f,cx-w*.14f,box.top+h*.50f,cx-w*.12f,box.top+h*.31f)
            path(canvas,hair,cx+w*.22f,box.top+h*.22f,cx+w*.23f,box.top+h*.47f,cx+w*.14f,box.top+h*.50f,cx+w*.12f,box.top+h*.31f)
            if(rank=="K") {
                // King's Persian crown: embossed gold band, three raised points and ruby.
                fill(canvas,Color.rgb(190,145,67))
                canvas.drawRect(cx-w*.22f,box.top+h*.16f,cx+w*.22f,box.top+h*.235f,paint)
                path(canvas,Color.rgb(222,185,104),cx-w*.22f,box.top+h*.17f,
                    cx-w*.19f,box.top+h*.055f,cx-w*.08f,box.top+h*.14f,
                    cx,box.top+h*.025f,cx+w*.08f,box.top+h*.14f,
                    cx+w*.19f,box.top+h*.055f,cx+w*.22f,box.top+h*.17f)
                fill(canvas,Color.rgb(151,38,47)); canvas.drawCircle(cx,box.top+h*.105f,w*.035f,paint)
                fill(canvas,Color.rgb(239,205,132)); canvas.drawCircle(cx,box.top+h*.105f,w*.014f,paint)
            } else {
                // Jack's dark steel helmet and upright feather crest.
                fill(canvas,Color.rgb(74,91,101))
                canvas.drawArc(RectF(cx-w*.24f,box.top+h*.065f,cx+w*.24f,box.top+h*.34f),180f,180f,true,paint)
                canvas.drawRect(cx-w*.24f,box.top+h*.19f,cx+w*.24f,box.top+h*.235f,paint)
                paint.style=Paint.Style.STROKE
                paint.strokeWidth=w*.035f
                paint.color=Color.rgb(145,43,48)
                canvas.drawArc(RectF(cx-w*.12f,box.top-h*.055f,cx+w*.12f,box.top+h*.19f),205f,130f,false,paint)
                paint.style=Paint.Style.FILL
                fill(canvas,Color.rgb(205,166,93))
                canvas.drawCircle(cx,box.top+h*.20f,w*.025f,paint)
            }
        }
        // Eyes, eyebrows, nose and expression.
        for(side in listOf(-1f,1f)) {
            fill(canvas,Color.rgb(65,42,32)); canvas.drawRoundRect(RectF(cx+side*w*.13f-w*.035f,box.top+h*.34f,cx+side*w*.13f+w*.035f,box.top+h*.36f),w*.012f,w*.012f,paint)
            oval(canvas,cx+side*w*.105f,box.top+h*.39f,w*.027f,h*.018f,Color.rgb(54,39,33))
        }
        fill(canvas,shadowSkin); canvas.drawLine(cx,box.top+h*.39f,cx-w*.018f,box.top+h*.47f,paint)
        fill(canvas,Color.rgb(118,55,47)); canvas.drawRoundRect(RectF(cx-w*.055f,box.top+h*.515f,cx+w*.055f,box.top+h*.535f),w*.014f,w*.014f,paint)
        if(rank!="Q") {
            oval(canvas,cx,box.top+h*.565f,w*.12f,h*.07f,hair)
            if(rank=="K") {
                path(canvas,hair,cx-w*.18f,box.top+h*.48f,cx-w*.13f,box.top+h*.62f,cx,box.top+h*.66f,cx+w*.13f,box.top+h*.62f,cx+w*.18f,box.top+h*.48f)
            } else {
                for(side in listOf(-1f,1f)) {
                    fill(canvas,Color.rgb(83,48,31))
                    canvas.drawLine(cx+side*w*.11f,box.top+h*.56f,cx+side*w*.21f,box.top+h*.64f,paint)
                }
            }
        }
        // Character-specific jewelry and embroidered Persian robe details.
        if(rank=="Q") {
            fill(canvas,Color.rgb(194,150,76))
            canvas.drawArc(RectF(cx-w*.17f,box.top+h*.56f,cx+w*.17f,box.top+h*.84f),8f,164f,false,
                paint.apply { style=Paint.Style.STROKE; strokeWidth=w*.018f })
            paint.style=Paint.Style.FILL
            for(side in listOf(-1f,1f)) {
                fill(canvas,Color.rgb(190,43,58))
                canvas.drawCircle(cx+side*w*.17f,box.top+h*.69f,w*.025f,paint)
                fill(canvas,Color.rgb(225,190,119))
                canvas.drawCircle(cx+side*w*.17f,box.top+h*.69f,w*.010f,paint)
            }
        } else {
            fill(canvas,Color.rgb(223,190,125))
            for(side in listOf(-1f,1f)) {
                canvas.drawCircle(cx+side*w*.25f,box.top+h*.75f,w*.025f,paint)
                canvas.drawCircle(cx+side*w*.25f,box.top+h*.75f,w*.010f,paint.apply { color=Color.rgb(151,38,47) })
            }
        }
        // Decorative collar and central jewel.
        path(canvas,Color.rgb(223,190,125),cx-w*.20f,box.top+h*.62f,cx,box.top+h*.72f,cx+w*.20f,box.top+h*.62f,cx+w*.13f,box.top+h*.78f,cx-w*.13f,box.top+h*.78f)
        fill(canvas,ink); canvas.drawCircle(cx,box.top+h*.70f,w*.035f,paint)
        fill(canvas,Color.rgb(239,205,132)); canvas.drawCircle(cx,box.top+h*.70f,w*.014f,paint)
        paint.style=Paint.Style.STROKE; paint.strokeWidth=w*.008f; paint.color=Color.rgb(128,82,42)
        canvas.drawRoundRect(box,w*.055f,w*.055f,paint); paint.style=Paint.Style.FILL
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w=width.toFloat(); val h=height.toFloat()
        if(w<=0f||h<=0f) return
        val rect=RectF(w*.025f,h*.015f,w*.975f,h*.985f)
        val red=card.suit=="♥"||card.suit=="♦"
        val ink=when(deckStyle) { 1 -> Color.rgb(226,190,112); 2 -> if(red) Color.rgb(137,42,45) else Color.rgb(42,91,65); else -> if(red) Color.rgb(184,35,43) else Color.rgb(28,48,72) }
        val paper=when(deckStyle) { 1 -> Color.rgb(20,22,26); 2 -> Color.rgb(232,237,221); else -> Color.rgb(255,252,242) }
        val frame=if(deckStyle==2) Color.rgb(57,105,76) else Color.rgb(194,139,53)
        // Layered stock edge, warm paper highlight and engraved double frame.
        fill(canvas, Color.argb(45, 0, 0, 0))
        canvas.drawRoundRect(RectF(rect.left + w*.008f, rect.top + h*.006f,
            rect.right + w*.008f, rect.bottom + h*.006f), w*.06f, w*.06f, paint)
        fill(canvas, paper)
        canvas.drawRoundRect(rect, w*.055f, w*.055f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = maxOf(1f, w*.018f)
        paint.color = frame
        canvas.drawRoundRect(rect, w*.055f, w*.055f, paint)
        paint.strokeWidth = maxOf(1f, w*.004f)
        paint.color = if (deckStyle == 1) Color.rgb(104, 82, 48) else Color.rgb(235, 211, 159)
        canvas.drawRoundRect(RectF(w*.055f,h*.035f,w*.945f,h*.965f),w*.045f,w*.045f,paint)
        // Four small corner ornaments make the face feel like a printed deck,
        // without obscuring rank, suit or pips at compact phone sizes.
        paint.strokeWidth = maxOf(1f, w*.006f)
        paint.color = frame
        for (corner in 0..3) {
            val x = if (corner % 2 == 0) w*.105f else w*.895f
            val y = if (corner < 2) h*.075f else h*.925f
            canvas.drawCircle(x, y, w*.022f, paint)
            canvas.drawCircle(x, y, w*.010f, paint)
        }
        paint.style = Paint.Style.FILL
        if(deckStyle==2) {
            // Fine engraved banknote-style guilloche lines and oval medallion.
            paint.strokeWidth=maxOf(1f,w*.0025f); paint.color=Color.argb(75,45,91,65)
            for(i in 0..10) { val yy=h*(.37f+i*.045f); canvas.drawLine(w*.12f,yy,w*.88f,yy+w*.025f,paint) }
            canvas.drawOval(RectF(w*.27f,h*.39f,w*.73f,h*.78f),paint)
            canvas.drawOval(RectF(w*.30f,h*.42f,w*.70f,h*.75f),paint)
        } else if(deckStyle==1) {
            paint.strokeWidth=maxOf(1f,w*.004f); paint.color=Color.rgb(164,125,58)
            canvas.drawRoundRect(RectF(w*.07f,h*.055f,w*.93f,h*.945f),w*.07f,w*.07f,paint)
            canvas.drawOval(RectF(w*.29f,h*.39f,w*.71f,h*.78f),paint)
        }
        paint.style=Paint.Style.FILL
        paint.color=ink; paint.textAlign=Paint.Align.LEFT; paint.typeface=Typeface.create("serif",Typeface.BOLD)
        paint.textSize=w*.19f; canvas.drawText(card.rank,w*.085f,h*.18f,paint)
        paint.textSize=w*.16f; canvas.drawText(card.suit,w*.085f,h*.31f,paint)
        if(card.rank=="K"||card.rank=="Q"||card.rank=="J") {
            val portraitBox=RectF(w*.22f,h*.35f,w*.78f,h*.79f)
            portrait(canvas,portraitBox,card.rank,ink)
        } else {
            paint.textAlign=Paint.Align.CENTER
            val count=if(card.rank=="A") 1 else card.rank.toIntOrNull()?.coerceIn(2,10)?:2
            val cols=if(count<=4) 2 else 3
            val rows=(count+cols-1)/cols
            val top=h*.42f; val bottom=h*.79f
            for(i in 0 until count) {
                val row=i/cols; val col=i%cols
                val x=w*(.5f+(col-(cols-1)/2f)*.20f)
                val y=if(rows==1) (top+bottom)/2f else top+row*(bottom-top)/(rows-1)
                paint.textSize=w*.23f; paint.color=ink
                canvas.drawText(card.suit,x,y,paint)
            }
        }
        canvas.save(); canvas.rotate(180f,w*.5f,h*.5f)
        paint.textAlign=Paint.Align.LEFT; paint.textSize=w*.19f; paint.color=ink
        canvas.drawText(card.rank,w*.085f,h*.18f,paint)
        paint.textSize=w*.16f; canvas.drawText(card.suit,w*.085f,h*.31f,paint)
        canvas.restore()
        paint.textAlign=Paint.Align.CENTER
    }
}

private class MotionCardBackView(context: android.content.Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val deckStyle = context.getSharedPreferences("hokm_game_settings", android.content.Context.MODE_PRIVATE)
        .getInt("deck_style", 0).coerceIn(0, 2)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val outer = RectF(w * .025f, h * .015f, w * .975f, h * .985f)
        val dark = deckStyle == 1
        val green = deckStyle == 2
        val paper = if (dark) Color.rgb(19, 20, 24) else if (green) Color.rgb(231, 237, 220) else Color.rgb(247, 239, 218)
        val base = if (dark) Color.rgb(25, 26, 30) else if (green) Color.rgb(43, 91, 65) else Color.rgb(28, 62, 86)
        val gold = if (green) Color.rgb(64, 112, 78) else Color.rgb(211, 169, 91)
        val emblem = if (dark) Color.rgb(224, 185, 103) else if (green) Color.rgb(227, 231, 207) else Color.rgb(225, 190, 119)
        paint.style = Paint.Style.FILL
        paint.color = paper
        canvas.drawRoundRect(outer, w * .09f, w * .09f, paint)
        val inner = RectF(w * .075f, h * .055f, w * .925f, h * .945f)
        paint.color = base
        canvas.drawRoundRect(inner, w * .065f, w * .065f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = maxOf(1f, w * .018f)
        paint.color = gold
        canvas.drawRoundRect(inner, w * .065f, w * .065f, paint)
        val frame = RectF(w * .13f, h * .12f, w * .87f, h * .88f)
        paint.strokeWidth = maxOf(1f, w * .009f)
        canvas.drawRoundRect(frame, w * .12f, w * .12f, paint)
        if (green) {
            paint.strokeWidth = maxOf(1f, w * .003f)
            paint.color = Color.argb(105, 220, 232, 205)
            for (i in 0..12) {
                val yy = h * (.19f + i * .052f)
                canvas.drawLine(w * .19f, yy, w * .81f, yy, paint)
            }
            canvas.drawOval(RectF(w * .25f, h * .34f, w * .75f, h * .69f), paint)
            canvas.drawOval(RectF(w * .29f, h * .37f, w * .71f, h * .66f), paint)
        } else {
            paint.strokeWidth = maxOf(1f, w * .006f)
            paint.color = gold
            canvas.drawOval(RectF(w * .22f, h * .28f, w * .78f, h * .73f), paint)
            canvas.drawOval(RectF(w * .27f, h * .32f, w * .73f, h * .69f), paint)
            for (i in 0..7) {
                val angle = Math.PI * i / 4.0
                val x = w * .5f + kotlin.math.cos(angle).toFloat() * w * .31f
                val y = h * .505f + kotlin.math.sin(angle).toFloat() * h * .25f
                canvas.drawCircle(x, y, w * .018f, paint)
            }
        }
        paint.style = Paint.Style.FILL
        paint.color = emblem
        canvas.drawCircle(w * .5f, h * .5f, w * .19f, paint)
        paint.color = base
        canvas.drawCircle(w * .5f, h * .5f, w * .145f, paint)
        paint.color = emblem
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.create("serif", Typeface.BOLD)
        paint.textSize = w * .20f
        canvas.drawText("ح", w * .5f, h * .56f, paint)
        paint.textSize = w * .075f
        canvas.drawText("حکم ایرانی", w * .5f, h * .76f, paint)
        val ornament = w * .028f
        listOf(
            w * .22f to h * .22f, w * .78f to h * .22f,
            w * .22f to h * .78f, w * .78f to h * .78f
        ).forEach { (x, y) -> canvas.drawCircle(x, y, ornament, paint) }
    }
}

class MainActivity : Activity() {
    private val aiMemory = HokmAiMemory()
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
    private var roomStyle = 0
    private val animationHandler = Handler(Looper.getMainLooper())
    private var aiTurnPending = false
    private val onlineLobby by lazy { OnlineLobbyClient(this) }
    private var activeOnlinePresence: OnlinePresenceClient? = null

    override fun onDestroy() {
        activeOnlinePresence?.stop()
        activeOnlinePresence = null
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        roomStyle = getSharedPreferences("hokm_game_settings", MODE_PRIVATE).getInt("room_style", 0).coerceIn(0, 9)
        showSplash()
    }

    private fun base(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(12, 16, 12, 16)
        setBackgroundColor(green)
        layoutParams = LinearLayout.LayoutParams(-1, -1)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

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

    private fun loungeBackground(): ImageView = ImageView(this).apply {
        setImageResource(R.drawable.hokm_lounge)
        scaleType = ImageView.ScaleType.CENTER_CROP
        contentDescription = "فضای سالن بازی با نور بنفش"
    }

    private fun showSplash() {
        val root = FrameLayout(this)
        root.addView(loungeBackground(), FrameLayout.LayoutParams(-1, -1))
        root.addView(View(this).apply { setBackgroundColor(Color.argb(105, 13, 3, 25)) }, FrameLayout.LayoutParams(-1, -1))
        val center = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        center.addView(TextView(this).apply {
            text = "♠"; textSize = 58f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(255, 91, 220)); setShadowLayer(22f, 0f, 0f, Color.rgb(255, 0, 190))
        })
        center.addView(TextView(this).apply {
            text = "حُکم ایرانی"; textSize = 46f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); typeface = Typeface.create("serif", Typeface.BOLD)
            setShadowLayer(18f, 0f, 0f, Color.rgb(245, 35, 205))
        })
        center.addView(TextView(this).apply {
            text = "بازی اصیل، رقابت بی‌پایان"; textSize = 15f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(238, 210, 248)); setPadding(0, dp(12), 0, 0)
        })
        root.addView(center, FrameLayout.LayoutParams(-1, -1))
        root.addView(TextView(this).apply {
            text = "در حال ورود به دنیای حکم..."; textSize = 14f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); setShadowLayer(8f, 0f, 0f, Color.MAGENTA)
        }, FrameLayout.LayoutParams(-1, dp(64), Gravity.BOTTOM))
        window.statusBarColor = Color.rgb(10, 4, 17)
        window.navigationBarColor = Color.rgb(10, 4, 17)
        setContentView(root)
        animationHandler.postDelayed({
            if (isFinishing) return@postDelayed
            if (!onlineLobby.hasSession()) {
                showOnlineAuthDialog({
                    showHome()
                }, forceAuth = true)
            } else {
                showHome()
            }
        }, 1500L)
    }

    private fun showHome() {
        window.statusBarColor = Color.rgb(14, 5, 25)
        window.navigationBarColor = Color.rgb(14, 5, 25)
        val root = FrameLayout(this)
        root.addView(loungeBackground(), FrameLayout.LayoutParams(-1, -1))
        root.addView(View(this).apply { setBackgroundColor(Color.argb(125, 13, 3, 25)) }, FrameLayout.LayoutParams(-1, -1))
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(8))
        }
        fun goldPanel() = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.rgb(65, 27, 83), Color.rgb(28, 12, 43))
        ).apply { cornerRadius = dp(15).toFloat(); setStroke(dp(1), Color.rgb(221, 177, 91)) }
        fun label(value: String, size: Float, color: Int = Color.WHITE) = TextView(this).apply {
            text = value; textSize = size; setTextColor(color); gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        }
        val topActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END }
        topActions.addView(TextView(this).apply {
            text = "⚙"; textSize = 23f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(255, 218, 132))
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(Color.rgb(54, 29, 66)); setStroke(dp(2), Color.rgb(225, 180, 91))
            }
            setOnClickListener { showGameSettings() }
        }, LinearLayout.LayoutParams(dp(46), dp(46)).apply { rightMargin = dp(8) })
        val profile = createAvatarView(dp(46)).apply { elevation = dp(5).toFloat() }
        topActions.addView(profile, LinearLayout.LayoutParams(dp(46), dp(46)))
        page.addView(topActions, LinearLayout.LayoutParams(-1, dp(50)).apply { bottomMargin = dp(8) })

        page.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        fun gameTile(symbol: String, heading: String, sub: String, action: () -> Unit) {
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.rgb(93, 25, 117), Color.rgb(43, 13, 63))
                ).apply { cornerRadius = dp(13).toFloat(); setStroke(dp(2), Color.rgb(190, 83, 221)) }
                elevation = dp(5).toFloat(); setPadding(dp(15), dp(10), dp(15), dp(10))
                isClickable = true; isFocusable = true; setOnClickListener { action() }
            }
            tile.addView(label(symbol, 30f, Color.rgb(255, 221, 153)), LinearLayout.LayoutParams(dp(66), dp(60)))
            val words = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), 0, 0, 0) }
            words.addView(label(heading, 19f, Color.rgb(255, 220, 155)))
            words.addView(label(sub, 11f, Color.rgb(231, 207, 240)))
            tile.addView(words, LinearLayout.LayoutParams(0, -2, 1f))
            page.addView(tile, LinearLayout.LayoutParams(-1, dp(82)).apply { setMargins(dp(10), dp(10), dp(10), dp(10)) })
        }
        gameTile("♛  VS", "بازی آنلاین", "ساخت اتاق خصوصی یا پیوستن با کد دعوت") { showOnlineMenu() }
        gameTile("♙  ♠", "بازی تک‌نفره", "بازی با هوش مصنوعی") { showSinglePlayerLobby() }
        page.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = goldPanel(); setPadding(dp(4), dp(7), dp(4), dp(7))
        }
        fun nav(text: String, action: () -> Unit) {
            bottom.addView(label(text, 12f, Color.rgb(244, 211, 151)).apply {
                setPadding(dp(4), dp(8), dp(4), dp(8)); setOnClickListener { action() }
            }, LinearLayout.LayoutParams(0, dp(48), 1f))
        }
        nav("🛒\nفروشگاه") { Toast.makeText(this@MainActivity, "فروشگاه به‌زودی فعال می‌شود.", Toast.LENGTH_SHORT).show() }
        nav("♠\nخانه") { showHome() }
        nav("♟♟\nبازی دوستانه") { showSetup() }
        page.addView(bottom, LinearLayout.LayoutParams(-1, dp(64)))
        root.addView(page, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
    }



    private fun onlineName(): String = onlineLobby.displayName(currentPlayerName()).trim().take(24).ifBlank { "بازیکن" }

    private fun showOnlineMenu() {
        if (!onlineLobby.hasSession()) {
            showOnlineAuthDialog()
            return
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("بازی آنلاین")
            .setItems(arrayOf("بازی دوستانه با دوستان", "خروج از حساب")) { _, which ->
                when (which) {
                    0 -> showOnlineFriendlyMenu()
                    1 -> {
                        onlineLobby.signOut()
                        Toast.makeText(this, "از حساب خارج شدید", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton("بستن", null)
            .show()
    }

    private fun showOnlineFriendlyMenu() {
        android.app.AlertDialog.Builder(this)
            .setTitle("بازی دوستانه آنلاین")
            .setMessage("با ساخت اتاق، کد دعوت را برای دوستانتان بفرستید؛ یا با کد دعوت وارد اتاق آن‌ها شوید.")
            .setItems(arrayOf("ساخت اتاق دوستانه", "پیوستن به اتاق دوستان")) { _, which ->
                when (which) {
                    0 -> showCreateOnlineRoom()
                    1 -> showJoinOnlineRoom()
                }
            }
            .setNegativeButton("بازگشت") { _, _ -> showOnlineMenu() }
            .show()
    }

    private fun showOnlineAuthDialog(onComplete: (() -> Unit)? = null, forceAuth: Boolean = false) {
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(4))
        }
        val displayName = EditText(this).apply {
            hint = "نام نمایشی"
            setSingleLine(true)
            setText(onlineName())
        }
        val methodGroup = android.widget.RadioGroup(this).apply {
            orientation = android.widget.RadioGroup.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val phoneChoice = android.widget.RadioButton(this).apply { text = "شماره تلفن"; id = View.generateViewId() }
        val emailChoice = android.widget.RadioButton(this).apply { text = "ایمیل"; id = View.generateViewId() }
        methodGroup.addView(phoneChoice)
        methodGroup.addView(emailChoice)
        methodGroup.check(phoneChoice.id)
        val identifier = EditText(this).apply {
            hint = "شماره موبایل، مثال 0912…"
            inputType = android.text.InputType.TYPE_CLASS_PHONE
            setSingleLine(true)
        }
        val otp = EditText(this).apply {
            hint = "کد تأیید"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setSingleLine(true)
            visibility = View.GONE
        }
        form.addView(displayName)
        form.addView(methodGroup)
        form.addView(identifier)
        form.addView(otp)
        val dialogBuilder = android.app.AlertDialog.Builder(this)
            .setTitle("ثبت‌نام یا ورود")
            .setMessage("روش دلخواه را انتخاب کنید؛ کد تأیید برای شما ارسال می‌شود.")
            .setView(form)
            .setPositiveButton("ارسال کد", null)
        if (!forceAuth) dialogBuilder.setNegativeButton("بستن", null)
        val dialog = dialogBuilder.create()
        dialog.setCancelable(!forceAuth)
        dialog.setCanceledOnTouchOutside(!forceAuth)
        var authFinished = false
        var codeSent = false
        fun finishAuth() {
            if (authFinished) return
            authFinished = true
            dialog.dismiss()
            if (onComplete != null) onComplete() else showOnlineMenu()
        }
        fun selectedIsPhone() = methodGroup.checkedRadioButtonId == phoneChoice.id
        fun normalizedIdentifier(): String {
            val raw = identifier.text.toString().trim()
            if (!selectedIsPhone()) {
                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(raw).matches()) {
                    throw IllegalArgumentException("ایمیل معتبر وارد کنید")
                }
                return raw
            }
            val compact = raw.replace(" ", "").replace("-", "")
            val normalized = when {
                compact.startsWith("+") -> compact
                compact.startsWith("00") -> "+${compact.drop(2)}"
                compact.startsWith("09") -> "+98${compact.drop(1)}"
                compact.startsWith("9") && compact.length == 10 -> "+98${compact}"
                else -> compact
            }
            if (!normalized.matches(Regex("^\\+[1-9][0-9]{7,14}$"))) {
                throw IllegalArgumentException("شماره را با کد کشور وارد کنید؛ نمونه: 0912… یا +98912…")
            }
            return normalized
        }
        methodGroup.setOnCheckedChangeListener { _, checkedId ->
            if (!codeSent) {
                val phone = checkedId == phoneChoice.id
                identifier.hint = if (phone) "شماره موبایل، مثال 0912…" else "نشانی ایمیل"
                identifier.inputType = if (phone) android.text.InputType.TYPE_CLASS_PHONE
                    else android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            }
        }
        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val contact = try { normalizedIdentifier() } catch (e: IllegalArgumentException) {
                    Toast.makeText(this, e.message, Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val isPhone = selectedIsPhone()
                val name = displayName.text.toString().trim().ifBlank { "بازیکن" }
                val action = dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE)
                action.isEnabled = false
                if (!codeSent) {
                    onlineLobby.sendOtp(contact, isPhone, name) { result ->
                        runOnUiThread {
                            action.isEnabled = true
                            result.onSuccess {
                                codeSent = true
                                identifier.isEnabled = false
                                methodGroup.isEnabled = false
                                phoneChoice.isEnabled = false
                                emailChoice.isEnabled = false
                                displayName.isEnabled = false
                                otp.visibility = View.VISIBLE
                                action.text = "تأیید کد"
                                dialog.setMessage("کد تأیید ارسال شد. کد دریافتی را وارد کنید.")
                                otp.requestFocus()
                                Toast.makeText(this, "کد تأیید ارسال شد", Toast.LENGTH_SHORT).show()
                            }.onFailure {
                                Toast.makeText(this, it.message ?: "ارسال کد ناموفق بود", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                } else {
                    val token = otp.text.toString().trim()
                    if (token.length !in 4..8) {
                        action.isEnabled = true
                        Toast.makeText(this, "کد تأیید معتبر وارد کنید", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }
                    onlineLobby.verifyOtp(contact, isPhone, token) { result ->
                        runOnUiThread {
                            action.isEnabled = true
                            result.onSuccess {
                                Toast.makeText(this, "ورود موفق بود", Toast.LENGTH_SHORT).show()
                                finishAuth()
                            }.onFailure {
                                Toast.makeText(this, it.message ?: "کد تأیید نامعتبر است", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
            }
        }
        dialog.show()
    }

    private fun showCreateOnlineRoom() {
        android.app.AlertDialog.Builder(this)
            .setTitle("تعداد دست‌های مسابقه")
            .setItems(arrayOf("سه‌دست", "هفت‌دست")) { _, which ->
                val length = if (which == 0) 3 else 7
                onlineLobby.createRoom(onlineName(), length) { result ->
                    runOnUiThread {
                        result.onSuccess { room -> showOnlineRoom(room.optString("room_code")) }
                            .onFailure { Toast.makeText(this, it.message ?: "ساخت اتاق ناموفق بود", Toast.LENGTH_LONG).show() }
                    }
                }
            }
            .setNegativeButton("انصراف", null)
            .show()
    }

    private fun showJoinOnlineRoom() {
        val codeInput = EditText(this).apply {
            hint = "کد ۸ رقمی اتاق"
            setSingleLine(true)
            filters = arrayOf(android.text.InputFilter.LengthFilter(8))
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("پیوستن به اتاق")
            .setView(codeInput)
            .setPositiveButton("ورود") { _, _ ->
                val code = codeInput.text.toString().trim().uppercase()
                if (code.length != 8) {
                    Toast.makeText(this, "کد اتاق باید ۸ کاراکتر باشد", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                onlineLobby.joinRoom(onlineName(), code) { result ->
                    runOnUiThread {
                        result.onSuccess { room -> showOnlineRoom(room.optString("room_code")) }
                            .onFailure { Toast.makeText(this, it.message ?: "ورود به اتاق ناموفق بود", Toast.LENGTH_LONG).show() }
                    }
                }
            }
            .setNegativeButton("انصراف", null)
            .show()
    }

        private fun showOnlineRoom(roomCode: String) {
        activeOnlinePresence?.stop()
        activeOnlinePresence = null
        onlineLobby.lookupRoom(roomCode) { result ->
            runOnUiThread {
                result.onSuccess { room ->
                    lateinit var dialog: android.app.AlertDialog
                    fun renderRoom(snapshot: JSONObject) {
                        val players = snapshot.optJSONArray("players")
                        val occupied = mutableMapOf<Int, String>()
                        if (players != null) {
                            for (i in 0 until players.length()) {
                                val player = players.optJSONObject(i) ?: continue
                                occupied[player.optInt("seat")] = player.optString("display_name", "بازیکن")
                            }
                        }
                        val seatLabels = (0..3).joinToString("\n") { seat ->
                            val direction = arrayOf("صندلی اول", "صندلی دوم", "صندلی سوم", "صندلی چهارم")[seat]
                            val name = occupied[seat] ?: "در انتظار بازیکن"
                            "$direction: $name"
                        }
                        val playerCount = snapshot.optInt("player_count")
                        val isHost = snapshot.optBoolean("is_host")
                        val matchStarted = snapshot.optBoolean("match_started")
                        val canHostStart = isHost && playerCount == 4 && !matchStarted
                        val status = when {
                            matchStarted -> "مسابقه شروع شده است؛ می‌توانید وارد بازی شوید."
                            playerCount < 4 && isHost -> "در انتظار بازیکنان دیگر؛ شروع بازی پس از تکمیل چهار صندلی فعال می‌شود."
                            playerCount < 4 -> "در انتظار تکمیل صندلی‌ها و شروع مسابقه توسط میزبان…"
                            isHost -> "چهار بازیکن حاضرند؛ شما می‌توانید مسابقه را شروع کنید."
                            else -> "چهار صندلی پر شده‌اند؛ منتظر شروع مسابقه توسط میزبان بمانید."
                        }
                        val actionLabel = when {
                            matchStarted -> "ورود به بازی"
                            canHostStart -> "شروع مسابقه"
                            playerCount < 4 && isHost -> "در انتظار بازیکنان"
                            else -> "در انتظار شروع میزبان"
                        }
                        dialog.setMessage(
                            "کد دعوت: $roomCode\\nبازیکنان: $playerCount/4\\n\\n$seatLabels\\n\\n$status"
                        )
                        if (dialog.isShowing) {
                            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE)?.apply {
                                text = actionLabel
                                isEnabled = matchStarted || canHostStart
                            }
                        }
                    }

                    val presence = OnlinePresenceClient(
                        lobby = onlineLobby,
                        onStatus = { connectionStatus ->
                            runOnUiThread {
                                if (dialog.isShowing) dialog.setTitle("اتاق دوستانه آنلاین • $connectionStatus")
                            }
                        },
                        onPresenceChanged = {
                            onlineLobby.lookupRoom(roomCode) { latest ->
                                runOnUiThread {
                                    if (latest.isSuccess && dialog.isShowing) {
                                        latest.getOrNull()?.let { renderRoom(it) }
                                    }
                                }
                            }
                        }
                    )
                    dialog = android.app.AlertDialog.Builder(this)
                        .setTitle("اتاق دوستانه آنلاین")
                        .setMessage("")
                        .setPositiveButton("شروع / ورود به بازی") { _, _ -> openOnlineGameOrStart(room.optString("match_id"), roomCode) }
                        .setNeutralButton("کپی کد") { _, _ ->
                            val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("کد اتاق حکم", roomCode))
                            Toast.makeText(this, "کد اتاق کپی شد", Toast.LENGTH_SHORT).show()
                        }
                        .setNegativeButton("تازه‌سازی") { _, _ -> showOnlineRoom(roomCode) }
                        .create()
                    dialog.setOnDismissListener {
                        presence.stop()
                        if (activeOnlinePresence === presence) activeOnlinePresence = null
                    }
                    dialog.show()
                    renderRoom(room)
                    activeOnlinePresence = presence
                    val matchId = room.optString("match_id")
                    if (matchId.isNotBlank()) {
                        presence.start(matchId)
                    } else {
                        dialog.setTitle("اتاق دوستانه آنلاین • تازه‌سازی دستی")
                    }
                }.onFailure {
                    Toast.makeText(this, it.message ?: "دریافت اطلاعات اتاق ناموفق بود", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun openOnlineGameOrStart(matchId: String, roomCode: String) {
        if (matchId.isBlank()) {
            Toast.makeText(this, "شناسه مسابقه موجود نیست", Toast.LENGTH_LONG).show()
            return
        }
        onlineLobby.privateGame("state", matchId) { stateResult ->
            if (stateResult.isSuccess) {
                runOnUiThread { showOnlineGame(matchId, roomCode) }
            } else {
                val error = stateResult.exceptionOrNull()?.message.orEmpty()
                if (error.contains("match_not_started")) {
                    onlineLobby.privateGame(
                        action = "start",
                        matchId = matchId,
                        callback = { startResult ->
                            runOnUiThread {
                                if (startResult.isSuccess) {
                                    showOnlineGame(matchId, roomCode)
                                } else {
                                    val startError = startResult.exceptionOrNull()?.message.orEmpty()
                                    if (startError.contains("host_only")) {
                                        Toast.makeText(
                                            this,
                                            "مسابقه هنوز شروع نشده؛ منتظر شروع سازنده اتاق بمانید.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                        showOnlineRoom(roomCode)
                                    } else {
                                        Toast.makeText(
                                            this,
                                            startError.ifBlank { "شروع مسابقه ناموفق بود" },
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            }
                        },
                        commandId = onlineLobby.newGameCommandId(),
                        expectedRevision = 0L
                    )
                } else {
                    runOnUiThread {
                        Toast.makeText(this, error.ifBlank { "ورود به بازی ناموفق بود" }, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun showOnlineGame(matchId: String, roomCode: String) {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        val scroll = ScrollView(this).apply { addView(content) }
        lateinit var dialog: android.app.AlertDialog
        lateinit var poll: Runnable
        var latestState: JSONObject? = null
        var loading = false

        fun showError(message: String) {
            val friendly = when {
                message.contains("not_your_turn") -> "هنوز نوبت شما نیست."
                message.contains("must_follow_suit") -> "اگر از خال شروع‌شده کارت داری، باید همان خال را بازی کنی."
                message.contains("card_not_in_hand") -> "این کارت در دست شما نیست."
                message.contains("not_hakem_turn") -> "فقط حاکم می‌تواند حکم را انتخاب کند."
                message.contains("revision_conflict") -> "وضعیت بازی تغییر کرده؛ اطلاعات تازه دریافت شد."
                message.contains("host_only") -> "فقط سازنده اتاق می‌تواند مسابقه را شروع کند."
                else -> message.ifBlank { "ارتباط با بازی ناموفق بود." }
            }
            Toast.makeText(this, friendly, Toast.LENGTH_SHORT).show()
        }

        lateinit var renderState: (JSONObject) -> Unit

        fun loadState() {
            if (loading || !dialog.isShowing) return
            loading = true
            onlineLobby.privateGame("state", matchId) { result ->
                runOnUiThread {
                    loading = false
                    if (result.isSuccess) {
                        result.getOrNull()?.optJSONObject("state")?.let { renderState(it) }
                    } else {
                        showError(result.exceptionOrNull()?.message.orEmpty())
                    }
                }
            }
        }

        fun sendCommand(action: String, payload: JSONObject) {
            val snapshot = latestState ?: return
            if (loading) return
            loading = true
            onlineLobby.privateGame(
                action = action,
                matchId = matchId,
                callback = { result ->
                    runOnUiThread {
                        loading = false
                        if (result.isSuccess) {
                            val state = result.getOrNull()?.optJSONObject("state")
                            if (state != null) renderState(state) else loadState()
                        } else {
                            showError(result.exceptionOrNull()?.message.orEmpty())
                            loadState()
                        }
                    }
                },
                commandId = onlineLobby.newGameCommandId(),
                expectedRevision = snapshot.optLong("revision"),
                payload = payload
            )
        }

        renderState = render@{ state: JSONObject ->
            latestState = state
            content.removeAllViews()
            val seat = state.optInt("your_seat", -1)
            val turn = state.optInt("turn", -1)
            val hakim = state.optInt("hakem", -1)
            val phase = state.optString("phase")
            val handNo = state.optInt("hand_no", 1)
            val matchLength = state.optInt("match_length", 3)
            val tricks = state.optJSONArray("tricks") ?: org.json.JSONArray()
            val score = state.optJSONArray("match_score") ?: org.json.JSONArray()
            content.addView(title("مسابقه آنلاین • دست " + handNo + " از " + matchLength, 21f))
            content.addView(title("امتیاز دست: تیم ۱ " + tricks.optInt(0) + " ـ " + tricks.optInt(1) + " تیم ۲", 16f))
            content.addView(title("نتیجه مسابقه: " + score.optInt(0) + " ـ " + score.optInt(1), 16f))

            val counts = state.optJSONObject("hand_counts") ?: JSONObject()
            val seatText = (0..3).joinToString("     ") { player -> "صندلی " + (player + 1) + ": " + counts.optInt(player.toString()) }
            content.addView(title(seatText, 13f))

            if (phase == "completed") {
                val winner = state.optInt("winner_team", -1)
                content.addView(title(if (winner == 0) "تیم اول برنده مسابقه شد" else "تیم دوم برنده مسابقه شد", 22f))
                content.addView(button("بازگشت به اتاق") { dialog.dismiss(); showOnlineRoom(roomCode) })
                return@render
            }

            val trumpText = if (state.isNull("trump")) "هنوز انتخاب نشده" else state.optString("trump")
            content.addView(title("خال حکم: " + trumpText, 18f))
            val status = when {
                phase == "choose_trump" && seat == hakim -> "شما حاکم هستید؛ خال حکم را انتخاب کنید."
                phase == "choose_trump" -> "در انتظار انتخاب حکم توسط حاکم…"
                turn == seat -> "نوبت شماست؛ یک کارت انتخاب کنید."
                else -> "در انتظار نوبت بازیکن صندلی " + (turn + 1) + "…"
            }
            content.addView(title(status, 16f))

            if (phase == "choose_trump" && seat == hakim) {
                val suitsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
                listOf("♠", "♥", "♦", "♣").forEach { suit ->
                    suitsRow.addView(button(suit) {
                        sendCommand("choose_trump", JSONObject().put("trump", suit))
                    }.apply { layoutParams = LinearLayout.LayoutParams(0, dp(52), 1f).apply { setMargins(dp(3), dp(4), dp(3), dp(4)) } })
                }
                content.addView(suitsRow)
            }

            val played = state.optJSONArray("played") ?: org.json.JSONArray()
            if (played.length() > 0) {
                content.addView(title("کارت‌های روی میز", 16f))
                for (i in 0 until played.length()) {
                    val item = played.optJSONObject(i) ?: continue
                    val card = item.optJSONObject("card") ?: continue
                    content.addView(title("صندلی " + (item.optInt("seat") + 1) + ": " + card.optString("rank") + card.optString("suit"), 15f))
                }
            }

            val hand = state.optJSONArray("hand") ?: org.json.JSONArray()
            content.addView(title(if (phase == "choose_trump") "پنج کارت اول شما" else "کارت‌های شما", 17f))
            val handRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val handScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(handRow) }
            val leadSuit = state.optString("lead_suit").takeIf { it.isNotBlank() && it != "null" }
            val handHasLead = leadSuit != null && (0 until hand.length()).any { hand.optJSONObject(it)?.optString("suit") == leadSuit }
            for (i in 0 until hand.length()) {
                val item = hand.optJSONObject(i) ?: continue
                val suit = item.optString("suit")
                val rank = item.optString("rank")
                val power = item.optInt("power")
                val legal = leadSuit == null || !handHasLead || suit == leadSuit
                val cardView = MotionCardView(this, Card(suit, rank, power)).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(62), dp(92)).apply { setMargins(dp(3), dp(4), dp(3), dp(4)) }
                    isClickable = phase == "playing" && turn == seat && legal && !loading
                    alpha = if (isClickable) 1f else 0.62f
                    setOnClickListener {
                        if (phase == "playing" && turn == seat && legal) {
                            sendCommand("play_card", JSONObject().put("suit", suit).put("rank", rank))
                        } else if (!legal) {
                            Toast.makeText(this@MainActivity, "باید از خال شروع‌شده پیروی کنی", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                handRow.addView(cardView)
            }
            content.addView(handScroll)
            if (phase == "playing" && turn != seat) {
                content.addView(title("کارت‌ها تا رسیدن نوبت شما غیرفعال هستند.", 13f))
            }
        }

        dialog = android.app.AlertDialog.Builder(this)
            .setTitle("حکم ایرانی • بازی آنلاین")
            .setView(scroll)
            .setNegativeButton("بازگشت به اتاق") { _, _ -> showOnlineRoom(roomCode) }
            .create()
        dialog.setOnDismissListener { animationHandler.removeCallbacks(poll) }
        dialog.show()

        onlineLobby.privateGame("state", matchId) { result ->
            runOnUiThread {
                if (result.isSuccess) result.getOrNull()?.optJSONObject("state")?.let { renderState(it) }
                else showError(result.exceptionOrNull()?.message.orEmpty())
            }
        }

        poll = object : Runnable {
            override fun run() {
                if (dialog.isShowing) {
                    loadState()
                    animationHandler.postDelayed(this, 1800L)
                }
            }
        }
        animationHandler.postDelayed(poll, 1800L)
    }

    private fun showSinglePlayerLobby() {
        window.statusBarColor = Color.rgb(14, 5, 25)
        window.navigationBarColor = Color.rgb(14, 5, 25)
        val root = FrameLayout(this)
        root.addView(loungeBackground(), FrameLayout.LayoutParams(-1, -1))
        root.addView(View(this).apply { setBackgroundColor(Color.argb(105, 12, 3, 25)) },
            FrameLayout.LayoutParams(-1, -1))
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(12), dp(18), dp(12))
        }
        fun panel(top: Int, bottom: Int, stroke: Int = Color.rgb(226, 183, 91)) =
            android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(top, bottom)
            ).apply { cornerRadius = dp(18).toFloat(); setStroke(dp(1), stroke) }
        fun text(value: String, size: Float, color: Int = Color.WHITE) =
            TextView(this).apply {
                this.text = value
                textSize = size
                gravity = Gravity.CENTER
                setTextColor(color)
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
            }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = panel(Color.rgb(59, 27, 77), Color.rgb(24, 9, 39))
            setPadding(dp(8), dp(5), dp(8), dp(5))
        }
        header.addView(text("‹", 34f, Color.rgb(75, 38, 17)).apply {
            background = panel(Color.rgb(255, 231, 163), Color.rgb(188, 117, 34))
            setOnClickListener { showHome() }
        }, LinearLayout.LayoutParams(dp(48), dp(46)))
        header.addView(text("♠  ۰ / ۵۰۰", 15f, Color.rgb(255, 231, 174)),
            LinearLayout.LayoutParams(0, dp(44), 1f))
        header.addView(text("🪙  ۲۰۰", 15f, Color.rgb(255, 220, 130)),
            LinearLayout.LayoutParams(0, dp(44), 1f))
        page.addView(header, LinearLayout.LayoutParams(-1, dp(58)))

        val profile = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = panel(Color.rgb(105, 43, 126), Color.rgb(45, 17, 66))
            setPadding(dp(9), dp(7), dp(9), dp(7))
        }
        profile.addView(text("♔", 27f, Color.rgb(255, 220, 133)).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(Color.rgb(55, 27, 70))
                setStroke(dp(2), Color.rgb(221, 170, 82))
            }
        }, LinearLayout.LayoutParams(dp(58), dp(58)))
        val profileInfo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), 0, 0, 0)
        }
        profileInfo.addView(text(currentPlayerName(), 14f))
        profileInfo.addView(text("⭐  سطح ۱     •     🏆  ۵۰", 11f, Color.rgb(255, 222, 158)))
        profile.addView(profileInfo, LinearLayout.LayoutParams(0, -1, 1f))
        page.addView(profile, LinearLayout.LayoutParams(-1, dp(76)).apply {
            topMargin = dp(18); bottomMargin = dp(14)
        })

        val rewardCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = panel(Color.rgb(39, 18, 68), Color.rgb(19, 8, 39), Color.rgb(166, 91, 205))
            setPadding(dp(16), dp(18), dp(16), dp(16))
            elevation = dp(7).toFloat()
        }
        rewardCard.addView(text("میز تک‌نفره", 27f, Color.rgb(255, 220, 143)),
            LinearLayout.LayoutParams(-1, dp(48)))
        rewardCard.addView(text("شرط برد: ۷", 18f, Color.rgb(244, 202, 255)).apply {
            background = panel(Color.rgb(117, 52, 144), Color.rgb(61, 26, 88), Color.rgb(195, 120, 222))
            setPadding(dp(18), dp(5), dp(18), dp(5))
        }, LinearLayout.LayoutParams(dp(190), dp(42)).apply { topMargin = dp(8) })
        rewardCard.addView(text("♠       🂠       ♥\n\n🪙  🪙  🪙", 42f, Color.rgb(255, 218, 145)),
            LinearLayout.LayoutParams(-1, 0, 1f))
        rewardCard.addView(text("جوایز", 17f, Color.rgb(255, 226, 170)))
        rewardCard.addView(text("⭐  +۲۰", 25f, Color.rgb(255, 211, 64)).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.argb(90, 92, 48, 113))
                cornerRadius = dp(9).toFloat()
                setStroke(dp(1), Color.rgb(171, 105, 199))
            }
            setPadding(dp(8), dp(10), dp(8), dp(10))
        }, LinearLayout.LayoutParams(-1, dp(62)).apply { topMargin = dp(8) })
        page.addView(rewardCard, LinearLayout.LayoutParams(-1, 0, 1f).apply {
            topMargin = dp(12); bottomMargin = dp(14)
        })

        page.addView(text("در بازی تک‌نفره می‌توانید ادامه بازی را در زمان دلخواه انجام دهید؛ حریفان شما هوش مصنوعی هستند.",
            13f, Color.rgb(247, 230, 255)).apply {
            background = panel(Color.rgb(40, 19, 65), Color.rgb(24, 10, 43), Color.rgb(129, 79, 163))
            setPadding(dp(12), dp(13), dp(12), dp(13))
        }, LinearLayout.LayoutParams(-1, dp(76)))
        page.addView(text("شروع با ۵۰ 🪙", 21f, Color.rgb(73, 36, 12)).apply {
            background = panel(Color.rgb(255, 230, 151), Color.rgb(195, 119, 35))
            setOnClickListener { showRoomSetup() }
        }, LinearLayout.LayoutParams(dp(270), dp(62)).apply {
            topMargin = dp(14); bottomMargin = dp(10)
        })
        page.addView(text("بازگشت به خانه", 13f, Color.rgb(255, 220, 157)).apply {
            setOnClickListener { showHome() }
        }, LinearLayout.LayoutParams(-1, dp(38)))
        root.addView(page, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
    }

    private fun showGameSettings() {
        val prefs = getSharedPreferences("hokm_game_settings", MODE_PRIVATE)
        val speedNames = arrayOf("آرام", "معمولی", "سریع")
        val deckNames = arrayOf("کلاسیک عاجی و طلایی", "مشکی و طلایی لوکس", "سبز بانکی با حکاکی ظریف")
        val speed = prefs.getInt("animation_speed", 1).coerceIn(0, 2)
        val deck = prefs.getInt("deck_style", 0).coerceIn(0, 2)
        val music = prefs.getBoolean("music_enabled", true)
        val effects = prefs.getBoolean("match_sound_enabled", true)
        val items = arrayOf(
            "سرعت حرکت کارت‌ها: ${speedNames[speed]}",
            "موسیقی بازی: ${if (music) "روشن" else "خاموش"}",
            "صدای افکت‌ها: ${if (effects) "روشن" else "خاموش"}",
            "طرح کارت‌ها: ${deckNames[deck]}", "بازگشت"
        )
        android.app.AlertDialog.Builder(this).setTitle("تنظیمات بازی")
            .setItems(items) { dialog, which ->
                when (which) {
                    0 -> android.app.AlertDialog.Builder(this).setTitle("سرعت حرکت کارت‌ها")
                        .setSingleChoiceItems(speedNames, speed) { d, value ->
                            prefs.edit().putInt("animation_speed", value).apply(); d.dismiss(); showGameSettings()
                        }.setNegativeButton("بازگشت", null).show()
                    1 -> { prefs.edit().putBoolean("music_enabled", !music).apply(); dialog.dismiss(); showGameSettings() }
                    2 -> { prefs.edit().putBoolean("match_sound_enabled", !effects).apply(); dialog.dismiss(); showGameSettings() }
                    3 -> android.app.AlertDialog.Builder(this).setTitle("طرح دسته کارت")
                        .setSingleChoiceItems(deckNames, deck) { d, value ->
                            prefs.edit().putInt("deck_style", value).apply(); d.dismiss(); showGameSettings()
                        }.setNegativeButton("بازگشت", null).show()
                    else -> dialog.dismiss()
                }
            }.show()
    }

    private fun showDeckStylePicker() {
        val prefs = getSharedPreferences("hokm_game_settings", MODE_PRIVATE)
        val current = prefs.getInt("deck_style", 0).coerceIn(0, 2)
        val styles = arrayOf("کلاسیک عاجی و طلایی", "مشکی و طلایی لوکس", "سبز بانکی با حکاکی ظریف")
        android.app.AlertDialog.Builder(this)
            .setTitle("طرح دسته کارت")
            .setSingleChoiceItems(styles, current) { dialog, which ->
                prefs.edit().putInt("deck_style", which).apply()
                Toast.makeText(this, "طرح کارت ذخیره شد؛ در پخش بعدی اعمال می‌شود.", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }
            .setNegativeButton("بازگشت", null)
            .show()
    }

    private fun animationSpeedLabel(): String {
        return when (getSharedPreferences("hokm_game_settings", MODE_PRIVATE)
            .getInt("animation_speed", 1).coerceIn(0, 2)) {
            0 -> "آرام"
            2 -> "سریع"
            else -> "معمولی"
        }
    }

    private fun animationDuration(base: Long): Long {
        val speed = getSharedPreferences("hokm_game_settings", MODE_PRIVATE)
            .getInt("animation_speed", 1)
        val factor = when (speed) {
            0 -> 1.25f
            2 -> 0.48f
            else -> 0.82f
        }
        return (base * factor).toLong().coerceAtLeast(35L)
    }

    private val avatarPickerRequest = 701

    private fun openAvatarPicker() {
        val prefs = getSharedPreferences("hokm_player_stats", MODE_PRIVATE)
        val avatars = arrayOf("♔", "👑", "🦁", "🐯", "🦅", "🐺", "🎖️", "⚔️", "🛡️", "🌟")
        val choices = arrayOf("انتخاب عکس از گالری") + avatars
        android.app.AlertDialog.Builder(this).setTitle("انتخاب تصویر پروفایل")
            .setItems(choices) { _, which ->
                if (which == 0) {
                    val intent = android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(android.content.Intent.CATEGORY_OPENABLE)
                        type = "image/*"
                    }
                    startActivityForResult(intent, avatarPickerRequest)
                } else {
                    prefs.edit().remove("avatar_image_uri").putString("avatar_emoji", avatars[which - 1]).apply()
                    showHome()
                }
            }.show()
    }

    private fun createAvatarView(size: Int, onAvatarClick: (() -> Unit)? = null): View {
        val prefs = getSharedPreferences("hokm_player_stats", MODE_PRIVATE)
        val uri = prefs.getString("avatar_image_uri", null)
        val frame = FrameLayout(this)
        val shape = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            setColor(Color.rgb(54, 29, 66)); setStroke(dp(2), Color.rgb(225, 180, 91))
        }
        if (!uri.isNullOrBlank()) {
            val photo = ImageView(this).apply {
                setImageURI(android.net.Uri.parse(uri))
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = shape; clipToOutline = true
            }
            frame.addView(photo, FrameLayout.LayoutParams(-1, -1))
        } else {
            frame.addView(TextView(this).apply {
                text = prefs.getString("avatar_emoji", "♔") ?: "♔"
                textSize = size * .48f; gravity = Gravity.CENTER
                setTextColor(Color.rgb(255, 218, 130)); background = shape
            }, FrameLayout.LayoutParams(-1, -1))
        }
        frame.setOnClickListener { (onAvatarClick ?: { showPlayerProfile() }).invoke() }
        frame.contentDescription = "نمایش پروفایل و آمار بازیکن"
        return frame
    }

    @Deprecated("Deprecated in Android API; retained for document-picker compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == avatarPickerRequest && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) { }
            getSharedPreferences("hokm_player_stats", MODE_PRIVATE).edit()
                .putString("avatar_image_uri", uri.toString()).apply()
            showHome()
        }
    }

    private fun showPlayerProfile() {
        val prefs = getSharedPreferences("hokm_player_stats", MODE_PRIVATE)
        val played = prefs.getInt("matches_played", 0)
        val wins = prefs.getInt("matches_won", 0)
        val losses = prefs.getInt("matches_lost", 0)
        val handsWon = prefs.getInt("hands_won", 0)
        val handsLost = prefs.getInt("hands_lost", 0)
        val winRate = if (played == 0) 0 else wins * 100 / played
        val levelNames = arrayOf("مبتدی", "حرفه‌ای", "استاد", "قهرمانان")
        val level = prefs.getInt("player_level", selectedStage).coerceIn(0, 3)
        val score = prefs.getInt("score", 0)
        val coins = prefs.getInt("coins", 200)
        val championships = prefs.getInt("championships_won", 0)
        val finals = prefs.getInt("championship_finals", 0)
        val bestStreak = prefs.getInt("best_win_streak", 0)
        val nameInput = EditText(this).apply {
            setSingleLine(true); hint = "نام نمایشی شما"
            setText(prefs.getString("player_name", "بازیکن")); textSize = 17f
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(8))
        }
        val avatar = createAvatarView(dp(82)) { openAvatarPicker() }
        content.addView(avatar, LinearLayout.LayoutParams(dp(82), dp(82)).apply {
            gravity = Gravity.CENTER; bottomMargin = dp(8)
        })
        content.addView(TextView(this).apply {
            text = prefs.getString("player_name", "بازیکن") ?: "بازیکن"
            textSize = 19f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(255, 218, 132))
        }, LinearLayout.LayoutParams(-1, dp(34)))
        content.addView(TextView(this).apply {
            text = "سطح بازیکن: ${levelNames[level]}     امتیاز کل: $score"
            textSize = 15f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(255, 231, 190))
        }, LinearLayout.LayoutParams(-1, dp(38)))
        fun statLine(label: String, value: String) {
            content.addView(TextView(this).apply {
                text = "$label    $value"
                textSize = 15f; gravity = Gravity.CENTER
                setTextColor(Color.rgb(255, 238, 210))
                setPadding(dp(6), dp(7), dp(6), dp(7))
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(Color.argb(75, 110, 75, 120))
                    cornerRadius = dp(9).toFloat()
                    setStroke(dp(1), Color.rgb(115, 82, 133))
                }
            }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(5) })
        }
        statLine("مسابقات انجام‌شده", played.toString())
        statLine("برد / باخت", "$wins / $losses")
        statLine("درصد برد مسابقات", "$winRate٪")
        statLine("دست‌های برده / باخته", "$handsWon / $handsLost")
        statLine("سکه", "🪙 $coins")
        statLine("امتیاز", "⭐ $score")
        statLine("قهرمانی‌های ثبت‌شده", "🏆 $championships")
        statLine("حضور در فینال قهرمانی", finals.toString())
        statLine("بهترین برد پیاپی", bestStreak.toString())
        content.addView(TextView(this).apply {
            text = "برای تغییر عکس پروفایل، روی آواتار بزنید."
            textSize = 12f; gravity = Gravity.CENTER
            setTextColor(Color.LTGRAY); setPadding(0, dp(5), 0, dp(8))
        })
        content.addView(nameInput)
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(content) }
        android.app.AlertDialog.Builder(this).setTitle("پروفایل و کارنامه بازیکن")
            .setView(scroll)
            .setPositiveButton("ذخیره نام") { _, _ ->
                val entered = nameInput.text.toString().trim()
                if (entered.isNotEmpty()) prefs.edit().putString("player_name", entered.take(24)).apply()
                showHome()
            }
            .setNegativeButton("بستن", null)
            .show()
    }

    private fun currentPlayerName(): String {
        return getSharedPreferences("hokm_player_stats", MODE_PRIVATE)
            .getString("player_name", "بازیکن")?.trim()?.takeIf { it.isNotEmpty() } ?: "بازیکن"
    }

    private fun playerStatsSummary(): String {
        val prefs = getSharedPreferences("hokm_player_stats", MODE_PRIVATE)
        val played = prefs.getInt("matches_played", 0)
        val wins = prefs.getInt("matches_won", 0)
        val losses = prefs.getInt("matches_lost", 0)
        val handsWon = prefs.getInt("hands_won", 0)
        val handsLost = prefs.getInt("hands_lost", 0)
        val playerName = prefs.getString("player_name", "بازیکن") ?: "بازیکن"
        val winRate = if (played == 0) 0 else (wins * 100 / played)
        return "$playerName  •  مسابقه: $played  •  برد: $wins  •  باخت: $losses  •  دست‌های برده: $handsWon  •  دست‌های باخته: $handsLost  •  درصد برد: $winRate٪"
    }

    private fun saveMatchResult(won: Boolean, handsWon: Int, handsLost: Int) {
        require(handsWon >= 0 && handsLost >= 0 && (handsWon + handsLost == 3 || handsWon + handsLost == 7))
        val prefs = getSharedPreferences("hokm_player_stats", MODE_PRIVATE)
        val editor = prefs.edit()
        editor.putInt("matches_played", prefs.getInt("matches_played", 0) + 1)
        val key = if (won) "matches_won" else "matches_lost"
        editor.putInt(key, prefs.getInt(key, 0) + 1)
        editor.putInt("hands_won", prefs.getInt("hands_won", 0) + handsWon)
        editor.putInt("hands_lost", prefs.getInt("hands_lost", 0) + handsLost)
        editor.apply()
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

    private var selectedStage = 0

    private fun showSetup() {
        window.statusBarColor = Color.rgb(14, 5, 25)
        window.navigationBarColor = Color.rgb(14, 5, 25)
        val density = resources.displayMetrics.density
        val screenWidth = resources.displayMetrics.widthPixels
        val cardWidth = (screenWidth * .70f).toInt()
        val root = FrameLayout(this)
        root.addView(loungeBackground(), FrameLayout.LayoutParams(-1, -1))
        root.addView(View(this).apply {
            setBackgroundColor(Color.argb(135, 10, 3, 24))
        }, FrameLayout.LayoutParams(-1, -1))
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(8))
        }
        fun panelBackground(top: Int, bottom: Int, stroke: Int = Color.rgb(224, 179, 91)) =
            android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(top, bottom)
            ).apply { cornerRadius = dp(13).toFloat(); setStroke(dp(1), stroke) }
        fun txt(value: String, size: Float, color: Int = Color.WHITE) = TextView(this).apply {
            text = value; textSize = size; gravity = Gravity.CENTER; setTextColor(color)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = panelBackground(Color.rgb(59, 27, 73), Color.rgb(25, 10, 38))
            setPadding(dp(8), dp(5), dp(8), dp(5))
        }
        header.addView(txt("‹", 38f, Color.rgb(255, 220, 140)).apply {
            background = panelBackground(Color.rgb(255, 226, 151), Color.rgb(189, 119, 36))
            setTextColor(Color.rgb(75, 38, 17))
            setOnClickListener { showHome() }
        }, LinearLayout.LayoutParams(dp(48), dp(46)))
        header.addView(txt("♠  ۰ / ۵۰۰", 16f, Color.rgb(255, 237, 199)),
            LinearLayout.LayoutParams(0, dp(42), 1f))
        header.addView(txt("🪙  ۲۰۰", 16f, Color.rgb(255, 224, 145)),
            LinearLayout.LayoutParams(0, dp(42), 1f))
        page.addView(header, LinearLayout.LayoutParams(-1, dp(58)))

        val profile = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = panelBackground(Color.rgb(104, 39, 121), Color.rgb(52, 17, 72))
            setPadding(dp(10), dp(7), dp(10), dp(7))
        }
        profile.addView(txt("♔", 27f, Color.rgb(255, 218, 132)).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(Color.rgb(68, 34, 79)); setStroke(dp(2), Color.rgb(213, 160, 76))
            }
        }, LinearLayout.LayoutParams(dp(58), dp(58)))
        val profileText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), 0, 0, 0)
        }
        profileText.addView(txt(currentPlayerName(), 15f))
        profileText.addView(txt("★  سطح ۱     •     🏆  ۵۰", 11f, Color.rgb(255, 225, 160)))
        profile.addView(profileText, LinearLayout.LayoutParams(0, -1, 1f))
        page.addView(profile, LinearLayout.LayoutParams(-1, dp(76)).apply {
            topMargin = dp(15); bottomMargin = dp(8)
        })

        var stageButton: TextView? = null
        val carousel = object : HorizontalScrollView(this) {
            var stageChange: ((Int) -> Unit)? = null
            override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
                super.onScrollChanged(l, t, oldl, oldt)
                stageChange?.invoke((l / (cardWidth + dp(14))).coerceIn(0, 3))
            }
        }.apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val track = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((screenWidth * .15f).toInt(), dp(12), (screenWidth * .15f).toInt(), dp(12))
        }
        val stageNames = arrayOf("مبتدی", "حرفه‌ای", "استاد", "قهرمانان")
        fun stageCard(index: Int): LinearLayout {
            val unlocked = true
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(14), dp(14), dp(14), dp(12))
                background = if (unlocked)
                    panelBackground(Color.rgb(49, 18, 75), Color.rgb(22, 8, 39), Color.rgb(175, 83, 207))
                else panelBackground(Color.rgb(38, 37, 43), Color.rgb(13, 14, 18), Color.rgb(100, 96, 106))
                elevation = dp(8).toFloat()
                isClickable = true
                setOnClickListener {
                    selectedStage = index
                    showSetup()
                }
            }
            card.addView(txt(stageNames[index], 25f, Color.rgb(255, 216, 139)),
                LinearLayout.LayoutParams(-1, dp(44)))
            card.addView(txt(when(index) { 0 -> "شروع آسان"; 1 -> "رقابت حرفه‌ای"; 2 -> "چالش استاد"; else -> "تالار قهرمانان" }, 17f,
                Color.rgb(244, 202, 255)).apply {
                background = panelBackground(
                    if (unlocked) Color.rgb(126, 53, 147) else Color.rgb(77, 74, 81),
                    if (unlocked) Color.rgb(65, 29, 90) else Color.rgb(39, 39, 43),
                    if (unlocked) Color.rgb(196, 120, 222) else Color.GRAY)
            }, LinearLayout.LayoutParams(dp(190), dp(42)).apply { topMargin = dp(4) })

            val art = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
            }
            val cards = txt(if (unlocked) "🂠  🂠  🂠" else "🂠  🂠  🂠", 48f,
                if (unlocked) Color.rgb(255, 231, 183) else Color.GRAY)
            art.addView(cards, FrameLayout.LayoutParams(-1, dp(105), Gravity.TOP or Gravity.CENTER_HORIZONTAL))
            art.addView(txt(if (unlocked) "🏆" else "🔒", 76f,
                if (unlocked) Color.rgb(230, 171, 83) else Color.LTGRAY),
                FrameLayout.LayoutParams(-1, dp(125), Gravity.CENTER))
            if (!unlocked) {
                art.addView(txt("⭐  سطح لازم: ۳", 16f, Color.rgb(255, 222, 150)).apply {
                    background = panelBackground(Color.rgb(76, 43, 87), Color.rgb(37, 24, 48), Color.GRAY)
                }, FrameLayout.LayoutParams(-1, dp(44), Gravity.BOTTOM))
            }
            card.addView(art)
            card.addView(txt("جوایز", 17f, Color.rgb(255, 222, 163)))
            val rewards = if (unlocked) "🪙 +۱۵۰       ⭐ +۵۰\n♠ +۱۰۰"
                else "🏆 +۱۰        🪙 +۴۰۰\n⭐ +۷۰        ♠ +۱۵۰"
            card.addView(txt(rewards, 19f,
                if (unlocked) Color.rgb(255, 230, 174) else Color.LTGRAY).apply {
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(if (unlocked) Color.argb(110, 75, 34, 91) else Color.argb(100, 50, 50, 55))
                    cornerRadius = dp(8).toFloat()
                    setStroke(dp(1), if (unlocked) Color.rgb(177, 111, 201) else Color.GRAY)
                }
                setPadding(dp(5), dp(8), dp(5), dp(8))
            }, LinearLayout.LayoutParams(-1, dp(86)).apply { topMargin = dp(10) })
            return card
        }
        for (index in 0..3) {
            val card = stageCard(index)
            val lp = LinearLayout.LayoutParams(cardWidth, dp(430))
            lp.setMargins(dp(7), 0, dp(7), 0)
            track.addView(card, lp)
        }
        carousel.addView(track)
        page.addView(carousel, LinearLayout.LayoutParams(-1, 0, 1f))
        carousel.post {
            val offset = selectedStage * (cardWidth + dp(14))
            carousel.smoothScrollTo(offset, 0)
        }

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
        }
        controls.addView(txt("❮", 30f, Color.rgb(255, 224, 143)).apply {
            setOnClickListener { carousel.smoothScrollBy(-cardWidth, 0) }
        }, LinearLayout.LayoutParams(dp(55), dp(52)))
        controls.addView(txt(stageNames[selectedStage.coerceIn(0, 3)], 14f,
            Color.rgb(245, 220, 255)), LinearLayout.LayoutParams(0, dp(52), 1f))
        controls.addView(txt("❯", 30f, Color.rgb(255, 224, 143)).apply {
            setOnClickListener { carousel.smoothScrollBy(cardWidth, 0) }
        }, LinearLayout.LayoutParams(dp(55), dp(52)))
        page.addView(controls)

        val startButton = TextView(this).apply {
            text = "شروع مسابقه"
            textSize = 19f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(75, 39, 15))
            background = panelBackground(Color.rgb(255, 231, 160), Color.rgb(202, 132, 43))
            setOnClickListener { showRoomSetup() }
        }
        stageButton = startButton
        carousel.stageChange = { index ->
            if (selectedStage != index) {
                selectedStage = index
                stageButton?.apply {
                    text = "شروع مسابقه"
                    setTextColor(Color.rgb(75, 39, 15))
                    background = panelBackground(Color.rgb(255, 231, 160), Color.rgb(202, 132, 43))
                }
            }
        }
        page.addView(startButton, LinearLayout.LayoutParams(dp(280), dp(62)).apply {
            gravity = Gravity.CENTER; topMargin = dp(8); bottomMargin = dp(8)
        })

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = panelBackground(Color.rgb(57, 25, 73), Color.rgb(24, 10, 38))
            setPadding(dp(5), dp(5), dp(5), dp(5))
        }
        fun nav(text: String, action: () -> Unit) {
            bottom.addView(txt(text, 12f, Color.rgb(238, 207, 151)).apply {
                setOnClickListener { action() }
            }, LinearLayout.LayoutParams(0, dp(54), 1f))
        }
        nav("🛒\nفروشگاه") { Toast.makeText(this, "فروشگاه به‌زودی فعال می‌شود.", Toast.LENGTH_SHORT).show() }
        nav("♠\nخانه") { showHome() }
        nav("♟♟\nبازی دوستانه") { showRoomSetup() }
        page.addView(bottom, LinearLayout.LayoutParams(-1, dp(66)))
        root.addView(page, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
    }

    private fun showRoomSetup() {
        // Keep the currently selected 3D room live behind the room picker.
        val root = FrameLayout(this)
        root.addView(createIranianRoomSurface(this, roomStyle), FrameLayout.LayoutParams(-1, -1))
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(12), dp(14), dp(12), dp(10))
            setBackgroundColor(Color.TRANSPARENT)
        }
        page.addView(title("انتخاب فضای بازی", 23f))
        page.addView(title("با لمس هر اتاق، محیط سه‌بعدی همان اتاق فعال می‌شود", 14f))
        val roomChoices = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val roomScroll = android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            addView(roomChoices, FrameLayout.LayoutParams(-2, -1))
        }
        for (style in 0..9) {
            val preview = RoomPreviewView(this, style, roomStyle == style) {
                roomStyle = style
                getSharedPreferences("hokm_game_settings", MODE_PRIVATE).edit().putInt("room_style", style).apply()
                showRoomSetup()
            }
            // A fixed width is essential: weighted zero-width children inside a
            // horizontal scroller were measured as zero and could not be selected.
            val lp = LinearLayout.LayoutParams(dp(176), dp(190))
            lp.setMargins(dp(6), dp(8), dp(6), dp(12))
            roomChoices.addView(preview, lp)
        }
        page.addView(roomScroll, LinearLayout.LayoutParams(-1, dp(204)))
        val selectedNames = arrayOf("قهوه‌خانه سنتی", "شاه‌نشین قاجاری", "حیاط خانه قدیمی", "بازار ایرانی", "کاروانسرای کویری", "خانه روستایی", "باغ ایرانی", "خانه جنوبی", "خانه خشتی", "کلبه شمالی")
        page.addView(title("اتاق فعال: " + selectedNames[roomStyle.coerceIn(0, 9)], 17f))
        val selectedDeck = getSharedPreferences("hokm_game_settings", MODE_PRIVATE).getInt("deck_style", 0).coerceIn(0, 2)
        val deckNames = arrayOf("کلاسیک عاجی و طلایی", "مشکی و طلایی لوکس", "سبز حکاکی‌شده")
        page.addView(title("طرح کارت انتخاب‌شده: ${deckNames[selectedDeck]}", 15f))
        page.addView(button("تغییر طرح کارت‌ها") { showDeckStylePicker(); showRoomSetup() })
        page.addView(title("انتخاب مسابقه حکم", 25f))
        page.addView(button("مسابقه سه‌دست") { matchRounds = 3; handNumber = 1; hakim = 0; tricks = IntArray(2); matchScore = IntArray(2); handHistory.clear(); chooseTrump() })
        page.addView(button("مسابقه هفت‌دست") { matchRounds = 7; handNumber = 1; hakim = 0; tricks = IntArray(2); matchScore = IntArray(2); handHistory.clear(); chooseTrump() })
        page.addView(button("بازگشت به مراحل") { showSetup() })
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(Color.TRANSPARENT)
            addView(page)
        }
        root.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
    }

    private fun chooseTrump() {
        prepareDeal()
        animateDeal(20, "پخش پنج کارت اول برای انتخاب حکم") {
            if (hakim != 0) {
                trump = chooseAiTrump(hakim)
                completeDeal()
                return@animateDeal
            }
            val roomRoot = FrameLayout(this).apply { setBackgroundColor(Color.TRANSPARENT) }
            roomRoot.addView(createIranianRoomSurface(this, roomStyle), FrameLayout.LayoutParams(-1, -1))
            val instructions = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(12), dp(18), dp(12), dp(150))
            }
            instructions.addView(title("شما حاکم هستید", 24f))
            instructions.addView(title("خال حکم را با توجه به پنج کارت خود انتخاب کنید", 16f))
            val suitButtons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
            suits.forEach { suit ->
                suitButtons.addView(button(suit) { trump = suit; completeDeal() }.apply {
                    textSize = 24f; minHeight = dp(52); minimumHeight = dp(52)
                    layoutParams = LinearLayout.LayoutParams(0, dp(54), 1f).apply {
                        setMargins(dp(4), dp(8), dp(4), dp(8))
                    }
                })
            }
            instructions.addView(suitButtons)
            roomRoot.addView(instructions, FrameLayout.LayoutParams(-1, -1))
            val fan = FrameLayout(this)
            hands[0].forEachIndexed { index, card ->
                val cardView = MotionCardView(this, card).apply { elevation = dp(10).toFloat() }
                fan.addView(cardView, FrameLayout.LayoutParams(dp(76), dp(112), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
                val center = (hands[0].size - 1) / 2f
                cardView.translationX = (index - center) * dp(34).toFloat()
                cardView.translationY = -(kotlin.math.abs(index - center) * dp(5)).toFloat()
                cardView.rotation = (index - center) * 7f
            }
            roomRoot.addView(fan, FrameLayout.LayoutParams(-1, dp(145), Gravity.BOTTOM))
            setContentView(roomRoot)
        }
    }

    private fun animateDeal(cardCount: Int, caption: String, onComplete: () -> Unit) {
        val frame = FrameLayout(this).apply { setBackgroundColor(Color.TRANSPARENT) }
        frame.addView(createIranianRoomSurface(this, roomStyle), FrameLayout.LayoutParams(-1, -1))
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
            var nextCard = 0
            val dealtPerSeat = IntArray(4)
            var completed = false

            // Deal strictly one card at a time. Never start a second animation while
            // the previous card is still travelling; this prevents card pile jitter.
            fun dealNextCard() {
                if (completed || isFinishing) return
                if (nextCard >= cardCount) {
                    completed = true
                    animationHandler.postDelayed({
                        seatViews.forEachIndexed { seatIndex, seat ->
                            val handIndex = when (seatIndex) { 0 -> 2; 1 -> 1; 2 -> 0; else -> 3 }
                            val count = if (seatIndex == 2) hands[0].size else hands[handIndex].size
                            seat.text = seats[seatIndex] + " · " + count + " کارت"
                        }
                        onComplete()
                    }, animationDuration(180L))
                    return
                }

                val index = nextCard++
                val recipient = (hakim + index) % 4
                val seatCardIndex = dealtPerSeat[recipient]++
                val cardBack = MotionCardBackView(this).apply {
                    elevation = dp(8).toFloat()
                    alpha = 0.96f
                    scaleX = 0.82f
                    scaleY = 0.82f
                }
                frame.addView(cardBack, FrameLayout.LayoutParams(dp(52), dp(76), Gravity.CENTER))
                // Center each hand using its actual size: the opening deal has five
                // cards per seat, while the second animation has eight. A fixed
                // 3.5-card origin shifted the five-card fan to one side.
                val cardsPerSeat = (cardCount + 3) / 4
                val centeredIndex = seatCardIndex - (cardsPerSeat - 1) / 2f
                // Horizontal seats use nearly card-width spacing; side seats use a
                // tighter vertical fan so all cards stay inside the visible table.
                // Compact overlap: each dealt card lands on the previous one, forming a neat pile.
                val horizontalStep = minOf(dp(7).toFloat(), width / (cardsPerSeat + 1).toFloat())
                val verticalStep = minOf(dp(7).toFloat(), height / (cardsPerSeat + 1).toFloat())
                val horizontalFan = centeredIndex * horizontalStep
                val verticalFan = centeredIndex * verticalStep
                val dx = when (recipient) {
                    1 -> width * 0.30f
                    3 -> -width * 0.30f
                    else -> horizontalFan
                }
                val dy = when (recipient) {
                    0 -> -height * 0.27f
                    2 -> height * 0.27f
                    1 -> verticalFan
                    else -> -verticalFan
                }
                cardBack.animate()
                    .translationX(dx).translationY(dy)
                    .rotation((if (recipient % 2 == 0) 3f else -3f) + centeredIndex * 0.35f)
                    .scaleX(0.72f).scaleY(0.72f)
                    .setDuration(animationDuration(90L))
                    .withEndAction {
                        animationHandler.postDelayed({ dealNextCard() }, animationDuration(8L))
                    }
                    .start()
            }
            dealNextCard()
        }
    }

    private fun prepareDeal() {
        aiMemory.reset()
        hands.forEach { it.clear() }
        val deck = DeckRules.createDeck(suits, ranks).shuffled()
        val openingDeal = DealRules.distribute(deck.take(20), hakim)
        openingDeal.forEachIndexed { player, cards -> hands[player].addAll(cards) }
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
        val finalDeal = DealRules.distribute(remainingDeck, hakim)
        finalDeal.forEachIndexed { player, cards -> hands[player].addAll(cards) }
        remainingDeck.clear()
        hands.forEach { it.sortWith(compareBy<Card>({ suits.indexOf(it.suit) }, { it.power })) }
        played.clear()
        leadSuit = ""
        turn = hakim
        statusText = "خال حکم: " + trump
        animateDeal(32, "پخش کارت‌های باقی‌مانده") {
            renderTable()
            if (turn != 0) requestAiTurn(turn)
        }
    }

    private fun legalCards(player: Int): List<Card> {
        val hand = hands[player]
        val legalIndices = TrickRules.legalCardIndices(hand.map { it.suit }, leadSuit.takeIf { played.isNotEmpty() })
        return legalIndices.map { hand[it] }
    }

    private fun playCard(player: Int, card: Card) {
        if (player != turn || card !in legalCards(player)) return
        hands[player].remove(card)
        if (played.isEmpty()) leadSuit = card.suit
        played.add(player to card)
        aiMemory.observe(card)
        turn = (turn + 1) % 4
        // Refresh the table immediately so the removed card disappears from the
        // player's hand before its flight animation begins. This also updates the
        // active-turn indicator while opponents are taking their turns.
        window.decorView.invalidate()
        animatePlayedCard(player, card) {
            if (played.size < 4) {
                if (turn != 0) {
                    requestAiTurn(turn)
                } else renderTable()
                return@animatePlayedCard
            }
            val winner = trickWinner()
            val completedTrick = played.toList()
            if (winner == 0 || winner == 2) tricks[0]++ else tricks[1]++
            // Keep the table clear: no winner announcement overlay/toast in the center.
            statusText = ""
            animateTrickCollection(completedTrick, winner) {
                played.clear()
                leadSuit = ""
                turn = winner
                if (hands.all { it.isEmpty() }) {
                    renderTable()
                    finishHand()
                } else {
                    renderTable()
                    if (turn != 0) requestAiTurn(turn)
                }
            }
        }
    }

    private val playedCardViews = mutableListOf<View>()

    private fun animatePlayedCard(player: Int, card: Card, onComplete: () -> Unit) {
        val root = window.decorView as? ViewGroup
        if (root == null || root.width == 0 || root.height == 0) { onComplete(); return }
        val cardView = MotionCardView(this, card)
        root.addView(cardView, FrameLayout.LayoutParams(dp(64), dp(92), Gravity.CENTER))
        playedCardViews.add(cardView)
        // Capture the slot synchronously. Reading the list size inside post{}
        // lets several queued callbacks observe the same final size and overlap.
        val position = playedCardViews.lastIndex
        cardView.post {
            // Player 0 is seated at the bottom; player 2 is opposite at the top.
            val startX = when (player) { 1 -> root.width*.34f; 3 -> -root.width*.34f; else -> 0f }
            val startY = when (player) { 0 -> root.height*.28f; 2 -> -root.height*.28f; else -> 0f }
            // Use a compact 2x2 landing grid instead of stacking four cards
            // almost on the same pixel. The slots remain centered on the table.
            val offsets = arrayOf(
                -dp(37).toFloat() to -dp(51).toFloat(),
                dp(37).toFloat() to -dp(51).toFloat(),
                -dp(37).toFloat() to dp(51).toFloat(),
                dp(37).toFloat() to dp(51).toFloat()
            )
            val target = offsets[position.coerceIn(0, 3)]
            cardView.translationX = startX
            cardView.translationY = startY
            cardView.scaleX = .78f
            cardView.scaleY = .78f
            cardView.elevation = dp(12 + position).toFloat()
            val startRotation = if (player % 2 == 0) 3f else -3f
            cardView.rotation = startRotation
            android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
                duration = animationDuration(760L)
                interpolator = android.view.animation.AccelerateDecelerateInterpolator()
                addUpdateListener { animator ->
                    val t = animator.animatedValue as Float
                    val arc = -kotlin.math.sin(Math.PI * t).toFloat() * dp(24)
                    cardView.translationX = startX + (target.first - startX) * t
                    cardView.translationY = startY + (target.second - startY) * t + arc
                    cardView.scaleX = .78f + .22f * t
                    cardView.scaleY = .78f + .22f * t
                    cardView.rotation = startRotation * (1f - t) + (if (player % 2 == 0) -3f else 3f) * t
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) { onComplete() }
                })
                start()
            }
        }
    }

    private fun animateTrickCollection(cards: List<Pair<Int, Card>>, winner: Int, onComplete: () -> Unit) {
        val root = window.decorView as? ViewGroup
        if (root == null || playedCardViews.size != 4) { playedCardViews.clear(); onComplete(); return }
        val targetX = when(winner) { 1 -> root.width*.34f; 3 -> -root.width*.34f; else -> 0f }
        // Collect the trick toward the actual winner's seat.
        val targetY = when(winner) { 0 -> root.height*.28f; 2 -> -root.height*.28f; else -> 0f }
        val cards = playedCardViews.toList()
        if (cards.isEmpty()) { onComplete(); return }
        var finished = 0
        cards.forEachIndexed { index, view ->
            val startX = view.translationX
            val startY = view.translationY
            val startRotation = view.rotation
            android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
                duration = animationDuration(650L)
                startDelay = index * animationDuration(35L)
                interpolator = android.view.animation.LinearInterpolator()
                addUpdateListener { animator ->
                    val t = animator.animatedValue as Float
                    val arc = -kotlin.math.sin(Math.PI * t).toFloat() * dp(34)
                    view.translationX = startX + (targetX - startX) * t
                    view.translationY = startY + (targetY - startY) * t + arc
                    view.rotation = startRotation * (1f - t) + (if (winner % 2 == 0) -8f else 8f) * t
                    val scale = 1f - .45f * t
                    view.scaleX = scale
                    view.scaleY = scale
                    view.alpha = 1f - t
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        root.removeView(view)
                        finished++
                        if (finished == cards.size) {
                            playedCardViews.clear()
                            onComplete()
                        }
                    }
                })
                start()
            }
        }
    }

    private fun requestAiTurn(player: Int) {
        if (player == 0 || player != turn || aiTurnPending) return
        val legal = legalCards(player)
        if (legal.isEmpty()) return

        // Offline-first AI: opponents can play without an API key, network, or external model.
        // The deterministic game rules remain authoritative; only strategy is selected here.
        aiTurnPending = true
        val chosen = chooseAiCard(player)
        animationHandler.postDelayed({
            aiTurnPending = false
            if (player != turn || player == 0) return@postDelayed
            val stillLegal = legalCards(player).firstOrNull { it == chosen }
                ?: legalCards(player).firstOrNull()
                ?: return@postDelayed
            playCard(player, stillLegal)
        }, 600L)
    }

    private fun chooseAiCard(player: Int): Card {
        val choices = legalCards(player)
        if (played.isEmpty()) {
            val nonTrump = choices.filter { it.suit != trump }
            val candidates = nonTrump.ifEmpty { choices }
            val preferredSuit = candidates.groupBy { it.suit }
                .maxByOrNull { (suit, _) -> aiMemory.leadScore(suit, candidates) }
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
        0 -> getSharedPreferences("hokm_player_stats", MODE_PRIVATE)
            .getString("player_name", "شما")?.takeIf { it.isNotBlank() } ?: "شما"
        1 -> "حریف راست"
        2 -> "هم‌تیمی"
        else -> "حریف چپ"
    }

    private fun finishHand() {
        val handWinner = HandRules.winningTeam(tricks[0], tricks[1])
        matchScore[handWinner]++
        val handTrump = trump
        val handHakim = playerName(hakim)
        val kotLabel = if (tricks[0] == 13 || tricks[1] == 13) " · کوت" else ""
        handHistory.add("دست " + handNumber + " · حکم " + handTrump + " · حاکم " + handHakim +
            " · نتیجه " + tricks[0] + " - " + tricks[1] + kotLabel)
        hakim = HandRules.nextHakem(hakim, handWinner)
        val isKot = HandRules.isKot(tricks[0], tricks[1])
        val message = if (handWinner == 0) {
            if (isKot) "کوت! تیم شما هر ۱۳ تریک را برد!" else "تیم شما این دست را برد!"
        } else {
            if (isKot) "کوت! تیم حریف هر ۱۳ تریک را برد." else "تیم حریف این دست را برد."
        }
        Toast.makeText(this, message + " نتیجه دست: " + tricks[0] + " به " + tricks[1], Toast.LENGTH_LONG).show()
        val page = base()
        page.addView(title("گزارش پایان دست " + handNumber, 26f))
        page.addView(title(message, 23f))
        page.addView(title("تریک‌های این دست", 17f))
        page.addView(title("تیم شما: " + tricks[0] + "     |     تیم حریف: " + tricks[1], 20f))
        page.addView(title("امتیاز مسابقه", 17f))
        page.addView(title("تیم شما  " + matchScore[0] + "   —   " + matchScore[1] + "  تیم حریف", 20f))
        page.addView(title("حاکم دست بعد: " + playerName(hakim), 17f))
        if (handNumber >= matchRounds) {
            val matchWinner = HandRules.matchWinner(matchScore[0], matchScore[1])
            val finalMessage = if (matchWinner == 0) "تیم شما قهرمان مسابقه شد!" else "تیم حریف برنده مسابقه شد."
            saveMatchResult(matchWinner == 0, matchScore[0], matchScore[1])
            page.addView(title("پایان مسابقه", 26f))
            page.addView(title(finalMessage, 22f))
            page.addView(title("تاریخچه دست‌ها", 17f))
            page.addView(title(handHistory.joinToString("\n"), 14f))
            page.addView(button("مسابقه جدید") { showSetup() })
        } else {
            handNumber++
            tricks = IntArray(2)
            page.addView(title("مرحله بعد: دست " + handNumber + " از " + matchRounds, 17f))
            page.addView(button("شروع دست بعدی") { chooseTrump() })
        }
        setContentView(page)
    }


    private inner class TraditionalRoomTable(private val use3dRoom: Boolean = false) : View(this@MainActivity) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val bounds = mutableListOf<Pair<RectF, Card>>()
        private var selectedCard: Card? = null
        private val ivory = Color.rgb(250, 239, 215)
        private val gold = Color.rgb(190, 139, 66)

        private fun label(c: Canvas, value: String, x: Float, y: Float, size: Float, color: Int) {
            p.color = color
            p.textSize = size
            p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            p.textAlign = Paint.Align.CENTER
            c.drawText(value, x, y, p)
        }

        override fun onDraw(c: Canvas) {
            super.onDraw(c)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            if (!use3dRoom) {
            val top = if (roomStyle == 0) Color.rgb(177,119,72) else Color.rgb(151,103,70)
            val bottom = if (roomStyle == 0) Color.rgb(91,52,35) else Color.rgb(105,61,43)
            p.shader = android.graphics.LinearGradient(0f,0f,0f,h,top,bottom,android.graphics.Shader.TileMode.CLAMP)
            c.drawRect(0f,0f,w,h,p)
            p.shader = null

            // Plastered and brick-pattern walls of the two traditional Iranian rooms.
            p.style = Paint.Style.STROKE
            p.strokeWidth = 2f
            p.color = Color.argb(65,40,22,14)
            for (i in 1..2) c.drawLine(w*i/3f,0f,w*i/3f,h*.43f,p)
            for (i in 1..3) c.drawLine(0f,h*i/8f,w,h*i/8f,p)
            p.style = Paint.Style.FILL

            // Stained-glass side windows inspired by traditional Iranian rooms.
            for (side in 0..1) {
                val wx = if (side == 0) w*.045f else w*.845f
                val window = RectF(wx,h*.055f,wx+w*.11f,h*.34f)
                p.color = Color.rgb(67,39,30)
                c.drawRoundRect(window,w*.045f,w*.045f,p)
                p.style = Paint.Style.STROKE
                p.strokeWidth = w*.008f
                p.color = gold
                c.drawRoundRect(window,w*.045f,w*.045f,p)
                p.style = Paint.Style.FILL
                val glassColors = intArrayOf(Color.rgb(48,105,104),Color.rgb(178,111,55),Color.rgb(117,57,65),Color.rgb(219,180,105))
                for (row in 0..3) for (col in 0..1) {
                    val cell = RectF(window.left+w*(.012f+col*.049f),window.top+h*(.018f+row*.064f),
                        window.left+w*(.047f+col*.049f),window.top+h*(.060f+row*.064f))
                    p.color = glassColors[(row+col+side)%glassColors.size]
                    c.drawRoundRect(cell,w*.008f,w*.008f,p)
                }
                p.color = gold
                p.strokeWidth = w*.006f
                c.drawLine(window.centerX(),window.top,window.centerX(),window.bottom,p)
                c.drawLine(window.left,window.centerY(),window.right,window.centerY(),p)
            }

            // Decorative Iranian arch niche and room sign.
            p.color = if (roomStyle == 0) Color.rgb(101,48,34) else Color.rgb(74,43,35)
            val arch = RectF(w*.19f,h*.035f,w*.81f,h*.37f)
            c.drawRoundRect(arch,w*.29f,w*.29f,p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = w*.012f
            p.color = gold
            c.drawRoundRect(arch,w*.29f,w*.29f,p)
            p.style = Paint.Style.FILL
            label(c,if(roomStyle==0) "خانه ایرانی اول" else "خانه ایرانی دوم",w*.5f,h*.105f,w*.039f,ivory)
            p.style = Paint.Style.STROKE
            p.strokeWidth = w*.006f
            p.color = Color.rgb(211,171,103)
            c.drawRoundRect(RectF(arch.left+w*.055f,arch.top+h*.045f,arch.right-w*.055f,arch.bottom-h*.045f),w*.22f,w*.22f,p)
            p.style = Paint.Style.FILL
            // Small pottery silhouettes on the niche shelf.
            p.color = Color.rgb(183,125,69)
            c.drawRoundRect(RectF(w*.285f,h*.235f,w*.335f,h*.315f),w*.018f,w*.018f,p)
            c.drawRoundRect(RectF(w*.665f,h*.235f,w*.715f,h*.315f),w*.018f,w*.018f,p)
            p.color = Color.rgb(224,190,126)
            c.drawRect(w*.295f,h*.225f,w*.325f,h*.245f,p)
            c.drawRect(w*.675f,h*.225f,w*.705f,h*.245f,p)

            // Persian rug.
            p.color = if(roomStyle==0) Color.rgb(107,28,35) else Color.rgb(32,72,66)
            val rug=RectF(w*.035f,h*.20f,w*.965f,h*.91f)
            c.drawRoundRect(rug,w*.10f,w*.10f,p)
            p.style=Paint.Style.STROKE
            p.strokeWidth=w*.009f
            p.color=gold
            c.drawRoundRect(RectF(rug.left+w*.025f,rug.top+h*.018f,rug.right-w*.025f,rug.bottom-h*.018f),w*.08f,w*.08f,p)
            p.style=Paint.Style.FILL
            // Dense woven border motifs and a central Persian medallion add depth to the rug.
            val borderPalette = intArrayOf(Color.rgb(224,181,112), Color.rgb(205,145,82), Color.rgb(55,30,39))
            for (i in 0..27) {
                val x = rug.left + rug.width()*(i+1)/28f
                val yTop = rug.top+h*.035f
                val yBottom = rug.bottom-h*.035f
                p.color = borderPalette[i%borderPalette.size]
                val motif = android.graphics.Path().apply {
                    moveTo(x,yTop-h*.012f); lineTo(x+w*.010f,yTop)
                    lineTo(x,yTop+h*.012f); lineTo(x-w*.010f,yTop); close()
                }
                c.drawPath(motif,p)
                val lower = android.graphics.Path().apply {
                    moveTo(x,yBottom-h*.012f); lineTo(x+w*.010f,yBottom)
                    lineTo(x,yBottom+h*.012f); lineTo(x-w*.010f,yBottom); close()
                }
                c.drawPath(lower,p)
            }
            val medallion = android.graphics.Path().apply {
                moveTo(w*.50f,h*.34f); lineTo(w*.60f,h*.55f)
                lineTo(w*.50f,h*.76f); lineTo(w*.40f,h*.55f); close()
            }
            p.color = Color.argb(95, 231, 183, 111)
            c.drawPath(medallion,p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = w*.004f
            p.color = Color.argb(155, 238, 195, 126)
            c.drawPath(medallion,p)
            val innerMedallion = android.graphics.Path().apply {
                moveTo(w*.50f,h*.405f); lineTo(w*.565f,h*.55f)
                lineTo(w*.50f,h*.695f); lineTo(w*.435f,h*.55f); close()
            }
            c.drawPath(innerMedallion,p)
            p.style = Paint.Style.FILL
            p.color = Color.argb(115, 245, 208, 145)
            for (i in 0..7) {
                val angle = Math.PI*i/4.0
                val x = w*.50f + (kotlin.math.cos(angle)*w*.075f).toFloat()
                val y = h*.55f + (kotlin.math.sin(angle)*h*.15f).toFloat()
                c.drawCircle(x,y,w*.009f,p)
            }
            // Traditional rug corner medallions and woven geometric details.
            val rugCorners = listOf(
                w*.085f to h*.245f, w*.915f to h*.245f,
                w*.085f to h*.865f, w*.915f to h*.865f
            )
            rugCorners.forEach { (x,y) ->
                p.color = Color.rgb(220,177,111)
                val motif = android.graphics.Path().apply {
                    moveTo(x,y-h*.025f); lineTo(x+w*.018f,y)
                    lineTo(x,y+h*.025f); lineTo(x-w*.018f,y); close()
                }
                c.drawPath(motif,p)
                p.color = Color.rgb(107,28,35)
                c.drawCircle(x,y,w*.006f,p)
            }
            p.color = Color.rgb(220,177,111)
            for (i in 0..10) {
                val x = w*(.13f+i*.074f)
                c.drawCircle(x,h*.218f,w*.004f,p)
                c.drawCircle(x,h*.895f,w*.004f,p)
            }

            // Carved wooden tabletop with a golden rim.
            val table=RectF(w*.075f,h*.235f,w*.925f,h*.855f)
            p.setShadowLayer(14f,0f,7f,Color.BLACK)
            p.shader=android.graphics.LinearGradient(table.left,table.top,table.right,table.bottom,
                intArrayOf(Color.rgb(65,27,19),Color.rgb(139,54,29),Color.rgb(105,38,23),Color.rgb(58,24,18)),null,android.graphics.Shader.TileMode.CLAMP)
            c.drawRoundRect(table,w*.105f,w*.105f,p)
            p.shader=null
            p.clearShadowLayer()
            p.style=Paint.Style.STROKE
            p.strokeWidth=w*.017f
            p.color=Color.rgb(53,24,17)
            c.drawRoundRect(RectF(table.left-w*.012f,table.top-w*.012f,table.right+w*.012f,table.bottom+w*.012f),w*.12f,w*.12f,p)
            p.strokeWidth=w*.006f
            p.color=gold
            c.drawRoundRect(table,w*.105f,w*.105f,p)
            p.strokeWidth=w*.0028f
            p.color=Color.rgb(224,184,119)
            c.drawRoundRect(RectF(table.left+w*.025f,table.top+h*.018f,table.right-w*.025f,table.bottom-h*.018f),w*.09f,w*.09f,p)
            p.style=Paint.Style.FILL
            for(i in 0..22) {
                val y=table.top+table.height()*(i+1)/24f
                p.color=Color.argb(if(i%3==0) 34 else 22, 35, 11, 5)
                p.strokeWidth=if(i%4==0) w*.0042f else w*.0024f
                val grain=android.graphics.Path().apply {
                    moveTo(table.left+w*.085f,y)
                    cubicTo(w*.31f,y-h*.012f,w*.67f,y+h*.014f,table.right-w*.085f,y+h*.004f)
                }
                c.drawPath(grain,p)
            }
            // Natural-looking knots and fine inlay marks in the polished wood.
            p.style=Paint.Style.STROKE
            p.strokeWidth=w*.002f
            p.color=Color.argb(42, 235, 183, 112)
            c.drawOval(RectF(w*.27f,h*.39f,w*.34f,h*.405f),p)
            c.drawOval(RectF(w*.272f,h*.392f,w*.338f,h*.403f),p)
            c.drawOval(RectF(w*.68f,h*.70f,w*.75f,h*.715f),p)
            p.style=Paint.Style.FILL

            }

            // Four player medallions.
            val sx=floatArrayOf(w*.50f,w*.855f,w*.50f,w*.145f)
            val sy=floatArrayOf(h*.245f,h*.535f,h*.795f,h*.535f)
            for(i in 0..3) {
                val x=sx[i]; val y=sy[i]
                p.color=Color.rgb(45,25,23); c.drawCircle(x,y,w*.060f,p)
                p.style=Paint.Style.STROKE; p.strokeWidth=w*.009f; p.color=gold
                c.drawCircle(x,y,w*.060f,p); p.style=Paint.Style.FILL
                p.color=if(i==2) Color.rgb(94,43,91) else Color.rgb(55,42,59)
                c.drawCircle(x,y,w*.050f,p)
                val player=when(i){0->2;1->1;2->0;else->3}
                drawPlayerAvatar(c,x,y,w*.050f,player)
                if(turn==player) {
                    p.style=Paint.Style.STROKE
                    p.strokeWidth=w*.009f
                    p.color=Color.rgb(255,220,105)
                    c.drawCircle(x,y,w*.068f,p)
                    p.style=Paint.Style.FILL
                    label(c,"نوبت",x,y-w*.075f,w*.022f,Color.rgb(255,225,130))
                }
                label(c,if(i==2) "شما" else "",x,y+w*.014f,w*.035f,ivory)
                label(c,playerName(player),x,y+w*.083f,w*.025f,ivory)
                label(c,hands[player].size.toString()+" کارت",x,y+w*.108f,w*.020f,gold)
                if(hakim==player) label(c,"♛",x+w*.055f,y-w*.047f,w*.035f,Color.rgb(255,215,91))
            }

            // Place each played card toward the seat that played it, keeping the trick readable.
            for(i in played.indices) {
                val player = played[i].first
                val cx = when(player) {
                    1 -> w*.625f
                    3 -> w*.375f
                    else -> w*.50f
                }
                // Canvas Y grows downward: player 0 is at the bottom, player 2 at the top.
                val cy = when(player) {
                    0 -> h*.625f
                    2 -> h*.415f
                    else -> h*.52f
                }
                drawCard(c,played[i].second,cx,cy,w*.085f,w*.13f,1f)
            }

            // User cards arranged as a fan.
            bounds.clear()
            val hand=hands[0]
            // Keep the full 13-card hand visible with a real playing-card aspect ratio.
            // The previous height based on the entire screen made cards unusually tall
            // and the wide fan hid most of each card behind its neighbours.
            val cw=w*.105f
            val ch=cw*1.52f
            val middle=(hand.size-1)/2f
            val spread=if(hand.size>1) minOf(cw*.70f,(w*.94f-cw)/(hand.size-1)) else cw
            val total=(hand.size-1)*spread+cw
            val left=(w-total)/2f
            for(i in hand.indices) {
                val card=hand[i]
                val offset=i-middle
                val normalized=if(middle>0f) offset/middle else 0f
                val x=left+i*spread
                val isSelected=selectedCard==card
                // Stronger curved fan: outer cards tilt away from the center and
                // rise slightly, while the middle cards stay upright and readable.
                val y=h*.965f-(normalized*normalized)*h*.045f-
                    if(isSelected) h*.060f else 0f
                bounds.add(RectF(x,y-ch,x+cw,y) to card)
                c.save()
                c.rotate(normalized*17f,x+cw/2f,y-ch*.38f)
                val playable = card in legalCards(0) && turn==0
                if(playable) {
                    p.style=Paint.Style.STROKE
                    p.strokeWidth=maxOf(2f,cw*.035f)
                    p.color=Color.argb(210,255,218,112)
                    c.drawRoundRect(RectF(x+cw*.015f,y-ch*.985f,x+cw*.985f,y-ch*.015f),cw*.10f,cw*.10f,p)
                    p.style=Paint.Style.FILL
                }
                drawCard(c,card,x+cw/2f,y-ch/2f,cw,ch,1f)
                c.restore()
            }
            if(selectedCard!=null && turn==0) {
                label(c,"برای بازی دوباره لمس کن",w*.5f,h*.835f,w*.024f,Color.rgb(255,225,130))
            }
            // Match header and a separate live trick-suit hint.
            label(c,"دست "+handNumber+" از "+matchRounds+"  •  حکم "+trump+"  •  مسابقه "+matchScore[0]+" - "+matchScore[1],w*.5f,h*.175f,w*.024f,ivory)
            val trickHint = when {
                turn != 0 -> "نوبت "+playerName(turn)
                played.isEmpty() -> "شروع بازی: یک کارت انتخاب کن"
                leadSuit.isNotEmpty() -> "خال شروع: "+leadSuit+"  •  کارت هم‌خال را بازی کن"
                else -> "نوبت شما"
            }
            label(c,trickHint,w*.5f,h*.215f,w*.021f,Color.rgb(255,225,155))
        }

        private fun drawPlayerAvatar(c: Canvas, cx: Float, cy: Float, radius: Float, player: Int) {
            val skin = Color.rgb(224, 174, 132)
            val robe = when (player) {
                0 -> Color.rgb(112, 52, 73)
                1 -> Color.rgb(42, 91, 83)
                2 -> Color.rgb(102, 65, 123)
                else -> Color.rgb(48, 73, 111)
            }
            p.style = Paint.Style.FILL
            p.color = Color.rgb(38, 27, 31)
            c.drawOval(RectF(cx-radius*.52f, cy-radius*.02f, cx+radius*.52f, cy+radius*.78f), p)
            p.color = robe
            c.drawRoundRect(RectF(cx-radius*.66f, cy+radius*.25f, cx+radius*.66f, cy+radius*.92f), radius*.28f, radius*.28f, p)
            p.color = skin
            c.drawOval(RectF(cx-radius*.30f, cy-radius*.55f, cx+radius*.30f, cy+radius*.30f), p)
            p.color = Color.rgb(54, 35, 29)
            c.drawArc(RectF(cx-radius*.34f, cy-radius*.61f, cx+radius*.34f, cy+radius*.10f), 180f, 180f, true, p)
            p.color = Color.rgb(224, 184, 112)
            p.strokeWidth = maxOf(1f, radius*.055f)
            c.drawLine(cx-radius*.45f, cy+radius*.43f, cx+radius*.45f, cy+radius*.43f, p)
            p.color = Color.rgb(54, 35, 29)
            c.drawCircle(cx-radius*.105f, cy-radius*.12f, radius*.035f, p)
            c.drawCircle(cx+radius*.105f, cy-radius*.12f, radius*.035f, p)
        }

        private fun drawCard(c:Canvas,card:Card,cx:Float,cy:Float,cw:Float,ch:Float,alpha:Float) {
            val a=(255*alpha).toInt()
            val rect=RectF(cx-cw/2,cy-ch/2,cx+cw/2,cy+ch/2)
            val red=card.suit=="♥"||card.suit=="♦"
            val ink=Color.argb(a,if(red) 174 else 25,if(red) 31 else 43,if(red) 43 else 66)

            // Layered ivory stock, subtle paper shading and a double gold frame.
            p.shader=android.graphics.LinearGradient(rect.left,rect.top,rect.right,rect.bottom,
                intArrayOf(Color.argb(a,255,255,249),Color.argb(a,246,238,218),Color.argb(a,255,251,238)),
                null,android.graphics.Shader.TileMode.CLAMP)
            p.setShadowLayer(7f,2f,4f,Color.BLACK)
            c.drawRoundRect(rect,cw*.09f,cw*.09f,p)
            p.clearShadowLayer()
            p.shader=null
            p.style=Paint.Style.STROKE
            p.strokeWidth=maxOf(1f,cw*.022f)
            p.color=Color.argb(a,171,126,61)
            c.drawRoundRect(RectF(rect.left+cw*.025f,rect.top+cw*.025f,rect.right-cw*.025f,rect.bottom-cw*.025f),cw*.08f,cw*.08f,p)
            p.strokeWidth=maxOf(1f,cw*.009f)
            p.color=Color.argb(a,218,184,119)
            c.drawRoundRect(RectF(rect.left+cw*.055f,rect.top+cw*.055f,rect.right-cw*.055f,rect.bottom-cw*.055f),cw*.065f,cw*.065f,p)
            p.style=Paint.Style.FILL

            // Small gold corner ornaments make the card frame feel like an Iranian miniature.
            p.color=Color.argb(a,190,145,73)
            val ornamentY=floatArrayOf(rect.top+ch*.13f,rect.bottom-ch*.13f)
            ornamentY.forEach { oy ->
                c.drawCircle(rect.left+cw*.075f,oy,cw*.018f,p)
                c.drawCircle(rect.right-cw*.075f,oy,cw*.018f,p)
            }

            p.color=ink
            p.textAlign=Paint.Align.LEFT
            p.typeface=Typeface.create("sans-serif",Typeface.BOLD)
            p.textSize=cw*.24f
            c.drawText(card.rank,rect.left+cw*.12f,rect.top+ch*.22f,p)
            p.textSize=cw*.20f
            c.drawText(card.suit,rect.left+cw*.12f,rect.top+ch*.40f,p)
            p.textAlign=Paint.Align.CENTER
            if (card.rank == "K" || card.rank == "Q" || card.rank == "J") {
                // Traditional double-ended court-card layout: the lower portrait mirrors the upper one.
                drawFacePortrait(c, card, cx, cy, cw, ch, a)
                c.save()
                c.rotate(180f, cx, cy)
                drawFacePortrait(c, card, cx, cy, cw, ch, a)
                c.restore()
            } else {
                // A restrained inset medallion gives number cards a consistent focal point.
                p.style=Paint.Style.STROKE
                p.strokeWidth=maxOf(1f,cw*.012f)
                p.color=Color.argb(a,205,170,105)
                c.drawOval(RectF(cx-cw*.31f,cy-ch*.29f,cx+cw*.31f,cy+ch*.29f),p)
                p.style=Paint.Style.FILL
                p.color=ink
                p.textSize=cw*.22f
                p.typeface=Typeface.create("serif",Typeface.NORMAL)
                if (card.rank == "A") {
                    drawAceEmblem(c, card.suit, cx, cy, cw, ch, a)
                } else {
                    val pipCount = card.rank.toIntOrNull()?.coerceIn(2,10) ?: 2
                    val top = cy-ch*.19f
                    val bottom = cy+ch*.19f
                    val middle = cy
                    val left = cx-cw*.16f
                    val right = cx+cw*.16f
                    val center = cx
                    val pipPoints = when(pipCount) {
                        2 -> listOf(left to top, right to bottom)
                        3 -> listOf(left to top, center to middle, right to bottom)
                        4 -> listOf(left to top, right to top, left to bottom, right to bottom)
                        5 -> listOf(left to top, right to top, center to middle, left to bottom, right to bottom)
                        6 -> listOf(left to top, right to top, left to middle, right to middle, left to bottom, right to bottom)
                        7 -> listOf(left to top, right to top, left to middle, center to middle, right to middle, left to bottom, right to bottom)
                        8 -> listOf(left to top, center to top, right to top, left to middle, right to middle, left to bottom, center to bottom, right to bottom)
                        9 -> listOf(left to top, center to top, right to top, left to middle, center to middle, right to middle, left to bottom, center to bottom, right to bottom)
                        else -> listOf(left to top, center to top, right to top, left to middle, center to middle-ch*.07f, right to middle, left to bottom, center to bottom, right to bottom, center to middle+ch*.07f)
                    }
                    pipPoints.forEachIndexed { index, point ->
                        c.save()
                        if (index >= pipPoints.size / 2) c.rotate(180f, point.first, point.second)
                        c.drawText(card.suit, point.first, point.second, p)
                        c.restore()
                    }
                }
            }
            c.save()
            c.rotate(180f,cx,cy)
            p.textAlign=Paint.Align.LEFT
            p.typeface=Typeface.create("sans-serif",Typeface.BOLD)
            p.color=ink
            p.textSize=cw*.24f
            c.drawText(card.rank,rect.left+cw*.12f,rect.top+ch*.22f,p)
            p.textSize=cw*.20f
            c.drawText(card.suit,rect.left+cw*.12f,rect.top+ch*.40f,p)
            c.restore()
            p.textAlign=Paint.Align.CENTER
        }

        private fun drawAceEmblem(c: Canvas, suit: String, cx: Float, cy: Float, cw: Float, ch: Float, alpha: Int) {
            val red = suit == "♥" || suit == "♦"
            val ink = Color.argb(alpha, if (red) 174 else 25, if (red) 31 else 43, if (red) 43 else 66)
            val gold = Color.argb(alpha, 190, 145, 73)
            val medallion = RectF(cx-cw*.29f, cy-ch*.25f, cx+cw*.29f, cy+ch*.25f)
            p.style = Paint.Style.STROKE
            p.strokeWidth = maxOf(1f, cw*.018f)
            p.color = gold
            c.drawOval(medallion, p)
            c.drawOval(RectF(medallion.left+cw*.035f, medallion.top+ch*.025f,
                medallion.right-cw*.035f, medallion.bottom-ch*.025f), p)
            p.style = Paint.Style.FILL
            p.color = ink
            p.textAlign = Paint.Align.CENTER
            p.typeface = Typeface.create("serif", Typeface.BOLD)
            p.textSize = cw*.72f
            c.drawText(suit, cx, cy+ch*.19f, p)
            p.color = gold
            c.drawCircle(cx, cy-ch*.205f, cw*.025f, p)
            c.drawCircle(cx, cy+ch*.205f, cw*.025f, p)
            p.textSize = cw*.075f
            p.color = ink
            c.drawText("A  •  HOKM", cx, cy+ch*.31f, p)
            p.textAlign = Paint.Align.CENTER
        }

        private fun drawFacePortrait(c: Canvas, card: Card, cx: Float, cy: Float, cw: Float, ch: Float, alpha: Int) {
            val redSuit = card.suit == "♥" || card.suit == "♦"
            val robe = when (card.rank) {
                "K" -> Color.rgb(125, 35, 38)
                "Q" -> Color.rgb(42, 75, 111)
                else -> Color.rgb(42, 91, 67)
            }
            val frame = RectF(cx-cw*.34f, cy-ch*.34f, cx+cw*.34f, cy+ch*.34f)
            p.color = Color.argb(alpha, 239, 222, 181)
            c.drawRoundRect(frame, cw*.10f, cw*.10f, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = maxOf(1f, cw*.025f)
            p.color = Color.argb(alpha, 157, 111, 58)
            c.drawRoundRect(frame, cw*.10f, cw*.10f, p)
            p.style = Paint.Style.FILL

            // Illustrated Persian court portrait: shoulders, face, hair and royal headwear.
            p.color = Color.argb(alpha, Color.red(robe), Color.green(robe), Color.blue(robe))
            val shoulders = RectF(cx-cw*.25f, cy+ch*.10f, cx+cw*.25f, cy+ch*.30f)
            c.drawRoundRect(shoulders, cw*.12f, cw*.12f, p)
            p.color = Color.argb(alpha, 225, 178, 135)
            c.drawOval(RectF(cx-cw*.13f, cy-ch*.18f, cx+cw*.13f, cy+ch*.13f), p)
            p.color = Color.argb(alpha, 57, 34, 27)
            if (card.rank == "Q") {
                c.drawOval(RectF(cx-cw*.17f, cy-ch*.22f, cx+cw*.17f, cy+ch*.12f), p)
                p.color = Color.argb(alpha, 225, 178, 135)
                c.drawOval(RectF(cx-cw*.105f, cy-ch*.16f, cx+cw*.105f, cy+ch*.10f), p)
            } else {
                c.drawOval(RectF(cx-cw*.15f, cy-ch*.22f, cx+cw*.15f, cy+ch*.02f), p)
                p.color = Color.argb(alpha, 225, 178, 135)
                c.drawOval(RectF(cx-cw*.105f, cy-ch*.16f, cx+cw*.105f, cy+ch*.10f), p)
                if (card.rank == "K") {
                    p.color = Color.argb(alpha, 65, 38, 28)
                    c.drawArc(RectF(cx-cw*.11f, cy-ch*.015f, cx+cw*.11f, cy+ch*.16f), 0f, 180f, false, p)
                } else {
                    p.color = Color.argb(alpha, 65, 38, 28)
                    c.drawLine(cx-cw*.08f, cy+ch*.035f, cx+cw*.08f, cy+ch*.035f, p)
                }
            }
            // Eyes and nose.
            p.color = Color.argb(alpha, 48, 34, 29)
            c.drawCircle(cx-cw*.045f, cy-ch*.035f, cw*.012f, p)
            c.drawCircle(cx+cw*.045f, cy-ch*.035f, cw*.012f, p)
            c.drawLine(cx, cy-ch*.02f, cx-cw*.012f, cy+ch*.025f, p)
            // Clearer facial expression and traditional embroidered clothing details.
            p.color = Color.argb(alpha, 116, 61, 48)
            c.drawLine(cx-cw*.035f, cy+ch*.055f, cx+cw*.035f, cy+ch*.055f, p)
            if (card.rank == "K") {
                p.color = Color.argb(alpha, 65, 38, 28)
                c.drawArc(RectF(cx-cw*.10f, cy+ch*.005f, cx+cw*.10f, cy+ch*.13f), 5f, 170f, false, p)
            }
            p.color = Color.argb(alpha, 218, 164, 54)
            p.strokeWidth = maxOf(1f, cw*.018f)
            c.drawLine(cx-cw*.20f, cy+ch*.19f, cx+cw*.20f, cy+ch*.19f, p)
            c.drawLine(cx-cw*.12f, cy+ch*.24f, cx-cw*.07f, cy+ch*.29f, p)
            c.drawLine(cx+cw*.12f, cy+ch*.24f, cx+cw*.07f, cy+ch*.29f, p)
            if (card.rank == "K") {
                // Crown for the king.
                p.color = Color.argb(alpha, 218, 164, 54)
                val crown = android.graphics.Path().apply {
                    moveTo(cx-cw*.17f, cy-ch*.17f)
                    lineTo(cx-cw*.14f, cy-ch*.29f)
                    lineTo(cx-cw*.04f, cy-ch*.20f)
                    lineTo(cx, cy-ch*.31f)
                    lineTo(cx+cw*.05f, cy-ch*.20f)
                    lineTo(cx+cw*.15f, cy-ch*.29f)
                    lineTo(cx+cw*.17f, cy-ch*.17f)
                    close()
                }
                c.drawPath(crown, p)
            } else if (card.rank == "Q") {
                // Queen's jeweled tiara and long hair.
                p.color = Color.argb(alpha, 218, 164, 54)
                c.drawArc(RectF(cx-cw*.15f, cy-ch*.25f, cx+cw*.15f, cy-ch*.08f), 180f, 180f, false, p)
                c.drawCircle(cx, cy-ch*.245f, cw*.025f, p)
            } else {
                // Jack's feathered cap.
                p.color = Color.argb(alpha, 40, 76, 91)
                c.drawOval(RectF(cx-cw*.17f, cy-ch*.27f, cx+cw*.14f, cy-ch*.16f), p)
                p.color = Color.argb(alpha, 218, 164, 54)
                c.drawLine(cx+cw*.08f, cy-ch*.23f, cx+cw*.20f, cy-ch*.34f, p)
            }
            p.color = Color.argb(alpha, 218, 164, 54)
            c.drawLine(cx, cy+ch*.12f, cx, cy+ch*.28f, p)
            p.color = Color.argb(alpha, if (redSuit) 184 else 38, if (redSuit) 35 else 48, if (redSuit) 43 else 72)
            p.textAlign = Paint.Align.CENTER
            p.textSize = cw*.10f
            p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            c.drawText(if (card.rank == "K") "شاه" else if (card.rank == "Q") "بی‌بی" else "سرباز", cx, cy+ch*.285f, p)
        }

        override fun onTouchEvent(event:MotionEvent):Boolean {
            if(event.action==MotionEvent.ACTION_UP && turn==0) {
                val selected=bounds.asReversed().firstOrNull{it.first.contains(event.x,event.y)}
                if(selected!=null) {
                    if(selected.second !in legalCards(0)) {
                        Toast.makeText(this@MainActivity,"باید از خال شروع‌شده پیروی کنی",Toast.LENGTH_SHORT).show()
                    } else {
                        selectedCard = null
                        playCard(0, selected.second)
                    }
                }
                return true
            }
            return true
        }
    }

    private fun renderTable() {
        val root = FrameLayout(this).apply { setBackgroundColor(Color.TRANSPARENT) }
        if (roomStyle in 0..9) {
            val room = createIranianRoomSurface(this, roomStyle)
            root.addView(room, FrameLayout.LayoutParams(-1, -1))
            root.addView(TraditionalRoomTable(use3dRoom = true).apply {
                setBackgroundColor(Color.TRANSPARENT)
            }, FrameLayout.LayoutParams(-1, -1))
        } else {
            root.addView(TraditionalRoomTable(), FrameLayout.LayoutParams(-1, -1))
        }

        // Match-side controls: each action is live and remains separate from card hit-testing.
        val side = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.rgb(83, 27, 105), Color.rgb(34, 10, 54))
            ).apply { cornerRadius = dp(10).toFloat(); setStroke(dp(2), Color.rgb(225, 180, 91)) }
            elevation = dp(8).toFloat()
        }
        val prefs = getSharedPreferences("hokm_game_settings", MODE_PRIVATE)
        fun sideAction(symbol: String, description: String, action: () -> Unit) {
            side.addView(TextView(this).apply {
                text = symbol
                textSize = 25f
                gravity = Gravity.CENTER
                setTextColor(Color.rgb(255, 232, 196))
                contentDescription = description
                setOnClickListener { action() }
            }, LinearLayout.LayoutParams(dp(48), dp(54)))
        }
        sideAction("⚙", "تنظیمات بازی") { showGameSettings() }
        sideAction("☏", "گفتگوی اتاق") {
            val input = EditText(this).apply { hint = "پیام خود را بنویسید" }
            val avatar = createAvatarView(dp(64))
            val content = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(16), dp(8), dp(16), dp(8))
                addView(avatar, LinearLayout.LayoutParams(dp(64), dp(64)).apply { bottomMargin = dp(8) })
                addView(input, LinearLayout.LayoutParams(-1, -2))
            }
            android.app.AlertDialog.Builder(this)
                .setTitle("گفتگوی اتاق")
                .setView(content)
                .setPositiveButton("ارسال") { _, _ ->
                    val message = input.text.toString().trim()
                    if (message.isNotEmpty()) Toast.makeText(this, "پیام محلی: $message", Toast.LENGTH_LONG).show()
                }
                .setNegativeButton("بستن", null)
                .show()
        }
        sideAction("↩", "خروج از مسابقه") {
            android.app.AlertDialog.Builder(this)
                .setTitle("خروج از مسابقه")
                .setMessage("آیا می‌خواهید مسابقه فعلی را ترک کنید؟")
                .setPositiveButton("خروج") { _, _ -> showHome() }
                .setNegativeButton("ادامه بازی", null)
                .show()
        }
        root.addView(side, FrameLayout.LayoutParams(dp(52), dp(164), Gravity.LEFT or Gravity.CENTER_VERTICAL).apply {
            leftMargin = dp(5)
        })

        val taunts = listOf(
            "این دست رو دیگه از دست دادی!",
            "فکر کردی کارت آس همیشه برنده‌ست؟",
            "حکم رو درست انتخاب کردی؟ معلوم می‌شه!",
            "هنوز بازی تموم نشده؛ عجله نکن!",
            "چه بازی‌ای بشه! آماده‌ای؟",
            "این یکی رو به حساب شانس بذار!",
            "حواست به خال‌ها باشه رفیق!",
            "فقط نگاه نکن؛ یه کارت بنداز!"
        )
        val messageIndex = (handNumber * 3 + played.size + turn).mod(taunts.size)
        val messageBubble = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val avatar = createAvatarView(dp(34))
            addView(avatar, LinearLayout.LayoutParams(dp(34), dp(34)).apply { rightMargin = dp(7) })
            val messageText = TextView(this@MainActivity).apply {
                text = "💬  ${playerName(if (turn == 0) 1 else turn)}: «${taunts[messageIndex]}»"
                textSize = 12f; gravity = Gravity.CENTER
                setTextColor(Color.rgb(69, 43, 27))
                setOnClickListener {
                    text = "💬  ${playerName(if (turn == 0) 1 else turn)}: «${taunts.random()}»"
                }
            }
            addView(messageText, LinearLayout.LayoutParams(0, -1, 1f))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(255, 247, 232))
                cornerRadius = dp(15).toFloat()
                setStroke(dp(1), Color.rgb(198, 164, 119))
            }
            setPadding(dp(8), dp(6), dp(10), dp(6))
            elevation = dp(5).toFloat()
        }
        root.addView(messageBubble, FrameLayout.LayoutParams(-1, dp(54), Gravity.BOTTOM).apply {
            bottomMargin = dp(102)
            leftMargin = dp(60)
            rightMargin = dp(8)
        })
        setContentView(root)
    }

}

/** Decodes the small royal portrait atlas once and reuses it for every face card. */
private object RoyalFaceAtlas {
    @Volatile private var cached: android.graphics.Bitmap? = null

    fun get(context: android.content.Context): android.graphics.Bitmap? {
        cached?.let { return it }
        return synchronized(this) {
            cached ?: try {
                android.graphics.BitmapFactory.decodeResource(
                    context.applicationContext.resources,
                    R.drawable.royal_faces
                )?.also { cached = it }
            } catch (_: Exception) {
                null
            }
        }
    }
}
