package com.example.toefl400

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class MasteryLevel(val label: String, val box: Int) {
    NEW("New", 0),
    LEARNING("Learning", 1),
    REVIEW("Review", 2),
    MASTERED("Mastered", 3);

    companion object {
        fun fromBox(box: Int): MasteryLevel = entries.find { it.box == box } ?: NEW
    }
}

enum class StudyMode(val title: String) {
    DEFINITION_QUIZ("SRS Definition Quiz"),
    CONTEXT_FILL("Fill-in-the-Blank"),
    FLASHCARDS("Flip Flashcards"),
    MISSED_DECK("Missed Words Review")
}

enum class ScreenState {
    MENU, PLAYING, FLASHCARD_STUDY, DECK_MANAGER, STOPPED, FINISHED
}

@Entity(tableName = "decks")
data class DeckEntity(
    @PrimaryKey(autoGenerate = true) val deckId: Long = 0,
    val name: String,
    val isBuiltIn: Boolean = false,
    val isSelected: Boolean = true
)

@Entity(
    tableName = "words",
    foreignKeys = [
        ForeignKey(
            entity = DeckEntity::class,
            parentColumns = ["deckId"],
            childColumns = ["deckId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("deckId")]
)
data class WordEntity(
    @PrimaryKey(autoGenerate = true) val wordId: Long = 0,
    val deckId: Long,
    val word: String,
    val definition: String,
    val example: String,
    val masteryBox: Int = 0,
    val isMissed: Boolean = false
) {
    val masteryLevel: MasteryLevel
        get() = MasteryLevel.fromBox(masteryBox)

    fun maskedExample(): String {
        if (example.isBlank()) return "_______"
        val regex = Regex("\\b${Regex.escape(word)}\\w*\\b", RegexOption.IGNORE_CASE)
        return if (regex.containsMatchIn(example)) {
            regex.replace(example, "_______")
        } else {
            example.replace(word, "_______", ignoreCase = true)
        }
    }
}
