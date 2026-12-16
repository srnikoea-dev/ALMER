package id.keluarga.bukailmu

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Menutupi layar saat waktu bermain habis dan menghalangi anak mencopot aplikasi. */
class Penjaga : AccessibilityService() {
    private val jam = Handler(Looper.getMainLooper())
    private var tutup: View? = null
    private var depan = ""
    private val data by lazy { getSharedPreferences("data", MODE_PRIVATE) }
    private val wm by lazy { getSystemService(WindowManager::class.java) }
    private val detak = object : Runnable {
        override fun run() { periksa(); jam.postDelayed(this, 1000) }
    }

    override fun onServiceConnected() { jam.removeCallbacks(detak); jam.post(detak) }
    override fun onInterrupt() {}
    override fun onDestroy() { jam.removeCallbacks(detak); lepas(); super.onDestroy() }

    private fun diizinkan() = data.getString("pin", null) == null ||
        System.currentTimeMillis() < data.getLong("izin", 0)

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        val paket = e.packageName?.toString() ?: return
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && paket != packageName) depan = paket
        // tutup Recents; nama layarnya berbeda di tiap merek HP
        val layarIni = "${e.className} ${e.text}".lowercase()
        if (!diizinkan() && e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && paket != packageName &&
            listOf("recents", "recent apps", "aplikasi terbaru", "aplikasi terkini").any { it in layarIni }) {
            performGlobalAction(GLOBAL_ACTION_HOME)
            return
        }
        val rawan = listOf("settings", "packageinstaller", "permissioncontroller", "securitycenter")
        if (diizinkan() || rawan.none { it in paket }) return
        // hanya layar yang menyebut nama aplikasi ini yang ditutup
        if (rootInActiveWindow?.findAccessibilityNodeInfosByText("Buka dengan Ilmu")?.isNotEmpty() == true)
            performGlobalAction(GLOBAL_ACTION_HOME)
    }

    private fun periksa() {
        val telepon = listOf("dialer", "incallui", "telecom").any { it in depan }
        val perlu = !diizinkan() && !MainActivity.tampil && !telepon &&
            System.currentTimeMillis() >= data.getLong("sampai", 0)
        if (perlu) pasang() else lepas()
    }

    private fun pasang() {
        if (tutup != null) return
        val k = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48); setBackgroundColor(0xFFE3F8FF.toInt()); isClickable = true
        }
        k.addView(TextView(this).apply {
            text = "🌙 ⭐ 📚\n\nAyo murojaah dan belajar dulu!"; textSize = 32f; gravity = Gravity.CENTER
            typeface = jakarta(context, 800); setTextColor(0xFF12343B.toInt()); setPadding(0, 0, 0, 48)
        })
        fun tombol(s: String, warna: String, aksi: () -> Unit) = k.addView(Button(this).apply {
            text = s; textSize = 26f; isAllCaps = false; typeface = jakarta(context, 700)
            setTextColor(-1); background = bulat(warna); setPadding(48, 32, 48, 32)
            setOnClickListener { aksi() }
        }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 16, 0, 16) })
        tombol("Mulai tantangan", WARNA[0]) {
            lepas()
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        tombol("Panggilan darurat", WARNA[4]) {
            lepas(); depan = "dialer"
            runCatching {
                startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure { depan = "" }
        }
        wm.addView(k, WindowManager.LayoutParams(-1, -1,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE))
        tutup = k
    }

    private fun lepas() { tutup?.let { wm.removeView(it) }; tutup = null }
}
