package com.outlookmanager.app.data

import android.content.Context
import com.outlookmanager.app.data.SortMode

/** 轻量设置（SharedPreferences）。 */
class AppSettings(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("app_settings", Context.MODE_PRIVATE)

    var sortMode: SortMode
        get() = SortMode.fromStored(prefs.getString(KEY_SORT_MODE, null))
        set(value) {
            prefs.edit().putString(KEY_SORT_MODE, value.name).apply()
        }

    companion object {
        private const val KEY_SORT_MODE = "sort_mode"
    }
}