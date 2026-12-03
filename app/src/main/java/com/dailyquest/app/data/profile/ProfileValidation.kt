package com.dailyquest.app.data.profile

import com.dailyquest.app.R
import com.dailyquest.app.data.settings.AppText
import com.dailyquest.app.data.auth.AuthValidator

/** 서버 검증 규칙(닉네임 2~12자, 비밀번호 8~64자, 새 비밀번호는 현재와 달라야 함)과 같은 기준의 사전 검증. */
object ProfileValidator {
    const val NICKNAME_MIN = 2
    const val NICKNAME_MAX = 12
    const val PASSWORD_MIN = 8
    const val PASSWORD_MAX = 64

    /** 서버로 보낼 닉네임. 앞뒤 공백은 제거한다. */
    fun normalizeNickname(value: String): String = value.trim()

    fun nickname(value: String, current: String?): String? {
        val v = normalizeNickname(value)
        return when {
            v.length !in NICKNAME_MIN..NICKNAME_MAX -> AppText.get(R.string.error_nickname_length)
            v.startsWith(AuthValidator.WITHDRAWN_NICKNAME_PREFIX) -> AppText.get(R.string.validation_nickname_reserved)
            v == current -> AppText.get(R.string.validation_nickname_same)
            else -> null
        }
    }

    fun currentPassword(value: String): String? =
        if (value.isEmpty()) AppText.get(R.string.validation_current_password) else null

    fun newPassword(value: String, current: String): String? =
        AuthValidator.passwordError(value, AppText.get(R.string.validation_new_password_label))
            ?: if (value == current) AppText.get(R.string.validation_new_password_same) else null

    fun confirmation(newPassword: String, confirm: String): String? =
        if (newPassword == confirm) null else AppText.get(R.string.validation_new_password_mismatch)

    /** 첫 번째로 발견한 오류. 없으면 null. */
    fun passwordChange(current: String, new: String, confirm: String): String? =
        currentPassword(current) ?: newPassword(new, current) ?: confirmation(new, confirm)
}
