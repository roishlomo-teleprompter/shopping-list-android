package com.example.myapplication

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.myapplication.ui.theme.MyApplicationTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {

    private var onPermissionResult: ((Boolean) -> Unit)? = null

    private val requestMicPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted: Boolean ->
            onPermissionResult?.invoke(granted)
            onPermissionResult = null
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MyApplicationTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    VoiceScreen(
                        requestMic = { cb: (Boolean) -> Unit ->
                            onPermissionResult = cb
                            requestMicPermission.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceScreen(
    requestMic: (((Boolean) -> Unit)) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val recorder = remember { AudioRecorder(context) }

    val client = remember {
        VoiceWhisperClient(
            functionUrl = "https://us-central1-shopping-list-218bd.cloudfunctions.net/transcribeAudio"
        )
    }

    var isRecording by remember { mutableStateOf(false) }
    var isUploading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("לחץ והחזק כדי לדבר") }
    var transcript by remember { mutableStateOf("") }

    var pendingStart by remember { mutableStateOf(false) }

    fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun startRecordingSafely() {
        try {
            recorder.start()
            isRecording = true
            status = "דבר..."
        } catch (_: Throwable) {
            isRecording = false
            status = "לא ניתן להתחיל הקלטה (בדוק הרשאות)"
        }
    }

    fun stopAndSend(file: File?) {
        if (file == null || !file.exists() || file.length() == 0L) {
            status = "לא נקלט אודיו"
            return
        }

        isUploading = true
        status = "שולח לתמלול..."

        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) { client.transcribe(file) }
                transcript = text
                status = if (text.isBlank()) "לא זוהה טקסט" else "מוכן"
            } catch (e: Throwable) {
                status = "שגיאה: ${e.message ?: "לא ידוע"}"
            } finally {
                isUploading = false
                try { file.delete() } catch (_: Throwable) {}
            }
        }
    }

    Scaffold { inner ->
        Column(
            modifier = Modifier
                .padding(inner)
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Text(text = status, style = MaterialTheme.typography.titleMedium)

            Spacer(modifier = Modifier.height(18.dp))

            if (isUploading) {
                CircularProgressIndicator()
                Spacer(modifier = Modifier.height(18.dp))
            }

            ElevatedButton(
                onClick = { },
                enabled = !isUploading,
                colors = ButtonDefaults.elevatedButtonColors(),
                modifier = Modifier
                    .size(120.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
                    .pointerInput(isUploading) {
                        if (isUploading) return@pointerInput

                        detectTapGestures(
                            onPress = {
                                if (!hasMicPermission()) {
                                    pendingStart = true
                                    requestMic { granted: Boolean ->
                                        if (granted && pendingStart) {
                                            startRecordingSafely()
                                        } else {
                                            status = "אין הרשאת מיקרופון"
                                        }
                                    }

                                    tryAwaitRelease()
                                    pendingStart = false
                                    return@detectTapGestures
                                }

                                startRecordingSafely()
                                val released = tryAwaitRelease()

                                if (released) {
                                    val file = try { recorder.stop() } catch (_: Throwable) { null }
                                    isRecording = false
                                    stopAndSend(file)
                                } else {
                                    try { recorder.stop() } catch (_: Throwable) {}
                                    isRecording = false
                                    status = "בוטל"
                                }
                            }
                        )
                    }
            ) {
                Text(if (isRecording) "●" else "🎤")
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (transcript.isNotBlank()) {
                Text(text = transcript, style = MaterialTheme.typography.bodyLarge)
            } else {
                Text(text = "כאן יופיע התמלול", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
