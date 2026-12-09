package com.taha.jarvis

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch

private val Night = Color(0xFF050914)
private val Panel = Color(0xFF101B31)
private val Cyan = Color(0xFF52E8FF)
private val Violet = Color(0xFF7657FF)
private val Red = Color(0xFFFF426F)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TahaApp()
        }
    }
}

@Composable
private fun TahaApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var provider by remember {
        mutableStateOf(TahaPrefs.get(context, "provider", "gemini"))
    }
    var model by remember {
        mutableStateOf(TahaPrefs.get(context, "model", "gemini-2.5-flash"))
    }
    var apiKey by remember {
        mutableStateOf(TahaPrefs.get(context, "key"))
    }
    var base by remember {
        mutableStateOf(TahaPrefs.get(context, "base", "https://api.openai.com/v1"))
    }
    var language by remember {
        mutableStateOf(TahaPrefs.get(context, "language", "Auto"))
    }
    var showSettings by remember { mutableStateOf(false) }
    var prompt by remember { mutableStateOf("") }
    var answer by remember {
        mutableStateOf(
            "Assalam-o-alaikum! Main TAHA AI hoon. Aap bol kar ya likh kar sawal pooch sakte hain."
        )
    }
    var status by remember {
        mutableStateOf("READY • Your assistant is waiting")
    }
    var busy by remember { mutableStateOf(false) }
    var cameraBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val microphoneGranted =
            grants[Manifest.permission.RECORD_AUDIO] == true ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED

        if (microphoneGranted) {
            enableAssistant(context)
        } else {
            status = "Microphone permission is required to start listening."
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        cameraBitmap = bitmap
        if (bitmap != null) {
            prompt = "Please look at this camera photo and answer my question about it."
            status = "Camera image captured. Add a question and press ASK TAHA."
        }
    }

    fun saveSettings() {
        TahaPrefs.save(
            context,
            mapOf(
                "provider" to provider,
                "model" to model.trim(),
                "key" to apiKey.trim(),
                "base" to base.trim(),
                "language" to language
            )
        )
        status = "Settings securely saved on this phone."
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Cyan,
            secondary = Violet,
            background = Night,
            surface = Panel
        )
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF10102B), Night, Color(0xFF071E2B))
                    )
                )
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "TAHA AI",
                            color = Cyan,
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            "JARVIS PRO  •  MULTILINGUAL VOICE ASSISTANT",
                            color = Color.LightGray,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    OutlinedButton(
                        onClick = { showSettings = !showSettings },
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(if (showSettings) "CLOSE" else "⚙ SETTINGS")
                    }
                }

                if (showSettings) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Panel),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(15.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Text(
                                "AI PROVIDER SETTINGS",
                                color = Cyan,
                                fontWeight = FontWeight.Bold
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = provider == "gemini",
                                    onClick = {
                                        provider = "gemini"
                                        if (model == "gpt-4o-mini") {
                                            model = "gemini-2.5-flash"
                                        }
                                    },
                                    label = { Text("Google Gemini") }
                                )

                                FilterChip(
                                    selected = provider == "openai",
                                    onClick = {
                                        provider = "openai"
                                        if (model.startsWith("gemini")) {
                                            model = "gpt-4o-mini"
                                        }
                                    },
                                    label = { Text("OpenAI compatible") }
                                )
                            }

                            OutlinedTextField(
                                value = model,
                                onValueChange = { model = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Model name") },
                                singleLine = true
                            )

                            OutlinedTextField(
                                value = apiKey,
                                onValueChange = { apiKey = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Your API key") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation()
                            )

                            if (provider == "openai") {
                                OutlinedTextField(
                                    value = base,
                                    onValueChange = { base = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("HTTPS API base URL") },
                                    singleLine = true
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { saveSettings() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("SAVE SETTINGS")
                                }

                                OutlinedButton(
                                    onClick = {
                                        saveSettings()
                                        busy = true
                                        status = "Testing API connection…"

                                        scope.launch {
                                            val result = runCatching {
                                                AiClient.ask(
                                                    context,
                                                    "Reply with: TAHA AI connection successful."
                                                )
                                            }

                                            status = if (result.isSuccess) {
                                                "API connection successful"
                                            } else {
                                                "API test failed: ${result.exceptionOrNull()?.message}"
                                            }
                                            busy = false
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    enabled = !busy
                                ) {
                                    Text("TEST API")
                                }
                            }

                            Text("Voice language", color = Color(0xFFB7C9DD))

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Auto", "Urdu", "Hindi", "English").forEach { option ->
                                    FilterChip(
                                        selected = language == option,
                                        onClick = { language = option },
                                        label = { Text(option) }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = Panel.copy(alpha = .94f)
                        ),
                        shape = RoundedCornerShape(26.dp)
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            val pulse by rememberInfiniteTransition(label = "orb").animateFloat(
                                initialValue = .88f,
                                targetValue = 1.08f,
                                animationSpec = infiniteRepeatable(
                                    tween(1100),
                                    RepeatMode.Reverse
                                ),
                                label = "pulse"
                            )

                            Box(
                                Modifier
                                    .size(104.dp)
                                    .scale(pulse)
                                    .shadow(22.dp, CircleShape)
                                    .background(
                                        Brush.linearGradient(listOf(Red, Violet, Cyan)),
                                        CircleShape
                                    )
                                    .padding(4.dp)
                                    .background(Night, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "T",
                                    color = Color.White,
                                    style = MaterialTheme.typography.displayLarge,
                                    fontWeight = FontWeight.Black
                                )
                            }

                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Your AI command center",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    "Speak naturally in Urdu, Roman Urdu, Hindi or English.",
                                    color = Color(0xFFB7C9DD),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Spacer(Modifier.height(7.dp))
                                Text(
                                    status,
                                    color = Cyan,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                val permissions =
                                    mutableListOf(Manifest.permission.RECORD_AUDIO)

                                if (Build.VERSION.SDK_INT >= 33) {
                                    permissions.add(Manifest.permission.POST_NOTIFICATIONS)
                                }

                                permissionLauncher.launch(permissions.toTypedArray())
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(15.dp)
                        ) {
                            Text("▶ START BACKGROUND ASSISTANT")
                        }

                        OutlinedButton(
                            onClick = {
                                FloatingAssistantService.stop(context)
                                status = "Assistant stopped."
                            },
                            shape = RoundedCornerShape(15.dp)
                        ) {
                            Text("STOP")
                        }
                    }

                    Text(
                        "When started, TAHA keeps listening with a visible Android notification. Tap STOP to end it.",
                        color = Color(0xFF91A8C1),
                        style = MaterialTheme.typography.labelSmall
                    )

                    Card(
                        colors = CardDefaults.cardColors(containerColor = Panel),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(15.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "LIVE CONVERSATION",
                                color = Cyan,
                                fontWeight = FontWeight.Bold
                            )

                            Text(answer, color = Color(0xFFE2F6FF))

                            if (cameraBitmap != null) {
                                Text(
                                    "📷 Camera photo attached",
                                    color = Cyan,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }

                            OutlinedTextField(
                                value = prompt,
                                onValueChange = { prompt = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Ask TAHA anything…") },
                                minLines = 2
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { cameraLauncher.launch(null) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("📷 CAMERA")
                                }

                                Button(
                                    onClick = {
                                        if (prompt.isBlank()) {
                                            status = "Write a question first."
                                            return@Button
                                        }

                                        saveSettings()
                                        busy = true
                                        status = "Connecting to $provider…"

                                        val question = prompt
                                        val image = cameraBitmap

                                        scope.launch {
                                            val result = runCatching {
                                                AiClient.ask(context, question, image)
                                            }

                                            answer = result.getOrElse {
                                                "Request failed: ${it.message ?: "Unknown error"}"
                                            }

                                            status = if (result.isSuccess) {
                                                "Answer received"
                                            } else {
                                                "Connection error"
                                            }

                                            busy = false
                                        }
                                    },
                                    enabled = !busy,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (busy) "WAIT…" else "ASK TAHA ➤")
                                }
                            }

                            if (cameraBitmap != null) {
                                TextButton(onClick = { cameraBitmap = null }) {
                                    Text("Remove camera photo")
                                }
                            }
                        }
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = Panel),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Column(
                            Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Text(
                                "QUICK SHORTCUTS",
                                color = Cyan,
                                fontWeight = FontWeight.Bold
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Shortcut(
                                    "▶ YouTube",
                                    "https://m.youtube.com",
                                    Modifier.weight(1f)
                                )
                                Shortcut(
                                    "⌕ Google",
                                    "https://www.google.com",
                                    Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Shortcut(
    label: String,
    url: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    OutlinedButton(
        onClick = {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(url))
                )
            }
        },
        modifier = modifier
    ) {
        Text(label)
    }
}

private fun enableAssistant(context: Context) {
    if (!Settings.canDrawOverlays(context)) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        context.startActivity(intent)
        return
    }

    val serviceIntent = Intent(context, FloatingAssistantService::class.java)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(serviceIntent)
    } else {
        context.startService(serviceIntent)
    }
}
