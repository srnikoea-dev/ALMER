package id.talock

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
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(48, 64, 48, 64)
        }
        setContentView(ScrollView(this).apply {
            isFillViewport = true
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFFE6F7EF.toInt(), 0xFFFFFBEE.toInt()))
            addView(kolom)
        })
        val awal = judul == "TALOCK"
        kolom.addView(logo(this, if (awal) 150 else 64))
        kolom.teks(judul, if (awal) 36f else 26f)
        if (awal) kolom.teks("Murojaah Dulu, HP Kemudian", 18f)
        return kolom
    }

    internal fun LinearLayout.teks(s: String, ukuran: Float) = addView(TextView(context).apply {
        text = s; textSize = maxOf(ukuran, 18f); gravity = Gravity.CENTER; setPadding(0, 8, 0, 20)
        typeface = jakarta(context, if (ukuran >= 24f) 800 else 500)
        setTextColor(0xFF0B4F3C.toInt())
    })

    internal fun LinearLayout.tombol(s: String, warna: String = WARNA[childCount % WARNA.size], aksi: () -> Unit) {
        val garis = warna == "#FFFFFF"
        val b = Button(context).apply {
            text = s; textSize = if (garis) 19f else 24f; isAllCaps = false; typeface = jakarta(context, 700)
            setTextColor(if (garis) 0xFF0B6E55.toInt() else 0xFFFFFFFF.toInt())
            background = bulat(warna).apply { if (garis) setStroke(3, 0xFF0B6E55.toInt()) }
            stateListAnimator = null; elevation = 6f
            minHeight = if (garis) 120 else 168; setPadding(32, 24, 32, 24); setOnClickListener { aksi() }
        }
        addView(b, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 12, 0, 12) })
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
        k.teks("1. Aktifkan Aksesibilitas untuk TALOCK.\n2. Aktifkan Admin Perangkat.\n3. Kembali ke sini lalu tutup layar.", 20f)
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

    private val mapel = listOf("Matematika", "Bahasa Indonesia", "PJOK", "Bahasa Inggris",
        "Informatika", "IPAS", "PAI", "SBdP", "PKn")

    internal fun beranda() {
        antrean.clear(); sibuk = false; jedaOrtu = 0
        data.edit().remove("izin").apply()
        val poin = data.getInt("poin", 0)
        val total = data.getInt("total", 0)
        val k = layar("TALOCK")
        k.teks("Poin: " + "⭐".repeat(poin) + "☆".repeat(5 - poin) + "  $poin/5", 30f)
        k.teks("Total $total poin. Bonus 60 menit dalam ${100 - total % 100} poin lagi.", 18f)
        val gratis = data.getInt("gratis", 0)
        if (gratis > 0) k.tombol("🎁 Pakai bonus 60 menit ($gratis)") {
            data.edit().putInt("gratis", gratis - 1).apply(); buka(60)
        }
        fun tanda(n: String) = if (data.getBoolean(n, false)) " ✓" else ""
        k.tombol("📖 Murojaah Al-Qur’an" + tanda("lulusM"), "#0E7C5B") {
            if (!data.getBoolean("lulusM", false)) { sibuk = true; murojaah.mulai() }
        }
        k.tombol("✏️ Soal Pelajaran" + tanda("lulusS"), "#E8710A") { if (!data.getBoolean("lulusS", false)) mulai() }
        val stok = bank().size
        k.teks(if (stok < jumlahSoal()) "⚠️ Stok soal habis. Minta orang tua update soal." else "Stok soal: $stok", 18f)
        k.tombol("🔄 Update soal", "#FFFFFF") { mintaPin { update() } }
        val materi = data.getString("materi", "")!!
        if (materi.isNotBlank()) k.tombol("Baca materi", "#FFFFFF") {
            val m = layar("Materi"); m.teks(materi, 20f); m.tombol("Kembali") { beranda() }
        }
        k.tombol("Menu orang tua", "#FFFFFF") { mintaPin() }
        k.addView(TextView(this).apply {
            text = "Dikembangkan oleh Niko EA, M.Pd"; textSize = 14f; gravity = Gravity.CENTER
            typeface = jakarta(context); setTextColor(0xFF5C7A70.toInt()); setPadding(0, 40, 0, 0)
        })
    }

    private fun tutupAkses() {
        data.edit().remove("sampai").apply()
        beranda()
    }

    private fun jumlahSoal() = data.getInt("jmlS", 5)

    /** Format baris: mapel|pertanyaan|benar|salah|salah */
    private fun bank(): List<String> {
        data.getString("bank", null)?.let { return it.lines().filter { b -> b.isNotBlank() } }
        val awal = assets.open("soal.txt").bufferedReader().readLines().filter { it.isNotBlank() }.map { "Umum|$it" }
        simpanBank(awal)
        return awal
    }

    private fun simpanBank(b: List<String>) = data.edit().putString("bank", b.joinToString("\n")).apply()

    private fun tambahSoal(baru: List<String>): Int {
        val sudah = data.getStringSet("sudah", emptySet())!!
        val lama = bank()
        val ada = lama.map { it.split("|")[1].lowercase() }.toSet()
        val masuk = baru.distinctBy { it.split("|")[1].lowercase() }
            .filter { val t = it.split("|")[1].lowercase(); t !in ada && t !in sudah }
        simpanBank(lama + masuk)
        return masuk.size
    }

    private fun terjawab(tanya: String) {
        val sudah = data.getStringSet("sudah", emptySet())!! + tanya.substringAfter("\n").lowercase()
        data.edit().putStringSet("sudah", sudah).apply()
        simpanBank(bank().filter { it.split("|")[1] != tanya.substringAfter("\n") })
    }

    private fun mulai() {
        val stok = bank()
        if (stok.size < jumlahSoal()) return pesan("Stok soal habis. Minta orang tua menekan Update soal.")
        antrean = stok.shuffled().take(jumlahSoal()).map {
            val x = it.split("|")
            Soal("${x[0]}\n${x[1]}", x[2], x.drop(2))
        }.toMutableList()
        nomor = 0; skor = 0
        tampil()
    }

    private fun update() {
        sibuk = true
        val key = data.getString("geminiKey", "")!!
        if (key.isEmpty()) return menuAi()
        val model = data.getString("geminiModel", "gemini-3.5-flash-lite")!!
        val perintah = "Buat soal pilihan ganda untuk anak SD kelas 3 dan 4 di Indonesia. " +
            "Tepat 10 soal untuk setiap pelajaran berikut: ${mapel.joinToString()}. " +
            "Satu soal per baris, format persis: pelajaran|pertanyaan|jawaban benar|salah|salah. " +
            "Tanpa nomor, tanpa markdown, tanpa teks lain. Variasikan topik. Kode acak: ${System.currentTimeMillis()}."
        val tunggu = AlertDialog.Builder(this).setMessage("Membuat soal baru, mohon tunggu...").setCancelable(false).show()
        Thread {
            val hasil = runCatching { tanyaAi(key, model, perintah) }
            runOnUiThread {
                tunggu.dismiss()
                hasil.onSuccess { jawab ->
                    val soal = jawab.lines().map { b -> b.split("|").map { it.trim() } }
                        .filter { x -> x.size == 5 && x.all { it.isNotEmpty() } && x[0] in mapel && x.drop(2).distinct().size == 3 }
                        .map { it.joinToString("|") }
                    val n = tambahSoal(soal)
                    beranda(); pesan("$n soal baru ditambahkan.")
                }.onFailure { beranda(); pesan("Gagal: ${it.message}") }
            }
        }.start()
    }

    private fun tampil() {
        if (nomor >= antrean.size) return selesai()
        val s = antrean[nomor]
        val k = layar("Soal ${nomor + 1} dari ${antrean.size}")
        k.teks(s.tanya, 24f)
        s.pilihan.shuffled().forEach { p ->
            k.tombol(p) {
                val betul = p == s.benar
                bunyi(this, betul)
                if (betul) { skor++; terjawab(s.tanya) }
                AlertDialog.Builder(this).setCancelable(false)
                    .setTitle(if (betul) "Benar, hebat!" else "Belum tepat")
                    .setMessage(if (betul) "" else "Jawaban yang benar:\n${s.benar}")
                    .setPositiveButton("Lanjut") { _, _ -> nomor++; tampil() }.tampilBesar()
            }
        }
    }

    private fun selesai() {
        val perlu = (antrean.size * 4 + 4) / 5
        val jumlah = antrean.size
        if (skor >= perlu) lulus("lulusS")
        else {
            antrean.clear()
            val k = layar("Benar $skor dari $jumlah. Perlu $perlu. Ayo coba lagi!")
            k.tombol("Ulangi") { mulai() }
            k.tombol("Kembali") { beranda() }
        }
    }

    fun lulus(nama: String) {
        data.edit().putBoolean(nama, true).apply()
        if (!(data.getBoolean("lulusM", false) && data.getBoolean("lulusS", false))) {
            beranda(); pesan("Lulus! Selesaikan satu tantangan lagi untuk dapat 1 poin.")
            return
        }
        val total = data.getInt("total", 0) + 1
        val poin = data.getInt("poin", 0) + 1
        val bonus = total % 100 == 0
        data.edit().remove("lulusM").remove("lulusS").putInt("total", total).putInt("poin", poin % 5)
            .putInt("gratis", data.getInt("gratis", 0) + if (bonus) 1 else 0).apply()
        if (poin >= 5) buka(data.getInt("menit", 30)) else beranda()
        pesan((if (poin >= 5) "5 poin terkumpul, HP terbuka!" else "Kamu dapat 1 poin!") +
            if (bonus) "\n🎁 100 poin! Kamu dapat bonus 60 menit." else "")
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
        k.tombol("🔒 Tutup akses sekarang", "#C92A2A") { tutupAkses() }
        k.tombol("Buka HP") { moveTaskToBack(true) }
        k.tombol("Menu orang tua") { mintaPin() }
    }

    private fun mintaPin(lanjut: () -> Unit = { menu() }) {
        sibuk = true
        val k = layar("Menu orang tua")
        val pin = inputPin(k)
        k.tombol("Masuk") {
            if (pin.text.toString() == data.getString("pin", null)) lanjut() else pin.error = "PIN salah"
        }
        k.tombol("Lupa PIN") { lupaPin() }
        k.tombol("Kembali") { onResume(); if (data.getLong("sampai", 0) <= System.currentTimeMillis()) beranda() }
    }

    private fun menu() {
        val k = layar("Pengaturan")
        k.tombol("Atur izin penutup layar") { aktifkan() }
        fun pilih(label: String, kunci: String, awal: Int, opsi: List<Int>, satuan: String) {
            k.tombol("$label: ${data.getInt(kunci, awal)} $satuan") {
                AlertDialog.Builder(this).setTitle(label)
                    .setItems(opsi.map { "$it $satuan" }.toTypedArray()) { _, i ->
                        data.edit().putInt(kunci, opsi[i]).apply(); menu()
                    }.show()
            }
        }
        pilih("Durasi buka layar", "menit", 30, listOf(15, 30, 60, 120), "menit")
        pilih("Soal murojaah", "jmlM", 5, listOf(3, 5, 10, 15), "soal")
        pilih("Soal pelajaran", "jmlS", 5, listOf(3, 5, 10, 15), "soal")
        k.tombol("🔒 Tutup akses tanpa tantangan", "#C92A2A") { tutupAkses() }
        k.tombol("Buka sekarang (tanpa tantangan)") { buka(data.getInt("menit", 30)) }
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
            tambahSoal(soal.map { b -> "Tambahan|" + b.split("|").joinToString("|") { it.trim() } })
            data.edit().putString("materi", materi).apply()
            menu()
        }
        k.tombol("Buang") { menuAi() }
    }
}
