package com.example.my_raz.ui.exam

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.my_raz.data.WordRepository
import com.example.my_raz.ui.theme.CorrectGreen
import com.example.my_raz.ui.theme.DarkTextColor
import com.example.my_raz.viewmodel.uistate.ExamMode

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
