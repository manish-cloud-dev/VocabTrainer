package com.example.toefl400

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FlashcardStudyScreen(
    words: List<WordEntity>,
    onSpeak: (String) -> Unit,
    onMarkResult: (WordEntity, Boolean) -> Unit,
    onStop: () -> Unit,
    onRestart: () -> Unit,
    onFinish: () -> Unit
) {
    var index by remember { mutableIntStateOf(0) }
    var isFlipped by remember { mutableStateOf(false) }

    if (words.isEmpty()) {
        onFinish()
        return
    }

    val currentWord = words[index]
    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 350),
        label = "cardFlip"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Card ${index + 1} / ${words.size}", fontWeight = FontWeight.Bold)
                AssistChip(onClick = {}, label = { Text("Box: ${currentWord.masteryLevel.label}") })
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (index + 1).toFloat() / words.size },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = Color(0xFFFFB300)
            )
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .graphicsLayer {
                    rotationY = rotation
                    cameraDistance = 12f * density
                }
                .clickable { isFlipped = !isFlipped },
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (rotation <= 90f) Color.White else Color(0xFFE8EAF6)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                if (rotation <= 90f) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = currentWord.word,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF1A237E)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        FilledTonalButton(onClick = { onSpeak(currentWord.word) }) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Pronounce")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Listen")
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                        Text("Tap card to flip", fontSize = 13.sp, color = Color.Gray)
                    }
                } else {
                    Column(
                        modifier = Modifier.graphicsLayer { rotationY = 180f },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = currentWord.definition,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1A237E),
                            textAlign = TextAlign.Center
                        )
                        if (currentWord.example.isNotBlank()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "\"${currentWord.example}\"",
                                fontSize = 15.sp,
                                fontStyle = FontStyle.Italic,
                                color = Color.DarkGray,
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        TextButton(onClick = { onSpeak("${currentWord.word}. ${currentWord.example}") }) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Read")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Read Aloud")
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = {
                        onMarkResult(currentWord, false)
                        if (index + 1 < words.size) { index++; isFlipped = false } else onFinish()
                    },
                    modifier = Modifier.weight(1f).height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                ) { Text("Still Learning") }
                Button(
                    onClick = {
                        onMarkResult(currentWord, true)
                        if (index + 1 < words.size) { index++; isFlipped = false } else onFinish()
                    },
                    modifier = Modifier.weight(1f).height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                ) { Text("Got It!") }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onStop, modifier = Modifier.weight(1f)) { Text("Stop") }
                OutlinedButton(onClick = onRestart, modifier = Modifier.weight(1f)) { Text("Restart") }
            }
        }
    }
}
