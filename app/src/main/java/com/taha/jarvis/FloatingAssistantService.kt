package com.taha.jarvis

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.speech.*
import android.speech.tts.TextToSpeech
import android.view.*
import android.widget.TextView
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import java.util.Locale
import kotlin.math.abs

class FloatingAssistantService : Service(), TextToSpeech.OnInitListener {
    private lateinit var wm: WindowManager
    private var orb: TextView? = null
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var listening = false
    private var speaking = false
    private var params: WindowManager.LayoutParams? = null

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this, this)
        createChannel()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification("Microphone assistant starting"),
                if (Build.VERSION.SDK_INT >= 34) android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0)
        } else {
            startForeground(NOTIFICATION_ID, notification("Microphone assistant starting"))
        }
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        addOrb()
        startListeningLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) stopSelf()
        return START_STICKY
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL, "TAHA background voice", NotificationManager.IMPORTANCE_LOW)
            channel.description = "Visible notification while TAHA listens for your voice commands"
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
    private fun notification(message: String): Notification {
        val stop = PendingIntent.getService(this, 2, Intent(this, FloatingAssistantService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val open = PendingIntent.getActivity(this, 3, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("TAHA AI is active")
            .setContentText(message).setContentIntent(open).setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "STOP LISTENING", stop).build()
    }
    private fun updateNotice(text: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(text))
        orb?.text = if (speaking) "♪" else if (listening) "T" else "…"
    }

    private fun addOrb() {
        val v = TextView(this).apply {
            text = "T"; textSize = 25f; setTextColor(0xFFFFFFFF.toInt()); gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFFFF315F.toInt(), 0xFF7829C9.toInt(), 0xFF08BFEA.toInt())).apply {
                shape = GradientDrawable.OVAL; setStroke(3, 0xFFBDF8FF.toInt())
            }
            elevation = 24f
            animate().scaleX(1.12f).scaleY(1.12f).setDuration(900).withEndAction {
                animate().scaleX(1f).scaleY(1f).setDuration(900).start()
            }.start()
        }
        val p = WindowManager.LayoutParams(68, 68,
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START; x = 18; y = 240 }
        var downX = 0; var downY = 0; var sx = 0; var sy = 0
        v.setOnTouchListener { _, e -> when (e.action) {
            MotionEvent.ACTION_DOWN -> { downX=e.rawX.toInt(); downY=e.rawY.toInt(); sx=p.x; sy=p.y; true }
            MotionEvent.ACTION_MOVE -> { p.x=sx+e.rawX.toInt()-downX; p.y=sy+e.rawY.toInt()-downY; wm.updateViewLayout(v,p); true }
            MotionEvent.ACTION_UP -> { if (abs(e.rawX.toInt()-downX)+abs(e.rawY.toInt()-downY)<14) {
                val i=Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                startActivity(i)
            }; true }
            else -> false
        } }
        orb=v; params=p
        runCatching { wm.addView(v,p) }
    }

    private fun startListeningLoop() {
        if (!listening) listening = true
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { updateNotice("Speech recognition unavailable on this phone"); return }
        runCatching {
            recognizer?.destroy()
            recognizer = if (Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this))
                SpeechRecognizer.createOnDeviceSpeechRecognizer(this) else SpeechRecognizer.createSpeechRecognizer(this)
            recognizer?.setRecognitionListener(listener)
            val lang = TahaPrefs.get(this, "language", "Auto")
            val locale = when(lang) { "Urdu" -> "ur-PK"; "Hindi" -> "hi-IN"; "English" -> "en-US"; else -> Locale.getDefault().toLanguageTag() }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            }
            updateNotice("Listening — say your question")
            recognizer?.startListening(intent)
        }.onFailure { updateNotice("Listening could not start: ${it.message}"); scheduleRestart(3500) }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) { updateNotice("Listening — microphone active") }
        override fun onBeginningOfSpeech() { updateNotice("Hearing your voice…") }
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() { updateNotice("Processing your question…") }
        override fun onError(error: Int) {
            if (!listening) return
            updateNotice("Listening paused briefly (speech code $error)")
            scheduleRestart(if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1800 else 900)
        }
        override fun onResults(results: Bundle?) {
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            if (text.isNotBlank()) handleQuestion(text) else scheduleRestart(700)
        }
        override fun onPartialResults(partialResults: Bundle?) {}
        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    private fun handleQuestion(question: String) {
        recognizer?.cancel()
        updateNotice("TAHA is answering…")
        scope.launch {
            val answer = runCatching { AiClient.ask(this@FloatingAssistantService, question) }
                .getOrElse { "API error: ${it.message ?: "Unknown error"}" }
            val ok = !answer.startsWith("API error:")
            if (ok) speak(answer) else updateNotice(answer.take(100))
            if (ok) scheduleRestart(1000)
        }
    }
    private fun speak(text: String) {
        val engine = tts ?: run { scheduleRestart(1000); return }
        val lang = TahaPrefs.get(this, "language", "Auto")
        engine.language = when(lang) { "Urdu" -> Locale.forLanguageTag("ur-PK"); "Hindi" -> Locale.forLanguageTag("hi-IN"); "English" -> Locale.US; else -> Locale.getDefault() }
        engine.setPitch(0.92f); engine.setSpeechRate(0.98f)
        speaking = true; updateNotice("Speaking answer")
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "taha_background_answer")
        handler.postDelayed({ speaking=false; scheduleRestart(700) }, (text.length * 65L).coerceIn(1800, 18000))
    }
    private fun scheduleRestart(delay: Long) {
        if (!listening) return
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ if (listening) startListeningLoop() }, delay)
    }

    override fun onInit(status: Int) { if (status == TextToSpeech.SUCCESS) tts?.setPitch(0.92f) }
    override fun onDestroy() {
        listening = false; handler.removeCallbacksAndMessages(null)
        runCatching { recognizer?.cancel(); recognizer?.destroy() }; recognizer=null
        runCatching { tts?.stop(); tts?.shutdown() }; tts=null
        orb?.let { runCatching { wm.removeView(it) } }; orb=null
        scope.cancel(); super.onDestroy()
    }
    override fun onBind(intent: Intent?) = null

    companion object {
        const val ACTION_STOP = "com.taha.jarvis.STOP_ASSISTANT"
        private const val CHANNEL = "taha_voice_assistant"
        private const val NOTIFICATION_ID = 42
        fun stop(context: Context) { context.stopService(Intent(context, FloatingAssistantService::class.java)) }
    }
}
