package com.dailyquest.app.data.auth

import com.dailyquest.app.R
import com.dailyquest.app.data.settings.AppText
import com.dailyquest.app.data.auth.social.SocialProvider
import com.dailyquest.app.data.auth.social.SocialSignInResult
import com.dailyquest.app.data.remote.ApiErrorCode
import com.dailyquest.app.data.remote.ApiException
import java.util.Locale

/** 서버 검증 규칙(이메일 형식, 비밀번호 8~64자·72바이트 이하, 닉네임 2~12자·"탈퇴회원" 접두어 금지)과 같은 기준의 클라이언트 사전 검증. */
object AuthValidator {
    private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

    fun email(value: String): String? =
        if (EMAIL.matches(value.trim())) null else AppText.get(R.string.error_email_format)

    /** 서버가 저장·조회에 쓰는 형태. 이메일은 대소문자를 구분하지 않고 서버가 소문자로 저장한다. */
    fun normalizeEmail(value: String): String = value.trim().lowercase(Locale.ROOT)

    const val PASSWORD_MIN = 8
    const val PASSWORD_MAX = 64
    /** BCrypt 한도. 글자 수가 아니라 UTF-8 바이트 수다(영문·숫자 64자, 한글 24자). */
    const val PASSWORD_MAX_BYTES = 72

    /** 서버 규칙: 8~64자이면서 UTF-8로 72바이트 이하. */
    fun passwordError(value: String, label: String = AppText.get(R.string.validation_password_label)): String? = when {
        value.length !in PASSWORD_MIN..PASSWORD_MAX -> AppText.get(R.string.validation_password_length_fmt, label, PASSWORD_MIN, PASSWORD_MAX)
        value.toByteArray(Charsets.UTF_8).size > PASSWORD_MAX_BYTES -> AppText.get(R.string.validation_password_bytes_fmt, label)
        else -> null
    }

    fun password(value: String): String? = passwordError(value)

    const val WITHDRAWN_NICKNAME_PREFIX = "탈퇴회원"

    /** 서버는 앞뒤 공백을 제거한 뒤 2~12자를 확인하고 "탈퇴회원"으로 시작하는 닉네임을 거절한다. */
    fun nickname(value: String): String? {
        val v = value.trim()
        return when {
            v.length !in 2..12 -> AppText.get(R.string.error_nickname_length)
            v.startsWith(WITHDRAWN_NICKNAME_PREFIX) -> AppText.get(R.string.validation_nickname_reserved)
            else -> null
        }
    }
}

/** 서버 오류를 사용자 안내 문구로 변환한다. 분기는 message가 아닌 code 기준이다. */
object AuthErrorMessages {
    fun forApi(e: ApiException): String = when (e) {
        is ApiException.Network ->
            if (e.isTlsFailure) AppText.get(R.string.error_tls)
            else AppText.get(R.string.error_network)
        is ApiException.Unexpected -> AppText.get(R.string.error_unexpected)
        is ApiException.Http -> when {
            e.isRateLimited -> rateLimited(e.retryAfterSeconds)
            e.code == ApiErrorCode.INVALID_CREDENTIALS -> AppText.get(R.string.error_invalid_credentials)
            e.code == ApiErrorCode.INVALID_OAUTH_TOKEN -> AppText.get(R.string.error_invalid_oauth)
            e.code == ApiErrorCode.DUPLICATE_EMAIL -> AppText.get(R.string.error_duplicate_email)
            e.code == ApiErrorCode.DUPLICATE_NICKNAME -> AppText.get(R.string.error_duplicate_nickname)
            e.code == ApiErrorCode.VALIDATION_ERROR -> AppText.get(R.string.error_validation)
            e.status >= 500 -> AppText.get(R.string.error_server)
            else -> AppText.get(R.string.error_request_failed)
        }
    }
}

/** 429 안내. 자동으로 다시 시도하지 않으며, Retry-After가 유효하면 대기시간을 함께 알려 준다. */
fun rateLimited(retryAfterSeconds: Long?): String {
    val wait = retryAfterSeconds?.takeIf { it > 0 } ?: return AppText.get(R.string.error_rate_limited)
    return if (wait < 60) AppText.get(R.string.error_rate_limited_seconds_fmt, wait)
    else AppText.get(R.string.error_rate_limited_minutes_fmt, (wait + 59) / 60)
}

/** 소셜 SDK 단계의 실패를 사용자 안내 문구로 변환한다. 취소는 오류로 표시하지 않는다(null). */
object SocialErrorMessages {
    fun forResult(provider: SocialProvider, r: SocialSignInResult): String? {
        val name = if (provider == SocialProvider.GOOGLE) "Google" else AppText.get(R.string.social_provider_kakao)
        return when (r) {
            is SocialSignInResult.Token, SocialSignInResult.Cancelled -> null
            SocialSignInResult.NoAccount ->
                if (provider == SocialProvider.GOOGLE) AppText.get(R.string.error_social_no_google_account)
                else AppText.get(R.string.error_social_no_account_fmt, name)
            SocialSignInResult.Network -> AppText.get(R.string.error_network)
            SocialSignInResult.MissingIdToken ->
                if (provider == SocialProvider.KAKAO) AppText.get(R.string.error_social_kakao_no_token)
                else AppText.get(R.string.error_social_google_no_token)
            SocialSignInResult.NotConfigured -> AppText.get(R.string.error_social_not_configured_fmt, name)
            SocialSignInResult.Failed -> AppText.get(R.string.error_social_failed_fmt, name)
        }
    }
}
