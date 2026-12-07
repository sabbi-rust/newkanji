package com.example.kanjiunlock

import android.content.Context

data class Word(
    val level: Int,      // 5 = N5 ... 1 = N1
    val type: String,    // "V" = vocabulary word, "K" = single kanji
    val kanji: String,
    val kana: String,    // reading(s); for single kanji this lists on/kun readings
    val meaning: String,
)

/**
 * Loads assets/words.txt. Format, one entry per line:
 *   level|type|kanji|kana or readings|english meaning
 * Lines starting with # are comments. Add your own lines to extend the list.
 */
object WordRepository {
    const val VOCAB = "V"
    const val KANJI = "K"

    @Volatile
    private var cache: List<Word>? = null

    fun all(context: Context): List<Word> =
        cache ?: synchronized(this) {
            cache ?: load(context.applicationContext).also { cache = it }
        }

    private fun load(context: Context): List<Word> =
        context.assets.open("words.txt").bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .mapNotNull { line ->
                    val p = line.split("|")
                    if (p.size < 5) return@mapNotNull null
                    val level = p[0].trim().toIntOrNull() ?: return@mapNotNull null
                    Word(level, p[1].trim(), p[2].trim(), p[3].trim(), p[4].trim())
                }
                .toList()
        }
}
