package com.example.my_raz.viewmodel

import android.os.CountDownTimer
import android.util.Log
import com.example.my_raz.data.WordRepository
import com.example.my_raz.model.Word
import com.example.my_raz.network.AiApiHandler
import com.example.my_raz.viewmodel.uistate.ExamMistake
import com.example.my_raz.viewmodel.uistate.ExamMode
import com.example.my_raz.viewmodel.uistate.ExamQuestion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class ExamManager(
    private val repository: WordRepository,
    aiApiHandler: AiApiHandler, // Pass handler to generator
    private val coroutineScope: CoroutineScope,
    private val addWordToMistakeBook: (Word) -> Unit
) {
    private val questionGenerator = QuestionGenerator(repository, aiApiHandler)

    companion object {
        const val EXAM_DURATION_MILLIS = 10 * 60 * 1000L
    }

    private val _examQuestions = MutableStateFlow<List<ExamQuestion>>(emptyList())
    private val _currentQuestionIndex = MutableStateFlow(0)
    val currentQuestionIndex: StateFlow<Int> = _currentQuestionIndex.asStateFlow()

    val currentQuestion: StateFlow<ExamQuestion?> = combine(
        _examQuestions, _currentQuestionIndex
    ) { questions, index -> questions.getOrNull(index) }
        .stateIn(coroutineScope, SharingStarted.Lazily, null)

    private val _isExamActive = MutableStateFlow(false)
    val isExamActive: StateFlow<Boolean> = _isExamActive.asStateFlow()

    private val _showExamSummary = MutableStateFlow(false)
    val showExamSummary: StateFlow<Boolean> = _showExamSummary.asStateFlow()

    private val _examMistakes = MutableStateFlow<List<ExamMistake>>(emptyList())
    val examMistakes: StateFlow<List<ExamMistake>> = _examMistakes.asStateFlow()

    private val _currentScore = MutableStateFlow(0)
    val currentScore: StateFlow<Int> = _currentScore.asStateFlow()

    private val _timeRemainingMillis = MutableStateFlow(0L)
    val timeRemainingFormatted: StateFlow<String> = _timeRemainingMillis.map { millis ->
        String.format(
            "%02d:%02d",
            TimeUnit.MILLISECONDS.toMinutes(millis),
            TimeUnit.MILLISECONDS.toSeconds(millis) - TimeUnit.MINUTES.toSeconds(TimeUnit.MILLISECONDS.toMinutes(millis))
        )
    }.stateIn(coroutineScope, SharingStarted.Lazily, "10:00")

    val totalWordsInCurrentGroup: StateFlow<Int> = _examQuestions.map { it.size }
        .stateIn(coroutineScope, SharingStarted.Lazily, 0)

    private val _currentExamSentenceVisible = MutableStateFlow(false)
    val currentExamSentenceVisible: StateFlow<Boolean> = _currentExamSentenceVisible.asStateFlow()

    private val _mistakeBookTrigger = MutableStateFlow(0)
    val isCurrentWordInWrongBook: StateFlow<Boolean> = combine(currentQuestion, _mistakeBookTrigger) { q, _ ->
        q != null && repository.isWordInMistakeBook(q.correctWord)
    }.stateIn(coroutineScope, SharingStarted.Lazily, false)

    private val _isAiQuizLoading = MutableStateFlow(false)
    val isAiQuizLoading: StateFlow<Boolean> = _isAiQuizLoading.asStateFlow()

    private val _aiQuizError = MutableStateFlow<String?>(null)
    val aiQuizError: StateFlow<String?> = _aiQuizError.asStateFlow()

    private val _aiQuizAnswers = MutableStateFlow<Map<Int, Int>>(emptyMap())
    val aiQuizAnswers: StateFlow<Map<Int, Int>> = _aiQuizAnswers.asStateFlow()

    private var examTimer: CountDownTimer? = null
    private var isCurrentWordMarkedAsKnown = false

    fun prepareAndStartExam(examMode: ExamMode, wordsForLevel: List<Word>, levelId: String) {
        coroutineScope.launch {
            resetExamState()
            _isExamActive.value = true
            _isAiQuizLoading.value = true
            _aiQuizError.value = null
            try {
                val questions = when (examMode) {
                    ExamMode.AI_DYNAMIC_QUIZ -> questionGenerator.generateAiQuiz(wordsForLevel)
                    ExamMode.AI_REINFORCED_PRACTICE -> questionGenerator.prepareAiReinforcedPractice()
                    else -> questionGenerator.prepareStandardExam(examMode, wordsForLevel, levelId)
                }
                _examQuestions.value = questions
                startTimer()
            } catch (e: Exception) {
                Log.e("ExamManager", "Failed to prepare exam", e)
                _aiQuizError.value = e.message ?: "发生未知错误"
                _isExamActive.value = false
            } finally {
                _isAiQuizLoading.value = false
            }
        }
    }

    fun onWordKnownAndShowSentence() {
        if (!_isExamActive.value || _showExamSummary.value) return
        if (!_currentExamSentenceVisible.value) { _currentScore.value++ }
        isCurrentWordMarkedAsKnown = true
        currentQuestion.value?.correctWord?.let { word ->
            if (repository.isWordInMistakeBook(word)) {
                coroutineScope.launch { repository.updateReviewWordProgress(word, isCorrect = true) }
            }
        }
        proceedToNextQuestion()
    }

    fun onSkipWord() {
        if (!_isExamActive.value || _showExamSummary.value) return
        val current = currentQuestion.value ?: return
        handleAnswer(isCorrect = false, correctWord = current.correctWord, yourAnswerText = "跳过")
        proceedToNextQuestion()
    }

    fun showHintSentence() {
        if (!_isExamActive.value || _showExamSummary.value || _currentExamSentenceVisible.value) return
        _currentExamSentenceVisible.value = true
    }

    fun manuallyAddCurrentWordToWrongBook() {
        currentQuestion.value?.correctWord?.let { 
            addWordToMistakeBook(it) 
            _mistakeBookTrigger.value++
        }
    }

    fun submitAnswer(selectedWord: Word) {
        val current = currentQuestion.value ?: return
        if (current !is ExamQuestion.MultipleChoice) return
        val isCorrect = selectedWord.text == current.correctWord.text
        handleAnswer(isCorrect, current.correctWord, selectedWord.text)
        proceedToNextQuestion()
    }

    fun submitFillWordPartAnswer(answer: String) {
        val current = currentQuestion.value ?: return
        if (current !is ExamQuestion.FillWordPart) return
        val isCorrect = answer == current.correctAnswer
        handleAnswer(isCorrect, current.correctWord, answer)
        proceedToNextQuestion()
    }

    fun submitDictationAnswer(submittedText: String) {
        val current = currentQuestion.value ?: return
        if (current !is ExamQuestion.Dictation) return
        val isCorrect = submittedText.equals(current.correctWord.text, ignoreCase = true)
        handleAnswer(isCorrect, current.correctWord, submittedText)
        proceedToNextQuestion()
    }

    fun onAiQuizAnswerSelected(questionIndex: Int, answerIndex: Int) {
        val newAnswers = _aiQuizAnswers.value.toMutableMap()
        newAnswers[questionIndex] = answerIndex
        _aiQuizAnswers.value = newAnswers
    }

    fun submitAiQuiz() {
        val quiz = (currentQuestion.value as? ExamQuestion.AiQuizContainer)?.quiz ?: return
        var score = 0
        val mistakes = mutableListOf<ExamMistake>()

        quiz.questions.forEachIndexed { index, question ->
            val userAnswerIndex = _aiQuizAnswers.value[index]
            val isCorrect = userAnswerIndex == question.correctAnswerIndex
            if (isCorrect) {
                score++
            } else {
                mistakes.add(ExamMistake(
                    questionContext = question.question,
                    yourAnswer = userAnswerIndex?.let { question.options.getOrNull(it) } ?: "未作答",
                    correctAnswerText = question.options[question.correctAnswerIndex],
                    correctWord = null
                ))
            }
        }
        _currentScore.value = _currentScore.value + score
        _examMistakes.value = _examMistakes.value + mistakes
        stopExam(false)
    }

    private fun handleAnswer(isCorrect: Boolean, correctWord: Word, yourAnswerText: String) {
        if (isCorrect) {
            _currentScore.value++
        } else {
            val current = currentQuestion.value ?: return
            val questionContext = when (current) {
                is ExamQuestion.FillInTheBlank -> current.sentenceWithBlank
                is ExamQuestion.Listening -> "听音选择: ${current.correctWord.text}"
                is ExamQuestion.ChineseToEnglishSelection -> "中选英: ${current.correctWord.chineseMeaning}"
                is ExamQuestion.Recognition -> "单词认读: ${current.correctWord.text}"
                is ExamQuestion.Dictation -> "听写: ${current.correctWord.text}"
                is ExamQuestion.FillWordPart -> "听音填空: ${current.wordWithBlank}"
                else -> "综合练习"
            }
            _examMistakes.value = _examMistakes.value + ExamMistake(questionContext, yourAnswerText, correctWord.text, correctWord)
            addWordToMistakeBook(correctWord)
        }

        if (repository.isWordInMistakeBook(correctWord)) {
             coroutineScope.launch { repository.updateReviewWordProgress(correctWord, isCorrect = isCorrect) }
        }
    }

    private fun proceedToNextQuestion() {
        if (_currentQuestionIndex.value < _examQuestions.value.size - 1) {
            _currentQuestionIndex.value++
            _currentExamSentenceVisible.value = false
            isCurrentWordMarkedAsKnown = false
        } else {
            stopExam(false)
        }
    }

    private fun stopExam(timedOut: Boolean = false) {
        if (timedOut && currentQuestion.value is ExamQuestion.Recognition && !isCurrentWordMarkedAsKnown) {
            currentQuestion.value?.correctWord?.let { word -> handleAnswer(false, word, "超时") }
        }
        examTimer?.cancel()
        _isExamActive.value = false
        _showExamSummary.value = true
    }

    fun resetExamState() {
        examTimer?.cancel()
        _isExamActive.value = false
        _currentQuestionIndex.value = 0
        _currentScore.value = 0
        _timeRemainingMillis.value = EXAM_DURATION_MILLIS
        _showExamSummary.value = false
        _currentExamSentenceVisible.value = false
        isCurrentWordMarkedAsKnown = false
        _examMistakes.value = emptyList()
        _aiQuizError.value = null
        _aiQuizAnswers.value = emptyMap()
        _examQuestions.value = emptyList()
    }

    private fun startTimer() {
        examTimer?.cancel()
        _timeRemainingMillis.value = EXAM_DURATION_MILLIS
        examTimer = object : CountDownTimer(EXAM_DURATION_MILLIS, 1000) {
            override fun onTick(millisUntilFinished: Long) { _timeRemainingMillis.value = millisUntilFinished }
            override fun onFinish() { stopExam(timedOut = true) }
        }.start()
    }

    fun onCleared() {
        examTimer?.cancel()
    }
}
