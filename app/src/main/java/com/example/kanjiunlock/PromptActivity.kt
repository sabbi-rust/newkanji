package com.example.kanjiunlock

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.random.Random

/** Fallback host for the quiz when the overlay window can't be used. */
class PromptActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val levels = Prefs.levels(this)
        val types = Prefs.types(this)
        val all = WordRepository.all(this)
        val words = all.filter { it.level in levels && it.type in types }
        if (words.isEmpty()) {
            finish()
            return
        }
        val vocabPool = all.filter { it.type == WordRepository.VOCAB }
        setContent {
            KanjiTheme {
                PromptScreen(words = words, vocabPool = vocabPool, onClose = { finish() })
            }
        }
    }

    /** The prompt is ephemeral: leaving it (home, screen off) closes it. */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) finish()
    }

    companion object {
        fun launch(context: Context) {
            context.startActivity(
                Intent(context, PromptActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}

/**
 * One random entry per prompt.
 *  - Vocabulary words: multiple choice (kanji shown, pick the meaning).
 *  - Single kanji: draw it from the meaning.
 */
@Composable
internal fun PromptScreen(words: List<Word>, vocabPool: List<Word>, onClose: () -> Unit) {
    val index = rememberSaveable { Random.nextInt(words.size) }
    val word = words[index.coerceIn(0, words.lastIndex)]
    val isVocab = word.type == WordRepository.VOCAB

    Surface(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth()) {
                Text(
                    if (isVocab) "Pick the meaning" else "Draw the kanji",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center),
                )
                TextButton(onClick = onClose, modifier = Modifier.align(Alignment.CenterEnd)) {
                    Text("✕")
                }
            }
            if (isVocab) ChoiceQuiz(word, vocabPool, onClose) else DrawQuiz(word, onClose)
        }
    }
}

/** Shrinks the answer text for long words so it stays on screen. */
private fun kanjiSize(text: String) = when {
    text.length <= 5 -> 44.sp
    text.length <= 8 -> 32.sp
    else -> 24.sp
}

/** The correct meaning plus three other meanings, preferring the same JLPT level, shuffled. */
private fun buildOptions(word: Word, pool: List<Word>): List<String> {
    val distractors = (pool.filter { it.level == word.level }.shuffled() + pool.shuffled())
        .map { it.meaning }
        .filter { it != word.meaning }
        .distinct()
        .take(3)
    return (distractors + word.meaning).shuffled()
}

// ---------------------------------------------------------------------------------------------
// Vocabulary: multiple choice
// ---------------------------------------------------------------------------------------------

@Composable
private fun ColumnScope.ChoiceQuiz(word: Word, pool: List<Word>, onClose: () -> Unit) {
    var hints by rememberSaveable { mutableIntStateOf(0) }       // 0, 1 (kana), 2 (meaning)
    var revealed by rememberSaveable { mutableStateOf(false) }   // answer shown, closing soon
    val wrong = remember { mutableStateListOf<String>() }
    val options = remember(word) { buildOptions(word, pool) }

    LaunchedEffect(revealed) {
        if (revealed) {
            delay(3500)
            onClose()
        }
    }

    Spacer(Modifier.height(16.dp))
    Text(
        word.kanji,
        fontSize = kanjiSize(word.kanji),
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )

    // Hint area: kana after hint 1, meaning after hint 2
    Box(Modifier.fillMaxWidth().heightIn(min = 72.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (hints >= 1 || revealed) {
                Text(word.kana, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            }
            if (hints >= 2 || revealed) {
                Text(
                    word.meaning,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (option in options) {
            val isCorrect = option == word.meaning
            val isWrong = option in wrong
            val buttonModifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            if (revealed && isCorrect) {
                Button(onClick = {}, modifier = buttonModifier) { OptionText(option) }
            } else {
                OutlinedButton(
                    onClick = {
                        if (isCorrect) {
                            revealed = true
                        } else {
                            wrong.add(option)
                        }
                    },
                    enabled = !revealed && !isWrong,
                    modifier = buttonModifier,
                    colors = ButtonDefaults.outlinedButtonColors(
                        disabledContentColor = if (isWrong) MaterialTheme.colorScheme.error else Color.Unspecified,
                    ),
                ) { OptionText(if (isWrong) "✗  $option" else option) }
            }
        }
    }

    Spacer(Modifier.height(8.dp))
    // Hint -> Hint -> Skip (then Close once the answer is showing)
    OutlinedButton(
        onClick = {
            when {
                revealed -> onClose()
                hints < 2 -> hints++
                else -> revealed = true
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            when {
                revealed -> "Close"
                hints < 2 -> "Hint"
                else -> "Skip"
            }
        )
    }
}

@Composable
private fun OptionText(text: String) {
    Text(text, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
}

// ---------------------------------------------------------------------------------------------
// Single kanji: draw it (unchanged behaviour)
// ---------------------------------------------------------------------------------------------

@Composable
private fun ColumnScope.DrawQuiz(word: Word, onClose: () -> Unit) {
    var hints by rememberSaveable { mutableIntStateOf(0) }          // 0, 1 (kana), 2 (kanji)
    var revealed by rememberSaveable { mutableStateOf(false) }      // answer shown, closing soon
    val strokes = remember { Strokes() }

    LaunchedEffect(revealed) {
        if (revealed) {
            delay(3500)
            onClose()
        }
    }

    Spacer(Modifier.height(8.dp))
    Text(
        word.meaning,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        maxLines = 4,
        overflow = TextOverflow.Ellipsis,
    )
    Spacer(Modifier.height(12.dp))

    // Hint / answer area (grows if a kanji has many readings)
    Box(Modifier.fillMaxWidth().heightIn(min = 112.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (revealed) {
                Text(
                    word.kanji,
                    fontSize = kanjiSize(word.kanji),
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )
                Text(word.kana, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            } else {
                if (hints >= 1) {
                    Text(word.kana, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                }
                if (hints >= 2) {
                    Text(word.kanji, fontSize = kanjiSize(word.kanji), textAlign = TextAlign.Center)
                }
            }
        }
    }

    DrawingPad(
        strokes = strokes,
        enabled = !revealed,
        modifier = Modifier.weight(1f).fillMaxWidth(),
    )

    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = strokes::undo,
            enabled = !revealed,
            modifier = Modifier.weight(1f),
        ) { Text("Undo") }
        OutlinedButton(
            onClick = strokes::clear,
            enabled = !revealed,
            modifier = Modifier.weight(1f),
        ) { Text("Clear") }
    }

    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // Hint -> Hint -> Skip
        OutlinedButton(
            onClick = { if (hints < 2) hints++ else revealed = true },
            enabled = !revealed,
            modifier = Modifier.weight(1f),
        ) { Text(if (hints < 2) "Hint" else "Skip") }

        Button(
            onClick = { if (revealed) onClose() else revealed = true },
            modifier = Modifier.weight(1f),
        ) { Text(if (revealed) "Close" else "Done") }
    }
}
