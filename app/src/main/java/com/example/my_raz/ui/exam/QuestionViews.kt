package com.example.my_raz.ui.exam

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import com.example.my_raz.model.Word
import com.example.my_raz.ui.theme.*
import com.example.my_raz.viewmodel.uistate.ExamQuestion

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
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 16.dp)
    ) {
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 70.dp)
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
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
                    Button(
                        onClick = onShowHintClick,
                        enabled = !isSentenceVisible,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = SoftOrangeSecondary, contentColor = DarkTextColor),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .padding(horizontal = 4.dp)
                    ) {
                        Icon(Icons.Filled.RemoveRedEye, contentDescription = "提示", modifier = Modifier.size(ButtonDefaults.IconSize))
                        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                        Text("提示", fontSize = 14.sp)
                    }
                    Button(
                        onClick = onWordKnownClick,
                        enabled = !isSentenceVisible,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = CorrectGreen, contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .padding(horizontal = 4.dp)
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = "我认识", modifier = Modifier.size(ButtonDefaults.IconSize))
                        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                        Text("认识", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onSkipClick,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = BrightBluePrimary, contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .padding(horizontal = 4.dp)
                    ) {
                        Text("跳过", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                        Icon(Icons.Filled.SkipNext, contentDescription = "跳过", modifier = Modifier.size(ButtonDefaults.IconSize))
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onAddWordToWrongBook,
                    enabled = !isCurrentWordInWrongBook,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = WrongWordsRed, disabledContentColor = Color.Gray),
                    border = BorderStroke(1.dp, if (!isCurrentWordInWrongBook) WrongWordsRed else Color.Gray),
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .height(50.dp)
                ) {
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
            Spacer(modifier = Modifier.size(ButtonDefaults.IconSize))
            Text("提交")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiChoiceExamView(
    question: ExamQuestion,
    onAnswerSelected: (Word) -> Unit,
    onFillWordPartAnswer: (String) -> Unit,
    onSpeak: (String) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 240.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header Item spanning full width
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val questionText = when (question) {
                    is ExamQuestion.Listening -> "听音，选择正确的单词"
                    is ExamQuestion.FillInTheBlank -> "根据例句，选择正确的单词"
                    is ExamQuestion.ChineseToEnglishSelection -> "根据中文，选择正确的单词"
                    is ExamQuestion.FillWordPart -> "听音，补全单词"
                    else -> ""
                }
                Text(
                    questionText,
                    style = MaterialTheme.typography.titleLarge,
                    color = DarkTextColor,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                when (question) {
                    is ExamQuestion.Listening -> {
                        ListenButton { onSpeak(question.correctWord.text) }
                        LaunchedEffect(question) { onSpeak(question.correctWord.text) }
                    }
                    is ExamQuestion.FillWordPart -> {
                        ListenButton { onSpeak(question.correctWord.text) }
                        Text(
                            question.wordWithBlank,
                            style = MaterialTheme.typography.displaySmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                        LaunchedEffect(question) { onSpeak(question.correctWord.text) }
                    }
                    is ExamQuestion.FillInTheBlank -> {
                        Text(
                            question.sentenceWithBlank,
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                    is ExamQuestion.ChineseToEnglishSelection -> {
                        Text(
                            question.correctWord.chineseMeaning,
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                     // Other types are not handled by this Composable
                    else -> {}
                }
            }
        }

        // Options
        if (question is ExamQuestion.MultipleChoice) {
            items(question.options, key = { it.id }) { word ->
                WordOptionCard(word.text) { onAnswerSelected(word) }
            }
        } else if (question is ExamQuestion.FillWordPart) {
            items(question.options, key = { it }) { option ->
                WordOptionCard(option) { onFillWordPartAnswer(option) }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WordOptionCard(text: String, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.aspectRatio(1.5f),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SoftOrangeSecondary, contentColor = DarkTextColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp), 
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleLarge,
                color = DarkTextColor,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}


@Composable
fun ListenButton(onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.size(150.dp), shape = RoundedCornerShape(75.dp), border = BorderStroke(2.dp, BrightBluePrimary)) {
        Icon(Icons.Filled.VolumeUp, contentDescription = "朗读单词", modifier = Modifier.size(60.dp), tint = BrightBluePrimary)
    }
}
