package com.example.kanjiunlock

import android.content.Context

/** Simple settings storage. By default the prompt is off and only N5 is enabled. */
object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("kanji_prefs", Context.MODE_PRIVATE)

    fun isEnabled(c: Context): Boolean = sp(c).getBoolean("enabled", false)

    fun setEnabled(c: Context, value: Boolean) {
        sp(c).edit().putBoolean("enabled", value).apply()
    }

    fun levels(c: Context): Set<Int> =
        sp(c).getStringSet("levels", null)
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: setOf(5)

    fun setLevels(c: Context, levels: Set<Int>) {
        sp(c).edit().putStringSet("levels", levels.map { it.toString() }.toSet()).apply()
    }

    /** Which entry types to practise: "V" = vocabulary words, "K" = single kanji. Default: both. */
    fun types(c: Context): Set<String> =
        sp(c).getStringSet("types", null)
            ?.filter { it == WordRepository.VOCAB || it == WordRepository.KANJI }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: setOf(WordRepository.VOCAB, WordRepository.KANJI)

    fun setTypes(c: Context, types: Set<String>) {
        sp(c).edit().putStringSet("types", types).apply()
    }

    /** Last unlock event the service handled, shown in the app's Status card for troubleshooting. */
    fun lastEvent(c: Context): String? = sp(c).getString("last_event", null)

    fun setLastEvent(c: Context, message: String) {
        val time = java.text.DateFormat.getTimeInstance().format(java.util.Date())
        sp(c).edit().putString("last_event", "$time - $message").apply()
    }
}
