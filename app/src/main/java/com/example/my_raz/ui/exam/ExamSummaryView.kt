package com.example.my_raz.ui.exam

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.my_raz.model.Word
import com.example.my_raz.ui.theme.*
import com.example.my_raz.viewmodel.uistate.ExamMistake

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamSummaryView(
    score: Int,
    totalWords: Int,
    mistakes: List<ExamMistake>,
    onWordClick: (Word) -> Unit,
    onSpeak: (String) -> Unit,
    onExitClick: () -> Unit
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        bottomBar = {
            BottomAppBar(
                containerColor = Color.Transparent,
                contentPadding = PaddingValues(16.dp)
            ) {
                Button(
                    onClick = onExitClick,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = BrightBluePrimary, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Check, contentDescription = "完成", modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    Text("完成", fontWeight = FontWeight.Bold)
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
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
