private fun openAppCommand(message: String): Boolean {
    val command = message.lowercase()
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

    val prefixes = listOf(
        "открой ", "открывай ", "запусти ", "включи ",
        "open ", "launch ", "start "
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

    if (target.endsWith(" аш")) {
        target = target.removeSuffix(" аш").trim()
        isCommand = true
    }

    if (!isCommand || target.isBlank()) return false

    val packageName = aliases[target]

    if (packageName == null) {
        speakText("Пока не знаю это приложение: $target")
        return true
    }

    val launchIntent =
        packageManager.getLaunchIntentForPackage(packageName)

    if (launchIntent == null) {
        speakText("Приложение не установлено")
        return true
    }

    replyText.text = "ОТКРЫВАЮ: $target"

    handler.postDelayed({
        try {
            startActivity(launchIntent)
        } catch (_: Exception) {
            replyText.text = "НЕ УДАЛОСЬ ОТКРЫТЬ"
        }
    }, 500)

    return true
}
