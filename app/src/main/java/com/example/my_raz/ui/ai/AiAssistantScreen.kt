package com.example.my_raz.ui.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.my_raz.ui.theme.CreamyWhiteCard
import com.example.my_raz.viewmodel.WordViewModel

@Composable
fun AiAssistantScreen(wordViewModel: WordViewModel, versionName: String, modifier: Modifier = Modifier) {
    var prompt by rememberSaveable { mutableStateOf("") }
    val bigModelResponse by wordViewModel.bigModelResponse.collectAsState()
    val isLoading by wordViewModel.isBigModelLoading.collectAsState()

    Box(modifier = modifier.fillMaxSize()) { // <-- Use Box for alignment
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("向AI助手提问...") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 5
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = { wordViewModel.sendToBigModel(prompt) },
                enabled = prompt.isNotBlank() && !isLoading,
                modifier = Modifier.align(Alignment.End)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White)
                } else {
                    Icon(Icons.Default.Send, contentDescription = "发送")
                    Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
                    Text("发送")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(CreamyWhiteCard, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                item {
                    if (isLoading && bigModelResponse.isEmpty()) {
                        Box(modifier = Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else {
                        Text(bigModelResponse)
                    }
                }
            }
        }

        // --- Version Number Added Here ---
        Text(
            text = "v$versionName",
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp),
            color = Color.Gray,
            style = MaterialTheme.typography.bodySmall
        )
    }
}
