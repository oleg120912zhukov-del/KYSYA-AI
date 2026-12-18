package ai.kysya.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Build
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.util.Locale

private data class ChatMessage(val text: String, val fromUser: Boolean)

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var onRecognized: ((String) -> Unit)? = null

    private val micPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startListeningInternal()
        else onRecognized?.invoke("Разрешение на микрофон не предоставлено.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        setContent {
            KysyaScreen(
                onSend = { message, speak -> handleMessage(message, speak) },
                onDownloadModel = {
                    val id = LocalModelManager.startDownload(this)
                    if (id == -1L) LocalModelManager.currentStatus(this)
                    else "Загрузка Qwen началась. Прогресс можно проверить кнопкой ниже."
                },
                onCheckModelStatus = { LocalModelManager.currentStatus(this) },
                onMic = { callback ->
                    onRecognized = callback
                    if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                        == PackageManager.PERMISSION_GRANTED) {
                        startListeningInternal()
                    } else {
                        micPermission.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            )
        }
    }

    private fun startListeningInternal() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            onRecognized?.invoke("На этом устройстве распознавание речи недоступно.")
            return
        }
        recognizer?.destroy()
        recognizer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
        } else {
            SpeechRecognizer.createSpeechRecognizer(this)
        }
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                onRecognized?.invoke("Не удалось распознать речь. Попробуй ещё раз.")
            }
            override fun onResults(results: Bundle?) {
                val words = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                onRecognized?.invoke(words?.firstOrNull().orEmpty())
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Скажите команду для KYSYA AI")
        }
        recognizer?.startListening(intent)
    }

    private fun handleMessage(message: String, speak: Boolean): String {
        if (message.isBlank()) return ""
        val answer = LocalAssistant.respond(this, message)
        if (speak) {
            tts?.language = Locale("ru", "RU")
            tts?.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "kysya_reply")
        }
        return answer
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts?.language = Locale("ru", "RU")
    }

    override fun onDestroy() {
        recognizer?.destroy()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun KysyaScreen(
    onSend: (String, Boolean) -> String,
    onDownloadModel: () -> String,
    onCheckModelStatus: () -> String,
    onMic: ((String) -> Unit) -> Unit
) {
    var input by remember { mutableStateOf("") }
    var voiceReply by remember { mutableStateOf(true) }
    var listening by remember { mutableStateOf(false) }
    val messages = remember {
        mutableStateListOf(ChatMessage("Привет! Я KYSYA AI. Сейчас работаю офлайн: отвечаю на простые вопросы и выполняю безопасные команды Android. Локальную языковую модель подключим следующим этапом.", false))
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFFB7A1FF),
            secondary = Color(0xFF80DEEA),
            background = Color(0xFF0B0B14),
            surface = Color(0xFF171727)
        )
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF17132B), Color(0xFF090A12))))
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(48.dp).background(Color(0xFF30264F), CircleShape),
                    contentAlignment = Alignment.Center
                ) { Text("🐈", style = MaterialTheme.typography.headlineMedium) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("KYSYA AI", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Твой офлайн-помощник · версия 0.2", color = Color(0xFFB6B1C9), style = MaterialTheme.typography.bodySmall)
                }
                Surface(color = Color(0xFF193D35), shape = RoundedCornerShape(50)) {
                    Text("OFFLINE", modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        color = Color(0xFF8BE0B7), style = MaterialTheme.typography.labelSmall)
                }
            }

            Spacer(Modifier.height(12.dp))
            var modelNotice by remember { mutableStateOf("") }
            OutlinedButton(
                onClick = { modelNotice = onDownloadModel() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Скачать локальную модель Qwen · ~491 МБ")
            }
            OutlinedButton(
                onClick = { modelNotice = onCheckModelStatus() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Проверить загрузку модели")
            }
            if (modelNotice.isNotBlank()) {
                Text(modelNotice, color = Color(0xFFB6B1C9), style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(8.dp))
            Text("Диалог", color = Color.White, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages) { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            color = if (msg.fromUser) Color(0xFF493A75) else Color(0xFF202033),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.widthIn(max = 310.dp)
                        ) {
                            Text(msg.text, modifier = Modifier.padding(14.dp), color = Color.White)
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Озвучивать ответы", color = Color(0xFFD4D0E0), modifier = Modifier.weight(1f))
                Switch(checked = voiceReply, onCheckedChange = { voiceReply = it })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Напиши команду…") },
                    shape = RoundedCornerShape(18.dp),
                    singleLine = true
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        onMic { spoken ->
                            listening = false
                            if (spoken.isNotBlank()) {
                                messages.add(ChatMessage(spoken, true))
                                messages.add(ChatMessage(onSend(spoken, voiceReply), false))
                            }
                        }
                        listening = true
                    },
                    modifier = Modifier.size(48.dp).background(Color(0xFF30264F), CircleShape)
                ) { Icon(Icons.Default.Mic, contentDescription = "Голосовой ввод", tint = Color.White) }
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = {
                        val sent = input.trim()
                        if (sent.isNotEmpty()) {
                            messages.add(ChatMessage(sent, true))
                            messages.add(ChatMessage(onSend(sent, voiceReply), false))
                            input = ""
                        }
                    },
                    modifier = Modifier.size(48.dp).background(Color(0xFF6650A4), CircleShape)
                ) { Icon(Icons.Default.Send, contentDescription = "Отправить", tint = Color.White) }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (listening) "Слушаю…" else "Без облака и платных API · базовые команды выполняются на устройстве.",
                color = Color(0xFF9691A8),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
