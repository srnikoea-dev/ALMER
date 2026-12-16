package id.keluarga.bukailmu

import android.app.*
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.*

data class Soal(val tanya: String, val benar: String, val pilihan: List<String>)

class MainActivity : Activity() {
    val data by lazy { getSharedPreferences("data", MODE_PRIVATE) }
    private val kunci by lazy { Kunci(this) }
    private var antrean = mutableListOf<Soal>()
    private var nomor = 0
    private var skor = 0
    private var dilepas = false

    private val murojaah by lazy { Murojaah(this) }
    private var sibuk = false
    private var jedaOrtu = 0L

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); jedaOrtu = 0 }

    override fun onCreate(b: Bundle?) { super.onCreate(b); kunci.pasang() }

    override fun onResume() {
        super.onResume()
        if (dilepas || System.currentTimeMillis() < jedaOrtu) return
        val sampai = data.getLong("sampai", 0)
        if (data.getString("pin", null) == null) buatPin()
        else if (sampai > System.currentTimeMillis()) bebas(sampai)
        else {
            if (kunci.pemilik) startLockTask()
            if (antrean.isEmpty() && !sibuk) beranda()
        }
    }

    @Deprecated("Tombol kembali dimatikan")
    override fun onBackPressed() {}

    internal fun layar(judul: String): LinearLayout {
        val kolom = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(48, 96, 48, 96)
        }
        setContentView(ScrollView(this).apply { isFillViewport = true; addView(kolom) })
        kolom.teks(judul, 24f)
        return kolom
    }

    internal fun LinearLayout.teks(s: String, ukuran: Float) = addView(TextView(context).apply {
        text = s; textSize = ukuran; gravity = Gravity.CENTER; setPadding(0, 16, 0, 32)
    })

    internal fun LinearLayout.tombol(s: String, aksi: () -> Unit) = addView(Button(context).apply {
        text = s; textSize = 20f; isAllCaps = false; setOnClickListener { aksi() }
    })

    private fun inputPin(k: LinearLayout) = EditText(this).apply {
        hint = "PIN orang tua (min. 6 angka)"
        inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        k.addView(this)
    }

    private fun buatPin() {
        val k = layar("Orang tua: buat PIN")
        val pin = inputPin(k)
        k.tombol("Simpan") {
            if (pin.text.length >= 6) {
                val acak = java.security.SecureRandom()
                val kode = (1..10).joinToString("") { acak.nextInt(10).toString() }
                data.edit().putString("pin", pin.text.toString()).putString("kode", kode).apply()
                AlertDialog.Builder(this).setCancelable(false).setTitle("Catat kode pemulihan")
                    .setMessage("$kode\n\nDipakai jika lupa PIN. Tulis di kertas, jangan diberikan ke anak.")
                    .setPositiveButton("Sudah dicatat") { _, _ -> beranda(); onResume() }.show()
            }
            else pin.error = "Minimal 6 angka"
        }
    }

    internal fun beranda() {
        antrean.clear(); sibuk = false; jedaOrtu = 0
        val k = layar("Buka dengan Ilmu\nSelesaikan keduanya untuk bermain")
        fun tanda(n: String) = if (data.getBoolean(n, false)) " ✓" else ""
        k.tombol("📖 Murojaah Al-Qur’an" + tanda("lulusM")) {
            if (!data.getBoolean("lulusM", false)) { sibuk = true; murojaah.mulai() }
        }
        k.tombol("✏️ Soal Pelajaran" + tanda("lulusS")) { if (!data.getBoolean("lulusS", false)) mulai() }
        val materi = data.getString("materi", "")!!
        if (materi.isNotBlank()) k.tombol("Baca materi") {
            val m = layar("Materi")
            m.teks(materi, 18f)
            m.tombol("Kembali") { beranda() }
        }
        k.tombol("Panggilan darurat") {
            runCatching { startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"))) }
        }
        k.tombol("Menu orang tua") { mintaPin() }
    }

    private fun mulai() {
        val bawaan = assets.open("soal.txt").bufferedReader().readLines()
        val dariAi = data.getString("soalAi", "")!!.lines().filter { it.isNotBlank() }
        val pelajaran = (if (dariAi.size >= 5) dariAi else dariAi + bawaan)
            .map { it.split("|") }.filter { it.size == 4 }
            .map { Soal(it[0], it[1], it.drop(1)) }.shuffled().take(5)
        antrean = pelajaran.toMutableList()
        nomor = 0; skor = 0
        tampil()
    }

    private fun tampil() {
        if (nomor >= antrean.size) return selesai()
        val s = antrean[nomor]
        val k = layar("Soal ${nomor + 1} dari ${antrean.size}")
        k.teks(s.tanya, 24f)
        s.pilihan.shuffled().forEach { p ->
            k.tombol(p) {
                val betul = p == s.benar
                if (betul) skor++
                AlertDialog.Builder(this).setCancelable(false)
                    .setTitle(if (betul) "Benar, hebat!" else "Belum tepat")
                    .setMessage(if (betul) "" else "Jawaban yang benar:\n${s.benar}")
                    .setPositiveButton("Lanjut") { _, _ -> nomor++; tampil() }.show()
            }
        }
    }

    private fun selesai() {
        if (skor >= 4) lulus("lulusS")
        else {
            antrean.clear()
            val k = layar("Benar $skor dari 5. Perlu 4. Ayo coba lagi!")
            k.tombol("Ulangi") { mulai() }
            k.tombol("Kembali") { beranda() }
        }
    }

    fun lulus(nama: String) {
        data.edit().putBoolean(nama, true).apply()
        if (data.getBoolean("lulusM", false) && data.getBoolean("lulusS", false)) buka(data.getInt("menit", 30))
        else { beranda(); pesan("Lulus! Tinggal satu tantangan lagi.") }
    }

    private fun buka(menit: Int) {
        antrean.clear(); sibuk = false
        data.edit().remove("lulusM").remove("lulusS").apply()
        val sampai = System.currentTimeMillis() + menit * 60_000L
        data.edit().putLong("sampai", sampai).apply()
        bebas(sampai)
    }

    private fun bebas(sampai: Long) {
        runCatching { stopLockTask() }
        val ulang = PendingIntent.getActivity(this, 1,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        runCatching {
            getSystemService(AlarmManager::class.java).setAlarmClock(AlarmManager.AlarmClockInfo(sampai, ulang), ulang)
        }
        val sisa = (sampai - System.currentTimeMillis() + 59_999) / 60_000
        val k = layar("Selamat bermain!\nSisa waktu $sisa menit")
        k.tombol("Buka HP") {
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val lain = packageManager.queryIntentActivities(home, 0).map { it.activityInfo }
                .firstOrNull { it.packageName != packageName && it.packageName != "com.android.settings" }
            if (lain != null) startActivity(Intent(home).setClassName(lain.packageName, lain.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        k.tombol("Menu orang tua") { mintaPin() }
    }

    private fun mintaPin() {
        val k = layar("Menu orang tua")
        val pin = inputPin(k)
        k.tombol("Masuk") {
            if (pin.text.toString() == data.getString("pin", null)) menu() else pin.error = "PIN salah"
        }
        k.tombol("Lupa PIN") { lupaPin() }
        k.tombol("Kembali") { onResume(); if (data.getLong("sampai", 0) <= System.currentTimeMillis()) beranda() }
    }

    private fun menu() {
        val k = layar("Pengaturan")
        k.teks(if (kunci.pemilik) "Mode terkunci penuh: AKTIF" else "Mode uji coba (belum Device Owner)", 16f)
        listOf(15, 30, 60).forEach { m ->
            k.tombol("Buka $m menit & jadikan durasi bermain") { data.edit().putInt("menit", m).apply(); buka(m) }
        }
        k.tombol("Buat soal & materi (Gemini)") { menuAi() }
        k.tombol("Unduh paket Al-Qur’an (Juz 30)") { murojaah.unduh() }
        k.tombol("Pilih surah hafalan") { murojaah.pilihSurah() }
        k.tombol("Lepas kunci & izinkan uninstall") {
            AlertDialog.Builder(this).setMessage("Yakin melepas Device Owner?")
                .setPositiveButton("Ya") { _, _ ->
                    dilepas = true; kunci.lepas()
                    layar("Kunci dilepas. Aplikasi sudah bisa di-uninstall.")
                }.setNegativeButton("Batal", null).show()
        }
    }

    private fun lupaPin() {
        val k = layar("Masukkan kode pemulihan")
        val isian = EditText(this).apply { inputType = InputType.TYPE_CLASS_NUMBER; k.addView(this) }
        k.tombol("Lanjut") {
            if (isian.text.toString() == data.getString("kode", null)) buatPin() else isian.error = "Kode salah"
        }
        k.tombol("Kembali") { mintaPin() }
    }

    private fun LinearLayout.isian(label: String, awal: String, rahasia: Boolean = false) =
        EditText(context).apply {
            hint = label; setText(awal)
            inputType = InputType.TYPE_CLASS_TEXT or
                if (rahasia) InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_TEXT_VARIATION_URI
            teks(label, 14f); addView(this)
        }

    private fun menuAi() {
        val k = layar("Buat soal & materi")
        val model = k.isian("Nama model", data.getString("geminiModel", "gemini-3.8-flash")!!)
        val key = k.isian("API key Gemini", data.getString("geminiKey", "")!!, true)
        k.tombol("Ambil API key di AI Studio") {
            jedaOrtu = System.currentTimeMillis() + 5 * 60_000
            runCatching { stopLockTask() }
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))) }
                .onFailure { pesan("Tidak ada browser di HP ini.") }
        }
        k.tombol("Tempel API key") {
            getSystemService(android.content.ClipboardManager::class.java).primaryClip
                ?.getItemAt(0)?.text?.let { key.setText(it.trim()) }
        }
        val kelas = k.isian("Kelas", "3")
        val topik = k.isian("Pelajaran dan topik", "Matematika: perkalian")
        k.tombol("Buat 10 soal") {
            val u = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions"
            val m = model.text.toString().trim()
            val rahasia = key.text.toString().trim()
            data.edit().putString("geminiModel", m).putString("geminiKey", rahasia).apply()
            val perintah = "Untuk anak SD kelas ${kelas.text} di Indonesia, topik ${topik.text}. " +
                "Tulis materi singkat (maksimal 120 kata), lalu 10 soal pilihan ganda, satu soal per baris " +
                "dengan format persis: pertanyaan|jawaban benar|salah|salah. " +
                "Tanpa nomor, tanpa markdown, jangan pakai karakter | di materi."
            val tunggu = AlertDialog.Builder(this).setMessage("Sedang membuat soal...").setCancelable(false).show()
            Thread {
                val hasil = runCatching { tanyaAi(u, rahasia, m, perintah) }
                runOnUiThread {
                    tunggu.dismiss()
                    hasil.onSuccess { periksa(it) }.onFailure { pesan("Gagal: ${it.message}") }
                }
            }.start()
        }
        k.tombol("Kembali") { menu() }
    }

    internal fun pesan(s: String) {
        AlertDialog.Builder(this).setMessage(s).setPositiveButton("OK", null).show()
    }

    /** Orang tua memeriksa hasil AI sebelum dipakai anak. */
    private fun periksa(jawaban: String) {
        val baris = jawaban.lines().map { it.trim() }
        val soal = baris.filter { b ->
            val x = b.split("|").map { it.trim() }
            x.size == 4 && x.all { it.isNotEmpty() } && x.drop(1).distinct().size == 3
        }
        if (soal.isEmpty()) return pesan("Format jawaban AI tidak terbaca. Coba lagi.")
        val materi = baris.filter { "|" !in it }.joinToString("\n").trim()
        val k = layar("Periksa dulu (${soal.size} soal)")
        k.teks("AI bisa salah. Cek kunci jawaban.", 16f)
        k.teks(materi, 16f)
        soal.forEach { val x = it.split("|"); k.teks("${x[0]}\nKunci: ${x[1]}\nLain: ${x[2]}, ${x[3]}", 16f) }
        k.tombol("Simpan & pakai") {
            data.edit().putString("soalAi", soal.joinToString("\n")).putString("materi", materi).apply()
            menu()
        }
        k.tombol("Buang") { menuAi() }
    }
}
