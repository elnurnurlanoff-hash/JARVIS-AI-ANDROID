private fun openAppCommand(message: String): Boolean {
    val command = message.lowercase()
        .replace("ё", "е")
        .replace(Regex("[,!?.,]"), "")
        .trim()

    val match = Regex(
        "^(?:джарвис\\s+)?(?:открой|открывай|запусти|включи)\\s+(.+)$"
    ).find(command) ?: return false

    val target = match.groupValues[1].trim()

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

    val packageName = aliases[target]

    if (packageName == null) {
        speakText("Пока не знаю это приложение: $target")
        return true
    }

    val launchIntent =
        packageManager.getLaunchIntentForPackage(packageName)

    if (launchIntent == null) {
        speakText("Приложение не найдено или недоступно")
        return true
    }

    try {
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(launchIntent)
        replyText.text = "ОТКРЫТО: $target"
        speakText("Открываю $target")
    } catch (e: Exception) {
        replyText.text = "Не удалось открыть $target"
    }

    return true
}
