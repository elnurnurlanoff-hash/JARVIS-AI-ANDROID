
package com.elnur.jarvis

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.io.DataOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread
import kotlin.math.cos
import kotlin.math.sin

class MainActivity : Activity() {

    companion object {
        private const val SERVER_URL =
            "https://jarvis-backend-production-7e2f9c5d.up.railway.app"

        private const val REQUEST_PHOTO = 100
        private const val REQUEST_MIC_PERMISSION = 201
    }

    private lateinit var root: LinearLayout
    private lateinit var replyText: TextView
    private lateinit var input: EditText
    private lateinit var reactor: ReactorView
    private lateinit var voiceButton: Button

    private var busy = false
    private var liveMode = false
    private var listening = false
    private var speechRecognizer: SpeechRecognizer? = null
    private var mediaPlayer: MediaPlayer? = null
    private var audioFile: File? = null

    private val handler = Handler(Looper.getMainLooper())

    private val bg = 0xFF03090E.toInt()
    private val panel = 0xFF071923.toInt()
    private val cyan = 0xFF00E5FF.toInt()
    private val muted = 0xFF75AAB8.toInt()
    private val white = 0xFFE8FAFF.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = bg
        window.navigationBarColor = bg

        window.setFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )

        buildInterface()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun buildInterface() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(14))
            setBackgroundColor(bg)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val brand = TextView(this).apply {
            text = "J.A.R.V.I.S."
            textSize = 23f
            letterSpacing = 0.18f
            setTextColor(cyan)
            typeface = Typeface.create(
                "sans-serif-condensed",
                Typeface.BOLD
            )
        }

        header.addView(
            brand,
            LinearLayout.LayoutParams(0, dp(42), 1f)
        )

        val live = TextView(this).apply {
            text = "● SYSTEM ONLINE"
            textSize = 10f
            letterSpacing = 0.12f
            setTextColor(0xFF42F5C5.toInt())
        }

        header.addView(live)
        root.addView(header)

        root.addView(
            View(this).apply {
                setBackgroundColor(0xFF124252.toInt())
            },
            LinearLayout.LayoutParams(-1, dp(1))
        )

        val sub = TextView(this).apply {
            text = "PERSONAL ARTIFICIAL INTELLIGENCE"
            textSize = 9f
            letterSpacing = 0.2f
            gravity = Gravity.CENTER
            setTextColor(muted)
            setPadding(0, dp(10), 0, dp(2))
        }

        root.addView(sub)

        reactor = ReactorView(this)

        root.addView(
            reactor,
            LinearLayout.LayoutParams(-1, 0, 1.05f)
        )

        val systemPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setBackgroundColor(panel)
        }

        val panelTitle = TextView(this).apply {
            text = "◈  JARVIS INTERFACE  /  RESPONSE"
            textSize = 10f
            letterSpacing = 0.1f
            setTextColor(cyan)
        }

        systemPanel.addView(panelTitle)

        replyText = TextView(this).apply {
            text = "Система готова. Чем могу помочь?"
            textSize = 16f
            setTextColor(white)
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(12), dp(4), dp(12))
            minHeight = dp(58)
        }

        systemPanel.addView(replyText)

        root.addView(
            systemPanel,
            LinearLayout.LayoutParams(
                -1,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        input = EditText(this).apply {
            hint = "Введите команду..."
            setHintTextColor(0xFF62818B.toInt())
            setTextColor(white)
            textSize = 16f
            isSingleLine = true
            setPadding(dp(12), 0, dp(12), 0)
            setBackgroundColor(0xFF0A202B.toInt())
        }

        root.addView(
            input,
            LinearLayout.LayoutParams(-1, dp(50)).apply {
                topMargin = dp(12)
            }
        )

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val send = makeButton("SEND", true)
        voiceButton = makeButton("ГОВОРИТЬ", false)
        val photo = makeButton("PHOTO", false)

        actions.addView(
            send,
            LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                marginEnd = dp(5)
            }
        )

        actions.addView(
            voiceButton,
            LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                marginEnd = dp(5)
            }
        )

        actions.addView(
            photo,
            LinearLayout.LayoutParams(0, dp(48), 1f)
        )

        root.addView(
            actions,
            LinearLayout.LayoutParams(-1, dp(48)).apply {
                topMargin = dp(8)
            }
        )

        val check = makeButton("CHECK SERVER STATUS", false)

        root.addView(
            check,
            LinearLayout.LayoutParams(-1, dp(42)).apply {
                topMargin = dp(7)
            }
        )

        send.setOnClickListener { sendMessage() }

        input.setOnEditorActionListener { _, _, _ ->
            sendMessage()
            true
        }

        voiceButton.setOnClickListener {
            toggleLiveConversation()
        }

        photo.setOnClickListener {
            choosePhoto()
        }

        check.setOnClickListener {
            checkServer()
        }

        setContentView(root)
    }

    private fun makeButton(
        label: String,
        primary: Boolean
    ): Button {
        return Button(this).apply {
            text = label
            textSize = 11f
            letterSpacing = 0.08f
            isAllCaps = false

            setTextColor(
                if (primary) bg else cyan
            )

            setBackgroundColor(
                if (primary) cyan else 0xFF0B2B38.toInt()
            )

            typeface = Typeface.create(
                "sans-serif",
                Typeface.BOLD
            )

            stateListAnimator = null
        }
    }

    private fun setBusy(value: Boolean) {
        busy = value

        reactor.setMood(
            if (value) ReactorView.MOOD_THINKING
            else ReactorView.MOOD_IDLE
        )
    }

    // ОТКРЫТИЕ ПРИЛОЖЕНИЙ ПО ГОЛОСОВОЙ КОМАНДЕ

    private fun openAppCommand(message: String): Boolean {

        val command = message.lowercase()
            .replace(Regex("[,!?]"), "")
            .trim()

        val match = Regex(
            "^(открой|запусти|включи)\\s+(.+)$"
        ).find(command) ?: return false

        val target = match.groupValues[2].trim()

        val aliases = mapOf(
            "youtube" to "com.google.android.youtube",
            "ютуб" to "com.google.android.youtube",
            "you tube" to "com.google.android.youtube",

            "whatsapp" to "com.whatsapp",
            "ватсап" to "com.whatsapp",

            "telegram" to "org.telegram.messenger",
            "телеграм" to "org.telegram.messenger",

            "instagram" to "com.instagram.android",
            "инстаграм" to "com.instagram.android",

            "tiktok" to "com.zhiliaoapp.musically",
            "тикток" to "com.zhiliaoapp.musically",

            "chrome" to "com.android.chrome",
            "хром" to "com.android.chrome",

            "roblox" to "com.roblox.client",
            "роблокс" to "com.roblox.client"
        )

        var launchIntent = aliases[target]?.let {
            packageManager.getLaunchIntentForPackage(it)
        }

        var appName = target

        if (launchIntent == null) {
            try {
                val installedApp =
                    packageManager.getInstalledApplications(0)
                        .firstOrNull { app ->
                            packageManager
                                .getApplicationLabel(app)
                                .toString()
                                .lowercase()
                                .contains(target)
                        }

                if (installedApp != null) {
                    launchIntent =
                        packageManager.getLaunchIntentForPackage(
                            installedApp.packageName
                        )

                    appName = packageManager
                        .getApplicationLabel(installedApp)
                        .toString()
                }
            } catch (_: Exception) {
            }
        }

        val intentToLaunch = launchIntent

        if (intentToLaunch == null) {
            speakText("Не нашёл приложение $target")
            return true
        }

        replyText.text = "ОТКРЫВАЮ: $appName"

        speakText("Открываю $appName")

        handler.postDelayed({
            try {
                startActivity(intentToLaunch)
            } catch (_: Exception) {
                Toast.makeText(
                    this,
                    "Не удалось открыть приложение",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }, 2500)

        return true
    }

    // ГОЛОСОВОЙ РЕЖИМ

    private fun toggleLiveConversation() {
        if (liveMode) {
            stopLiveConversation()
        } else {
            if (!SpeechRecognizer.isRecognitionAvailable(this)) {
                Toast.makeText(
                    this,
                    "Распознавание речи недоступно",
                    Toast.LENGTH_LONG
                ).show()
                return
            }

            if (
                checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(
                    arrayOf(Manifest.permission.RECORD_AUDIO),
                    REQUEST_MIC_PERMISSION
                )
                return
            }

            startLiveConversation()
        }
    }

    private fun startLiveConversation() {
        liveMode = true
        voiceButton.text = "СТОП"
        replyText.text = "СЛУШАЮ... СКАЖИТЕ «ДЖАРВИС»"
        reactor.setMood(ReactorView.MOOD_INTEREST)

        if (speechRecognizer == null) {
            speechRecognizer =
                SpeechRecognizer.createSpeechRecognizer(this).also { recognizer ->

                    recognizer.setRecognitionListener(
                        object : RecognitionListener {

                            override fun onReadyForSpeech(
                                params: Bundle?
                            ) {
                                listening = true

                                if (liveMode && !busy) {
                                    replyText.text =
                                        "СЛУШАЮ... СКАЖИТЕ «ДЖАРВИС»"
                                }
                            }

                            override fun onBeginningOfSpeech() {
                                reactor.setMood(
                                    ReactorView.MOOD_INTEREST
                                )
                            }

                            override fun onRmsChanged(rmsdB: Float) {}

                            override fun onBufferReceived(
                                buffer: ByteArray?
                            ) {}

                            override fun onEndOfSpeech() {
                                listening = false
                            }

                            override fun onError(error: Int) {
                                listening = false

                                if (liveMode && !busy) {
                                    handler.postDelayed({
                                        startListeningAgain()
                                    }, 700)
                                }
                            }

                            override fun onResults(results: Bundle?) {
                                listening = false

                                val spoken = results
                                    ?.getStringArrayList(
                                        SpeechRecognizer.RESULTS_RECOGNITION
                                    )
                                    ?.firstOrNull()
                                    ?.trim()

                                if (!spoken.isNullOrBlank() && liveMode) {

                                    val startsWithWakeWord = Regex(
                                        "^\\s*(джарвис|jarvis)",
                                        RegexOption.IGNORE_CASE
                                    ).containsMatchIn(spoken)

                                    if (startsWithWakeWord) {

                                        val command = spoken.replaceFirst(
                                            Regex(
                                                "(?i)^\\s*(джарвис|jarvis)[,.!?\\s]*"
                                            ),
                                            ""
                                        ).trim()

                                        if (command.isEmpty()) {
                                            replyText.text = "Слушаю, сэр."
                                            speakText("Слушаю, сэр.")
                                        } else {
                                            input.setText(command)
                                            sendMessage()
                                        }

                                    } else {
                                        startListeningAgain()
                                    }

                                } else if (liveMode && !busy) {
                                    startListeningAgain()
                                }
                            }

                            override fun onPartialResults(
                                partialResults: Bundle?
                            ) {}

                            override fun onEvent(
                                eventType: Int,
                                params: Bundle?
                            ) {}
                        }
                    )
                }
        }

        startListeningAgain()
    }

    private fun startListeningAgain() {
        if (!liveMode || busy || listening) return

        try {
            val intent = Intent(
                RecognizerIntent.ACTION_RECOGNIZE_SPEECH
            ).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )

                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE,
                    java.util.Locale.getDefault().toLanguageTag()
                )

                putExtra(
                    RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                    true
                )

                putExtra(
                    RecognizerIntent.EXTRA_MAX_RESULTS,
                    3
                )

                putExtra(
                    "android.speech.extra.LANGUAGE_DETECTION_ALLOWED",
                    true
                )

                putExtra(
                    "android.speech.extra.ENABLE_LANGUAGE_SWITCH",
                    true
                )
            }

            speechRecognizer?.startListening(intent)

        } catch (_: Exception) {
            listening = false

            if (liveMode) {
                replyText.text =
                    "Не удалось включить микрофон. Проверь разрешение."

                stopLiveConversation()
            }
        }
    }

    private fun stopLiveConversation() {
        liveMode = false
        listening = false

        handler.removeCallbacksAndMessages(null)

        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
        } catch (_: Exception) {
        }

        stopAudio()

        voiceButton.text = "ГОВОРИТЬ"
        replyText.text = "Голосовой разговор остановлен."

        reactor.setMood(ReactorView.MOOD_IDLE)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        )

        if (requestCode == REQUEST_MIC_PERMISSION) {
            if (
                grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED
            ) {
                startLiveConversation()
            } else {
                Toast.makeText(
                    this,
                    "Нужно разрешить доступ к микрофону",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // ОТПРАВКА СООБЩЕНИЯ GEMINI

    private fun sendMessage() {
        val message = input.text.toString().trim()

        if (message.isEmpty() || busy) return

        if (openAppCommand(message)) {
            input.setText("")
            return
        }

        input.setText("")
        replyText.text = "ЗАПРОС ОБРАБАТЫВАЕТСЯ..."
        setBusy(true)

        thread {
            var conn: HttpURLConnection? = null

            try {
                conn = (
                    URL("$SERVER_URL/chat").openConnection()
                    as HttpURLConnection
                ).apply {
                    requestMethod = "POST"
                    connectTimeout = 20000
                    readTimeout = 60000
                    doOutput = true

                    setRequestProperty(
                        "Content-Type",
                        "application/json; charset=utf-8"
                    )
                }

                val payload = JSONObject()
                    .put("message", message)
                    .toString()

                conn.outputStream.use {
                    it.write(payload.toByteArray(Charsets.UTF_8))
                }

                val code = conn.responseCode

                val stream =
                    if (code in 200..299) conn.inputStream
                    else conn.errorStream

                val body = stream.bufferedReader().use {
                    it.readText()
                }

                if (code !in 200..299) {
                    throw IllegalStateException(
                        "HTTP $code: $body"
                    )
                }

                val answer = JSONObject(body).optString(
                    "reply",
                    JSONObject(body).optString(
                        "response",
                        "Сервер вернул пустой ответ."
                    )
                )

                runOnUiThread {
                    replyText.text = answer
                    setBusy(false)

                    reactor.setMood(
                        ReactorView.MOOD_INTEREST
                    )

                    speakText(answer)
                }

            } catch (e: Exception) {
                runOnUiThread {
                    replyText.text =
                        "Не удалось подключиться к серверу.\n" +
                        (e.localizedMessage
                            ?: "Проверь интернет и Railway.")

                    setBusy(false)
                    reactor.setMood(
                        ReactorView.MOOD_WARNING
                    )

                    if (liveMode) {
                        handler.postDelayed({
                            startListeningAgain()
                        }, 900)
                    }
                }
            } finally {
                conn?.disconnect()
            }
        }
    }

    // ПРОВЕРКА СЕРВЕРА

    private fun checkServer() {
        replyText.text = "ПРОВЕРКА СОЕДИНЕНИЯ..."
        reactor.setMood(ReactorView.MOOD_THINKING)

        thread {
            try {
                val conn = (
                    URL("$SERVER_URL/health").openConnection()
                    as HttpURLConnection
                ).apply {
                    connectTimeout = 12000
                    readTimeout = 12000
                }

                val code = conn.responseCode

                val body = (
                    if (code in 200..299) conn.inputStream
                    else conn.errorStream
                ).bufferedReader().use {
                    it.readText()
                }

                conn.disconnect()

                runOnUiThread {
                    replyText.text =
                        if (code in 200..299) {
                            "СЕРВЕР ONLINE\n$body"
                        } else {
                            "СЕРВЕР ОТВЕТИЛ: $code\n$body"
                        }

                    reactor.setMood(
                        if (code in 200..299)
                            ReactorView.MOOD_HAPPY
                        else
                            ReactorView.MOOD_WARNING
                    )
                }

            } catch (e: Exception) {
                runOnUiThread {
                    replyText.text =
                        "СЕРВЕР OFFLINE\n" +
                        (e.localizedMessage ?: "Нет соединения")

                    reactor.setMood(
                        ReactorView.MOOD_WARNING
                    )
                }
            }
        }
    }

    // РАСПОЗНАВАНИЕ ФОТО

    private fun choosePhoto() {
        val intent = Intent(
            Intent.ACTION_OPEN_DOCUMENT
        ).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }

        startActivityForResult(intent, REQUEST_PHOTO)
    }

    @Deprecated(
        "Deprecated in Android API, kept for broad device compatibility"
    )
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(
            requestCode,
            resultCode,
            data
        )

        if (resultCode != RESULT_OK || data == null) return

        if (requestCode == REQUEST_PHOTO) {
            data.data?.let { uploadPhoto(it) }
        }
    }

    private fun uploadPhoto(uri: Uri) {
        if (busy) return

        if (liveMode) {
            try {
                speechRecognizer?.cancel()
            } catch (_: Exception) {
            }

            listening = false
        }

        setBusy(true)
        replyText.text = "АНАЛИЗ ИЗОБРАЖЕНИЯ..."

        thread {
            var connection: HttpURLConnection? = null

            try {
                val boundary =
                    "----JARVIS${System.currentTimeMillis()}"

                connection = (
                    URL("$SERVER_URL/vision").openConnection()
                    as HttpURLConnection
                ).apply {
                    requestMethod = "POST"
                    connectTimeout = 20000
                    readTimeout = 90000
                    doOutput = true

                    setRequestProperty(
                        "Content-Type",
                        "multipart/form-data; boundary=$boundary"
                    )
                }

                val output = DataOutputStream(
                    connection.outputStream
                )

                output.writeBytes("--$boundary\r\n")

                output.writeBytes(
                    "Content-Disposition: form-data; " +
                    "name=\"image\"; filename=\"photo.jpg\"\r\n"
                )

                output.writeBytes(
                    "Content-Type: image/jpeg\r\n\r\n"
                )

                contentResolver.openInputStream(uri)?.use {
                    it.copyTo(output)
                } ?: throw IllegalStateException(
                    "Не удалось открыть изображение"
                )

                output.writeBytes("\r\n--$boundary--\r\n")
                output.flush()
                output.close()

                val code = connection.responseCode

                val stream =
                    if (code in 200..299) connection.inputStream
                    else connection.errorStream

                val body = stream.bufferedReader().use {
                    it.readText()
                }

                if (code !in 200..299) {
                    throw IllegalStateException("HTTP $code")
                }

                val answer = JSONObject(body).optString(
                    "reply",
                    "Не удалось распознать изображение."
                )

                runOnUiThread {
                    replyText.text = answer
                    setBusy(false)

                    reactor.setMood(
                        ReactorView.MOOD_INTEREST
                    )

                    speakText(answer)
                }

            } catch (e: Exception) {
                runOnUiThread {
                    replyText.text =
                        "Не удалось проанализировать фото.\n" +
                        (e.localizedMessage ?: "Ошибка")

                    setBusy(false)

                    reactor.setMood(
                        ReactorView.MOOD_WARNING
                    )

                    if (liveMode) {
                        handler.postDelayed({
                            startListeningAgain()
                        }, 900)
                    }
                }
            } finally {
                connection?.disconnect()
            }
        }
    }

    // ПОДГОТОВКА ТЕКСТА ДЛЯ ELEVENLABS

    private fun cleanForSpeech(raw: String): String {
        return raw
            .replace(Regex("```[\\s\\S]*?```"), " ")
            .replace(Regex("`([^`]*)`"), "$1")
            .replace(Regex("\\*\\*(.*?)\\*\\*"), "$1")
            .replace(Regex("__(.*?)__"), "$1")
            .replace(Regex("(?m)^\\s{0,3}#{1,6}\\s*"), "")
            .replace(Regex("[*_~#]"), "")
            .replace(
                Regex("\\[([^\\]]+)]\\([^)]*\\)"),
                "$1"
            )
            .replace(Regex("(?m)^\\s*[-•>]\\s*"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    // ГОЛОС ELEVENLABS

    private fun speakText(text: String) {
        val clean = cleanForSpeech(text)

        if (clean.isBlank()) {
            if (liveMode) {
                handler.postDelayed({
                    startListeningAgain()
                }, 300)
            }
            return
        }

        stopAudio()

        replyText.text = text
        reactor.setMood(ReactorView.MOOD_HAPPY)

        thread {
            var conn: HttpURLConnection? = null

            try {
                conn = (
                    URL("$SERVER_URL/speak").openConnection()
                    as HttpURLConnection
                ).apply {
                    requestMethod = "POST"
                    connectTimeout = 20000
                    readTimeout = 90000
                    doOutput = true

                    setRequestProperty(
                        "Content-Type",
                        "application/json; charset=utf-8"
                    )

                    setRequestProperty(
                        "Accept",
                        "audio/mpeg"
                    )
                }

                val payload = JSONObject()
                    .put("text", clean)
                    .toString()

                conn.outputStream.use {
                    it.write(payload.toByteArray(Charsets.UTF_8))
                }

                val code = conn.responseCode

                if (code !in 200..299) {
                    val errorBody = (
                        conn.errorStream ?: conn.inputStream
                    ).bufferedReader().use {
                        it.readText()
                    }

                    throw IllegalStateException(
                        "ElevenLabs HTTP $code: $errorBody"
                    )
                }

                val file = File(
                    cacheDir,
                    "jarvis_voice_${System.currentTimeMillis()}.mp3"
                )

                conn.inputStream.use { input ->
                    file.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }

                runOnUiThread {
                    if (isFinishing || isDestroyed) {
                        file.delete()
                    } else {
                        playAudio(file)
                    }
                }

            } catch (e: Exception) {
                runOnUiThread {
                    replyText.text =
                        "Ответ готов, но голос ElevenLabs недоступен.\n" +
                        "Проверь ELEVENLABS_API_KEY в Railway."

                    reactor.setMood(
                        ReactorView.MOOD_WARNING
                    )

                    if (liveMode) {
                        handler.postDelayed({
                            startListeningAgain()
                        }, 900)
                    }
                }
            } finally {
                conn?.disconnect()
            }
        }
    }

    private fun playAudio(file: File) {
        stopAudio()
        audioFile = file

        try {
            mediaPlayer = MediaPlayer().apply {

                setDataSource(file.absolutePath)

                setOnCompletionListener {
                    stopAudio()

                    reactor.setMood(
                        ReactorView.MOOD_INTEREST
                    )

                    if (liveMode) {
                        handler.postDelayed({
                            startListeningAgain()
                        }, 350)
                    }
                }

                setOnErrorListener { _, _, _ ->
                    stopAudio()

                    replyText.text =
                        "Не удалось воспроизвести голос ElevenLabs."

                    reactor.setMood(
                        ReactorView.MOOD_WARNING
                    )

                    if (liveMode) {
                        handler.postDelayed({
                            startListeningAgain()
                        }, 700)
                    }

                    true
                }

                prepare()
                start()
            }

        } catch (e: Exception) {
            stopAudio()

            replyText.text =
                "Ошибка воспроизведения аудио: " +
                (e.localizedMessage ?: "MP3")

            reactor.setMood(
                ReactorView.MOOD_WARNING
            )

            if (liveMode) {
                handler.postDelayed({
                    startListeningAgain()
                }, 700)
            }
        }
    }

    private fun stopAudio() {
        try {
            mediaPlayer?.setOnCompletionListener(null)
            mediaPlayer?.setOnErrorListener(null)
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }

        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }

        mediaPlayer = null

        audioFile?.delete()
        audioFile = null
    }

    // ЖИЗНЕННЫЙ ЦИКЛ

    override fun onPause() {
        super.onPause()

        if (liveMode) {
            try {
                speechRecognizer?.cancel()
            } catch (_: Exception) {
            }

            listening = false
        }
    }

    override fun onResume() {
        super.onResume()

        if (liveMode && !busy && mediaPlayer == null) {
            handler.postDelayed({
                startListeningAgain()
            }, 500)
        }
    }

    override fun onDestroy() {
        liveMode = false

        handler.removeCallbacksAndMessages(null)

        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }

        speechRecognizer = null

        stopAudio()

        super.onDestroy()
    }

    // ARC REACTOR

    class ReactorView(
        context: android.content.Context
    ) : View(context) {

        companion object {
            const val MOOD_IDLE = 0
            const val MOOD_HAPPY = 1
            const val MOOD_INTEREST = 2
            const val MOOD_THINKING = 3
            const val MOOD_WARNING = 4
        }

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        private var mood = MOOD_IDLE
        private var rotation = 0f

        private val cyan = 0xFF00E5FF.toInt()

        fun setMood(value: Int) {
            mood = value
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)

            val cx = width / 2f
            val cy = height / 2f

            val radius = (
                minOf(width, height) * 0.30f
            ).coerceAtLeast(60f)

            val color = when (mood) {
                MOOD_HAPPY -> 0xFF43F5A5.toInt()
                MOOD_INTEREST -> 0xFFB56CFF.toInt()
                MOOD_THINKING -> 0xFFFFC247.toInt()
                MOOD_WARNING -> 0xFFFF4C5B.toInt()
                else -> cyan
            }

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.5f
            paint.color = 0xFF124252.toInt()

            canvas.drawCircle(
                cx,
                cy,
                radius * 1.42f,
                paint
            )

            paint.strokeWidth = 2.5f
            paint.color = color
            paint.alpha = 170

            canvas.drawCircle(
                cx,
                cy,
                radius * 1.22f,
                paint
            )

            paint.alpha = 255
            paint.strokeWidth = 1f

            val oval = RectF(
                cx - radius * 1.08f,
                cy - radius * 1.08f,
                cx + radius * 1.08f,
                cy + radius * 1.08f
            )

            canvas.drawArc(
                oval,
                rotation,
                105f,
                false,
                paint
            )

            canvas.drawArc(
                oval,
                rotation + 180f,
                65f,
                false,
                paint
            )

            for (i in 0 until 48) {
                val angle = Math.toRadians(
                    (i * 7.5 - 90).toDouble()
                )

                val outer = radius * 1.36f

                val inner = if (i % 4 == 0) {
                    radius * 1.19f
                } else {
                    radius * 1.27f
                }

                paint.strokeWidth =
                    if (i % 4 == 0) 2f else 1f

                paint.alpha =
                    if (i % 4 == 0) 210 else 95

                canvas.drawLine(
                    cx + cos(angle).toFloat() * inner,
                    cy + sin(angle).toFloat() * inner,
                    cx + cos(angle).toFloat() * outer,
                    cy + sin(angle).toFloat() * outer,
                    paint
                )
            }

            paint.alpha = 255
            paint.style = Paint.Style.FILL
            paint.color = color

            paint.setShadowLayer(
                28f,
                0f,
                0f,
                color
            )

            canvas.drawCircle(
                cx,
                cy,
                radius * 0.55f,
                paint
            )

            paint.clearShadowLayer()
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 5f
            paint.color = color

            canvas.drawCircle(
                cx,
                cy,
                radius * 0.72f,
                paint
            )

            paint.strokeWidth = 1f
            paint.color = 0xFFB8F8FF.toInt()

            canvas.drawCircle(
                cx,
                cy,
                radius * 0.42f,
                paint
            )

            paint.style = Paint.Style.FILL
            paint.color = 0xFF75AAB8.toInt()
            paint.textSize = 10f

            paint.typeface = Typeface.create(
                "sans-serif",
                Typeface.BOLD
            )

            paint.textAlign = Paint.Align.CENTER

            canvas.drawText(
                "ARC REACTOR  /  ${moodLabel()}",
                cx,
                cy + radius * 1.68f,
                paint
            )

            canvas.drawText(
                "J.A.R.V.I.S. CORE",
                cx,
                cy - radius * 1.58f,
                paint
            )

            rotation = (rotation + 1.2f) % 360f

            postInvalidateDelayed(35)
        }

        private fun moodLabel(): String {
            return when (mood) {
                MOOD_HAPPY -> "POSITIVE"
                MOOD_INTEREST -> "ANALYZING"
                MOOD_THINKING -> "PROCESSING"
                MOOD_WARNING -> "WARNING"
                else -> "STANDBY"
            }
        }
    }
}
