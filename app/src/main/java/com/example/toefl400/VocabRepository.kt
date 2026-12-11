package com.example.toefl400

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

class VocabRepository(private val context: Context) {
    private val dao = AppDatabase.getInstance(context).vocabDao()

    val decksFlow: Flow<List<DeckEntity>> = dao.observeDecks()
    val allWordsFlow: Flow<List<WordEntity>> = dao.observeAllWords()

    /** One-time seeding from bundled assets/toefl_400_vocabulary_list.txt */
    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        val existingDecks = dao.getAllDecks()
        if (existingDecks.isEmpty()) {
            val builtInDeckId = dao.insertDeck(
                DeckEntity(name = "TOEFL 400 (Built-in)", isBuiltIn = true, isSelected = true)
            )
            dao.insertDeck(
                DeckEntity(name = "My Custom Words", isBuiltIn = false, isSelected = true)
            )
            try {
                context.assets.open("toefl_400_vocabulary_list.txt").use { stream ->
                    val parsed = ToeflTextCodec.parseStream(BufferedReader(InputStreamReader(stream, Charsets.UTF_8)))
                    val entities = parsed.map {
                        WordEntity(deckId = builtInDeckId, word = it.word, definition = it.definition, example = it.example)
                    }
                    dao.insertWords(entities)
                }
            } catch (_: Exception) {
                // Asset missing fallback handled gracefully
            }
        }
    }

    suspend fun importCustomTxtDeck(uri: Uri): Result<Pair<String, Int>> = withContext(Dispatchers.IO) {
        try {
            val fileName = resolveFileName(uri).removeSuffix(".txt")
            val parsed = context.contentResolver.openInputStream(uri)?.use { stream ->
                ToeflTextCodec.parseStream(BufferedReader(InputStreamReader(stream, Charsets.UTF_8)))
            } ?: emptyList()

            if (parsed.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("No valid TOEFL numbered entries found."))
            }

            val newDeckId = dao.insertDeck(
                DeckEntity(name = fileName, isBuiltIn = false, isSelected = true)
            )
            val entities = parsed.map {
                WordEntity(deckId = newDeckId, word = it.word, definition = it.definition, example = it.example)
            }
            dao.insertWords(entities)
            Result.success(fileName to entities.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportDeckToUri(deck: DeckEntity, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val words = dao.getWordsByDeck(deck.deckId)
            val formatted = ToeflTextCodec.formatToText(deck.name, words)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(formatted.toByteArray(Charsets.UTF_8))
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun toggleDeckSelection(deck: DeckEntity) = withContext(Dispatchers.IO) {
        dao.updateDeck(deck.copy(isSelected = !deck.isSelected))
    }

    suspend fun deleteDeck(deck: DeckEntity) = withContext(Dispatchers.IO) {
        if (!deck.isBuiltIn) dao.deleteDeck(deck)
    }

    suspend fun addWord(deckId: Long, word: String, definition: String, example: String) = withContext(Dispatchers.IO) {
        dao.insertWord(
            WordEntity(deckId = deckId, word = word.trim(), definition = definition.trim(), example = example.trim())
        )
    }

    suspend fun updateWord(word: WordEntity) = withContext(Dispatchers.IO) {
        dao.updateWord(word)
    }

    suspend fun deleteWord(word: WordEntity) = withContext(Dispatchers.IO) {
        dao.deleteWord(word)
    }

    suspend fun recordAnswer(word: WordEntity, isCorrect: Boolean) = withContext(Dispatchers.IO) {
        val newBox = if (isCorrect) (word.masteryBox + 1).coerceAtMost(3) else 0
        dao.updateWord(word.copy(masteryBox = newBox, isMissed = !isCorrect))
    }

    suspend fun resetAllProgress() = withContext(Dispatchers.IO) {
        dao.resetAllProgress()
    }

    suspend fun buildSrsQueue(count: Int, onlyMissed: Boolean): List<WordEntity> = withContext(Dispatchers.IO) {
        val activeWords = dao.getActiveWords()
        if (onlyMissed) {
            return@withContext activeWords.filter { it.isMissed }.shuffled()
        }
        val weighted = activeWords.flatMap { word ->
            val weight = when (word.masteryBox) {
                0 -> 5
                1 -> 3
                2 -> 2
                else -> 1
            }
            List(weight) { word }
        }
        weighted.shuffled().distinctBy { it.wordId }.take(count)
    }

    fun getQuizOptions(target: WordEntity, pool: List<WordEntity>, mode: StudyMode): List<String> {
        val distractors = pool.filter { it.wordId != target.wordId }.shuffled().take(3)
        return if (mode == StudyMode.CONTEXT_FILL) {
            (distractors.map { it.word } + target.word).shuffled()
        } else {
            (distractors.map { it.definition } + target.definition).shuffled()
        }
    }

    private fun resolveFileName(uri: Uri): String {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && nameIdx >= 0) {
                return cursor.getString(nameIdx)
            }
        }
        return "Imported Deck"
    }
}
