package id.keluarga.bukailmu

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

val WARNA = listOf("#0F7B5F", "#D9480F", "#5F3DC4", "#1864AB", "#A61E4D")

fun AlertDialog.Builder.tampilBesar() {
    val d = show()
    d.findViewById<TextView>(android.R.id.message)?.apply { typeface = jakarta(context); textSize = 24f }
}
