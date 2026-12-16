package id.keluarga.bukailmu

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.*
import android.os.Build
import android.os.UserManager
import android.telecom.TelecomManager

/** Semua pengaturan Device Owner ada di sini. */
class Kunci(private val a: Activity) {
    private val dpm = a.getSystemService(DevicePolicyManager::class.java)
    private val admin = ComponentName(a, AdminReceiver::class.java)
    val pemilik get() = dpm.isDeviceOwnerApp(a.packageName)

    private val batasan = buildList {
        add(UserManager.DISALLOW_SAFE_BOOT)
        add(UserManager.DISALLOW_FACTORY_RESET)
        add(UserManager.DISALLOW_ADD_USER)
        if (Build.VERSION.SDK_INT >= 28) add(UserManager.DISALLOW_CONFIG_DATE_TIME)
    }

    fun pasang() {
        if (!pemilik) return
        dpm.setUninstallBlocked(admin, a.packageName, true)
        batasan.forEach { dpm.addUserRestriction(admin, it) }
        val telepon = a.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
        dpm.setLockTaskPackages(admin, listOfNotNull(a.packageName, telepon).toTypedArray())
        if (Build.VERSION.SDK_INT >= 28)
            dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS)
        val home = IntentFilter(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME); addCategory(Intent.CATEGORY_DEFAULT)
        }
        dpm.addPersistentPreferredActivity(admin, home, ComponentName(a, MainActivity::class.java))
    }

    fun lepas() {
        if (!pemilik) return
        runCatching { a.stopLockTask() }
        dpm.setUninstallBlocked(admin, a.packageName, false)
        batasan.forEach { dpm.clearUserRestriction(admin, it) }
        dpm.clearPackagePersistentPreferredActivities(admin, a.packageName)
        @Suppress("DEPRECATION") dpm.clearDeviceOwnerApp(a.packageName)
    }
}
