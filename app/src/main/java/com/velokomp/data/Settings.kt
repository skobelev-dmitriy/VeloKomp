package com.velokomp.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class Prefs(
    val theme: String = "sand",
    val autoPause: Boolean = true,
    val voicePraise: Boolean = false,
)

class Settings(context: Context) {
    private val sp = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _prefs = MutableStateFlow(read())
    val prefs: StateFlow<Prefs> = _prefs

    private fun read() = Prefs(
        theme = sp.getString("theme", "sand") ?: "sand",
        autoPause = sp.getBoolean("autoPause", true),
        voicePraise = sp.getBoolean("voicePraise", false),
    )

    fun update(block: (Prefs) -> Prefs) {
        val p = block(_prefs.value)
        sp.edit()
            .putString("theme", p.theme)
            .putBoolean("autoPause", p.autoPause)
            .putBoolean("voicePraise", p.voicePraise)
            .apply()
        _prefs.value = p
    }
}
