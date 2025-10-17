package com.example.my_raz.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.my_raz.ui.theme.BrightBluePrimary
import com.example.my_raz.ui.theme.DarkTextColor
import com.example.my_raz.ui.theme.LightYellowBackground
import com.example.my_raz.ui.theme.SoftOrangeSecondary
import com.example.my_raz.ui.theme.TimerRed
import com.example.my_raz.viewmodel.WordViewModel

@Composable
fun WordDetailScreen(wordViewModel: WordViewModel) {
    val word by wordViewModel.selectedWordForDetail.collectAsState()
    val details by wordViewModel.wordDetails.collectAsState()
    val isLoading by wordViewModel.isWordDetailLoading.collectAsState()
    val error by wordViewModel.wordDetailError.collectAsState()

    // This will cover the whole screen
    Surface(modifier = Modifier.fillMaxSize(), color = LightYellowBackground) {
        word?.let { currentWord ->
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                // Header with Back Button
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { wordViewModel.clearWordDetails() }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("单词详情", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    Divider()
                }

                // Word, IPA, and Speak Button
                item {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(currentWord.text, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold, color = DarkTextColor)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(currentWord.chineseMeaning, style = MaterialTheme.typography.titleLarge, color = DarkTextColor.copy(alpha = 0.7f))
                            Spacer(modifier = Modifier.weight(1f))
                            IconButton(onClick = { wordViewModel.speak(currentWord.text) }) {
                                Icon(Icons.Default.VolumeUp, contentDescription = "朗读单词", tint = BrightBluePrimary, modifier = Modifier.size(32.dp))
                            }
                        }
                    }
                }

                // Loading or Details Section
                item {
                    Box(
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth()
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                        } else {
                            error?.let {
                                Text(it, color = TimerRed, modifier = Modifier.padding(16.dp))
                            } ?: Column {

                                // --- IMAGE DISPLAY (FIXED) ---
                                details?.imageUrl?.let { imageUrl ->
                                    SubcomposeAsyncImage(
                                        model = imageUrl,
                                        contentDescription = "Image for ${currentWord.text}",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f) // Square image
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.LightGray.copy(alpha = 0.5f)),
                                        loading = {
                                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                CircularProgressIndicator()
                                            }
                                        },
                                        error = {
                                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                Icon(Icons.Default.BrokenImage, contentDescription = "Image loading failed")
                                            }
                                        }
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                }

                                if (details?.ipa != null) {
                                    DetailSection(title = "音标", content = details!!.ipa!!)
                                    Spacer(modifier = Modifier.height(16.dp))
                                }

                                if (details?.etymology != null) {
                                    DetailSection(title = "词根词缀解析", content = details!!.etymology!!)
                                    Spacer(modifier = Modifier.height(16.dp))
                                }

                                DetailSection(title = "原示例句", content = currentWord.exampleSentence ?: "无")
                                Spacer(modifier = Modifier.height(16.dp))

                                if (!details?.newSentences.isNullOrEmpty()) {
                                    DetailSection(title = "AI生成例句", items = details!!.newSentences, onSpeak = { sentence -> wordViewModel.speak(sentence) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DetailSection(title: String, content: String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BrightBluePrimary)
        Spacer(modifier = Modifier.height(8.dp))
        Text(content, style = MaterialTheme.typography.bodyLarge, color = DarkTextColor, lineHeight = 22.sp)
    }
}

@Composable
fun DetailSection(title: String, items: List<String>, onSpeak: (String) -> Unit) {
    Column {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BrightBluePrimary)
        Spacer(modifier = Modifier.height(8.dp))
        items.forEachIndexed { index, sentence ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                Text("${index + 1}. ", style = MaterialTheme.typography.bodyLarge, color = DarkTextColor, modifier = Modifier.padding(end = 8.dp))
                Text(sentence, style = MaterialTheme.typography.bodyLarge, color = DarkTextColor, modifier = Modifier.weight(1f), lineHeight = 22.sp)
                IconButton(onClick = { onSpeak(sentence) }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.VolumeUp, contentDescription = "朗读例句", tint = SoftOrangeSecondary, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}
