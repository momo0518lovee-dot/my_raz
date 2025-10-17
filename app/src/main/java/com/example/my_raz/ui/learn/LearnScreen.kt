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
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
    val searchQuery by wordViewModel.searchQuery.collectAsState()

    var isLevelSelectorExpanded by rememberSaveable { mutableStateOf(false) } // Default to collapsed
    var isWordListExpanded by rememberSaveable { mutableStateOf(true) } // Default to expanded

    val isWrongBookSelected = selectedLevel == WordRepository.WRONG_WORDS_LEVEL_ID
    val isSearchActive = searchQuery.isNotBlank()

    Column(modifier = modifier.padding(horizontal = 16.dp).fillMaxSize()) {
        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { wordViewModel.onSearchQueryChanged(it) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            label = { Text("搜索全部单词...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
            trailingIcon = {
                if (isSearchActive) {
                    IconButton(onClick = { wordViewModel.onSearchQueryChanged("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(50) // Pill shape
        )

        // Level Selector (only visible when not searching)
        AnimatedVisibility(visible = !isSearchActive) {
            Column {
                ExpandableSectionHeader(title = "选择级别", isExpanded = isLevelSelectorExpanded, onToggle = { isLevelSelectorExpanded = !isLevelSelectorExpanded })
                AnimatedVisibility(visible = isLevelSelectorExpanded) {
                    LevelSelector(
                        levels = levels, 
                        selectedLevel = selectedLevel, 
                        onLevelSelected = { level -> wordViewModel.selectLevel(level) }, 
                        modifier = Modifier.padding(bottom = 16.dp, top = 8.dp)
                    )
                }
            }
        }
        
        // Title for the list
        val listTitle = when {
            isSearchActive -> "搜索结果 (${currentWords.size} 个)"
            selectedLevel != null -> "级别 $selectedLevel: (${currentWords.size} 个)"
            else -> "请选择一个级别"
        }

        ExpandableSectionHeader(title = listTitle, isExpanded = isWordListExpanded, onToggle = { isWordListExpanded = !isWordListExpanded })
        
        // Word List
        AnimatedVisibility(visible = isWordListExpanded) {
            WordList(
                words = currentWords, 
                isWrongBook = isWrongBookSelected, 
                onRemoveClick = { word -> wordViewModel.removeWordFromMistakeBook(word) }, 
                onWordClick = { word -> wordViewModel.onWordSelectedForDetail(word) },
                isSearchActive = isSearchActive
            )
        }
    }
}

@Composable
fun WordList(words: List<Word>, modifier: Modifier = Modifier, isWrongBook: Boolean = false, onRemoveClick: (Word) -> Unit, onWordClick: (Word) -> Unit = {}, isSearchActive: Boolean) {
    if (words.isEmpty()) {
        Box(modifier = modifier.fillMaxSize().padding(top = 16.dp), contentAlignment = Alignment.TopCenter) {
            val emptyText = when {
                isSearchActive -> "没有找到匹配的单词。"
                isWrongBook -> "错题库是空的，太棒了！快去考试吧！"
                else -> "这个级别还没有单词哦！"
            }
            Text(emptyText, style = MaterialTheme.typography.bodyLarge, color = DarkTextColor, textAlign = TextAlign.Center)
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 160.dp), // Slightly increase minSize
        modifier = modifier.padding(top = 8.dp, bottom = 16.dp), // Add padding to bottom
        verticalArrangement = Arrangement.spacedBy(16.dp), // Increase spacing
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(words, key = { it.id }) { word ->
            WordCard(word = word, isWrongBook = isWrongBook, onRemoveClick = { onRemoveClick(word) }, onClick = { onWordClick(word) })
        }
    }
}

@Composable
fun WordCard(word: Word, modifier: Modifier = Modifier, isWrongBook: Boolean, onRemoveClick: () -> Unit, onClick: () -> Unit) {
    Card(
        modifier = modifier
            .height(220.dp) // Set a fixed height for uniform cards
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp), // Slightly larger corner radius
        colors = CardDefaults.cardColors(containerColor = CreamyWhiteCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp), // More pronounced shadow
        border = BorderStroke(1.dp, BrightBluePrimary.copy(alpha = 0.6f))
    ) {
        Column(Modifier.fillMaxSize()) { // Make column fill the card
            // This Box simulates an image placeholder
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.8f) // Give slightly less weight to the image part
                    .background(Color.LightGray.copy(alpha = 0.3f)),
                contentAlignment = Alignment.Center
            ) {
                Text(word.text, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = DarkTextColor, textAlign = TextAlign.Center)
            }
            // This Box contains the word text and meaning
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f) // The text part takes more relative space
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.Center // Center text vertically in its space
                ) {
                    Text(
                        text = word.text,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = DarkTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = word.chineseMeaning,
                        style = MaterialTheme.typography.bodyMedium,
                        color = DarkTextColor.copy(alpha = 0.7f),
                        maxLines = 2, // Allow up to 2 lines for the meaning
                        overflow = TextOverflow.Ellipsis
                    )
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
