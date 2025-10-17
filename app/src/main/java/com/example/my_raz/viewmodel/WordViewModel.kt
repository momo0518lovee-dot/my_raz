package com.example.my_raz.viewmodel

import android.app.Application
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.my_raz.data.WordRepository
import com.example.my_raz.model.Word
import com.example.my_raz.network.AiApiHandler
import com.example.my_raz.viewmodel.uistate.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Locale

class WordViewModel(application: Application) : AndroidViewModel(application), TextToSpeech.OnInitListener {

    private val repository = WordRepository(application.applicationContext)
    private var tts: TextToSpeech? = null
    private val aiApiHandler = AiApiHandler()

    private val _showToast = MutableSharedFlow<String>()
    val showToast: SharedFlow<String> = _showToast.asSharedFlow()

    private val examManager = ExamManager(repository, aiApiHandler, viewModelScope) { word ->
        viewModelScope.launch {
            if (repository.addWordToMistakeBook(word)) {
                _showToast.emit("已加入错题本")
            }
        }
    }
    private val wordDetailProvider = WordDetailProvider(aiApiHandler, viewModelScope)

    // --- UI State --- //
    private val _levels = MutableStateFlow<List<String>>(emptyList())
    val levels: StateFlow<List<String>> = _levels.asStateFlow()

    private val _selectedLevel = MutableStateFlow<String?>(null)
    val selectedLevel: StateFlow<String?> = _selectedLevel.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    val currentWords: StateFlow<List<Word>> = combine(
        selectedLevel,
        searchQuery.debounce(300) // Debounce to avoid too many searches
    ) { level, query ->
        if (query.isBlank()) {
            level?.let { repository.getWordsByLevel(it) } ?: emptyList()
        } else {
            repository.searchWords(query)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())


    private val _examMode = MutableStateFlow(ExamMode.RECOGNITION)
    val examMode: StateFlow<ExamMode> = _examMode.asStateFlow()

    // --- Delegated State --- //
    val isExamActive: StateFlow<Boolean> = examManager.isExamActive
    val showExamSummary: StateFlow<Boolean> = examManager.showExamSummary
    val currentQuestion: StateFlow<ExamQuestion?> = examManager.currentQuestion
    val timeRemainingFormatted: StateFlow<String> = examManager.timeRemainingFormatted
    val currentScore: StateFlow<Int> = examManager.currentScore
    val totalWordsInCurrentGroup: StateFlow<Int> = examManager.totalWordsInCurrentGroup
    val examMistakes: StateFlow<List<ExamMistake>> = examManager.examMistakes
    val isCurrentWordInWrongBook: StateFlow<Boolean> = examManager.isCurrentWordInWrongBook
    val currentExamSentenceVisible: StateFlow<Boolean> = examManager.currentExamSentenceVisible
    val isAiQuizLoading: StateFlow<Boolean> = examManager.isAiQuizLoading
    val aiQuizError: StateFlow<String?> = examManager.aiQuizError
    val aiQuizAnswers: StateFlow<Map<Int, Int>> = examManager.aiQuizAnswers
    val wordDetails: StateFlow<WordDetails?> = wordDetailProvider.wordDetails
    val isWordDetailLoading: StateFlow<Boolean> = wordDetailProvider.isWordDetailLoading
    val wordDetailError: StateFlow<String?> = wordDetailProvider.wordDetailError
    val currentQuestionIndex: StateFlow<Int> = examManager.currentQuestionIndex

    private val _selectedWordForDetail = MutableStateFlow<Word?>(null)
    val selectedWordForDetail: StateFlow<Word?> = _selectedWordForDetail.asStateFlow()

    private val _bigModelResponse = MutableStateFlow("")
    val bigModelResponse: StateFlow<String> = _bigModelResponse.asStateFlow()

    private val _isBigModelLoading = MutableStateFlow(false)
    val isBigModelLoading: StateFlow<Boolean> = _isBigModelLoading.asStateFlow()

    init {
        tts = TextToSpeech(application.applicationContext, this)
        viewModelScope.launch {
            repository.initialize()
            loadLevels()
            // When the app starts, if no level is selected, select the first one.
            if (_selectedLevel.value == null) {
                _levels.value.firstOrNull()?.let { selectLevel(it) }
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts?.language = Locale.US
    }

    fun onSearchQueryChanged(newQuery: String) {
        _searchQuery.value = newQuery
    }

    fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "")
    }

    private fun loadLevels() {
        _levels.value = repository.getAllLevels()
    }

    fun selectLevel(level: String) {
        _selectedLevel.value = level
        _searchQuery.value = "" // Clear search when a new level is selected
        examManager.resetExamState()
    }

    fun removeWordFromMistakeBook(word: Word) {
        viewModelScope.launch {
            repository.removeWordFromMistakeBook(word)
            if (_selectedLevel.value == WordRepository.WRONG_WORDS_LEVEL_ID) {
                // The StateFlow will update automatically, no need to manually filter
            }
            _showToast.emit("已从错题本移除")
            loadLevels() // Refresh levels in case 错题库 becomes empty
        }
    }

    fun setExamMode(mode: ExamMode) { _examMode.value = mode }

    fun startExam() {
        val level = _selectedLevel.value ?: return
        examManager.prepareAndStartExam(_examMode.value, currentWords.value, level)
    }

    fun exitExam() = examManager.resetExamState()
    fun onWordKnownAndShowSentence() = examManager.onWordKnownAndShowSentence()
    fun onSkipWord() = examManager.onSkipWord()
    fun showHintSentence() = examManager.showHintSentence()
    fun manuallyAddCurrentWordToWrongBook() = examManager.manuallyAddCurrentWordToWrongBook()

    fun submitAnswer(selectedWord: Word) = examManager.submitAnswer(selectedWord)
    fun submitDictationAnswer(submittedText: String) = examManager.submitDictationAnswer(submittedText)
    fun submitFillWordPartAnswer(answer: String) = examManager.submitFillWordPartAnswer(answer)
    fun onAiQuizAnswerSelected(qIndex: Int, aIndex: Int) = examManager.onAiQuizAnswerSelected(qIndex, aIndex)
    fun submitAiQuiz() = examManager.submitAiQuiz()

    fun onWordSelectedForDetail(word: Word) {
        _selectedWordForDetail.value = word
        wordDetailProvider.fetch(word)
    }

    fun clearWordDetails() {
        _selectedWordForDetail.value = null
        wordDetailProvider.clear()
    }

    fun sendToBigModel(prompt: String) {
        viewModelScope.launch {
            _isBigModelLoading.value = true
            _bigModelResponse.value = ""
            try {
                _bigModelResponse.value = aiApiHandler.createChatCompletion(prompt) ?: "请求失败或模型未返回内容。"
            } catch (e: Exception) {
                Log.e("WordViewModel", "ZhipuAI SDK call failed", e)
                _bigModelResponse.value = "Fatal Error: ${e.message}"
            } finally {
                _isBigModelLoading.value = false
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        tts?.stop()
        tts?.shutdown()
        examManager.onCleared()
    }
}
