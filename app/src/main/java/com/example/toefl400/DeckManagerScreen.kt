package com.example.toefl400

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun DeckManagerScreen(
    decks: List<DeckEntity>,
    allWords: List<WordEntity>,
    repository: VocabRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var selectedDeckFilter by remember { mutableStateOf<Long?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingWord by remember { mutableStateOf<WordEntity?>(null) }
    var deckPendingExport by remember { mutableStateOf<DeckEntity?>(null) }

    // Import .txt launcher
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = repository.importCustomTxtDeck(uri)
                res.onSuccess { (name, count) ->
                    Toast.makeText(context, "Imported '$name' ($count words)", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, err.message ?: "Import failed", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // Export .txt launcher
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val deck = deckPendingExport
        if (uri != null && deck != null) {
            scope.launch {
                val ok = repository.exportDeckToUri(deck, uri)
                Toast.makeText(
                    context,
                    if (ok) "Exported ${deck.name}.txt" else "Export failed",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val filteredWords = remember(allWords, searchQuery, selectedDeckFilter) {
        allWords.filter { w ->
            val matchesDeck = selectedDeckFilter == null || w.deckId == selectedDeckFilter
            val matchesQuery = searchQuery.isBlank() ||
                w.word.contains(searchQuery, ignoreCase = true) ||
                w.definition.contains(searchQuery, ignoreCase = true)
            matchesDeck && matchesQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                Spacer(modifier = Modifier.width(4.dp))
                Text("Back to Study")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { importLauncher.launch("text/plain") }) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Import .txt")
                }
                Button(
                    onClick = { showAddDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A237E))
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Word")
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text("Active Study Decks", fontWeight = FontWeight.Bold, color = Color(0xFF1A237E))

        // Deck Selection & Export List
        decks.forEach { deck ->
            val count = allWords.count { it.deckId == deck.deckId }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Checkbox(
                            checked = deck.isSelected,
                            onCheckedChange = { scope.launch { repository.toggleDeckSelection(deck) } }
                        )
                        Column {
                            Text(deck.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text("$count words", fontSize = 12.sp, color = Color.Gray)
                        }
                    }
                    Row {
                        IconButton(onClick = {
                            deckPendingExport = deck
                            exportLauncher.launch("${deck.name.replace(" ", "_")}.txt")
                        }) {
                            Icon(Icons.Default.Download, contentDescription = "Export .txt", tint = Color(0xFF1A237E))
                        }
                        if (!deck.isBuiltIn && deck.name != "My Custom Words") {
                            IconButton(onClick = { scope.launch { repository.deleteDeck(deck) } }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete Deck", tint = Color.Red)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Search & Filter Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text("Search words or definitions...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(8.dp))
        // Scrollable Word List
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(filteredWords, key = { it.wordId }) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(item.word, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF1A237E))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("[${item.masteryLevel.label}]", fontSize = 11.sp, color = Color.Gray)
                            }
                            Text(item.definition, fontSize = 13.sp, color = Color.DarkGray)
                        }
                        Row {
                            IconButton(onClick = { editingWord = item }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Word", tint = Color(0xFF1565C0))
                            }
                            IconButton(onClick = { scope.launch { repository.deleteWord(item) } }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Word", tint = Color.Red)
                            }
                        }
                    }
                }
            }
        }
    }

    // Add or Edit Word Dialog
    if (showAddDialog || editingWord != null) {
        val targetEdit = editingWord
        var wordText by remember { mutableStateOf(targetEdit?.word ?: "") }
        var defText by remember { mutableStateOf(targetEdit?.definition ?: "") }
        var exText by remember { mutableStateOf(targetEdit?.example ?: "") }
        val defaultCustomDeck = decks.find { it.name == "My Custom Words" } ?: decks.firstOrNull()
        var chosenDeckId by remember { mutableStateOf(targetEdit?.deckId ?: defaultCustomDeck?.deckId ?: 1L) }

        AlertDialog(
            onDismissRequest = {
                showAddDialog = false
                editingWord = null
            },
            title = { Text(if (targetEdit == null) "Add Vocabulary Word" else "Edit Word") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (targetEdit == null && decks.isNotEmpty()) {
                        Text("Target Deck:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        decks.forEach { d ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = chosenDeckId == d.deckId,
                                    onClick = { chosenDeckId = d.deckId }
                                )
                                Text(d.name, fontSize = 13.sp)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = wordText,
                        onValueChange = { wordText = it },
                        label = { Text("Word (e.g., Ubiquitous)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = defText,
                        onValueChange = { defText = it },
                        label = { Text("Definition") }
                    )
                    OutlinedTextField(
                        value = exText,
                        onValueChange = { exText = it },
                        label = { Text("Example Sentence") }
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = wordText.isNotBlank() && defText.isNotBlank(),
                    onClick = {
                        scope.launch {
                            if (targetEdit == null) {
                                repository.addWord(chosenDeckId, wordText, defText, exText)
                            } else {
                                repository.updateWord(
                                    targetEdit.copy(
                                        word = wordText.trim(),
                                        definition = defText.trim(),
                                        example = exText.trim()
                                    )
                                )
                            }
                            showAddDialog = false
                            editingWord = null
                        }
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAddDialog = false
                    editingWord = null
                }) {
                    Text("Cancel")
                }
            }
        )
    }
}
