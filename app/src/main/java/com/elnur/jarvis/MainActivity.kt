
package com.elnur.jarvis

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.view.animation.AlphaAnimation
import android.widget.*
import android.Manifest
import android.content.pm.PackageManager
import android.content.Context
import android.net.Uri
import android.util.Base64
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity(), TextToSpeech.OnInitListener {

    private val server = "https://jarvis-backend-production-7e2f9c5d.up.railway.app"
    private val executor = Executors.newSingleThreadExecutor()

    private lateinit var status: TextView
    private lateinit var output: TextView
    private lateinit var reactor: TextView
    private lateinit var tts: TextToSpeech
    private lateinit var input: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        tts = TextToSpeech(this, this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 30, 24, 24)
            setBackgroundColor(Color.rgb(3, 10, 18))
        }

        fun text(value: String, size: Float): TextView {
            return TextView(this).apply {
                text = value
                textSize = size
                setTextColor(Color.rgb(0, 220, 255))
                gravity = Gravity.CENTER
            }
        }

        val title = text("J.A.R.V.I.S.", 30f)
        title.typeface = Typeface.DEFAULT_BOLD
        root.addView(title)

        status = text("SYSTEM ONLINE", 13f)
        root.addView(status)

        reactor = text("◉", 125f)
        reactor.setPadding(0, 35, 0, 35)
        root.addView(reactor)

        val animation = AlphaAnimation(0.55f, 1f).apply {
            duration = 1400
            repeatMode = AlphaAnimation.REVERSE
            repeatCount = AlphaAnimation.INFINITE
        }
        reactor.startAnimation(animation)

        output = text("Здравствуйте, сэр.\nЯ готов к работе.", 17f)
        output.setTextColor(Color.WHITE)
        root.addView(output)

        input = EditText(this).apply {
            hint = "Введите команду..."
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            setSingleLine(true)
        }
        root.addView(input)

        fun button(label: String, action: () -> Unit) {
            val b = Button(this).apply {
                text = label
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.rgb(0, 90, 120))
                setOnClickListener { action() }
            }
            root.addView(b)
        }

        button("ОТПРАВИТЬ") {
            val message = input.text.toString().trim()
            if (message.isNotEmpty()) sendMessage(message)
        }

        button("🎙 ГОВОРИТЬ") { listen() }

        button("📷 РАСПОЗНАТЬ ФОТО") {
            val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                type = "image/*"
            }
            startActivityForResult(intent, 100)
        }

        button("ПРОВЕРИТЬ СЕРВЕР") {
            sendMessage("Ответь коротко: JARVIS на связи?")
        }

        setContentView(root)
    }

    private fun sendMessage(message: String) {
        status.text = "ОБРАБОТКА..."
        executor.execute {
            try {
                val url = URL("$server/chat")
                val connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "POST"
                connection.setRequestProperty("Content-Type", "application/json")
                connection.doOutput = true
                connection.connectTimeout = 15000
                connection.readTimeout = 30000

                val json = JSONObject().put("message", message)
                connection.outputStream.use {
                    it.write(json.toString().toByteArray())
                }

                val response = connection.inputStream.bufferedReader().use {
                    it.readText()
                }
                val answer = JSONObject(response).optString(
                    "reply",
                    JSONObject(response).optString("response", "Нет ответа")
                )

                runOnUiThread {
                    output.text = answer
                    status.text = "JARVIS ONLINE"
                    setEmotion(answer)
                    tts.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "jarvis")
                }
                connection.disconnect()
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = "ОШИБКА СЕРВЕРА"
                    output.text = "Не удалось подключиться к серверу."
                }
            }
        }
    }

    private fun listen() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 10)
            return
        }

        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            intent.putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            startActivityForResult(intent, 200)
        } catch (e: Exception) {
            output.text = "Голосовой ввод недоступен."
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (resultCode != RESULT_OK || data?.data == null) return

        if (requestCode == 200) {
            val words = data.getStringArrayListExtra(
                RecognizerIntent.EXTRA_RESULTS
            )
            words?.firstOrNull()?.let { sendMessage(it) }
        }

        if (requestCode == 100) {
            sendPhoto(data.data!!)
        }
    }

    private fun sendPhoto(uri: Uri) {
        output.text = "Фото выбрано. Подготовка к анализу..."
        status.text = "PHOTO MODE"

        // Для анализа фото серверу нужен отдельный endpoint /vision.
        // Его добавим в следующем шаге.
        output.text = "Фото выбрано. Сейчас подключим распознавание через Gemini Vision."
    }

    private fun setEmotion(answer: String) {
        val value = answer.lowercase()
        val color = when {
            "рад" in value || "отлично" in value ->
                Color.GREEN
            "интересно" in value || "любопытно" in value ->
                Color.MAGENTA
            "думаю" in value || "анализ" in value ->
                Color.YELLOW
            "внимание" in value || "ошибка" in value ->
                Color.RED
            else -> Color.CYAN
        }
        reactor.setTextColor(color)
        reactor.text = "◉"
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) {
            tts.language = Locale("ru", "RU")
        }
    }

    override fun onDestroy() {
        tts.stop()
        tts.shutdown()
        executor.shutdown()
        super.onDestroy()
    }
}
