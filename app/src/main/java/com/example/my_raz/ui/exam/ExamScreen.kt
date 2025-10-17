package com.example.my_raz.ui.exam

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.my_raz.data.WordRepository
import com.example.my_raz.ui.common.ExpandableSectionHeader
import com.example.my_raz.ui.common.LevelSelector
import com.example.my_raz.ui.theme.DarkTextColor
import com.example.my_raz.ui.theme.TimerRed
import com.example.my_raz.viewmodel.WordViewModel
import com.example.my_raz.viewmodel.uistate.ExamQuestion

@Composable
fun ExamScreen(wordViewModel: WordViewModel, modifier: Modifier = Modifier) {
    val levels by wordViewModel.levels.collectAsState()
    val selectedLevel by wordViewModel.selectedLevel.collectAsState()
    val examMode by wordViewModel.examMode.collectAsState()

    val isExamActive by wordViewModel.isExamActive.collectAsState()
    val showExamSummary by wordViewModel.showExamSummary.collectAsState()
    val isLoading by wordViewModel.isAiQuizLoading.collectAsState()
    val error by wordViewModel.aiQuizError.collectAsState()

    var isLevelSelectorExpanded by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // The level selector is always visible unless an exam is active.
        if (!isExamActive && !showExamSummary) {
            ExpandableSectionHeader(title = "选择考试级别", isExpanded = isLevelSelectorExpanded, onToggle = { isLevelSelectorExpanded = !isLevelSelectorExpanded })
            AnimatedVisibility(visible = isLevelSelectorExpanded) {
                LevelSelector(levels = levels, selectedLevel = selectedLevel, onLevelSelected = { level -> wordViewModel.selectLevel(level) }, modifier = Modifier.padding(bottom = 16.dp, top = 8.dp))
            }
        }

        if (selectedLevel == null) {
            Text("请先选择一个级别开始备考。", style = MaterialTheme.typography.bodyLarge, color = DarkTextColor, modifier = Modifier.padding(top = 16.dp))
            return
        }

        // The main content area that switches between states.
        when {
            showExamSummary -> {
                val score by wordViewModel.currentScore.collectAsState()
                val mistakes by wordViewModel.examMistakes.collectAsState()
                val totalWords by wordViewModel.totalWordsInCurrentGroup.collectAsState()

                ExamSummaryView(
                    score = score,
                    totalWords = totalWords,
                    mistakes = mistakes,
                    onWordClick = { word -> wordViewModel.onWordSelectedForDetail(word) },
                    onSpeak = { text -> wordViewModel.speak(text) },
                    onExitClick = { wordViewModel.exitExam() }
                )
            }
            isExamActive -> {
                if (isLoading) {
                    // Loading state for AI quiz generation
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("AI 正在为你生成考题...", style = MaterialTheme.typography.bodyLarge, color = DarkTextColor, textAlign = TextAlign.Center)
                    }
                } else {
                    // Error state for AI quiz generation
                    error?.let { errorMessage ->
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = "错误", tint = TimerRed, modifier = Modifier.size(48.dp))
                            Spacer(modifier = Modifier.height(16.dp))
                            Text("生成失败", style = MaterialTheme.typography.titleLarge, color = TimerRed)
                            Text(errorMessage, style = MaterialTheme.typography.bodyMedium, color = DarkTextColor, textAlign = TextAlign.Center, modifier = Modifier.padding(16.dp))
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(onClick = { wordViewModel.startExam() }) {
                                Text("再试一次")
                            }
                        }
                    } ?: run {
                        // The actual exam view
                        val currentQuestion by wordViewModel.currentQuestion.collectAsState()
                        val timeRemaining by wordViewModel.timeRemainingFormatted.collectAsState()
                        val score by wordViewModel.currentScore.collectAsState()
                        val totalWordsInGroup by wordViewModel.totalWordsInCurrentGroup.collectAsState()
                        val currentQuestionIndex by wordViewModel.currentQuestionIndex.collectAsState()

                        Column(Modifier.fillMaxSize()) {
                             Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceAround,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("时间: $timeRemaining", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if (timeRemaining.startsWith("00:")) TimerRed else DarkTextColor)
                                Text("进度: ${currentQuestionIndex + 1} / $totalWordsInGroup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DarkTextColor)
                                Text("得分: $score", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DarkTextColor)
                            }

                            when (val question = currentQuestion) {
                                is ExamQuestion.Recognition -> {
                                    val isSentenceVisible by wordViewModel.currentExamSentenceVisible.collectAsState()
                                    val isCurrentWordInWrongBook by wordViewModel.isCurrentWordInWrongBook.collectAsState()

                                    LaunchedEffect(question) {
                                        wordViewModel.speak(question.correctWord.text)
                                    }

                                    ClassicExamView(
                                        currentExamWord = question.correctWord,
                                        isSentenceVisible = isSentenceVisible,
                                        onWordKnownClick = { wordViewModel.onWordKnownAndShowSentence() },
                                        onSkipClick = { wordViewModel.onSkipWord() },
                                        onShowHintClick = { wordViewModel.showHintSentence() },
                                        isCurrentWordInWrongBook = isCurrentWordInWrongBook,
                                        onAddWordToWrongBook = { wordViewModel.manuallyAddCurrentWordToWrongBook() },
                                        onSpeakClick = { wordViewModel.speak(question.correctWord.text) }
                                    )
                                }
                                is ExamQuestion.FillWordPart, is ExamQuestion.MultipleChoice -> {
                                    MultiChoiceExamView(
                                        question = question,
                                        onAnswerSelected = { word -> wordViewModel.submitAnswer(word) },
                                        onFillWordPartAnswer = { answer -> wordViewModel.submitFillWordPartAnswer(answer) },
                                        onSpeak = { text -> wordViewModel.speak(text) }
                                    )
                                }
                                is ExamQuestion.Dictation -> {
                                    DictationExamView(
                                        question = question,
                                        onAnswerSubmitted = { text -> wordViewModel.submitDictationAnswer(text) },
                                        onSpeak = { text -> wordViewModel.speak(text) }
                                    )
                                }
                                is ExamQuestion.AiQuizContainer -> {
                                    val aiQuizAnswers by wordViewModel.aiQuizAnswers.collectAsState()
                                    AiQuizView(
                                        quiz = question.quiz,
                                        userAnswers = aiQuizAnswers,
                                        onAnswerSelected = { questionIndex, answerIndex -> wordViewModel.onAiQuizAnswerSelected(questionIndex, answerIndex) },
                                        onSubmit = { wordViewModel.submitAiQuiz() }
                                    )
                                }
                                null -> {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text("正在加载题目...", style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                // The initial prompt to start an exam
                StartExamPromptView(
                    examMode = examMode,
                    onModeChange = { mode -> wordViewModel.setExamMode(mode) },
                    onStartExamClick = { wordViewModel.startExam() },
                    isMistakeBookSelected = selectedLevel == WordRepository.WRONG_WORDS_LEVEL_ID
                )
            }
        }
    }
}
