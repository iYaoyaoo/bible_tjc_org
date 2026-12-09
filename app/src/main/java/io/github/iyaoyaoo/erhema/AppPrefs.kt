package io.github.iyaoyaoo.erhema

import android.content.Context
import android.webkit.WebSettings

enum class UaMode {
    DEFAULT,
    DESKTOP,
    CUSTOM
}

class AppPrefs(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var uaMode: UaMode
        get() = runCatching {
            UaMode.valueOf(prefs.getString(KEY_MODE, UaMode.DEFAULT.name) ?: UaMode.DEFAULT.name)
        }.getOrDefault(UaMode.DEFAULT)
        set(value) {
            prefs.edit().putString(KEY_MODE, value.name).apply()
        }

    var customUa: String
        get() = prefs.getString(KEY_CUSTOM, "").orEmpty()
        set(value) {
            prefs.edit().putString(KEY_CUSTOM, value).apply()
        }

    var convertTraditional: Boolean
        get() = prefs.getBoolean(KEY_CONVERT, true)
        set(value) {
            prefs.edit().putBoolean(KEY_CONVERT, value).apply()
        }

    fun effectiveUa(context: Context): String {
        val custom = customUa.trim()
        return when (uaMode) {
            UaMode.DEFAULT -> WebSettings.getDefaultUserAgent(context)
            UaMode.DESKTOP -> DESKTOP_CHROME_UA
            UaMode.CUSTOM -> if (isValidUa(custom)) custom else WebSettings.getDefaultUserAgent(context)
        }
    }

    fun save(mode: UaMode, custom: String) {
        prefs.edit()
            .putString(KEY_MODE, mode.name)
            .putString(KEY_CUSTOM, custom)
            .apply()
    }

    fun reset() {
        prefs.edit().remove(KEY_MODE).remove(KEY_CUSTOM).apply()
    }

    companion object {
        const val DESKTOP_CHROME_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

        private const val PREFS_NAME = "erhema_prefs"
        private const val KEY_MODE = "ua_mode"
        private const val KEY_CUSTOM = "ua_custom"
        private const val KEY_CONVERT = "convert_traditional"

        fun isValidUa(value: String): Boolean {
            if (value.isEmpty() || value.length > 512) return false
            return value.all { it in ' '..'~' }
        }
    }
}
