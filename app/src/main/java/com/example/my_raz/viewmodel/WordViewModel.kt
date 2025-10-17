package com.example.my_raz.viewmodel

import android.app.Application
import android.os.CountDownTimer
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.my_raz.data.WordRepository
import com.example.my_raz.model.Word
import com.example.my_raz.network.AiApiHandler
import com.example.my_raz.viewmodel.uistate.*
import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.TimeUnit

class WordViewModel(application: Application) : AndroidViewModel(application), TextToSpeech.OnInitListener {

    private val repository = WordRepository(application.applicationContext)
    private var tts: TextToSpeech? = null
    private val aiApiHandler = AiApiHandler()
    private val gson = Gson()

    companion object {
        const val EXAM_GROUP_SIZE = 10
        const val EXAM_DURATION_MILLIS = 10 * 60 * 1000L
        const val OPTION_COUNT = 4
        const val AI_QUIZ_WORD_COUNT = 5
    }

    private val _levels = MutableStateFlow<List<String>>(emptyList())
    val levels: StateFlow<List<String>> = _levels.asStateFlow()

    private val _selectedLevel = MutableStateFlow<String?>(null)
    val selectedLevel: StateFlow<String?> = _selectedLevel.asStateFlow()

    private val _currentWords = MutableStateFlow<List<Word>>(emptyList())
    val currentWords: StateFlow<List<Word>> = _currentWords.asStateFlow()

    private val _examMode = MutableStateFlow(ExamMode.RECOGNITION)
    val examMode: StateFlow<ExamMode> = _examMode.asStateFlow()

    private val _examQuestions = MutableStateFlow<List<ExamQuestion>>(emptyList())
    private val _currentQuestionIndex = MutableStateFlow(0)
    val currentQuestionIndex: StateFlow<Int> = _currentQuestionIndex.asStateFlow()
    val currentQuestion: StateFlow<ExamQuestion?> = combine(
        _examQuestions, _currentQuestionIndex
    ) { questions, index -> questions.getOrNull(index) }
        .stateIn(viewModelScope, SharingStarted.Lazily, null)

    val isCurrentWordInWrongBook: StateFlow<Boolean> = currentQuestion.map { q ->
        q != null && repository.isWordInMistakeBook(q.correctWord)
    }.stateIn(viewModelScope, SharingStarted.Lazily, false)

    private val _currentExamSentenceVisible = MutableStateFlow(false)
    val currentExamSentenceVisible: StateFlow<Boolean> = _currentExamSentenceVisible.asStateFlow()
    private var isCurrentWordMarkedAsKnown = false

    private val _showListeningWordHint = MutableStateFlow(false)
    val showListeningWordHint: StateFlow<Boolean> = _showListeningWordHint.asStateFlow()

    private val _isAiQuizLoading = MutableStateFlow(false)
    val isAiQuizLoading: StateFlow<Boolean> = _isAiQuizLoading.asStateFlow()
    private val _aiQuiz = MutableStateFlow<AiQuiz?>(null)
    val aiQuiz: StateFlow<AiQuiz?> = _aiQuiz.asStateFlow()
    private val _aiQuizError = MutableStateFlow<String?>(null)
    val aiQuizError: StateFlow<String?> = _aiQuizError.asStateFlow()
    private val _aiQuizAnswers = MutableStateFlow<Map<Int, Int>>(emptyMap())
    val aiQuizAnswers: StateFlow<Map<Int, Int>> = _aiQuizAnswers.asStateFlow()

    private val _selectedWordForDetail = MutableStateFlow<Word?>(null)
    val selectedWordForDetail: StateFlow<Word?> = _selectedWordForDetail.asStateFlow()
    private val _wordDetails = MutableStateFlow<WordDetails?>(null)
    val wordDetails: StateFlow<WordDetails?> = _wordDetails.asStateFlow()
    private val _isWordDetailLoading = MutableStateFlow(false)
    val isWordDetailLoading: StateFlow<Boolean> = _isWordDetailLoading.asStateFlow()
    private val _wordDetailError = MutableStateFlow<String?>(null)
    val wordDetailError: StateFlow<String?> = _wordDetailError.asStateFlow()

    private var examTimer: CountDownTimer? = null
    private val _timeRemainingMillis = MutableStateFlow(0L)
    val timeRemainingFormatted: StateFlow<String> = _timeRemainingMillis.map { millis ->
        String.format(
            "%02d:%02d",
            TimeUnit.MILLISECONDS.toMinutes(millis),
            TimeUnit.MILLISECONDS.toSeconds(millis) - TimeUnit.MINUTES.toSeconds(
                TimeUnit.MILLISECONDS.toMinutes(millis)
            )
        )
    }.stateIn(viewModelScope, SharingStarted.Lazily, "10:00")

    private val _currentScore = MutableStateFlow(0)
    val currentScore: StateFlow<Int> = _currentScore.asStateFlow()

    private val _isExamActive = MutableStateFlow(false)
    val isExamActive: StateFlow<Boolean> = _isExamActive.asStateFlow()

    private val _showExamSummary = MutableStateFlow(false)
    val showExamSummary: StateFlow<Boolean> = _showExamSummary.asStateFlow()

    val totalWordsInCurrentGroup: StateFlow<Int> =
        combine(_examQuestions, _aiQuiz) { questions, aiQuiz ->
            val activeAiQuiz = questions.firstOrNull() as? ExamQuestion.AiQuizContainer
            activeAiQuiz?.quiz?.questions?.size ?: questions.size
        }.stateIn(viewModelScope, SharingStarted.Lazily, 0)

    private val _examMistakes = MutableStateFlow<List<ExamMistake>>(emptyList())
    val examMistakes: StateFlow<List<ExamMistake>> = _examMistakes.asStateFlow()

    private val _bigModelResponse = MutableStateFlow("")
    val bigModelResponse: StateFlow<String> = _bigModelResponse.asStateFlow()
    private val _isBigModelLoading = MutableStateFlow(false)
    val isBigModelLoading: StateFlow<Boolean> = _isBigModelLoading.asStateFlow()

    init {
        tts = TextToSpeech(application.applicationContext, this)
        viewModelScope.launch {
            repository.initialize()
            loadLevels()
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts?.language = Locale.US
    }

    fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "")
    }

    override fun onCleared() {
        super.onCleared()
        tts?.stop()
        tts?.shutdown()
    }

    private fun loadLevels() {
        viewModelScope.launch {
            _levels.value = repository.getAllLevels()
            val currentSelected = _selectedLevel.value
            if (currentSelected == null || !_levels.value.contains(currentSelected)) {
                _levels.value.firstOrNull()?.let { selectLevel(it) }
            }
        }
    }

    fun selectLevel(level: String) {
        _selectedLevel.value = level
        viewModelScope.launch {
            if (level != WordRepository.WRONG_WORDS_LEVEL_ID) {
                _examMode.value = ExamMode.RECOGNITION
            }
            _currentWords.value = repository.getWordsByLevel(level).distinctBy { it.id }
            resetAndPrepareForNewLevelExam()
        }
    }

    fun setExamMode(mode: ExamMode) {
        _examMode.value = mode
    }

    private fun resetAndPrepareForNewLevelExam() {
        examTimer?.cancel()
        _isExamActive.value = false
        _currentQuestionIndex.value = 0
        _currentScore.value = 0
        _timeRemainingMillis.value = EXAM_DURATION_MILLIS
        _showExamSummary.value = false
        _currentExamSentenceVisible.value = false
        _showListeningWordHint.value = false
        isCurrentWordMarkedAsKnown = false
        _examMistakes.value = emptyList()
        _aiQuiz.value = null
        _aiQuizError.value = null
        _aiQuizAnswers.value = emptyMap()
    }

    fun startExam() {
        viewModelScope.launch {
            resetAndPrepareForNewLevelExam()
            _isExamActive.value = true
            _isAiQuizLoading.value = true
            _aiQuizError.value = null
            try {
                prepareExam()
            } catch (e: Exception) {
                Log.e("WordViewModel", "Failed to prepare exam", e)
                _aiQuizError.value = "准备考试失败: ${e.message}"
                _isExamActive.value = false
            } finally {
                _isAiQuizLoading.value = false
            }
        }
    }

    private suspend fun prepareExam() {
        when (_examMode.value) {
            ExamMode.AI_DYNAMIC_QUIZ -> {
                generateAiQuiz()
                return
            }
            ExamMode.AI_REINFORCED_PRACTICE -> {
                prepareAiReinforcedPractice()
                return
            }
            else -> {
                val wordsForExamSource = if (_selectedLevel.value.equals(WordRepository.WRONG_WORDS_LEVEL_ID, ignoreCase = true)) {
                    repository.getWordsToReviewForExam().distinctBy { it.id }
                } else {
                    _currentWords.value
                }
                val shuffledWordsForExam = wordsForExamSource.shuffled().take(EXAM_GROUP_SIZE)
                if (shuffledWordsForExam.isEmpty()) {
                    _isExamActive.value = false
                    return
                }
                val allWordsForDistractors = repository.getAllWords()
                if (allWordsForDistractors.size < OPTION_COUNT) {
                    _aiQuizError.value = "单词库总词量不足，无法生成选项。"
                    _isExamActive.value = false
                    return
                }
                when (_examMode.value) {
                    ExamMode.RECOGNITION -> {
                        _examQuestions.value = shuffledWordsForExam.map { ExamQuestion.Recognition(it) }
                    }
                    ExamMode.LISTENING -> {
                        _examQuestions.value = generateListeningQuestions(shuffledWordsForExam, allWordsForDistractors)
                    }
                    ExamMode.FILL_IN_THE_BLANK -> {
                        _examQuestions.value = generateAiFillInTheBlankQuestions(shuffledWordsForExam, allWordsForDistractors)
                    }
                    else -> {}
                }
                if (_examQuestions.value.isNotEmpty()) {
                    startTimer()
                } else {
                    _aiQuizError.value = "无法生成有效的考题。"
                    _isExamActive.value = false
                }
            }
        }
    }

    private fun generateListeningQuestions(examWords: List<Word>, allWords: List<Word>): List<ExamQuestion> {
        return examWords.mapNotNull { correctWord ->
            val distractors = allWords.filter { it.text != correctWord.text }.shuffled().take(OPTION_COUNT - 1)
            if (distractors.size < OPTION_COUNT - 1) return@mapNotNull null
            val options = (distractors + correctWord).shuffled()
            ExamQuestion.Listening(correctWord, options)
        }
    }

    private suspend fun generateAiFillInTheBlankQuestions(examWords: List<Word>, allWords: List<Word>): List<ExamQuestion> {
        val wordListJson = gson.toJson(examWords.map { it.text })
        val prompt = """你是一位专业的少儿英语出题老师。请为以下 JSON 数组中的每一个单词，创作一个适合8-10岁儿童理解的、全新的、地道的英文例句。请确保每个例句都清晰地使用了对应的单词。请严格按照 JSON 格式返回结果，不要添加任何额外的解释或标记。\n\n输入：\n$wordListJson\n\n输出格式示例：\n{\n  "sentences": [\n    {"word": "apple", "sentence": "I ate a red apple for a snack."}\n  ]\n}\n"""
        val aiResponse = aiApiHandler.createChatCompletion(prompt)
        if (aiResponse != null) {
            try {
                val cleanedJson = aiResponse.trim().removePrefix("'''json").removeSuffix("'''")
                val type = object : TypeToken<AiSentenceList>() {}.type
                val aiSentences: AiSentenceList = gson.fromJson(cleanedJson, type)
                val sentenceMap = aiSentences.sentences.associateBy({ it.word.lowercase() }, { it.sentence })
                val questions = examWords.mapNotNull { correctWord ->
                    val sentence = sentenceMap[correctWord.text.lowercase()]
                    if (sentence == null || !sentence.contains(correctWord.text, ignoreCase = true)) {
                        null
                    } else {
                        val distractors = allWords.filter { it.text != correctWord.text }.shuffled().take(OPTION_COUNT - 1)
                        if (distractors.size < OPTION_COUNT - 1) return@mapNotNull null
                        val options = (distractors + correctWord).shuffled()
                        val sentenceWithBlank = sentence.replace(correctWord.text, "_____", ignoreCase = true)
                        ExamQuestion.FillInTheBlank(correctWord, options, sentenceWithBlank)
                    }
                }
                if (questions.isNotEmpty()) return questions
            } catch (e: Exception) {
                Log.e("WordViewModel", "Failed to parse AI sentences, falling back.", e)
            }
        }
        return generateSimpleFillInTheBlankQuestions(examWords, allWords)
    }

    private fun generateSimpleFillInTheBlankQuestions(examWords: List<Word>, allWords: List<Word>): List<ExamQuestion> {
        return examWords.mapNotNull { correctWord ->
            val distractors = allWords.filter { it.text != correctWord.text }.shuffled().take(OPTION_COUNT - 1)
            if (distractors.size < OPTION_COUNT - 1) return@mapNotNull null
            val options = (distractors + correctWord).shuffled()

            val sentence = correctWord.exampleSentence
            if (sentence.isNullOrBlank() || !sentence.contains(correctWord.text, ignoreCase = true)) return@mapNotNull null
            val sentenceWithBlank = sentence.replace(correctWord.text, "_____", ignoreCase = true)
            ExamQuestion.FillInTheBlank(correctWord, options, sentenceWithBlank)
        }
    }

    fun onWordSelectedForDetail(word: Word) {
        _selectedWordForDetail.value = word
        _wordDetails.value = null
        _wordDetailError.value = null
        fetchWordDetails(word)
    }

    fun clearWordDetails() {
        _selectedWordForDetail.value = null
        _wordDetails.value = null
        _wordDetailError.value = null
    }

    private fun fetchWordDetails(word: Word) {
        viewModelScope.launch {
            _isWordDetailLoading.value = true
            try {
                val ipaPrompt = "请给出单词 '${word.text}' 的美式英语国际音标 (IPA)，并只返回音标，例如 /wɜːrd/ 或 [wɜːrd]。不要包含任何额外的解释。"
                val sentencesPrompt = "请为单词 '${word.text}' 创作3个适合6-8岁孩子阅读的、全新的英文例句。请只返回例句，每个例句占一行，不要带序号。"
                val etymologyPrompt = "请用通俗易懂的中文，解释单词 '${word.text}' 的词根、前缀和后缀，并举1-2个包含相同词根的单词作为例子。如果这个单词过于简单，没有可分析的词根，请直接返回'这个单词很简单，没有可分析的词根词缀。'"
                val imagePrompt = "A cute and simple cartoon of a ${word.text}, suitable for a 6-year-old child, clean background."

                val ipaDeferred = async(Dispatchers.IO) { aiApiHandler.createChatCompletion(ipaPrompt) }
                val sentencesDeferred = async(Dispatchers.IO) { aiApiHandler.createChatCompletion(sentencesPrompt) }
                val etymologyDeferred = async(Dispatchers.IO) { aiApiHandler.createChatCompletion(etymologyPrompt) }
                val imageDeferred = async(Dispatchers.IO) { aiApiHandler.createImage(imagePrompt) }

                val ipaResult = ipaDeferred.await()
                val sentencesResult = sentencesDeferred.await()
                val etymologyResult = etymologyDeferred.await()
                val imageUrlResult = imageDeferred.await()

                if (ipaResult == null && sentencesResult == null && etymologyResult == null && imageUrlResult == null) {
                    _wordDetailError.value = "获取单词详情失败，AI模型未返回任何有效数据。"
                } else {
                    val sentences = sentencesResult?.lines()?.filter { it.isNotBlank() } ?: emptyList()
                    _wordDetails.value = WordDetails(
                        ipa = ipaResult?.trim(),
                        newSentences = sentences,
                        etymology = etymologyResult?.trim(),
                        imageUrl = imageUrlResult
                    )
                }
            } catch (e: Exception) {
                Log.e("WordViewModel", "Failed to fetch word details", e)
                _wordDetailError.value = "加载详情时发生未知错误: ${e.message}"
            } finally {
                _isWordDetailLoading.value = false
            }
        }
    }

    fun onWordKnownAndShowSentence() {
        if (!_isExamActive.value || _showExamSummary.value) return
        if (!_currentExamSentenceVisible.value) { _currentScore.value++ }
        isCurrentWordMarkedAsKnown = true
        currentQuestion.value?.correctWord?.let { word ->
            if (repository.isWordInMistakeBook(word)) {
                repository.updateReviewWordProgress(word, isCorrect = true)
            }
        }
        proceedToNextAdvancedQuestion()
    }

    fun onSkipWord() {
        if (!_isExamActive.value || _showExamSummary.value) return
        val current = currentQuestion.value ?: return
        handleAnswer(isCorrect = false, correctWord = current.correctWord, yourAnswerText = "跳过")
        proceedToNextAdvancedQuestion()
    }

    fun showHintSentence() {
        if (!_isExamActive.value || _showExamSummary.value || _currentExamSentenceVisible.value) return
        _currentExamSentenceVisible.value = true
    }

    fun manuallyAddCurrentWordToWrongBook() {
        currentQuestion.value?.correctWord?.let { addWordToMistakeBook(it) }
    }

    fun showListeningWordHint() {
        _showListeningWordHint.value = true
    }

    fun submitAnswer(selectedWord: Word) {
        val current = currentQuestion.value ?: return
        if (current !is ExamQuestion.MultipleChoice) return
        val isCorrect = selectedWord.text == current.correctWord.text
        handleAnswer(isCorrect, current.correctWord, selectedWord.text)
        proceedToNextAdvancedQuestion()
    }

    fun submitDictationAnswer(submittedText: String) {
        val current = currentQuestion.value ?: return
        if (current !is ExamQuestion.Dictation) return
        val isCorrect = submittedText.equals(current.correctWord.text, ignoreCase = true)
        handleAnswer(isCorrect, current.correctWord, submittedText)
        proceedToNextAdvancedQuestion()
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
                else -> "综合练习"
            }
            val mistake = ExamMistake(questionContext, yourAnswerText, correctWord.text, correctWord)
            _examMistakes.value = _examMistakes.value + mistake
        }
        if (_selectedLevel.value == WordRepository.WRONG_WORDS_LEVEL_ID) {
            repository.updateReviewWordProgress(correctWord, isCorrect = isCorrect)
        } else if (!isCorrect) {
            addWordToMistakeBook(correctWord)
        }
    }

    private fun proceedToNextAdvancedQuestion() {
        if (_currentQuestionIndex.value < _examQuestions.value.size - 1) {
            _currentQuestionIndex.value++
            _showListeningWordHint.value = false
            _currentExamSentenceVisible.value = false
            isCurrentWordMarkedAsKnown = false
        } else {
            stopExam(false)
        }
    }

    private suspend fun generateAiQuiz() {
        _aiQuizError.value = null
        _aiQuiz.value = null
        try {
            val wordsForStory = _currentWords.value.shuffled().take(AI_QUIZ_WORD_COUNT)
            if (wordsForStory.size < AI_QUIZ_WORD_COUNT) {
                _aiQuizError.value = "当前级别单词数量不足，无法生成AI考题。"
                _isExamActive.value = false
                return
            }
            val wordListString = wordsForStory.joinToString(", ") { it.text }
            val storyPrompt = "请你扮演一位专业的少儿英语出题老师。请用以下这几个单词：'$wordListString'，创作一篇适合8-10岁孩子阅读的、不超过150个单词的英文小故事。故事内容必须健康、积极、有趣。"
            val storyResponse = aiApiHandler.createChatCompletion(storyPrompt)

            if (storyResponse.isNullOrBlank()) {
                _aiQuizError.value = "生成故事失败，请检查网络或稍后重试。"
                _isExamActive.value = false
                return
            }

            val questionsPrompt = """请根据以下英文故事：\n\n`${storyResponse}`\n\n为这个故事出3道英文单项选择题，考察孩子对故事内容的理解。请遵循以下要求：\n1. 每道题有4个选项。\n2. 只有一个正确答案。\n3. 题目和选项都必须是英文。\n4. 必须严格按照以下JSON格式返回，不要包含任何额外的解释或标记：\n{\n  "questions": [\n    {\n      "question": "问题1的题干",\n      "options": ["选项A", "选项B", "选项C", "选项D"],\n      "correct_answer_index": 0\n    }\n  ]\n}\n"""
            val questionsResponse = aiApiHandler.createChatCompletion(questionsPrompt)

            if (questionsResponse.isNullOrBlank()) {
                _aiQuizError.value = "生成题目失败，请检查网络或稍后重试。"
                _isExamActive.value = false
                return
            }

            try {
                val cleanedJson = questionsResponse.trim().removePrefix("'''json").removeSuffix("'''")
                val quizData = gson.fromJson(cleanedJson, AiQuiz::class.java)
                val container = ExamQuestion.AiQuizContainer(AiQuiz(story = storyResponse, questions = quizData.questions))
                _examQuestions.value = listOf(container)
                _aiQuiz.value = container.quiz
                _showExamSummary.value = false
                _currentScore.value = 0
                startTimer()
            } catch (e: JsonSyntaxException) {
                Log.e("WordViewModel", "Failed to parse AI questions JSON", e)
                _aiQuizError.value = "无法解析AI返回的题目格式。\n原始数据: $questionsResponse"
                _isExamActive.value = false
            }

        } catch (e: Exception) {
            Log.e("WordViewModel", "AI Quiz generation failed", e)
            _aiQuizError.value = "发生未知错误: ${e.message}"
            _isExamActive.value = false
        } finally {
            _isAiQuizLoading.value = false
        }
    }

    private suspend fun prepareAiReinforcedPractice() {
        val reviewWords = repository.getWordsToReviewForExam().distinctBy { it.id }
        if (reviewWords.isEmpty()) {
            _aiQuizError.value = "错题库是空的，太棒了！"
            _isExamActive.value = false
            return
        }

        val allWords = repository.getAllWords()
        val questions = mutableListOf<ExamQuestion>()

        val wordsForAiSentences = reviewWords.filter { it.exampleSentence.isNullOrBlank() }
        val aiSentenceMap = if (wordsForAiSentences.isNotEmpty()) {
            fetchAiSentencesForWords(wordsForAiSentences)
        } else {
            emptyMap()
        }

        reviewWords.shuffled().forEach { word ->
            val questionTypes = mutableListOf(0, 1, 2)
            questionTypes.shuffle()

            for (type in questionTypes) {
                val q = when (type) {
                    0 -> ExamQuestion.Dictation(word)
                    1 -> {
                        val distractors = allWords.filter { it.text != word.text }.shuffled().take(OPTION_COUNT - 1)
                        if (distractors.size == OPTION_COUNT - 1) {
                            val options = (distractors + word).shuffled()
                            ExamQuestion.ChineseToEnglishSelection(word, options)
                        } else null
                    }
                    else -> {
                        val sentence = aiSentenceMap[word.text.lowercase()] ?: word.exampleSentence
                        if (!sentence.isNullOrBlank() && sentence.contains(word.text, ignoreCase = true)) {
                            val distractors = allWords.filter { it.text != word.text }.shuffled().take(OPTION_COUNT - 1)
                            if (distractors.size == OPTION_COUNT - 1) {
                                val options = (distractors + word).shuffled()
                                val sentenceWithBlank = sentence.replace(word.text, "_____", ignoreCase = true)
                                ExamQuestion.FillInTheBlank(word, options, sentenceWithBlank)
                            } else null
                        } else null
                    }
                }
                if (q != null) {
                    questions.add(q)
                    return@forEach
                }
            }
        }

        _examQuestions.value = questions.shuffled().ifEmpty {
            _aiQuizError.value = "无法为错题生成强化练习。"
            _isExamActive.value = false
            emptyList()
        }
        if(isExamActive.value && _examQuestions.value.isNotEmpty()) startTimer()
    }

    private suspend fun fetchAiSentencesForWords(words: List<Word>): Map<String, String> {
        if (words.isEmpty()) return emptyMap()
        val wordListJson = gson.toJson(words.map { it.text })
        val prompt = """你是一位专业的少儿英语出题老师。请为以下 JSON 数组中的每一个单词，创作一个适合8-10岁儿童理解的、全新的、地道的英文例句。请确保每个例句都清晰地使用了对应的单词。请严格按照 JSON 格式返回结果，不要添加任何额外的解释或标记。\n\n输入：\n$wordListJson\n\n输出格式示例：\n{\n  "sentences": [\n    {"word": "apple", "sentence": "I ate a red apple for a snack."}\n  ]\n}\n"""
        val aiResponse = aiApiHandler.createChatCompletion(prompt)
        if (aiResponse != null) {
            try {
                val cleanedJson = aiResponse.trim().removePrefix("'''json
").removeSuffix("'''")
                val type = object : TypeToken<AiSentenceList>() {}.type
                val aiSentences: AiSentenceList = gson.fromJson(cleanedJson, type)
                return aiSentences.sentences.associateBy({ it.word.lowercase() }, { it.sentence })
            } catch (e: Exception) {
                Log.e("WordViewModel", "Failed to parse AI sentences for reinforced practice.", e)
            }
        }
        return emptyMap()
    }

    fun onAiQuizAnswerSelected(questionIndex: Int, answerIndex: Int) {
        val newAnswers = _aiQuizAnswers.value.toMutableMap()
        newAnswers[questionIndex] = answerIndex
        _aiQuizAnswers.value = newAnswers
    }

    fun submitAiQuiz() {
        val quiz = aiQuiz.value ?: return
        var score = 0
        val mistakes = mutableListOf<ExamMistake>()

        quiz.questions.forEachIndexed { index, question ->
            val userAnswerIndex = _aiQuizAnswers.value[index]
            val isCorrect = userAnswerIndex == question.correctAnswerIndex

            if (isCorrect) {
                score++
            } else {
                val mistake = ExamMistake(
                    questionContext = question.question,
                    yourAnswer = userAnswerIndex?.let { question.options.getOrNull(it) } ?: "未作答",
                    correctAnswerText = question.options[question.correctAnswerIndex],
                    correctWord = null
                )
                mistakes.add(mistake)
            }
        }
        _currentScore.value = score
        _examMistakes.value = mistakes
        stopExam(timedOut = false)
    }

    fun sendToBigModel(prompt: String) {
        viewModelScope.launch {
            _isBigModelLoading.value = true
            _bigModelResponse.value = ""
            try {
                val responseText = aiApiHandler.createChatCompletion(prompt)
                _bigModelResponse.value = responseText ?: "请求失败或模型未返回内容。"
            } catch (e: Exception) {
                Log.e("WordViewModel", "ZhipuAI SDK call failed", e)
                _bigModelResponse.value = "Fatal Error: ${e.message}"
            } finally {
                _isBigModelLoading.value = false
            }
        }
    }

    private fun stopExam(timedOut: Boolean = false) {
        if (timedOut && currentQuestion.value is ExamQuestion.Recognition && !isCurrentWordMarkedAsKnown) {
            currentQuestion.value?.correctWord?.let { word -> handleAnswer(false, word, "超时") }
        }
        examTimer?.cancel()
        _isExamActive.value = false
        _showExamSummary.value = true
        loadLevels()
    }

    private fun startTimer() {
        examTimer?.cancel()
        _timeRemainingMillis.value = EXAM_DURATION_MILLIS
        examTimer = object : CountDownTimer(EXAM_DURATION_MILLIS, 1000) {
            override fun onTick(millisUntilFinished: Long) { _timeRemainingMillis.value = millisUntilFinished }
            override fun onFinish() { stopExam(timedOut = true) }
        }.start()
    }

    fun exitExam() {
        resetAndPrepareForNewLevelExam()
        loadLevels()
    }

    private fun addWordToMistakeBook(word: Word) {
        viewModelScope.launch {
            repository.addWordToMistakeBook(word)
            if (_selectedLevel.value == WordRepository.WRONG_WORDS_LEVEL_ID) {
                _currentWords.value = repository.getWordsByLevel(WordRepository.WRONG_WORDS_LEVEL_ID).distinctBy { it.id }
            }
            loadLevels()
        }
    }

    fun removeWordFromMistakeBook(word: Word) {
        viewModelScope.launch {
            repository.removeWordFromMistakeBook(word)
            if (_selectedLevel.value == WordRepository.WRONG_WORDS_LEVEL_ID) {
                _currentWords.value = repository.getWordsByLevel(WordRepository.WRONG_WORDS_LEVEL_ID).distinctBy { it.id }
            }
            _examQuestions.value = _examQuestions.value.filter { it.correctWord.text != word.text }
            loadLevels()
        }
    }
}
