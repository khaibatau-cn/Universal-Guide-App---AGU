package com.example.voicetest

import java.text.Normalizer

enum class CoreApp(val displayName: String, val keywords: List<String>) {
    ZALO("Zalo", listOf("zalo", "za lo", "da lo")),
    PHONE("Điện thoại", listOf("goi dien", "dien thoai", "phone", "goi cho")),
    MESSAGES("Tin nhắn", listOf("tin nhan", "nhan tin", "messages", "sms")),
    CAMERA("Máy ảnh", listOf("may anh", "camera", "chup anh", "chup hinh")),
    YOUTUBE("YouTube", listOf("youtube", "you tube", "du tup", "xem video")),
    FACEBOOK("Facebook", listOf("facebook", "face book", "fb", "phay buc"))
}

object KeywordMatcher {

    // Bỏ dấu, chữ thường, bỏ ký tự lạ: "Zalo ở đâu vậy?" -> "zalo o dau vay"
    fun normalize(text: String): String {
        val noAccent = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace('đ', 'd')
        return noAccent
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun match(text: String): CoreApp? {
        val padded = " ${normalize(text)} "
        return CoreApp.values().firstOrNull { app ->
            app.keywords.any { padded.contains(" $it ") }
        }
    }
}
