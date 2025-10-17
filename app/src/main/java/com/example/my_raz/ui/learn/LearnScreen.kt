package com.example.my_raz.ui.learn

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.my_raz.data.WordRepository
import com.example.my_raz.model.Word
import com.example.my_raz.ui.common.ExpandableSectionHeader
import com.example.my_raz.ui.common.LevelSelector
import com.example.my_raz.ui.theme.BrightBluePrimary
import com.example.my_raz.ui.theme.CreamyWhiteCard
import com.example.my_raz.ui.theme.DarkTextColor
import com.example.my_raz.ui.theme.WrongWordsRed
import com.example.my_raz.viewmodel.WordViewModel

@Composable
fun LearnScreen(
    wordViewModel: WordViewModel, 
    windowWidthSizeClass: WindowWidthSizeClass, 
    modifier: Modifier = Modifier
) {
    val levels by wordViewModel.levels.collectAsState()
    val selectedLevel by wordViewModel.selectedLevel.collectAsState()
    val currentWords by wordViewModel.currentWords.collectAsState()
    var isLevelSelectorExpanded by rememberSaveable { mutableStateOf(true) }
    var isWordListExpanded by rememberSaveable { mutableStateOf(true) }

    val isWrongBookSelected = selectedLevel == WordRepository.WRONG_WORDS_LEVEL_ID

    Column(modifier = modifier.padding(horizontal = 16.dp).fillMaxSize()) {
        ExpandableSectionHeader(title = "选择级别", isExpanded = isLevelSelectorExpanded, onToggle = { isLevelSelectorExpanded = !isLevelSelectorExpanded })
        AnimatedVisibility(visible = isLevelSelectorExpanded) {
            LevelSelector(levels = levels, selectedLevel = selectedLevel, onLevelSelected = { level -> wordViewModel.selectLevel(level) }, modifier = Modifier.padding(bottom = 16.dp, top = 8.dp))
        }
        if (selectedLevel != null) {
            ExpandableSectionHeader(title = "级别 $selectedLevel: (${currentWords.size} 个)", isExpanded = isWordListExpanded, onToggle = { isWordListExpanded = !isWordListExpanded })
            AnimatedVisibility(visible = isWordListExpanded) {
                WordList(words = currentWords, isWrongBook = isWrongBookSelected, onRemoveClick = { word -> wordViewModel.removeWordFromMistakeBook(word) }, onWordClick = { word -> wordViewModel.onWordSelectedForDetail(word) })
            }
        }
    }
}

@Composable
fun WordList(words: List<Word>, modifier: Modifier = Modifier, isWrongBook: Boolean = false, onRemoveClick: (Word) -> Unit, onWordClick: (Word) -> Unit = {}) {
    if (words.isEmpty()) {
        Box(modifier = modifier.fillMaxSize().padding(top = 16.dp), contentAlignment = Alignment.TopCenter) {
            Text(if (isWrongBook) "错题库是空的，太棒了！快去考试吧！" else "这个级别还没有单词哦！", style = MaterialTheme.typography.bodyLarge, color = DarkTextColor, textAlign = TextAlign.Center)
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        modifier = modifier.padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(words, key = { it.id }) { word ->
            WordCard(word = word, isWrongBook = isWrongBook, onRemoveClick = { onRemoveClick(word) }, onClick = { onWordClick(word) })
        }
    }
}

@Composable
fun WordCard(word: Word, modifier: Modifier = Modifier, isWrongBook: Boolean, onRemoveClick: () -> Unit, onClick: () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CreamyWhiteCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, BrightBluePrimary.copy(alpha = 0.7f))
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.LightGray.copy(alpha = 0.3f)),
                contentAlignment = Alignment.Center
            ) {
                Text(word.text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = DarkTextColor)
            }
            Box {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(text = word.text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = DarkTextColor, modifier = Modifier.padding(end = 24.dp))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = word.chineseMeaning, style = MaterialTheme.typography.bodyMedium, color = DarkTextColor.copy(alpha = 0.7f))
                }
                if (isWrongBook) {
                    IconButton(onClick = onRemoveClick, modifier = Modifier.align(Alignment.TopEnd)) {
                        Icon(Icons.Default.Delete, contentDescription = "从错题库移除", tint = WrongWordsRed)
                    }
                }
            }
        }
    }
}
