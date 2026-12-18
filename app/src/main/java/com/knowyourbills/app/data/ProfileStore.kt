package com.knowyourbills.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Your name for the Profile page. One small value, so it lives in SharedPreferences (a tiny
 * key-value file) instead of a database table. Exposed as a StateFlow so the UI updates on save.
 */
class ProfileStore(context: Context) {
    private val prefs = context.getSharedPreferences("profile", Context.MODE_PRIVATE)
    private val _name = MutableStateFlow(prefs.getString(KEY_NAME, "").orEmpty())
    val name: StateFlow<String> = _name.asStateFlow()

    /** Dark mode, switched from the side drawer. Off by default: the app is designed light-first. */
    private val _dark = MutableStateFlow(prefs.getBoolean(KEY_DARK, false))
    val dark: StateFlow<Boolean> = _dark.asStateFlow()

    fun setDark(on: Boolean) {
        prefs.edit().putBoolean(KEY_DARK, on).apply()
        _dark.value = on
    }

    fun setName(name: String) {
        val clean = name.trim().take(40)
        prefs.edit().putString(KEY_NAME, clean).apply()
        _name.value = clean
    }

    private companion object {
        const val KEY_NAME = "name"
        const val KEY_DARK = "dark"
    }
}
