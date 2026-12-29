package com.example.voicetest

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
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
    var status by remember { mutableStateOf("Bấm nút rồi nói thử") }
    var result by remember { mutableStateOf("") }
    var listening by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }
    var matched by remember { mutableStateOf("") }
    val xungHo = "bác"

    // ---- Text-to-Speech ----
    val ttsHolder = remember { arrayOfNulls<TextToSpeech>(1) }

    DisposableEffect(Unit) {
        ttsHolder[0] = TextToSpeech(context) { st ->
            if (st == TextToSpeech.SUCCESS) {
                val r = ttsHolder[0]?.setLanguage(Locale("vi", "VN"))
                ttsReady = r != TextToSpeech.LANG_MISSING_DATA &&
                        r != TextToSpeech.LANG_NOT_SUPPORTED
                ttsHolder[0]?.setSpeechRate(0.85f)
            }
        }
        onDispose { ttsHolder[0]?.shutdown() }
    }

    fun speak(text: String) {
        ttsHolder[0]?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "uga")
    }

    // ---- Speech Recognition ----
    val recognizer = remember { SpeechRecognizer.createSpeechRecognizer(context) }

    DisposableEffect(Unit) {
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { status = "Đang nghe..." }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { status = "Đang xử lý..." }
            override fun onError(error: Int) {
                listening = false
                status = "Lỗi nhận diện, mã: $error"
            }
            override fun onResults(results: Bundle?) {
                listening = false
                val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                result = list?.firstOrNull() ?: "(không nghe được gì)"
                val app = KeywordMatcher.match(result)
                matched = app?.displayName ?: "Không nhận ra"
                val reply = if (app != null) {
                    "Dạ, để con chỉ ${app.displayName} cho $xungHo nhé"
                } else {
                    "Dạ, $xungHo nói lại giúp con được không ạ"
                }
                speak(reply)
                status = "Xong. Bấm để nói lại"
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val list = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                list?.firstOrNull()?.let { result = it }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose { recognizer.destroy() }
    }

    fun startListening() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        result = ""
        matched = ""
        listening = true
        recognizer.startListening(intent)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startListening() else status = "Chưa được cấp quyền micro"
    }

    // ---- Giao diện ----
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(status, fontSize = 20.sp)
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = {
                val has = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (has) startListening() else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            enabled = !listening
        ) {
            Text(if (listening) "Đang nghe..." else "Nói", fontSize = 24.sp)
        }
        Spacer(Modifier.height(24.dp))
        Text(result, fontSize = 22.sp)
        Spacer(Modifier.height(8.dp))
        Text("App nhận ra: $matched", fontSize = 18.sp)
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