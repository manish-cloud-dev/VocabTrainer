package com.example.toefl400

import android.app.Activity
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToeflGameApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { VocabRepository(context) }

    LaunchedEffect(Unit) {
        repository.ensureSeeded()
    }

    val decks by repository.decksFlow.collectAsState(initial = emptyList())
    val allWords by repository.allWordsFlow.collectAsState(initial = emptyList())

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        val engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) tts?.language = Locale.US
        }
        tts = engine
        onDispose { engine.stop(); engine.shutdown() }
    }

    fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "toefl_tts")
    }

    var screenState by remember { mutableStateOf(ScreenState.MENU) }
    var studyMode by remember { mutableStateOf(StudyMode.DEFINITION_QUIZ) }
    var batchSize by remember { mutableIntStateOf(20) }

    var queue by remember { mutableStateOf(emptyList<WordEntity>()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var selectedOption by remember { mutableStateOf<String?>(null) }
    var options by remember { mutableStateOf(emptyList<String>()) }
    var showQuitDialog by remember { mutableStateOf(false) }

    val activeDeckIds = remember(decks) { decks.filter { it.isSelected }.map { it.deckId }.toSet() }
    val activeWords = remember(allWords, activeDeckIds) { allWords.filter { it.deckId in activeDeckIds } }

    fun startSession(mode: StudyMode, size: Int = batchSize) {
        scope.launch {
            studyMode = mode
            batchSize = size
            val sessionWords = repository.buildSrsQueue(size, onlyMissed = (mode == StudyMode.MISSED_DECK))
            if (sessionWords.isEmpty()) {
                Toast.makeText(context, "No words available in selected decks!", Toast.LENGTH_SHORT).show()
                return@launch
            }
            queue = sessionWords
            currentIndex = 0
            score = 0
            selectedOption = null
            if (mode == StudyMode.FLASHCARDS) {
                screenState = ScreenState.FLASHCARD_STUDY
            } else {
                options = repository.getQuizOptions(sessionWords.first(), allWords, mode)
                screenState = ScreenState.PLAYING
            }
        }
    }

    fun advanceQuiz() {
        if (currentIndex + 1 < queue.size) {
            currentIndex++
            selectedOption = null
            options = repository.getQuizOptions(queue[currentIndex], allWords, studyMode)
        } else {
            screenState = ScreenState.FINISHED
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("TOEFL 400 Master", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF1A237E),
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                actions = {
                    if (screenState == ScreenState.PLAYING || screenState == ScreenState.FLASHCARD_STUDY) {
                        IconButton(onClick = { screenState = ScreenState.STOPPED }) {
                            Icon(Icons.Default.Stop, contentDescription = "Stop")
                        }
                        IconButton(onClick = { startSession(studyMode, batchSize) }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Restart")
                        }
                    }
                    IconButton(onClick = { showQuitDialog = true }) {
                        Icon(Icons.Default.Close, contentDescription = "Quit")
                    }
                }
            )
        }
    ) { paddingValues ->
        Surface(
            modifier = Modifier.fillMaxSize().padding(paddingValues),
            color = Color(0xFFF5F7FA)
        ) {
            when (screenState) {
                ScreenState.MENU -> {
                    val newCount = activeWords.count { it.masteryBox == 0 }
                    val learningCount = activeWords.count { it.masteryBox == 1 }
                    val reviewCount = activeWords.count { it.masteryBox == 2 }
                    val masteredCount = activeWords.count { it.masteryBox == 3 }
                    val missedCount = activeWords.count { it.isMissed }

                    val selectedDecks = decks.filter { it.isSelected }
                    val activeDeckLabel = when {
                        selectedDecks.isEmpty() -> "No Deck Selected"
                        selectedDecks.size == decks.size && decks.size > 1 -> "All Decks Combined"
                        selectedDecks.size == 1 -> selectedDecks.first().name
                        else -> "${selectedDecks.size} Decks Combined"
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "Select Study Deck",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color(0xFF1A237E),
                            modifier = Modifier.fillMaxWidth()
                        )
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(decks.size) { idx ->
                                val deck = decks[idx]
                                val isSingleSelected = selectedDecks.size == 1 && deck.isSelected
                                FilterChip(
                                    selected = isSingleSelected,
                                    onClick = { scope.launch { repository.selectSingleDeck(deck.deckId) } },
                                    label = { Text(deck.name) }
                                )
                            }
                            if (decks.size > 1) {
                                item {
                                    FilterChip(
                                        selected = selectedDecks.size == decks.size,
                                        onClick = { scope.launch { repository.selectAllDecks() } },
                                        label = { Text("All Decks") }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    "$activeDeckLabel (${activeWords.size} Words)",
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1A237E)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    MasteryBadge("New", newCount, Color.Gray)
                                    MasteryBadge("Learning", learningCount, Color(0xFFEF6C00))
                                    MasteryBadge("Review", reviewCount, Color(0xFF1565C0))
                                    MasteryBadge("Mastered", masteredCount, Color(0xFF2E7D32))
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedButton(
                            onClick = { screenState = ScreenState.DECK_MANAGER },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp)
                        ) {
                            Icon(Icons.Default.LibraryBooks, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Manage Decks, Words & Import/Export .txt", maxLines = 1)
                        }


                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Session Batch Size", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(15, 30, 50, activeWords.size.coerceAtLeast(1)).distinct().forEach { count ->
                                FilterChip(
                                    selected = batchSize == count,
                                    onClick = { batchSize = count },
                                    label = {
                                        Text(
                                            text = if (count == activeWords.size) "All" else "$count",
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { startSession(StudyMode.FLASHCARDS) },
                            enabled = activeWords.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF283593))
                        ) {
                            Icon(Icons.Default.Style, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Flip Flashcards (Study + Audio)")
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { startSession(StudyMode.DEFINITION_QUIZ) },
                            enabled = activeWords.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A237E))
                        ) {
                            Icon(Icons.Default.Quiz, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("SRS Definition Quiz")
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { startSession(StudyMode.CONTEXT_FILL) },
                            enabled = activeWords.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00695C))
                        ) {
                            Icon(Icons.Default.EditNote, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Fill-in-the-Blank Context Quiz")
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { startSession(StudyMode.MISSED_DECK) },
                            enabled = missedCount > 0,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Missed Words Review Deck ($missedCount)")
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            TextButton(onClick = {
                                scope.launch {
                                    repository.resetAllProgress()
                                    Toast.makeText(context, "Progress reset", Toast.LENGTH_SHORT).show()
                                }
                            }) { Text("Reset Progress", color = Color.DarkGray) }
                            TextButton(onClick = { showQuitDialog = true }) {
                                Text("Quit App", color = Color.Red)
                            }
                        }
                    }
                }

                ScreenState.DECK_MANAGER -> {
                    DeckManagerScreen(
                        decks = decks,
                        allWords = allWords,
                        repository = repository,
                        onBack = { screenState = ScreenState.MENU }
                    )
                }

                ScreenState.FLASHCARD_STUDY -> {
                    FlashcardStudyScreen(
                        words = queue,
                        onSpeak = { speak(it) },
                        onMarkResult = { word, ok -> scope.launch { repository.recordAnswer(word, ok) } },
                        onStop = { screenState = ScreenState.STOPPED },
                        onRestart = { startSession(studyMode, batchSize) },
                        onFinish = { screenState = ScreenState.FINISHED }
                    )
                }
                ScreenState.PLAYING -> {
                    val currentWord = queue[currentIndex]
                    val isContextMode = studyMode == StudyMode.CONTEXT_FILL

                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${currentIndex + 1}/${queue.size}  •  Score: $score", fontWeight = FontWeight.Bold)
                                Text("Box: ${currentWord.masteryLevel.label}", fontWeight = FontWeight.Bold, color = Color(0xFF1A237E))
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { (currentIndex + 1).toFloat() / queue.size },
                                modifier = Modifier.fillMaxWidth().height(8.dp),
                                color = Color(0xFFFFB300)
                            )
                        }

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (isContextMode) {
                                    Text("Complete the sentence:", fontSize = 13.sp, color = Color.Gray)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "\"${currentWord.maskedExample()}\"",
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF1A237E),
                                        textAlign = TextAlign.Center
                                    )
                                    if (selectedOption != null) {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text("${currentWord.word}: ${currentWord.definition}", fontSize = 14.sp, textAlign = TextAlign.Center)
                                        IconButton(onClick = { speak("${currentWord.word}. ${currentWord.example}") }) {
                                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Listen", tint = Color(0xFF1A237E))
                                        }
                                    }
                                } else {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(currentWord.word, fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1A237E))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        IconButton(onClick = { speak(currentWord.word) }) {
                                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Pronounce", tint = Color(0xFF1A237E))
                                        }
                                    }
                                    if (selectedOption != null && currentWord.example.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "\"${currentWord.example}\"",
                                            fontSize = 14.sp,
                                            fontStyle = FontStyle.Italic,
                                            color = Color.DarkGray,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            val correctAnswer = if (isContextMode) currentWord.word else currentWord.definition
                            options.forEach { option ->
                                val isCorrect = option == correctAnswer
                                val isSelected = option == selectedOption
                                val bgColor = when {
                                    selectedOption == null -> Color.White
                                    isCorrect -> Color(0xFFC8E6C9)
                                    isSelected -> Color(0xFFFFCDD2)
                                    else -> Color.White
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (selectedOption == null) {
                                            selectedOption = option
                                            scope.launch { repository.recordAnswer(currentWord, isCorrect) }
                                            if (isCorrect) score++
                                            speak(currentWord.word)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(containerColor = bgColor)
                                ) {
                                    Text(
                                        text = option,
                                        color = Color.Black,
                                        fontSize = if (isContextMode) 17.sp else 14.sp,
                                        fontWeight = if (isContextMode) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.padding(vertical = 6.dp),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { screenState = ScreenState.STOPPED }, modifier = Modifier.weight(1f)) { Text("Stop") }
                            OutlinedButton(onClick = { startSession(studyMode, batchSize) }, modifier = Modifier.weight(1f)) { Text("Restart") }
                            Button(
                                onClick = { advanceQuiz() },
                                enabled = selectedOption != null,
                                modifier = Modifier.weight(1.5f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A237E))
                            ) { Text(if (currentIndex + 1 == queue.size) "Finish" else "Next") }
                        }
                    }
                }

                ScreenState.STOPPED, ScreenState.FINISHED -> {
                    val heading = if (screenState == ScreenState.STOPPED) "Session Stopped" else "Session Complete!"
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(heading, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1A237E))
                        Spacer(modifier = Modifier.height(12.dp))
                        if (studyMode != StudyMode.FLASHCARDS) {
                            val totalAnswered = if (screenState == ScreenState.STOPPED) currentIndex else queue.size
                            Text("Score: $score / $totalAnswered", fontSize = 20.sp)
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = { startSession(studyMode, batchSize) },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A237E))
                        ) { Text("Restart Same Mode") }
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { screenState = ScreenState.MENU },
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) { Text("Back to Main Menu") }
                        Spacer(modifier = Modifier.height(12.dp))
                        TextButton(onClick = { showQuitDialog = true }) { Text("Quit App", color = Color.Red) }
                    }
                }
            }
        }
    }

    if (showQuitDialog) {
        AlertDialog(
            onDismissRequest = { showQuitDialog = false },
            title = { Text("Quit Application?") },
            text = { Text("Your decks and progress are saved in SQLite. Close TOEFL 400 Master?") },
            confirmButton = {
                TextButton(onClick = { (context as? Activity)?.finish() }) { Text("Quit", color = Color.Red) }
            },
            dismissButton = {
                TextButton(onClick = { showQuitDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MasteryBadge(label: String, count: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = "$count", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = color)
        Text(text = label, fontSize = 12.sp, color = Color.DarkGray)
    }
}
