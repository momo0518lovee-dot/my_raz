package com.example.my_raz

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.my_raz.ui.ai.AiAssistantScreen
import com.example.my_raz.ui.detail.WordDetailScreen
import com.example.my_raz.ui.exam.ExamScreen
import com.example.my_raz.ui.learn.LearnScreen
import com.example.my_raz.ui.theme.*
import com.example.my_raz.viewmodel.WordViewModel
import kotlinx.coroutines.flow.collectLatest

sealed class Screen(val route: String, val label: String, val icon: ImageVector) {
    object Learn : Screen("learn", "单词学习", Icons.Filled.List)
    object Exam : Screen("exam", "单词考试", Icons.Filled.Edit)
    object AI : Screen("ai", "AI助手", Icons.Filled.Star)
}

val bottomNavItems = listOf(Screen.Learn, Screen.Exam, Screen.AI)

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            My_RAZTheme {
                val windowSizeClass = calculateWindowSizeClass(this)
                RazAppScreen(windowWidthSizeClass = windowSizeClass.widthSizeClass)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RazAppScreen(wordViewModel: WordViewModel = viewModel(), windowWidthSizeClass: WindowWidthSizeClass) {
    var currentRoute by rememberSaveable { mutableStateOf(Screen.Learn.route) }
    val currentScreen = bottomNavItems.find { it.route == currentRoute } ?: Screen.Learn
    val isExamActive by wordViewModel.isExamActive.collectAsState()
    val selectedWordForDetail by wordViewModel.selectedWordForDetail.collectAsState()

    val context = LocalContext.current
    val packageInfo = try { context.packageManager.getPackageInfo(context.packageName, 0) } catch (e: Exception) { null }
    val versionName = packageInfo?.versionName

    LaunchedEffect(key1 = wordViewModel) {
        wordViewModel.showToast.collectLatest {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = LightYellowBackground,
            topBar = {
                CenterAlignedTopAppBar(
                    title = { Text(currentScreen.label, fontWeight = FontWeight.Bold) },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = BrightBluePrimary,
                        titleContentColor = Color.White
                    ),
                    actions = {
                        if (isExamActive) {
                            IconButton(onClick = { wordViewModel.exitExam() }) {
                                Icon(Icons.Filled.Close, contentDescription = "退出考试", tint = Color.White)
                            }
                        }
                    }
                )
            },
            bottomBar = {
                NavigationBar(containerColor = CreamyWhiteCard, contentColor = BrightBluePrimary) {
                    bottomNavItems.forEach { screen ->
                        NavigationBarItem(
                            icon = { Icon(screen.icon, contentDescription = screen.label) },
                            label = { Text(screen.label, fontWeight = FontWeight.SemiBold) },
                            selected = currentScreen.route == screen.route,
                            onClick = { currentRoute = screen.route },
                            enabled = !isExamActive && selectedWordForDetail == null,
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = BrightBluePrimary,
                                unselectedIconColor = SoftOrangeSecondary,
                                selectedTextColor = BrightBluePrimary,
                                unselectedTextColor = SoftOrangeSecondary,
                                indicatorColor = LightYellowBackground
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            when (currentScreen) {
                is Screen.Learn -> LearnScreen(wordViewModel = wordViewModel, windowWidthSizeClass = windowWidthSizeClass, modifier = Modifier.padding(innerPadding))
                is Screen.Exam -> ExamScreen(wordViewModel = wordViewModel, modifier = Modifier.padding(innerPadding))
                is Screen.AI -> AiAssistantScreen(wordViewModel = wordViewModel, versionName = versionName ?: "N/A", modifier = Modifier.padding(innerPadding))
            }
        }

        AnimatedVisibility(visible = selectedWordForDetail != null) {
            WordDetailScreen(wordViewModel = wordViewModel)
        }
    }
}
