package com.example.voicetest

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                VoiceScreen()
            }
        }
    }
}

@Composable
fun VoiceScreen() {
    val context = LocalContext.current
    val xungHo = "bác"

    var status by remember { mutableStateOf("Bấm nút rồi nói thử") }
    var result by remember { mutableStateOf("") }
    var matched by remember { mutableStateOf("") }
    var listening by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf(DialogState.IDLE) }
    var failCount by remember { mutableStateOf(0) }
    var latencyMs by remember { mutableStateOf<Long?>(null) }

    val timing = remember { LongArray(1) }                       // thời điểm nói xong
    val afterSpeak = remember { arrayOfNulls<() -> Unit>(1) }    // việc làm sau khi đọc xong

    // ---- Text-to-Speech ----
    val ttsHolder = remember { arrayOfNulls<TextToSpeech>(1) }

    DisposableEffect(Unit) {
        ttsHolder[0] = TextToSpeech(context) { st ->
            if (st == TextToSpeech.SUCCESS) {
                val tts = ttsHolder[0]
                val r = tts?.setLanguage(Locale("vi", "VN"))
                ttsReady = r != TextToSpeech.LANG_MISSING_DATA &&
                        r != TextToSpeech.LANG_NOT_SUPPORTED
                tts?.setSpeechRate(0.85f)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        if (timing[0] > 0L) {
                            latencyMs = SystemClock.elapsedRealtime() - timing[0]
                            timing[0] = 0L
                        }
                    }
                    override fun onDone(utteranceId: String?) {
                        val next = afterSpeak[0]
                        afterSpeak[0] = null
                        if (next != null) Handler(Looper.getMainLooper()).post { next() }
                    }
                    override fun onError(utteranceId: String?) {
                        val next = afterSpeak[0]
                        afterSpeak[0] = null
                        if (next != null) Handler(Looper.getMainLooper()).post { next() }
                    }
                })
            }
        }
        onDispose { ttsHolder[0]?.shutdown() }
    }

    fun speak(text: String, then: (() -> Unit)? = null) {
        afterSpeak[0] = then
        ttsHolder[0]?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "uga")
    }

    // ---- Speech Recognition ----
    val recognizer = remember { SpeechRecognizer.createSpeechRecognizer(context) }

    fun startListening() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        result = ""
        matched = ""
        timing[0] = 0L
        listening = true
        dialog = DialogState.LISTENING
        recognizer.startListening(intent)
    }

    // Không nghe được hoặc không nhận ra: hỏi lại tối đa 2 lần, lần 3 thì dừng
    fun handleRetryable(silent: Boolean) {
        failCount += 1
        val prompt = Dialogue.retryPrompt(failCount, silent, xungHo)
        if (prompt != null) {
            dialog = DialogState.NOT_FOUND
            status = "Không nhận ra, đang hỏi lại ($failCount)"
            speak(prompt) { startListening() }
        } else {
            failCount = 0
            dialog = DialogState.ERROR
            status = "Dừng sau 3 lần không nhận ra"
            speak(Dialogue.giveUp(xungHo))
        }
    }

    DisposableEffect(Unit) {
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { status = "Đang nghe..." }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                timing[0] = SystemClock.elapsedRealtime()
                dialog = DialogState.PROCESSING
                status = "Đang xử lý..."
            }
            override fun onError(error: Int) {
                listening = false
                when (error) {
                    6 -> handleRetryable(silent = true)    // không nghe thấy tiếng
                    7 -> handleRetryable(silent = false)   // nghe nhưng không ra chữ
                    else -> {
                        failCount = 0
                        dialog = DialogState.ERROR
                        status = "Lỗi nhận diện, mã: $error"
                        speak(Dialogue.fatalMessage(error, xungHo))
                    }
                }
            }
            override fun onResults(results: Bundle?) {
                listening = false
                val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = list?.firstOrNull().orEmpty()
                result = text.ifBlank { "(không nghe được gì)" }
                val app = KeywordMatcher.match(text)
                if (app != null) {
                    failCount = 0
                    matched = app.displayName
                    dialog = DialogState.FOUND
                    status = "Xong. Bấm để nói lại"
                    speak(Dialogue.confirm(app, xungHo))
                } else {
                    matched = "Không nhận ra"
                    handleRetryable(silent = text.isBlank())
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val list = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                list?.firstOrNull()?.let { result = it }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose { recognizer.destroy() }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            failCount = 0
            startListening()
        } else status = "Chưa được cấp quyền micro"
    }

    // ---- Giao diện ----
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Trạng thái: ${dialog.label}", fontSize = 16.sp)
        Spacer(Modifier.height(8.dp))
        Text(status, fontSize = 20.sp)
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = {
                val has = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (has) {
                    failCount = 0
                    startListening()
                } else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            enabled = !listening
        ) {
            Text(if (listening) "Đang nghe..." else "Nói", fontSize = 24.sp)
        }
        Spacer(Modifier.height(24.dp))
        Text(result, fontSize = 22.sp)
        Spacer(Modifier.height(8.dp))
        Text("App nhận ra: $matched", fontSize = 18.sp)
        Spacer(Modifier.height(8.dp))
        latencyMs?.let { Text("Độ trễ xác nhận: $it ms", fontSize = 16.sp) }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { speak("Bác vừa nói: $result") },
            enabled = ttsReady && result.isNotBlank()
        ) {
            Text("Nghe lại", fontSize = 20.sp)
        }
        if (!ttsReady) {
            Text("(Chưa có giọng đọc tiếng Việt)", fontSize = 14.sp)
        }
    }
}