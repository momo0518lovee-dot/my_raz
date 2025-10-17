package com.example.my_raz.ui.exam

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.my_raz.ui.theme.CorrectGreen
import com.example.my_raz.ui.theme.CreamyWhiteCard
import com.example.my_raz.viewmodel.uistate.AiQuiz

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
