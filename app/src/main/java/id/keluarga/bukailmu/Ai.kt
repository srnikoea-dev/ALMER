package id.keluarga.bukailmu

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** API Gemini asli. Jalankan di luar thread utama. */
fun tanyaAi(key: String, model: String, perintah: String): String {
    require(key.isNotEmpty()) { "API key masih kosong" }
    var terakhir = ""
    // bila model pilihan tidak tersedia/sibuk, coba model cadangan
    val calon = mutableListOf(model, "gemini-3.5-flash-lite", "gemini-3.8-flash")
    var sudahCari = false
    var n = 0
    while (n < calon.size) {
        val m = calon[n++]
        if (m.isEmpty()) continue
        val c = URL("https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent")
            .openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"; c.doOutput = true
            c.connectTimeout = 20000; c.readTimeout = 180000
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("x-goog-api-key", key)
            val bagian = JSONArray().put(JSONObject().put("text", perintah))
            val isi = JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", bagian)))
            c.outputStream.use { it.write(isi.toString().toByteArray()) }
            val kode = c.responseCode
            if (kode == 200) {
                val p = JSONObject(c.inputStream.bufferedReader().readText())
                    .getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
                return (0 until p.length()).joinToString("") { p.getJSONObject(it).optString("text") }
            }
            val detail = c.errorStream?.bufferedReader()?.readText().orEmpty()
            val pesan = runCatching { JSONObject(detail).getJSONObject("error").getString("message") }.getOrDefault(detail.take(200))
            terakhir = "Kode $kode ($m): $pesan"
            if (kode !in listOf(404, 429, 503)) break
            // 404: tanyakan ke Google model apa yang tersedia untuk key ini
            if (kode == 404 && !sudahCari) { sudahCari = true; calon.addAll(daftarModel(key).filter { it !in calon }) }
        } finally { c.disconnect() }
    }
    error(terakhir)
}

private fun daftarModel(key: String): List<String> = runCatching {
    val c = URL("https://generativelanguage.googleapis.com/v1beta/models?pageSize=200").openConnection() as HttpURLConnection
    c.setRequestProperty("x-goog-api-key", key)
    c.connectTimeout = 20000; c.readTimeout = 30000
    val a = JSONObject(c.inputStream.bufferedReader().readText()).getJSONArray("models")
    (0 until a.length()).map { a.getJSONObject(it) }
        .filter { "generateContent" in it.optString("supportedGenerationMethods") }
        .map { it.getString("name").removePrefix("models/") }
        .filter { n -> "flash" in n && listOf("image", "tts", "live", "audio").none { it in n } }
        .sortedDescending().take(4)
}.getOrDefault(emptyList())
