package com.dailyquest.app.data.mission

import com.dailyquest.app.R
import com.dailyquest.app.data.settings.AppText
import com.dailyquest.app.data.auth.AuthErrorMessages
import com.dailyquest.app.data.remote.ApiErrorCode
import com.dailyquest.app.data.remote.ApiException

/** 미션 관련 서버 오류 코드를 지금 앱 언어의 안내로 바꾼다. 분기는 message가 아니라 code로 한다. */
object MissionErrorMessages {
    /** 수정·삭제용. 권한(403)과 인증 상태(409)를 구분해 안내한다. */
    fun forManage(e: ApiException, deleting: Boolean): String {
        if (e !is ApiException.Http) return AuthErrorMessages.forApi(e)
        return when (e.code) {
            ApiErrorCode.MISSION_HAS_PROOFS -> AppText.get(if (deleting) R.string.error_mission_has_proofs_delete else R.string.error_mission_has_proofs_edit)
            ApiErrorCode.APP_MISSION_IMMUTABLE -> AppText.get(if (deleting) R.string.error_app_mission_delete else R.string.error_app_mission_edit)
            ApiErrorCode.MISSION_NOT_FOUND -> AppText.get(R.string.error_mission_already_deleted)
            ApiErrorCode.FORBIDDEN -> if (deleting) AppText.get(R.string.error_mission_delete_forbidden) else AppText.get(R.string.error_mission_edit_forbidden)
            ApiErrorCode.VALIDATION_ERROR -> AppText.get(R.string.error_mission_edit_validation)
            else -> if (e.status == 429 || e.isRateLimited) AuthErrorMessages.forApi(e) else forApi(e)
        }
    }

    fun forApi(e: ApiException): String {
        if (e !is ApiException.Http) return AuthErrorMessages.forApi(e)
        return when (e.code) {
            ApiErrorCode.MISSION_NOT_FOUND -> AppText.get(R.string.error_mission_not_found)
            ApiErrorCode.ROOM_NOT_FOUND -> AppText.get(R.string.error_room_not_found)
            ApiErrorCode.NOT_A_MEMBER -> AppText.get(R.string.error_mission_not_member)
            // 나를 차단한 멤버를 지정했을 때(api.md 13.2). 서버 문구를 그대로 보여 준다(차단이라는 말은 없다).
            ApiErrorCode.CANNOT_SEND_MISSION -> e.serverMessage ?: AppText.get(R.string.error_cannot_send_mission)
            ApiErrorCode.FORBIDDEN -> AppText.get(R.string.error_mission_members_only)
            ApiErrorCode.MISSION_EXPIRED -> AppText.get(R.string.error_mission_expired)
            ApiErrorCode.NO_ACTIVE_TEMPLATE -> AppText.get(R.string.error_no_template)
            ApiErrorCode.VALIDATION_ERROR -> AppText.get(R.string.error_mission_validation)
            else -> when (e.status) {
                403 -> AppText.get(R.string.error_mission_members_only)
                404 -> AppText.get(R.string.error_mission_info_not_found)
                else -> AuthErrorMessages.forApi(e)
            }
        }
    }
}
