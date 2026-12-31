package com.example.voicetest

enum class DialogState(val label: String) {
    IDLE("Sẵn sàng"),
    LISTENING("Đang nghe"),
    PROCESSING("Đang xử lý"),
    FOUND("Đã tìm thấy"),
    NOT_FOUND("Không nhận ra"),
    ERROR("Lỗi")
}

object Dialogue {

    private fun cap(s: String) = s.replaceFirstChar { it.uppercase() }

    fun confirm(app: CoreApp, xungHo: String) =
        "Dạ, để con chỉ ${app.displayName} cho $xungHo nhé"

    // Lần thất bại thứ 1 và 2 thì hỏi lại, lần 3 thì dừng. Trả về null nghĩa là dừng.
    fun retryPrompt(attempt: Int, silent: Boolean, xungHo: String): String? = when (attempt) {
        1 -> if (silent) "Dạ, con chưa nghe thấy tiếng, ${xungHo} nói to hơn giúp con nhé"
        else "Dạ, ${xungHo} nói lại giúp con được không ạ"
        2 -> "Dạ, con chỉ chỉ được Zalo, Điện thoại, Tin nhắn, Máy ảnh, YouTube và Facebook thôi ạ. " +
                "${cap(xungHo)} muốn mở cái nào ạ"
        else -> null
    }

    fun giveUp(xungHo: String) = "Dạ, ${xungHo} bấm nút rồi nói lại sau nhé"

    // Các lỗi không nên tự nghe lại (mạng, micro, quyền...)
    fun fatalMessage(code: Int, xungHo: String): String = when (code) {
        1, 2 -> "Dạ, mạng đang yếu, ${xungHo} kiểm tra mạng giúp con nhé"
        3 -> "Dạ, micro đang có vấn đề, ${xungHo} thử lại sau nhé"
        4, 11 -> "Dạ, hệ thống đang bận, ${xungHo} thử lại sau một lát nhé"
        5 -> "Dạ, có lỗi nhỏ, ${xungHo} bấm nói lại giúp con nhé"
        8 -> "Dạ, con đang bận một chút, ${xungHo} đợi con nhé"
        9 -> "Dạ, con chưa được cấp quyền nghe, ${xungHo} nhờ người nhà bật giúp nhé"
        10 -> "Dạ, ${xungHo} đợi một lát rồi nói lại nhé"
        12, 13 -> "Dạ, máy chưa có gói tiếng Việt cho nhận diện giọng nói"
        else -> "Dạ, có lỗi nhỏ, ${xungHo} thử lại giúp con nhé"
    }
}
