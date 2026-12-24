package com.example.prayertimes

import android.content.Context

object Prefs {
    private const val NAME = "prayer_prefs"

    data class Cfg(val lat: Double, val lon: Double, val tz: Double, val method: String)

    private fun sp(c: Context) = c.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun load(c: Context): Cfg {
        val s = sp(c)
        return Cfg(
            s.getString("lat", null)?.toDoubleOrNull() ?: 22.8109787,
            s.getString("lon", null)?.toDoubleOrNull() ?: 89.548567653,
            s.getString("tz", null)?.toDoubleOrNull() ?: 6.0,
            s.getString("method", null) ?: "Karachi"
        )
    }

    fun save(c: Context, lat: String, lon: String, tz: String, method: String) {
        sp(c).edit().putString("lat", lat).putString("lon", lon)
            .putString("tz", tz).putString("method", method).apply()
    }

    fun saveDb(c: Context, json: String) { sp(c).edit().putString("db", json).apply() }

    fun db(c: Context): String? = sp(c).getString("db", null)
}
