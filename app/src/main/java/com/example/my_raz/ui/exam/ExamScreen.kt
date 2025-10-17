package com.example.my_raz.ui.exam

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.my_raz.data.WordRepository
import com.example.my_raz.model.Word
import com.example.my_raz.ui.common.ExpandableSectionHeader
import com.example.my_raz.ui.common.LevelSelector
import com.example.my_raz.ui.theme.*
import com.example.my_raz.viewmodel.*

@Composable
fun ExamScreen(wordViewModel: WordViewModel, modifier: Modifier = Modifier) {
    val levels by wordViewModel.levels.collectAsState()
    val selectedLevel by wordViewModel.selectedLevel.collectAsState()
    val examMode by wordViewModel.examMode.collectAsState()

    val isExamActive by wordViewModel.isExamActive.collectAsState()
    val showExamSummary by wordViewModel.showExamSummary.collectAsState()
    val isLoading by wordViewModel.isAiQuizLoading.collectAsState()
    val error by wordViewModel.aiQuizError.collectAsState()

    var isLevelSelectorExpanded by rememberSaveable { mutableStateOf(true) }

    Column(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ExpandableSectionHeader(title = "选择考试级别", isExpanded = isLevelSelectorExpanded, onToggle = { isLevelSelectorExpanded = !isLevelSelectorExpanded })
        AnimatedVisibility(visible = isLevelSelectorExpanded && !isExamActive) {
            LevelSelector(levels = levels, selectedLevel = selectedLevel, onLevelSelected = { level -> wordViewModel.selectLevel(level) }, modifier = Modifier.padding(bottom = 16.dp, top = 8.dp), enabled = !isExamActive)
        }

        if (selectedLevel == null) {
            Text("请先选择一个级别开始备考。", style = MaterialTheme.typography.bodyLarge, color = DarkTextColor, modifier = Modifier.padding(top = 16.dp))
            return
        }

        when {
            showExamSummary -> {
                val score by wordViewModel.currentScore.collectAsState()
                val totalWords by wordViewModel.totalWordsInCurrentGroup.collectAsState()
                val mistakes by wordViewModel.examMistakes.collectAsState()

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
                                is ExamQuestion.MultipleChoice -> {
                                    MultiChoiceExamView(
                                        question = question,
                                        onAnswerSelected = { word -> wordViewModel.submitAnswer(word) },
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
                                else -> {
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

@Composable
fun StartExamPromptView(
    examMode: ExamMode,
    onModeChange: (ExamMode) -> Unit,
    onStartExamClick: () -> Unit,
    isMistakeBookSelected: Boolean
) {
    val availableModes = if (isMistakeBookSelected) {
        listOf("常规" to ExamMode.RECOGNITION, "AI强化" to ExamMode.AI_REINFORCED_PRACTICE)
    } else {
        listOf("认读" to ExamMode.RECOGNITION, "听力" to ExamMode.LISTENING, "填空" to ExamMode.FILL_IN_THE_BLANK, "AI出题" to ExamMode.AI_DYNAMIC_QUIZ)
    }

    Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("选择考试模式", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = DarkTextColor)
        Spacer(modifier = Modifier.height(16.dp))
        ExamModeToggle(selectedMode = examMode, modes = availableModes, onModeChange = onModeChange)
        Spacer(modifier = Modifier.height(48.dp))
        Button(onClick = onStartExamClick, shape = RoundedCornerShape(50), colors = ButtonDefaults.buttonColors(containerColor = CorrectGreen, contentColor = Color.White), modifier = Modifier.fillMaxWidth(0.8f).height(50.dp)) {
            Icon(Icons.Filled.PlayArrow, contentDescription = "开始考试", modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
            Text("开始考试", fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamModeToggle(selectedMode: ExamMode, modes: List<Pair<String, ExamMode>>, onModeChange: (ExamMode) -> Unit) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        modes.forEachIndexed { index, (label, mode) ->
            SegmentedButton(
                shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                onClick = { onModeChange(mode) },
                selected = selectedMode == mode,
                icon = {}
            ) {
                Text(label)
            }
        }
    }
}

@Composable
fun AiQuizView(
    quiz: AiQuiz,
    userAnswers: Map<Int, Int>,
    onAnswerSelected: (questionIndex: Int, answerIndex: Int) -> Unit,
    onSubmit: () -> Unit
) {
    LazyColumn(modifier = Modifier
        .fillMaxSize()
        .padding(vertical = 8.dp)) {
        item {
            Text("阅读理解", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CreamyWhiteCard),
                elevation = CardDefaults.cardElevation(2.dp)
            ) {
                Text(text = quiz.story, modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge, lineHeight = 24.sp)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        itemsIndexed(quiz.questions) { questionIndex, question ->
            Text(
                text = "${questionIndex + 1}. ${question.question}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
            question.options.forEachIndexed { answerIndex, option ->
                val isSelected = userAnswers[questionIndex] == answerIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = isSelected,
                            onClick = { onAnswerSelected(questionIndex, answerIndex) }
                        )
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = isSelected,
                        onClick = { onAnswerSelected(questionIndex, answerIndex) }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = option, style = MaterialTheme.typography.bodyLarge)
                }
            }
            Divider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(50.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = CorrectGreen, contentColor = Color.White),
                enabled = userAnswers.size == quiz.questions.size
            ) {
                Icon(Icons.Filled.Check, contentDescription = "提交答案")
                Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
                Text("提交答案", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}


@Composable
fun ClassicExamView(
    currentExamWord: Word?,
    isSentenceVisible: Boolean,
    onWordKnownClick: () -> Unit,
    onSkipClick: () -> Unit,
    onShowHintClick: () -> Unit,
    isCurrentWordInWrongBook: Boolean,
    onAddWordToWrongBook: () -> Unit,
    onSpeakClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier
        .fillMaxSize()
        .padding(bottom = 16.dp)) {
        currentExamWord?.let { word ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .defaultMinSize(minHeight = 150.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CreamyWhiteCard),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                border = BorderStroke(2.dp, BrightBluePrimary)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(text = word.text, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.ExtraBold, color = DarkTextColor, textAlign = TextAlign.Center)
                    IconButton(onClick = onSpeakClick, modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)) {
                        Icon(Icons.Filled.VolumeUp, contentDescription = "朗读单词", tint = BrightBluePrimary)
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Box(modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 70.dp)
                .padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                if (isSentenceVisible) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = word.chineseMeaning, style = MaterialTheme.typography.titleMedium, color = DarkTextColor.copy(alpha = 0.8f), textAlign = TextAlign.Center)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = word.exampleSentence ?: "这个单词没有例句哦！", style = MaterialTheme.typography.bodyLarge, color = Color.Gray, textAlign = TextAlign.Center)
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = onShowHintClick, enabled = !isSentenceVisible, shape = RoundedCornerShape(50), colors = ButtonDefaults.buttonColors(containerColor = SoftOrangeSecondary, contentColor = DarkTextColor), modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .padding(horizontal = 4.dp)) {
                        Icon(Icons.Filled.RemoveRedEye, contentDescription = "提示", modifier = Modifier.size(ButtonDefaults.IconSize))
                        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                        Text("提示", fontSize = 14.sp)
                    }
                    Button(onClick = onWordKnownClick, enabled = !isSentenceVisible, shape = RoundedCornerShape(50), colors = ButtonDefaults.buttonColors(containerColor = CorrectGreen, contentColor = Color.White), modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .padding(horizontal = 4.dp)) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = "我认识", modifier = Modifier.size(ButtonDefaults.IconSize))
                        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                        Text("认识", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(onClick = onSkipClick, shape = RoundedCornerShape(50), colors = ButtonDefaults.buttonColors(containerColor = BrightBluePrimary, contentColor = Color.White), modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .padding(horizontal = 4.dp)) {
                        Text("跳过", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                        Icon(Icons.Filled.SkipNext, contentDescription = "跳过", modifier = Modifier.size(ButtonDefaults.IconSize))
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(onClick = onAddWordToWrongBook, enabled = !isCurrentWordInWrongBook, shape = RoundedCornerShape(50), colors = ButtonDefaults.outlinedButtonColors(contentColor = WrongWordsRed, disabledContentColor = Color.Gray), border = BorderStroke(1.dp, if (!isCurrentWordInWrongBook) WrongWordsRed else Color.Gray), modifier = Modifier
                    .fillMaxWidth(0.8f)
                    .height(50.dp)) {
                    if (isCurrentWordInWrongBook) {
                        Icon(Icons.Filled.Check, contentDescription = "已在错题本")
                        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                        Text("已在错题本")
                    } else {
                        Icon(Icons.Filled.BookmarkAdd, contentDescription = "加入错题本")
                        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                        Text("加入错题本")
                    }
                }
            }
        } ?: run {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("正在加载单词...", style = MaterialTheme.typography.bodyLarge, color = DarkTextColor)
            }
        }
    }
}

@Composable
fun DictationExamView(
    question: ExamQuestion.Dictation,
    onAnswerSubmitted: (String) -> Unit,
    onSpeak: (String) -> Unit
) {
    var text by rememberSaveable { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(question) {
        onSpeak(question.correctWord.text)
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("请写出你听到的单词", style = MaterialTheme.typography.titleMedium, color = DarkTextColor, modifier = Modifier.padding(16.dp))
        ListenButton { onSpeak(question.correctWord.text) }
        Spacer(modifier = Modifier.height(32.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("在此输入答案...") },
            modifier = Modifier.fillMaxWidth(0.8f),
            singleLine = true,
            keyboardOptions = KeyboardOptions.Default.copy(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                keyboardController?.hide()
                onAnswerSubmitted(text)
            })
        )
        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = {
                keyboardController?.hide()
                onAnswerSubmitted(text)
            },
            enabled = text.isNotBlank()
        ) {
            Icon(Icons.Default.Check, contentDescription = "提交")
            Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
            Text("提交")
        }
    }
}

@Composable
fun MultiChoiceExamView(
    question: ExamQuestion.MultipleChoice,
    onAnswerSelected: (Word) -> Unit,
    onSpeak: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
        when (question) {
            is ExamQuestion.Listening -> {
                Text("听音，选择正确的单词", style = MaterialTheme.typography.titleMedium, color = DarkTextColor, modifier = Modifier.padding(16.dp))
                ListenButton { onSpeak(question.correctWord.text) }
                Spacer(modifier = Modifier.height(16.dp))
                OptionsGrid(options = question.options, onAnswerSelected = onAnswerSelected)
                LaunchedEffect(question) { onSpeak(question.correctWord.text) }
            }
            is ExamQuestion.FillInTheBlank -> {
                Text("根据例句，选择正确的单词", style = MaterialTheme.typography.titleMedium, color = DarkTextColor, modifier = Modifier.padding(16.dp))
                Text(question.sentenceWithBlank, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.padding(16.dp).weight(1f))
                OptionsGrid(options = question.options, onAnswerSelected = onAnswerSelected)
            }
            is ExamQuestion.ChineseToEnglishSelection -> {
                Text("根据中文，选择正确的单词", style = MaterialTheme.typography.titleMedium, color = DarkTextColor, modifier = Modifier.padding(16.dp))
                Box(modifier = Modifier
                    .padding(16.dp)
                    .weight(1f), contentAlignment = Alignment.Center) {
                    Text(question.correctWord.chineseMeaning, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                }
                OptionsGrid(options = question.options, onAnswerSelected = onAnswerSelected)
            }
        }
    }
}

@Composable
fun ListenButton(onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.size(150.dp), shape = RoundedCornerShape(75.dp), border = BorderStroke(2.dp, BrightBluePrimary)) {
        Icon(Icons.Filled.VolumeUp, contentDescription = "朗读单词", modifier = Modifier.size(60.dp), tint = BrightBluePrimary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OptionsGrid(
    options: List<Word>,
    onAnswerSelected: (Word) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(options) { word ->
            Card(
                onClick = { onAnswerSelected(word) },
                modifier = Modifier.aspectRatio(1f),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SoftOrangeSecondary, contentColor = DarkTextColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = word.text,
                        textAlign = TextAlign.Center,
                        fontSize = 16.sp,
                        color = DarkTextColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ExamSummaryView(
    score: Int,
    totalWords: Int,
    mistakes: List<ExamMistake>,
    onWordClick: (Word) -> Unit,
    onSpeak: (String) -> Unit,
    onExitClick: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(vertical = 16.dp, horizontal = 16.dp)
    ) {
        item {
            Text("本组考试结束！", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = DarkTextColor, modifier = Modifier.padding(bottom = 16.dp))
            Text("你的得分: $score / $totalWords", style = MaterialTheme.typography.titleLarge, color = CorrectGreen, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 32.dp))
        }

        if (mistakes.isNotEmpty()) {
            item {
                Text("错题回顾", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = DarkTextColor, modifier = Modifier.padding(bottom = 8.dp))
            }
            items(mistakes) { mistake ->
                MistakeItem(mistake = mistake, onWordClick = onWordClick, onSpeak = onSpeak)
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        item {
            Button(
                onClick = onExitClick,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = BrightBluePrimary, contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .height(50.dp)
                    .padding(top = 32.dp)
            ) {
                Icon(Icons.Filled.Check, contentDescription = "完成", modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                Text("完成", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun MistakeItem(
    mistake: ExamMistake,
    onWordClick: (Word) -> Unit,
    onSpeak: (String) -> Unit
) {
    val isClickable = mistake.correctWord != null
    val clickModifier = if (isClickable) {
        Modifier.clickable { onWordClick(mistake.correctWord!!) }
    } else {
        Modifier
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(clickModifier),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CreamyWhiteCard),
        border = BorderStroke(1.dp, WrongWordsRed.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = mistake.questionContext,
                style = MaterialTheme.typography.bodyLarge,
                color = DarkTextColor,
                fontWeight = FontWeight.Bold,
                lineHeight = 22.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Divider()
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Cancel, contentDescription = "你的答案", tint = WrongWordsRed, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("你的答案: ${mistake.yourAnswer}", color = WrongWordsRed, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, contentDescription = "正确答案", tint = CorrectGreen, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("正确答案: ${mistake.correctAnswerText}", color = CorrectGreen, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                if(mistake.correctWord != null) {
                    IconButton(onClick = { onSpeak(mistake.correctAnswerText) }) {
                        Icon(Icons.Filled.VolumeUp, contentDescription = "朗读答案", tint = BrightBluePrimary)
                    }
                }
            }
            if(isClickable) {
                Text(
                    text = "点击卡片查看 '${mistake.correctAnswerText}' 详情 >",
                    color = Color.Gray,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                )
            }
        }
    }
}
