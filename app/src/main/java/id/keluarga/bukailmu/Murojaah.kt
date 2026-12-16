package id.keluarga.bukailmu

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class Surah(val no: Int, val nama: String, val ayat: List<String>)

class Murojaah(private val a: MainActivity) {
    private val paket get() = File(a.filesDir, "juz30.json")
    private val font get() = File(a.filesDir, "quran.ttf")
    private var nomor = 0
    private var skor = 0
    private var jumlah = 5

    private val bawaan = listOf(
        Surah(108, "Al-Kautsar", listOf("إِنَّا أَعْطَيْنَاكَ الْكَوْثَرَ", "فَصَلِّ لِرَبِّكَ وَانْحَرْ", "إِنَّ شَانِئَكَ هُوَ الْأَبْتَرُ")),
        Surah(112, "Al-Ikhlas", listOf("قُلْ هُوَ اللَّهُ أَحَدٌ", "اللَّهُ الصَّمَدُ", "لَمْ يَلِدْ وَلَمْ يُولَدْ", "وَلَمْ يَكُن لَّهُ كُفُوًا أَحَدٌ")),
        Surah(114, "An-Nas", listOf("قُلْ أَعُوذُ بِرَبِّ النَّاسِ", "مَلِكِ النَّاسِ", "إِلَٰهِ النَّاسِ", "مِن شَرِّ الْوَسْوَاسِ الْخَنَّاسِ", "الَّذِي يُوَسْوِسُ فِي صُدُورِ النَّاسِ", "مِنَ الْجِنَّةِ وَالنَّاسِ"))
    )

    private fun semua(): List<Surah> {
        if (!paket.exists()) return bawaan
        return runCatching {
            val d = JSONObject(paket.readText()).getJSONObject("data").getJSONArray("ayahs")
            (0 until d.length()).map { d.getJSONObject(it) }
                .groupBy { it.getJSONObject("surah").getInt("number") }
                .map { (no, list) ->
                    Surah(no, list[0].getJSONObject("surah").getString("englishName"), list.map { o ->
                        val t = o.getString("text").replace("\uFEFF", "").trim()
                        // ayat pertama dari sumber diawali basmalah (4 kata)
                        if (o.getInt("numberInSurah") == 1) t.split(" ").drop(4).joinToString(" ") else t
                    })
                }
        }.getOrDefault(bawaan)
    }

    private fun dipilih(): List<Surah> {
        val pilih = a.data.getStringSet("surah", emptySet())!!
        val s = semua()
        return s.filter { it.no.toString() in pilih }.ifEmpty { s.filter { it.no >= 108 } }
    }

    /** Menu orang tua: pilih surah hafalan. */
    fun pilihSurah() {
        val s = semua()
        val aktif = dipilih().map { it.no }
        val cek = BooleanArray(s.size) { s[it].no in aktif }
        AlertDialog.Builder(a).setTitle("Surah yang dihafal")
            .setMultiChoiceItems(s.map { "${it.no}. ${it.nama}" }.toTypedArray(), cek) { _, i, v -> cek[i] = v }
            .setPositiveButton("Simpan") { _, _ ->
                val hasil = s.filterIndexed { i, _ -> cek[i] }.map { it.no.toString() }.toSet()
                a.data.edit().putStringSet("surah", hasil).apply()
            }.show()
    }

    private fun ambil(url: String): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 20000; c.readTimeout = 60000
        try {
            check(c.responseCode == 200) { "Kode ${c.responseCode}" }
            return c.inputStream.readBytes()
        } finally { c.disconnect() }
    }

    fun unduh() {
        val tunggu = AlertDialog.Builder(a).setMessage("Mengunduh Juz 30...").setCancelable(false).show()
        Thread {
            val hasil = runCatching {
                val isi = ambil("https://api.alquran.cloud/v1/juz/30/quran-uthmani")
                val n = JSONObject(String(isi)).getJSONObject("data").getJSONArray("ayahs").length()
                check(n == 564) { "Data tidak lengkap ($n ayat)" }
                paket.writeBytes(isi)
                runCatching { font.writeBytes(ambil("https://raw.githubusercontent.com/google/fonts/main/ofl/amiriquran/AmiriQuran-Regular.ttf")) }.isSuccess
            }
            a.runOnUiThread {
                tunggu.dismiss()
                a.pesan(hasil.fold(
                    { "Juz 30 tersimpan." + if (it) "" else " Font gagal diunduh, memakai font HP." },
                    { "Gagal mengunduh: ${it.message}" }))
            }
        }.start()
    }

    private fun kartu(t: TextView, warna: String) {
        t.background = GradientDrawable().apply {
            setColor(Color.parseColor(warna)); cornerRadius = 32f; setStroke(4, Color.parseColor("#1B6B4A"))
        }
        t.setTextColor(Color.parseColor("#143D2B"))
        t.typeface = runCatching { Typeface.createFromFile(font) }.getOrDefault(Typeface.SERIF)
        t.textDirection = View.TEXT_DIRECTION_RTL
        t.setPadding(32, 32, 32, 32)
        t.setLineSpacing(0f, 1.3f)
        (t.layoutParams as LinearLayout.LayoutParams).setMargins(0, 12, 0, 12)
    }

    private fun LinearLayout.arab(s: String) = TextView(a).also {
        it.text = s; it.textSize = 30f; it.gravity = android.view.Gravity.CENTER
        addView(it, LinearLayout.LayoutParams(-1, -2)); kartu(it, "#FBF6E9")
    }

    private fun LinearLayout.pilihan(s: String, aksi: (TextView) -> Unit) =
        arab(s).also { t -> t.textSize = 26f; kartu(t, "#E8F3EC"); t.setOnClickListener { aksi(t) } }

    fun mulai() { nomor = 0; skor = 0; soal() }

    private fun soal() {
        if (nomor == jumlah) return selesai()
        val s = dipilih().random()
        val i = s.ayat.indices.random()
        val judul = "Murojaah ${nomor + 1}/$jumlah"
        val kata = s.ayat[i].split(" ").filter { it.isNotBlank() }
        val semuaKata = dipilih().flatMap { it.ayat }.flatMap { it.split(" ") }.distinct()
        when ((0..4).random()) {
            0 -> if (i == s.ayat.lastIndex) soal() else {
                val salah = semua().flatMap { it.ayat }.distinct()
                    .filter { it != s.ayat[i] && it != s.ayat[i + 1] }.shuffled().take(2)
                ganda(judul, "Surah ${s.nama}: sambung ayatnya", s.ayat[i], s.ayat[i + 1], salah)
            }
            1 -> if (kata.size < 2) soal() else {
                val h = kata.indices.random()
                val teks = kata.mapIndexed { j, k -> if (j == h) "ـــــ" else k }.joinToString(" ")
                ganda(judul, "Surah ${s.nama}: cari kata yang hilang", teks, kata[h],
                    semuaKata.filter { it != kata[h] }.shuffled().take(2))
            }
            2 -> ganda(judul, "Ayat ini ada di surah apa?", s.ayat[i], s.nama,
                semua().map { it.nama }.filter { it != s.nama }.shuffled().take(2))
            3 -> if (kata.size !in 3..10) soal() else urut(judul, "Susun kata menjadi ayat (${s.nama})", kata)
            else -> {
                val mulai = (0..maxOf(0, s.ayat.size - 4)).random()
                urut(judul, "Urutkan ayat surah ${s.nama}", s.ayat.drop(mulai).take(4))
            }
        }
    }

    private fun ganda(judul: String, tanya: String, ayat: String, benar: String, salah: List<String>) = with(a) {
        val k = layar(judul)
        k.teks(tanya, 18f)
        k.arab(ayat)
        (salah + benar).shuffled().forEach { p -> k.pilihan(p) { hasil(p == benar, benar) } }
    }

    /** Puzzle ketuk berurutan. Lebih dari 2 salah ketuk tidak dihitung. */
    private fun urut(judul: String, tanya: String, benar: List<String>) = with(a) {
        val k = layar(judul)
        k.teks(tanya, 18f)
        val susunan = k.arab("…")
        val isi = mutableListOf<String>()
        var keliru = 0
        benar.shuffled().forEach { p ->
            k.pilihan(p) { t ->
                if (p == benar[isi.size]) {
                    isi.add(p)
                    susunan.text = isi.joinToString(if (" " in p) "\n" else " ")
                    t.visibility = View.GONE
                    if (isi.size == benar.size) hasil(keliru <= 2, benar.joinToString(" "))
                } else {
                    keliru++
                    android.widget.Toast.makeText(a, "Belum urutannya, coba lagi", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun hasil(betul: Boolean, kunci: String) {
        if (betul) skor++
        AlertDialog.Builder(a).setCancelable(false)
            .setTitle(if (betul) "Masya Allah, benar!" else "Ayo diingat lagi")
            .setMessage(if (betul) "" else kunci)
            .setPositiveButton("Lanjut") { _, _ -> nomor++; soal() }.show()
    }

    private fun selesai() {
        if (skor >= 4) a.lulus("lulusM")
        else {
            val pesan = "Benar $skor dari $jumlah. Perlu 4."
            with(a) {
            val k = layar(pesan)
            k.tombol("Ulangi") { this@Murojaah.mulai() }
            k.tombol("Kembali") { beranda() }
            }
        }
    }
}
