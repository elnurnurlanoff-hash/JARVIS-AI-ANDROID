package com.elnur.jarvis

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.animation.AlphaAnimation
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.provider.OpenableColumns
import org.json.JSONObject
import java.io.DataOutputStream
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
    private lateinit var input: EditText
    private lateinit var tts: TextToSpeech

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 28, 24, 24)
            setBackgroundColor(Color.rgb(3, 10, 18))
        }

        fun makeText(value: String, size: Float): TextView =
            TextView(this).apply {
                text = value
                textSize = size
                gravity = Gravity.CENTER
                setTextColor(Color.rgb(0, 220, 255))
            }

        val title = makeText("J.A.R.V.I.S.", 30f).apply {
            typeface = Typeface.DEFAULT_BOLD
        }
        root.addView(title)

        status = makeText("SYSTEM ONLINE", 13f)
        root.addView(status)

        reactor = makeText("◉", 112f).apply {
            setPadding(0, 22, 0, 22)
        }
        reactor.startAnimation(AlphaAnimation(0.5f, 1f).apply {
            duration = 1400
            repeatMode = AlphaAnimation.REVERSE
            repeatCount = AlphaAnimation.INFINITE
        })
        root.addView(reactor)

        output = makeText("Здравствуйте, сэр.\nЯ готов к работе.", 17f).apply {
            setTextColor(Color.WHITE)
            setPadding(0, 10, 0, 18)
        }
        root.addView(output)

        input = EditText(this).apply {
            hint = "Введите команду..."
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            setSingleLine(true)
        }
        root.addView(input)

        addButton(root, "ОТПРАВИТЬ") {
            val message = input.text.toString().trim()
            if (message.isNotEmpty()) sendMessage(message)
        }
        addButton(root, "🎙 ГОВОРИТЬ") { listen() }
        addButton(root, "📷 ВЫБРАТЬ ФОТО") { choosePhoto() }
        addButton(root, "ПРОВЕРИТЬ СЕРВЕР") {
            sendMessage("Ответь коротко: JARVIS на связи?")
        }

        setContentView(root)
    }

    private fun addButton(root: LinearLayout, label: String, action: () -> Unit) {
        root.addView(Button(this).apply {
            text = label
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(0, 90, 120))
            setOnClickListener { action() }
        })
    }

    private fun sendMessage(message: String) {
        status.text = "ОБРАБОТКА..."
        executor.execute {
            try {
                val connection = (URL("$server/chat").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    doOutput = true
                    connectTimeout = 15000
                    readTimeout = 60000
                }
                connection.outputStream.use {
                    it.write(JSONObject().put("message", message).toString().toByteArray(Charsets.UTF_8))
                }
                val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
                val body = stream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                if (connection.responseCode !in 200..299) throw Exception(json.optString("error", "Ошибка сервера"))
                showAnswer(json.optString("reply", "Сервер не вернул ответ"))
                connection.disconnect()
            } catch (e: Exception) {
                showError(e.message ?: "Не удалось подключиться")
            }
        }
    }

    private fun choosePhoto() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        startActivityForResult(intent, 100)
    }

    private fun uploadPhoto(uri: Uri) {
        status.text = "АНАЛИЗ ФОТО..."
        output.text = "JARVIS изучает изображение..."
        executor.execute {
            val boundary = "----JarvisBoundary${System.currentTimeMillis()}"
            try {
                val connection = (URL("$server/vision").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 20000
                    readTimeout = 90000
                    setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                }

                val fileName = queryFileName(uri)
                val mime = contentResolver.getType(uri) ?: "image/jpeg"
                val out = DataOutputStream(connection.outputStream)

                out.writeBytes("--$boundary\r\n")
                out.writeBytes("Content-Disposition: form-data; name=\"question\"\r\n\r\n")
                out.writeBytes("Опиши фотографию на русском языке. Распознай предметы и прочитай видимый текст.\r\n")

                out.writeBytes("--$boundary\r\n")
                out.writeBytes("Content-Disposition: form-data; name=\"image\"; filename=\"$fileName\"\r\n")
                out.writeBytes("Content-Type: $mime\r\n\r\n")

                contentResolver.openInputStream(uri).use { stream ->
                    if (stream == null) throw Exception("Не удалось открыть фотографию")
                    val buffer = ByteArray(8192)
                    var count: Int
                    while (stream.read(buffer).also { count = it } != -1) {
                        out.write(buffer, 0, count)
                    }
                }
                out.writeBytes("\r\n--$boundary--\r\n")
                out.flush()
                out.close()

                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                if (code !in 200..299) throw Exception(json.optString("error", "Ошибка анализа фото"))
                showAnswer(json.optString("reply", "Не удалось распознать изображение"))
                connection.disconnect()
            } catch (e: Exception) {
                showError(e.message ?: "Не удалось отправить фото")
            }
        }
    }

    private fun queryFileName(uri: Uri): String {
        var name = "photo.jpg"
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) name = it.getString(0) ?: name
        }
        return name.replace("\"", "_")
    }

    private fun listen() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 10)
            return
        }
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            }
            startActivityForResult(intent, 200)
        } catch (_: Exception) {
            Toast.makeText(this, "Голосовой ввод недоступен", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data == null) return

        when (requestCode) {
            100 -> data.data?.let { uploadPhoto(it) }
            200 -> {
                val words = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                words?.firstOrNull()?.let { sendMessage(it) }
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 10 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) listen()
    }

    private fun showAnswer(answer: String) {
        runOnUiThread {
            output.text = answer
            status.text = "JARVIS ONLINE"
            setEmotion(answer)
            if (::tts.isInitialized) tts.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "jarvis")
        }
    }

    private fun showError(message: String) {
        runOnUiThread {
            status.text = "ОШИБКА"
            output.text = message
        }
    }

    private fun setEmotion(answer: String) {
        val value = answer.lowercase()
        val color = when {
            "рад" in value || "отлично" in value -> Color.GREEN
            "интересно" in value || "любопытно" in value -> Color.MAGENTA
            "думаю" in value || "анализ" in value -> Color.YELLOW
            "внимание" in value || "ошибка" in value -> Color.RED
            else -> Color.CYAN
        }
        reactor.setTextColor(color)
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) tts.language = Locale("ru", "RU")
    }

    override fun onDestroy() {
        if (::tts.isInitialized) {
            tts.stop()
            tts.shutdown()
        }
        executor.shutdown()
        super.onDestroy()
    }
}
