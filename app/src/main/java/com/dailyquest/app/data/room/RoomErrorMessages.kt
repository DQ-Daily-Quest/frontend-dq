package com.dailyquest.app.data.room

import com.dailyquest.app.R
import com.dailyquest.app.data.settings.AppText
import com.dailyquest.app.data.auth.AuthErrorMessages
import com.dailyquest.app.data.remote.ApiErrorCode
import com.dailyquest.app.data.remote.ApiException

/** 방 관련 서버 오류 코드를 지금 앱 언어의 안내로 바꾼다. 분기는 message가 아니라 code로 한다. */
object RoomErrorMessages {
    fun forApi(e: ApiException): String {
        if (e !is ApiException.Http) return AuthErrorMessages.forApi(e)
        return when (e.code) {
            ApiErrorCode.ROOM_NOT_FOUND -> AppText.get(R.string.error_room_not_found)
            ApiErrorCode.ROOM_NOT_PUBLIC -> AppText.get(R.string.error_room_not_public)
            ApiErrorCode.ALREADY_JOINED -> AppText.get(R.string.error_already_joined)
            ApiErrorCode.ROOM_FULL -> AppText.get(R.string.error_room_full)
            ApiErrorCode.INVALID_INVITE_CODE -> AppText.get(R.string.error_invite_code)
            ApiErrorCode.OWNER_CANNOT_LEAVE -> AppText.get(R.string.error_owner_cannot_leave)
            ApiErrorCode.MAX_MEMBERS_BELOW_CURRENT -> AppText.get(R.string.error_max_members)
            ApiErrorCode.ROOM_NOT_PRIVATE -> AppText.get(R.string.error_room_not_private)
            ApiErrorCode.CANNOT_KICK_SELF -> AppText.get(R.string.error_kick_self)
            ApiErrorCode.NOT_A_MEMBER -> AppText.get(R.string.error_room_not_member)
            ApiErrorCode.ALREADY_OWNER -> AppText.get(R.string.error_already_owner)
            ApiErrorCode.FORBIDDEN -> AppText.get(R.string.error_no_permission)
            ApiErrorCode.VALIDATION_ERROR -> AppText.get(R.string.error_room_validation)
            else -> when {
                e.status == 403 -> AppText.get(R.string.error_no_permission)
                e.status == 404 -> AppText.get(R.string.error_room_info_not_found)
                else -> AuthErrorMessages.forApi(e)
            }
        }
    }
}
