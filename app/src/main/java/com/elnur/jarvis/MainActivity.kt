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

    val packageName = apps[target]

    try {
        val intent = if (packageName != null) {
            packageManager.getLaunchIntentForPackage(packageName)
        } else null

        val finalIntent = intent ?: when (target) {
            "youtube", "ютуб", "ютьюб" ->
                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com"))
            else -> {
                speakText("Не удалось найти приложение $target")
                return true
            }
        }

        finalIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        replyText.text = "ОТКРЫВАЮ: $target"
        speakText("Открываю $target")

        handler.postDelayed({
            try {
                startActivity(finalIntent)
            } catch (e: Exception) {
                replyText.text = "Не удалось открыть приложение"
            }
        }, 1800)

    } catch (e: Exception) {
        replyText.text = "Ошибка запуска"
    }

    return true
}
