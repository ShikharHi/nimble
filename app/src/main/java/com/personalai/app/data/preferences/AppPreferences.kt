package com.personalai.app.data.preferences

import android.content.Context
import android.content.SharedPreferences

/** Keeps the historical preference file name so upgrades retain existing settings. */
class AppPreferences(context: Context) {
    private val values = context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
    fun getString(key: String, fallback: String): String = values.getString(key, fallback) ?: fallback
    fun getBoolean(key: String, fallback: Boolean): Boolean = values.getBoolean(key, fallback)
    fun getInt(key: String, fallback: Int): Int = values.getInt(key, fallback)
    fun putString(key: String, value: String) { values.edit().putString(key, value).apply() }
    fun putBoolean(key: String, value: Boolean) { values.edit().putBoolean(key, value).apply() }
    fun remove(key: String) { values.edit().remove(key).apply() }
    fun edit(): SharedPreferences.Editor = values.edit()
    fun shared(): SharedPreferences = values
    companion object { const val FILE_NAME = "MainActivity" }
}
