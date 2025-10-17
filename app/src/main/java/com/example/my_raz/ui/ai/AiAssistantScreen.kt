package com.example.my_raz.ui.ai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.my_raz.ui.theme.CreamyWhiteCard
import com.example.my_raz.viewmodel.WordViewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import java.util.Locale

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun AiAssistantScreen(wordViewModel: WordViewModel, versionName: String, modifier: Modifier = Modifier) {
    var prompt by rememberSaveable { mutableStateOf("") }
    val bigModelResponse by wordViewModel.bigModelResponse.collectAsState()
    val isLoading by wordViewModel.isBigModelLoading.collectAsState()

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data: Intent? = result.data
            val spokenText: String? =
                data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.let { results ->
                    results[0]
                }
            if (spokenText != null) {
                prompt = spokenText
            }
        }
    }

    val permissionState = rememberPermissionState(permission = Manifest.permission.RECORD_AUDIO)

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    if (permissionState.status.isGranted) {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "请开始说话...")
                        }
                        voiceLauncher.launch(intent)
                    } else {
                        permissionState.launchPermissionRequest()
                    }
                }) {
                    Icon(Icons.Default.Mic, contentDescription = "语音输入", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { wordViewModel.sendToBigModel(prompt) },
                    enabled = prompt.isNotBlank() && !isLoading,
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White)
                    } else {
                        Icon(Icons.Default.Send, contentDescription = "发送")
                        Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
                        Text("发送")
                    }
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
