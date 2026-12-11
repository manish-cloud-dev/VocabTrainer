package com.example.toefl400

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface VocabDao {
    @Query("SELECT * FROM decks ORDER BY isBuiltIn DESC, deckId ASC")
    fun observeDecks(): Flow<List<DeckEntity>>

    @Query("SELECT * FROM decks ORDER BY isBuiltIn DESC, deckId ASC")
    suspend fun getAllDecks(): List<DeckEntity>

    @Insert
    suspend fun insertDeck(deck: DeckEntity): Long

    @Update
    suspend fun updateDeck(deck: DeckEntity)

    @Delete
    suspend fun deleteDeck(deck: DeckEntity)

    @Query("SELECT * FROM words ORDER BY word ASC")
    fun observeAllWords(): Flow<List<WordEntity>>

    @Query("""
        SELECT w.* FROM words w 
        INNER JOIN decks d ON w.deckId = d.deckId 
        WHERE d.isSelected = 1
    """)
    suspend fun getActiveWords(): List<WordEntity>

    @Query("SELECT * FROM words WHERE deckId = :deckId ORDER BY wordId ASC")
    suspend fun getWordsByDeck(deckId: Long): List<WordEntity>

    @Insert
    suspend fun insertWords(words: List<WordEntity>)

    @Insert
    suspend fun insertWord(word: WordEntity): Long

    @Update
    suspend fun updateWord(word: WordEntity)

    @Delete
    suspend fun deleteWord(word: WordEntity)

    @Query("UPDATE words SET masteryBox = 0, isMissed = 0")
    suspend fun resetAllProgress()
}

@Database(entities = [DeckEntity::class, WordEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun vocabDao(): VocabDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "toefl_400_multi_deck.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
