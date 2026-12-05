
package com.elnur.jarvis

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.provider.CalendarContract
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.*
import androidx.core.app.ActivityCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {

    private lateinit var status: TextView
    private lateinit var reply: TextView
    private lateinit var input: EditText
    private lateinit var tts: TextToSpeech

    private var speech: SpeechRecognizer? = null

    private val blue = Color.rgb(0, 210, 255)
    private val dark = Color.rgb(2, 8, 23)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = dark
        window.navigationBarColor = dark

        tts = TextToSpeech(this, this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(24, 30, 24, 24)
            setBackgroundColor(dark)
        }

        val title = TextView(this).apply {
            text = "JARVIS"
            textSize = 34f
            setTextColor(blue)
            gravity = Gravity.CENTER
        }

        status = TextView(this).apply {
            text = "SYSTEM ONLINE"
            textSize = 13f
            setTextColor(Color.GREEN)
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 25)
        }

        val reactor = TextView(this).apply {
            text = "◉"
            textSize = 110f
            setTextColor(blue)
            gravity = Gravity.CENTER
            setPadding(0, 15, 0, 15)
        }

        reply = TextView(this).apply {
            text = "ДОБРО ПОЖАЛОВАТЬ"
            textSize = 17f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(10, 20, 10, 25)
        }

        input = EditText(this).apply {
            hint = "Введите команду..."
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            textSize = 16f
            setSingleLine(true)
        }

        val send = makeButton("ОТПРАВИТЬ")
        val mic = makeButton("ГОЛОС")
        val calendar = makeButton("КАЛЕНДАРЬ")
        val whatsapp = makeButton("WHATSAPP")

        root.addView(title)
        root.addView(status)
        root.addView(reactor)
        root.addView(reply)

        root.addView(input, LinearLayout.LayoutParams(
            -1, -2
        ))

        root.addView(send)
        root.addView(mic)
        root.addView(calendar)
        root.addView(whatsapp)

        setContentView(root)

        send.setOnClickListener {
            handleCommand(input.text.toString())
        }

        mic.setOnClickListener {
            startListening()
        }

        calendar.setOnClickListener {
            showCalendar()
        }

        whatsapp.setOnClickListener {
            openWhatsApp()
        }

        requestPermissionsIfNeeded()
    }

    private fun makeButton(text: String): Button {
        return Button(this).apply {
            this.text = text
            setTextColor(blue)
            setBackgroundColor(Color.rgb(5, 30, 50))
            textSize = 14f
        }
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) {
            tts.language = Locale("ru", "RU")
        }
    }

    private fun speak(message: String) {
        reply.text = message

        if (::tts.isInitialized) {
            tts.speak(
                message,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "jarvis"
            )
        }
    }

    private fun requestPermissionsIfNeeded() {
        val permissions = arrayOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_CALENDAR
        )

        val missing = permissions.filter {
            ActivityCompat.checkSelfPermission(
                this, it
            ) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(
                this,
                missing.toTypedArray(),
                100
            )
        }
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            speak("Распознавание речи недоступно")
            return
        }

        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissionsIfNeeded()
            return
        }

        speech?.destroy()
        speech = SpeechRecognizer.createSpeechRecognizer(this)

        val intent = Intent(
            RecognizerIntent.ACTION_RECOGNIZE_SPEECH
        ).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                "ru-RU"
            )
        }

        speech?.setRecognitionListener(
            object : RecognitionListener {

                override fun onReadyForSpeech(params: Bundle?) {
                    status.text = "LISTENING..."
                }

                override fun onResults(results: Bundle?) {
                    status.text = "SYSTEM ONLINE"

                    val words = results?.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION
                    )

                    val command = words?.firstOrNull().orEmpty()

                    input.setText(command)
                    handleCommand(command)
                }

                override fun onError(error: Int) {
                    status.text = "SYSTEM ONLINE"
                    speak("Не удалось распознать команду")
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            }
        )

        speech?.startListening(intent)
    }

    private fun handleCommand(message: String) {
        val command = message.lowercase(Locale.ROOT).trim()

        when {
            command.contains("календар") -> showCalendar()

            command.contains("добавь событие") ||
            command.contains("создай событие") -> addCalendarEvent()

            command.contains("whatsapp") ||
            command.contains("ватсап") -> openWhatsApp()

            command.contains("привет") ->
                speak("Здравствуйте. Система JARVIS готова.")

            else -> {
                if (!openAppCommand(message)) {
                    speak("Команда пока не распознана")
                }
            }
        }
    }

    private fun showCalendar() {
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_CALENDAR
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissionsIfNeeded()
            speak("Разрешите доступ к календарю")
            return
        }

        try {
            val now = System.currentTimeMillis()

            val cursor = contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                arrayOf(
                    CalendarContract.Events.TITLE,
                    CalendarContract.Events.DTSTART
                ),
                "${CalendarContract.Events.DTSTART} >= ?",
                arrayOf(now.toString()),
                "${CalendarContract.Events.DTSTART} ASC"
            )

            val events = mutableListOf<String>()

            cursor?.use {
                while (it.moveToNext() && events.size < 5) {
                    val name = it.getString(0) ?: "Без названия"
                    val date = it.getLong(1)

                    val formatted = SimpleDateFormat(
                        "dd.MM HH:mm",
                        Locale.getDefault()
                    ).format(Date(date))

                    events.add("$formatted — $name")
                }
            }

            if (events.isEmpty()) {
                speak("Предстоящих событий не найдено")
            } else {
                reply.text = "ВАШ КАЛЕНДАРЬ:\n\n" +
                    events.joinToString("\n")

                speak("Вот ваши ближайшие события")
            }

        } catch (e: Exception) {
            speak("Не удалось прочитать календарь")
        }
    }

    private fun addCalendarEvent() {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(
                CalendarContract.Events.TITLE,
                "Новое событие"
            )
        }

        try {
            startActivity(intent)
        } catch (e: Exception) {
            speak("Не удалось открыть календарь")
        }
    }

    private fun openWhatsApp() {
        val intent = packageManager.getLaunchIntentForPackage(
            "com.whatsapp"
        )

        if (intent != null) {
            speak("Открываю WhatsApp")
            startActivity(intent)
        } else {
            speak("WhatsApp не установлен")
        }
    }

    private fun openAppCommand(message: String): Boolean {
        val command = message.lowercase(Locale.ROOT)
            .replace("ё", "е")
            .replace(Regex("[,!?.,]"), "")
            .trim()
            .removePrefix("джарвис ")
            .removePrefix("jarvis ")
            .trim()

        val aliases = mapOf(
            "youtube" to "com.google.android.youtube",
            "ютуб" to "com.google.android.youtube",
            "ютубе" to "com.google.android.youtube",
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

        val prefixes = listOf(
            "открой ",
            "открывай ",
            "запусти ",
            "включи ",
            "open ",
            "launch ",
            "start "
        )

        var target = command
        var isCommand = false

        for (prefix in prefixes) {
            if (target.startsWith(prefix)) {
                target = target.removePrefix(prefix).trim()
                isCommand = true
                break
            }
        }

        if (!isCommand || target.isBlank()) return false

        val packageName = aliases[target]

        if (packageName == null) {
            speak("Пока не знаю это приложение: $target")
            return true
        }

        val launchIntent =
            packageManager.getLaunchIntentForPackage(packageName)

        if (launchIntent == null) {
            speak("Приложение не установлено")
            return true
        }

        speak("Открываю $target")

        try {
            startActivity(launchIntent)
        } catch (e: Exception) {
            speak("Не удалось открыть приложение")
        }

        return true
    }

    override fun onDestroy() {
        speech?.destroy()

        if (::tts.isInitialized) {
            tts.stop()
            tts.shutdown()
        }

        super.onDestroy()
    }
}
