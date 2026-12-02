package com.dailyquest.app.data.safety

import androidx.annotation.StringRes
import com.dailyquest.app.R
import com.dailyquest.app.data.settings.AppText
import com.dailyquest.app.data.auth.AuthErrorMessages
import com.dailyquest.app.data.auth.rateLimited
import com.dailyquest.app.data.remote.ApiErrorCode
import com.dailyquest.app.data.remote.ApiException
import com.dailyquest.app.data.remote.ApiResult
import com.dailyquest.app.data.remote.DqApi
import com.dailyquest.app.data.remote.apiCall
import com.dailyquest.app.data.remote.dto.AvatarDto
import com.dailyquest.app.data.remote.dto.ReportRequest

/** 신고 대상 (api.md 13.1). */
enum class ReportTarget { PROOF, USER, ROOM, MISSION }

/** 신고 사유 (api.md 13.1). [code]는 서버 값. 순서는 화면에 보이는 순서. */
enum class ReportReason(val code: String, @param:StringRes val labelRes: Int) {
    SPAM("SPAM", R.string.safety_reason_spam),
    SEXUAL("SEXUAL", R.string.safety_reason_sexual),
    VIOLENCE("VIOLENCE", R.string.safety_reason_violence),
    HARASSMENT("HARASSMENT", R.string.safety_reason_harassment),
    HATE("HATE", R.string.safety_reason_hate),
    ILLEGAL("ILLEGAL", R.string.safety_reason_illegal),
    PRIVACY("PRIVACY", R.string.safety_reason_privacy),
    OTHER("OTHER", R.string.safety_reason_other),
}

/** 신고 설명 최대 길이(서버 500자). */
const val REPORT_DETAIL_MAX = 500

/** 내가 차단한 사람 (api.md 13.3). */
data class BlockedUser(val userId: Long, val nickname: String, val avatar: AvatarDto?, val blockedAt: String?)

/**
 * 신고·차단 (사용자 신고·차단, api.md 13장 v0.21).
 * 화면은 이 인터페이스만 쓴다. 앱은 [UserSafetyRepository](서버)를 쓴다.
 */
interface UserSafety {
    /** 같은 대상을 다시 신고해도 서버는 한 건으로 처리한다(201). */
    suspend fun report(target: ReportTarget, targetId: Long, reason: ReportReason, detail: String? = null): ApiResult<Unit>

    suspend fun block(userId: Long): ApiResult<Unit>

    suspend fun unblock(userId: Long): ApiResult<Unit>

    /** 최근에 차단한 순서. */
    suspend fun blocks(): ApiResult<List<BlockedUser>>
}

class UserSafetyRepository(private val api: DqApi) : UserSafety {
    override suspend fun report(target: ReportTarget, targetId: Long, reason: ReportReason, detail: String?): ApiResult<Unit> = apiCall {
        api.report(ReportRequest(target.name, targetId, reason.code, detail?.trim()?.take(REPORT_DETAIL_MAX)?.takeIf { it.isNotEmpty() }))
        Unit
    }

    override suspend fun block(userId: Long): ApiResult<Unit> = apiCall { api.block(userId) }

    override suspend fun unblock(userId: Long): ApiResult<Unit> = apiCall { api.unblock(userId) }

    override suspend fun blocks(): ApiResult<List<BlockedUser>> = apiCall {
        api.listBlocks().map { BlockedUser(it.userId, it.nickname, it.avatar, it.blockedAt) }
    }
}

/** 신고·차단 오류 안내 (api.md 13장). */
object SafetyErrorMessages {
    fun forApi(e: ApiException): String {
        if (e !is ApiException.Http) return AuthErrorMessages.forApi(e)
        return when (e.code) {
            ApiErrorCode.CANNOT_REPORT_SELF -> AppText.get(R.string.safety_error_report_self)
            ApiErrorCode.CANNOT_BLOCK_SELF -> AppText.get(R.string.safety_error_block_self)
            ApiErrorCode.USER_NOT_FOUND -> AppText.get(R.string.safety_error_user_not_found)
            ApiErrorCode.PROOF_NOT_FOUND -> AppText.get(R.string.safety_error_proof_not_found)
            ApiErrorCode.MISSION_NOT_FOUND -> AppText.get(R.string.safety_error_mission_not_found)
            ApiErrorCode.ROOM_NOT_FOUND -> AppText.get(R.string.safety_error_room_not_found)
            ApiErrorCode.FORBIDDEN -> AppText.get(R.string.safety_error_forbidden)
            else -> if (e.isRateLimited) rateLimited(e.retryAfterSeconds) else AuthErrorMessages.forApi(e)
        }
    }
}
