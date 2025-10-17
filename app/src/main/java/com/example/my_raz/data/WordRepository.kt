package com.example.my_raz.data

import android.content.Context
import android.util.Log
import com.example.my_raz.model.ReviewWord
import com.example.my_raz.model.Word
import com.example.my_raz.model.WordJson
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.concurrent.atomic.AtomicInteger

class WordRepository(private val context: Context) {

    private val allWordsCache = mutableMapOf<String, List<Word>>()
    private var reviewWordsCache = mutableListOf<ReviewWord>()
    private val idCounter = AtomicInteger(0)

    companion object {
        const val WRONG_WORDS_LEVEL_ID = "错题库"
        private const val MISTAKES_FILE_NAME = "mistakes.json"
        private val ALL_LEVELS = listOf("aa", "a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k", "l", "m", "n", "o", "p", "q", "r", "s", "t", "u", "v", "w", "x", "y", "z")
        private val REVIEW_INTERVALS = listOf(1, 2, 4, 7, 15, 30, 60)
    }

    suspend fun initialize() {
        withContext(Dispatchers.IO) {
            ALL_LEVELS.forEach { level ->
                val rawWords = loadWordsFromFile("$level.json")
                allWordsCache[level] = rawWords.map { wordJson ->
                    Word(
                        id = idCounter.getAndIncrement(),
                        text = wordJson.text,
                        chineseMeaning = wordJson.chineseMeaning,
                        exampleSentence = wordJson.exampleSentence,
                        level = level
                    )
                }
            }
            reviewWordsCache = loadReviewWords().toMutableList()
        }
    }

    private fun loadWordsFromFile(fileName: String): List<WordJson> {
        return try {
            val jsonString = context.assets.open(fileName).bufferedReader().use { it.readText() }
            val listType = object : TypeToken<List<WordJson>>() {}.type
            Gson().fromJson(jsonString, listType) ?: emptyList()
        } catch (e: Exception) { // Catch all exceptions
            Log.e("WordRepository", "Failed to load or parse $fileName. Check for JSON syntax errors.", e)
            e.printStackTrace()
            emptyList() // Return an empty list for this level, preventing a crash.
        }
    }

    private fun loadReviewWords(): List<ReviewWord> {
        return try {
            val jsonString = context.openFileInput(MISTAKES_FILE_NAME).bufferedReader().use { it.readText() }
            val listType = object : TypeToken<List<ReviewWord>>() {}.type
            Gson().fromJson(jsonString, listType) ?: emptyList()
        } catch (e: Exception) { // Catches FileNotFoundException for the first run
            e.printStackTrace()
            emptyList()
        }
    }

    private suspend fun saveReviewWords() = withContext(Dispatchers.IO) {
        try {
            val jsonString = Gson().toJson(reviewWordsCache)
            context.openFileOutput(MISTAKES_FILE_NAME, Context.MODE_PRIVATE).use {
                it.write(jsonString.toByteArray())
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun getWordsByLevel(level: String): List<Word> {
        return if (level.equals(WRONG_WORDS_LEVEL_ID, ignoreCase = true)) {
            getAllMistakeWords()
        } else {
            allWordsCache[level] ?: emptyList()
        }
    }

    fun searchWords(query: String): List<Word> {
        if (query.isBlank()) {
            return emptyList()
        }
        return allWordsCache.values.flatten().filter {
            it.text.contains(query, ignoreCase = true) || it.chineseMeaning.contains(query, ignoreCase = true)
        }
    }

    fun getAllWords(): List<Word> {
        return allWordsCache.values.flatten()
    }

    private fun getAllMistakeWords(): List<Word> {
        val mistakeWordTexts = reviewWordsCache.map { it.text }.toSet()
        return allWordsCache.values.flatten().filter { it.text in mistakeWordTexts }
    }

    fun getWordsToReviewForExam(): List<Word> {
        // Return all words from the mistake book for the exam
        return getAllMistakeWords()
    }

    fun getAllLevels(): List<String> {
        return if (reviewWordsCache.isNotEmpty()) {
            listOf(WRONG_WORDS_LEVEL_ID) + ALL_LEVELS
        } else {
            ALL_LEVELS
        }
    }

    suspend fun addWordToMistakeBook(word: Word): Boolean {
        val existingReviewWord = reviewWordsCache.find { it.text == word.text }
        val isNew = if (existingReviewWord == null) {
            val newReviewWord = ReviewWord(
                text = word.text,
                lastReviewedDate = System.currentTimeMillis(),
                nextReviewDate = getNextReviewTimeMillis(0), // Review tomorrow
                masteryLevel = 0,
                wrongCount = 1
            )
            reviewWordsCache.add(newReviewWord)
            true
        } else {
            updateReviewWordProgress(word, isCorrect = false)
            false
        }
        saveReviewWords()
        return isNew
    }

    suspend fun updateReviewWordProgress(word: Word, isCorrect: Boolean) {
        val reviewWord = reviewWordsCache.find { it.text == word.text } ?: return

        val newMasteryLevel: Int
        val newWrongCount: Int

        if (isCorrect) {
            newMasteryLevel = (reviewWord.masteryLevel + 1).coerceAtMost(REVIEW_INTERVALS.size - 1)
            newWrongCount = reviewWord.wrongCount
        } else {
            newMasteryLevel = 0
            newWrongCount = reviewWord.wrongCount + 1
        }

        val updatedReviewWord = reviewWord.copy(
            lastReviewedDate = System.currentTimeMillis(),
            nextReviewDate = getNextReviewTimeMillis(newMasteryLevel),
            masteryLevel = newMasteryLevel,
            wrongCount = newWrongCount
        )

        reviewWordsCache.remove(reviewWord)
        reviewWordsCache.add(updatedReviewWord)
        saveReviewWords() // Ensure changes are persisted immediately
    }

    suspend fun removeWordFromMistakeBook(word: Word) {
        reviewWordsCache.removeAll { it.text == word.text }
        saveReviewWords()
    }

    private fun getNextReviewTimeMillis(masteryLevel: Int): Long {
        val intervalDays = REVIEW_INTERVALS.getOrElse(masteryLevel) { REVIEW_INTERVALS.last() }
        return Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, intervalDays)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun isWordInMistakeBook(word: Word): Boolean {
        return reviewWordsCache.any { it.text == word.text }
    }
}
