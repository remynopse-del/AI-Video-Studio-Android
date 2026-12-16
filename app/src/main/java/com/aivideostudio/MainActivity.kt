package com.aivideostudio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { VideoStudioScreen() } }
    }
}

@Composable
private fun VideoStudioScreen() {
    var prompt by remember { mutableStateOf("") }
    var duration by remember { mutableFloatStateOf(60f) }
    var ratio by remember { mutableStateOf("16:9") }
    var quality by remember { mutableStateOf("High") }
    var baseUrl by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Connect a cloud generation backend to begin.") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("AI Video Studio", style = MaterialTheme.typography.headlineLarge)
        Text("Create longer videos using a cloud AI generation service.")
        OutlinedTextField(value = prompt, onValueChange = { prompt = it }, label = { Text("Describe your video") }, modifier = Modifier.fillMaxWidth(), minLines = 4)
        Text("Duration: ${duration.toInt()} seconds (${duration.toInt() / 60}m ${duration.toInt() % 60}s)")
        Slider(value = duration, onValueChange = { duration = it }, valueRange = 15f..600f)
        Text("Aspect ratio")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("16:9", "9:16", "1:1").forEach { FilterChip(selected = ratio == it, onClick = { ratio = it }, label = { Text(it) }) }
        }
        Text("Quality")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Standard", "High", "Ultra").forEach { FilterChip(selected = quality == it, onClick = { quality = it }, label = { Text(it) }) }
        }
        OutlinedTextField(value = baseUrl, onValueChange = { baseUrl = it }, label = { Text("Cloud API base URL (HTTPS)") }, placeholder = { Text("https://your-service.example") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Button(enabled = !busy && prompt.isNotBlank() && baseUrl.isNotBlank(), onClick = {
            busy = true
            status = "Submitting generation request…"
            scope.launch {
                try {
                    val result = CloudApi.create(baseUrl, GenerationRequest(prompt.trim(), duration.toInt(), ratio, quality.lowercase()))
                    status = "Submitted • ID: ${result.id} • Status: ${result.status}"
                } catch (e: Exception) {
                    status = "Could not submit: ${e.message ?: "Unknown error"}"
                } finally { busy = false }
            }
        }, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Submitting…" else "Generate video") }
        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Generation status", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(status)
            }
        }
        Text("Backend required: this app sends a generation request to your HTTPS service. The service must implement POST /v1/videos/generations and return JSON with an id. Video rendering, progress polling, playback and downloads are not included yet.", style = MaterialTheme.typography.bodySmall)
    }
}
