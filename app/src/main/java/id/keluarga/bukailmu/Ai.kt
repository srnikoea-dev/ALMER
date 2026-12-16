package id.keluarga.bukailmu

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Memanggil API berformat "chat completions". Jalankan di luar thread utama. */
fun tanyaAi(url: String, key: String, model: String, perintah: String): String {
    require(url.startsWith("https://")) { "URL harus diawali https://" }
    val c = URL(url).openConnection() as HttpURLConnection
    try {
        c.requestMethod = "POST"; c.doOutput = true
        c.connectTimeout = 20000; c.readTimeout = 90000
        c.setRequestProperty("Content-Type", "application/json")
        c.setRequestProperty("Authorization", "Bearer $key")
        val pesan = JSONObject().put("role", "user").put("content", perintah)
        val isi = JSONObject().put("model", model).put("messages", JSONArray().put(pesan))
        c.outputStream.use { it.write(isi.toString().toByteArray()) }
        if (c.responseCode !in 200..299)
            error("Kode ${c.responseCode}: " + c.errorStream?.bufferedReader()?.readText()?.take(300))
        return JSONObject(c.inputStream.bufferedReader().readText())
            .getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
    } finally { c.disconnect() }
}
