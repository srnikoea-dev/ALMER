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
    companion object { var tampil = false }
    private val admin by lazy { android.content.ComponentName(this, AdminReceiver::class.java) }
    private val dpm by lazy { getSystemService(android.app.admin.DevicePolicyManager::class.java) }

    private fun izinkan(menit: Int) {
        data.edit().putLong("izin", System.currentTimeMillis() + menit * 60_000L).apply()
        jedaOrtu = System.currentTimeMillis() + menit * 60_000L
    }

    override fun onPause() { super.onPause(); tampil = false; murojaah.diam() }

    val data by lazy { getSharedPreferences("data", MODE_PRIVATE) }
    private var antrean = mutableListOf<Soal>()
    private var nomor = 0
    private var skor = 0

    private val murojaah by lazy { Murojaah(this) }
    private var sibuk = false
    private var jedaOrtu = 0L

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); jedaOrtu = 0 }

    
    override fun onResume() {
        super.onResume()
        tampil = true
        if (System.currentTimeMillis() < jedaOrtu) return
        val sampai = data.getLong("sampai", 0)
        if (data.getString("pin", null) == null) buatPin()
        else if (sampai > System.currentTimeMillis()) bebas(sampai)
        else {
            if (antrean.isEmpty() && !sibuk) beranda()
        }
    }

    @Deprecated("Tombol kembali dimatikan")
    override fun onBackPressed() {}

    internal fun layar(judul: String): LinearLayout {
        val kolom = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(40, 72, 40, 72)
        }
        setContentView(ScrollView(this).apply {
            isFillViewport = true
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFFE3F8FF.toInt(), 0xFFFFF4D6.toInt()))
            addView(kolom)
        })
        kolom.teks("🌙 ⭐ 📚", 40f)
        kolom.teks(judul, 30f)
        return kolom
    }

    internal fun LinearLayout.teks(s: String, ukuran: Float) = addView(TextView(context).apply {
        text = s; textSize = maxOf(ukuran, 18f); gravity = Gravity.CENTER; setPadding(0, 8, 0, 24)
        typeface = jakarta(context, if (ukuran >= 24f) 800 else 500)
        setTextColor(0xFF12343B.toInt())
    })

    internal fun LinearLayout.tombol(s: String, aksi: () -> Unit) {
        val b = Button(context).apply {
            text = s; textSize = 24f; isAllCaps = false; typeface = jakarta(context, 700)
            setTextColor(0xFFFFFFFF.toInt()); background = bulat(WARNA[childCount % WARNA.size])
            minHeight = 160; setPadding(32, 24, 32, 24); setOnClickListener { aksi() }
        }
        addView(b, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 14, 0, 14) })
    }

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
                    .setPositiveButton("Sudah dicatat") { _, _ -> aktifkan() }.show()
            }
            else pin.error = "Minimal 6 angka"
        }
    }

    private fun aktifkan() {
        data.edit().remove("sampai").remove("lulusM").remove("lulusS").apply()
        val k = layar("Aktifkan penutup layar")
        k.teks("1. Aktifkan Aksesibilitas untuk Buka dengan Ilmu.\n2. Aktifkan Admin Perangkat.\n3. Kembali ke sini lalu tutup layar.", 20f)
        k.tombol("1. Buka Aksesibilitas") {
            izinkan(5)
            startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        k.tombol("2. Aktifkan Admin Perangkat") {
            izinkan(5)
            startActivity(Intent(android.app.admin.DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                .putExtra(android.app.admin.DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin))
        }
        k.tombol("3. 🔒 Tutup layar sekarang") {
            val aktif = android.provider.Settings.Secure.getString(contentResolver, "enabled_accessibility_services")
            if (aktif?.contains("$packageName/") == true && dpm.isAdminActive(admin)) { jedaOrtu = 0; beranda() }
            else pesan("Langkah 1 dan 2 belum aktif.")
        }
    }

    internal fun beranda() {
        antrean.clear(); sibuk = false; jedaOrtu = 0
        data.edit().remove("izin").apply()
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
                    .setPositiveButton("Lanjut") { _, _ -> nomor++; tampil() }.tampilBesar()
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
        val sisa = (sampai - System.currentTimeMillis() + 59_999) / 60_000
        val k = layar("Selamat bermain!\nSisa waktu $sisa menit")
        k.tombol("Buka HP") { moveTaskToBack(true) }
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
        k.tombol("Atur izin penutup layar") { aktifkan() }
        listOf(15, 30, 60).forEach { m ->
            k.tombol("Buka $m menit & jadikan durasi bermain") { data.edit().putInt("menit", m).apply(); buka(m) }
        }
        k.tombol("Buat soal & materi (Gemini)") { menuAi() }
        listOf(30, 29, 28).forEach { j -> k.tombol("⬇️ Unduh Juz $j") { murojaah.unduh(j) } }
        k.tombol("Pilih surah hafalan") { murojaah.pilihSurah() }
        k.tombol("🔊 Unduh audio surah hafalan") { murojaah.unduhAudio() }
        k.tombol("Izinkan uninstall (10 menit)") {
            izinkan(10)
            dpm.removeActiveAdmin(admin)
            pesan("Penjaga dimatikan 10 menit. Silakan uninstall aplikasi.")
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
            typeface = jakarta(context); textSize = 20f
            hint = label; setText(awal)
            inputType = InputType.TYPE_CLASS_TEXT or
                if (rahasia) InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_TEXT_VARIATION_URI
            teks(label, 14f); addView(this)
        }

    private fun menuAi() {
        val k = layar("Buat soal & materi")
        val model = k.isian("Nama model", data.getString("geminiModel", "gemini-3.5-flash-lite")!!)
        val key = k.isian("API key Gemini", data.getString("geminiKey", "")!!, true)
        k.tombol("Ambil API key di AI Studio") {
            izinkan(5)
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
                        val m = model.text.toString().trim().lowercase().removePrefix("models/").replace(" ", "-")
            val rahasia = key.text.toString().filterNot { it.isWhitespace() || it in "\"'" }
            data.edit().putString("geminiModel", m).putString("geminiKey", rahasia).apply()
            val perintah = "Untuk anak SD kelas ${kelas.text} di Indonesia, topik ${topik.text}. " +
                "Tulis materi singkat (maksimal 120 kata), lalu 10 soal pilihan ganda, satu soal per baris " +
                "dengan format persis: pertanyaan|jawaban benar|salah|salah. " +
                "Tanpa nomor, tanpa markdown, jangan pakai karakter | di materi."
            val tunggu = AlertDialog.Builder(this).setMessage("Sedang membuat soal...").setCancelable(false).show()
            Thread {
                val hasil = runCatching { tanyaAi(rahasia, m, perintah) }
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
