package com.dailyquest.app.data.profile

import com.dailyquest.app.R
import com.dailyquest.app.data.settings.AppText
import com.dailyquest.app.data.auth.AuthErrorMessages
import com.dailyquest.app.data.remote.ApiErrorCode
import com.dailyquest.app.data.remote.ApiException

/** 프로필·계정 관리 서버 오류를 지금 앱 언어의 안내로 바꾼다. 분기는 message가 아니라 code로 한다. */
object ProfileErrorMessages {
    fun forNickname(e: ApiException): String {
        if (e !is ApiException.Http) return AuthErrorMessages.forApi(e)
        return when (e.code) {
            ApiErrorCode.DUPLICATE_NICKNAME -> AppText.get(R.string.error_duplicate_nickname)
            ApiErrorCode.VALIDATION_ERROR -> AppText.get(R.string.error_nickname_length)
            else -> AuthErrorMessages.forApi(e)
        }
    }

    fun forPasswordChange(e: ApiException): String {
        if (e !is ApiException.Http) return AuthErrorMessages.forApi(e)
        return when (e.code) {
            ApiErrorCode.INVALID_CREDENTIALS -> AppText.get(R.string.error_current_password)
            ApiErrorCode.NO_PASSWORD_SET -> NO_PASSWORD
            ApiErrorCode.VALIDATION_ERROR -> AppText.get(R.string.error_new_password)
            else -> AuthErrorMessages.forApi(e)
        }
    }

    fun forWithdraw(e: ApiException): String {
        if (e !is ApiException.Http) return AuthErrorMessages.forApi(e)
        return when (e.code) {
            ApiErrorCode.INVALID_CREDENTIALS -> AppText.get(R.string.error_password_mismatch)
            ApiErrorCode.VALIDATION_ERROR -> AppText.get(R.string.error_withdraw_password)
            ApiErrorCode.OWNER_MUST_TRANSFER ->
                AppText.get(R.string.error_withdraw_owner)
            else -> AuthErrorMessages.forApi(e)
        }
    }

    val NO_PASSWORD: String get() = AppText.get(R.string.error_no_password)

    /** 비밀번호 변경 요청의 결과를 알 수 없을 때(응답 유실·타임아웃·서버 오류). */
    val PASSWORD_UNCONFIRMED: String get() = AppText.get(R.string.error_password_unconfirmed)

    /** 위 안내 이후 현재 비밀번호가 맞지 않다고 나오는 경우: 이전 요청이 이미 반영됐을 수 있다. */
    val PASSWORD_MAYBE_CHANGED: String get() = AppText.get(R.string.error_password_maybe_changed)

    val WITHDRAW_UNCONFIRMED: String get() = AppText.get(R.string.error_withdraw_unconfirmed)
    val WITHDRAW_NOT_APPLIED: String get() = AppText.get(R.string.error_withdraw_not_applied)
}
