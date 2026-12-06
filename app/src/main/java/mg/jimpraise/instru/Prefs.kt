package mg.jimpraise.instru

import android.content.Context
import android.content.SharedPreferences

class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.getSharedPreferences("jim_prefs", Context.MODE_PRIVATE)

    var pinHash: String?
        get() = sp.getString("pin_hash", null)
        set(v) { sp.edit().putString("pin_hash", v).apply() }

    var pinSalt: String?
        get() = sp.getString("pin_salt", null)
        set(v) { sp.edit().putString("pin_salt", v).apply() }

    var biometric: Boolean
        get() = sp.getBoolean("biometric", false)
        set(v) { sp.edit().putBoolean("biometric", v).apply() }

    var autoLockSeconds: Int
        get() = sp.getInt("auto_lock", 30)
        set(v) { sp.edit().putInt("auto_lock", v).apply() }

    var blockScreenshots: Boolean
        get() = sp.getBoolean("block_screenshots", false)
        set(v) { sp.edit().putBoolean("block_screenshots", v).apply() }

    var keepScreenOn: Boolean
        get() = sp.getBoolean("keep_screen_on", true)
        set(v) { sp.edit().putBoolean("keep_screen_on", v).apply() }

    var themeMode: Int
        get() = sp.getInt("theme_mode", 0)
        set(v) { sp.edit().putInt("theme_mode", v).apply() }

    var failedAttempts: Int
        get() = sp.getInt("failed_attempts", 0)
        set(v) { sp.edit().putInt("failed_attempts", v).apply() }

    var lockUntil: Long
        get() = sp.getLong("lock_until", 0L)
        set(v) { sp.edit().putLong("lock_until", v).apply() }
}
