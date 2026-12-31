package com.materialapps.gallery.data

import android.content.Context

/**
 * Android SharedPreferences-backed [PrefsStore] for `material_gallery_prefs`.
 *
 * The prefs file stores app settings, language, and favorites. Reads are
 * ClassCastException-safe and fall back to null/default values; writes use `.apply()`.
 */
class SharedPrefsStore(context: Context) : PrefsStore {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun getString(key: String): String? = try {
        prefs.getString(key, null)
    } catch (e: ClassCastException) {
        null
    }

    override fun getInt(key: String, default: Int): Int = try {
        prefs.getInt(key, default)
    } catch (e: ClassCastException) {
        default
    }

    override fun getBoolean(key: String, default: Boolean): Boolean = try {
        prefs.getBoolean(key, default)
    } catch (e: ClassCastException) {
        default
    }

    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    override fun putInt(key: String, value: Int) {
        prefs.edit().putInt(key, value).apply()
    }

    override fun putBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    companion object {
        const val PREFS_NAME = "material_gallery_prefs"
    }
}
