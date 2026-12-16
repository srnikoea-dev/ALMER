package id.talock

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.widget.TextView

fun jakarta(c: Context, tebal: Int = 500): Typeface = runCatching {
    Typeface.Builder(c.assets, "jakarta.ttf").setFontVariationSettings("'wght' $tebal").build()!!
}.getOrDefault(Typeface.DEFAULT)

fun bulat(warna: String, radius: Float = 48f) = GradientDrawable().apply {
    setColor(Color.parseColor(warna)); cornerRadius = radius
}

val WARNA = listOf("#0E7C5B", "#E8710A", "#1971C2", "#7048E8", "#C2255C")

fun AlertDialog.Builder.tampilBesar() {
    val d = show()
    d.findViewById<TextView>(android.R.id.message)?.apply { typeface = jakarta(context); textSize = 24f }
}

fun bunyi(c: Context, betul: Boolean) {
    android.media.MediaPlayer.create(c, if (betul) R.raw.benar else R.raw.salah)?.apply {
        setOnCompletionListener { it.release() }
        start()
    }
}

fun logo(c: Context, dp: Int) = android.widget.ImageView(c).apply {
    setImageResource(R.drawable.logo)
    val px = (dp * c.resources.displayMetrics.density).toInt()
    layoutParams = android.widget.LinearLayout.LayoutParams(px, px)
}
