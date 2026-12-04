
private fun openAppCommand(message: String): Boolean {
    val command = message.lowercase()
        .replace("джарвис", "")
        .replace(Regex("[,!?]"), "")
        .replace(Regex("\\s+"), " ")
        .trim()

    val match = Regex(
        "^(открой|запусти|включи|открывай)\\s+(.+)$"
    ).find(command) ?: return false

    val target = match.groupValues[2]
        .replace("пожалуйста", "")
        .replace("приложение", "")
        .trim()

    val apps = mapOf(
        "youtube" to "com.google.android.youtube",
        "ютуб" to "com.google.android.youtube",
        "ютьюб" to "com.google.android.youtube",
        "you tube" to "com.google.android.youtube",
        "whatsapp" to "com.whatsapp",
        "ватсап" to "com.whatsapp",
        "ватсапп" to "com.whatsapp",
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

    val packageName = apps[target]

    val launchIntent = packageName?.let {
        packageManager.getLaunchIntentForPackage(it)
    }

    val intentToLaunch = launchIntent ?: run {
        if (packageName == "com.google.android.youtube") {
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com")
            )
        } else {
            speakText("Не удалось найти приложение $target")
            return true
        }
    }

    val appName = if (packageName == "com.google.android.youtube") {
        "YouTube"
    } else {
        target
    }

    replyText.text = "ОТКРЫВАЮ: $appName"
    speakText("Открываю $appName")

    handler.postDelayed({
        try {
            startActivity(intentToLaunch)
        } catch (e: Exception) {
            replyText.text = "Не удалось открыть $appName"
            Toast.makeText(
                this,
                "Ошибка запуска приложения",
                Toast.LENGTH_SHORT
            ).show()
        }
    }, 1800)

    return true
}
