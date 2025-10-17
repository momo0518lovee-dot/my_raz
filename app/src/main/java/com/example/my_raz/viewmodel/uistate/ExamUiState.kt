package com.example.my_raz.viewmodel.uistate

import com.example.my_raz.model.Word
import com.google.gson.annotations.SerializedName

enum class ExamMode {
    RECOGNITION,            // Classic self-assessment mode
    LISTENING,              // Listen -> Choose Eng
    FILL_IN_THE_BLANK,      // Sentence blank -> Choose Eng
    AI_DYNAMIC_QUIZ,        // AI Generated Reading Comprehension
    AI_REINFORCED_PRACTICE  // AI Generated mixed-type practice for mistake book
}

// --- Data Models for AI-Generated Quiz ---
data class AiQuiz(
    val story: String,
    val questions: List<AiQuestion>
)

data class AiQuestion(
    val question: String,
    val options: List<String>,
    @SerializedName("correct_answer_index")
    val correctAnswerIndex: Int
)

// --- Data Models for AI-Generated Sentences ---
data class AiGeneratedSentence(val word: String, val sentence: String)
data class AiSentenceList(val sentences: List<AiGeneratedSentence>)


// --- Data Model for Word Details (with Image URL) ---
data class WordDetails(
    val ipa: String?,
    val newSentences: List<String>,
    val etymology: String?,
    val imageUrl: String? = null // Added for image generation
)

// --- REFACTORED Exam Question Model ---
sealed class ExamQuestion {
    abstract val correctWord: Word

    data class Recognition(override val correctWord: Word) : ExamQuestion()

    sealed class MultipleChoice : ExamQuestion() {
        abstract val options: List<Word>
    }

    data class Listening(override val correctWord: Word, override val options: List<Word>) : MultipleChoice()

    data class FillInTheBlank(override val correctWord: Word, override val options: List<Word>, val sentenceWithBlank: String) : MultipleChoice()
    
    data class FillWordPart(
        override val correctWord: Word,
        val wordWithBlank: String,
        val options: List<String>,
        val correctAnswer: String
    ) : ExamQuestion() // It's not a multiple choice of whole words


    data class ChineseToEnglishSelection(override val correctWord: Word, override val options: List<Word>) : MultipleChoice()

    data class Dictation(override val correctWord: Word) : ExamQuestion()

    data class AiQuizContainer(val quiz: AiQuiz) : ExamQuestion() {
        override val correctWord: Word get() = Word(id = 0, text = "AI Quiz", chineseMeaning = "", level = "", exampleSentence = null)
    }
}

// --- ENHANCED data class for tracking mistakes ---
data class ExamMistake(
    val questionContext: String,    // e.g., "单词认读", "听音选择", or the full sentence/question
    val yourAnswer: String,
    val correctAnswerText: String,
    val correctWord: Word?          // The actual Word object, nullable for AI quizzes
)
