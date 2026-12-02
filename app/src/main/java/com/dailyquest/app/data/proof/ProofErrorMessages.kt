package com.dailyquest.app.data.proof

import com.dailyquest.app.R
import com.dailyquest.app.data.settings.AppText
import com.dailyquest.app.data.auth.AuthErrorMessages
import com.dailyquest.app.data.remote.ApiErrorCode
import com.dailyquest.app.data.remote.ApiException

/** 인증·업로드·승인 관련 서버 오류 코드를 지금 앱 언어의 안내로 바꾼다. 분기는 message가 아니라 code로 한다. */
object ProofErrorMessages {
    fun forApi(e: ApiException): String {
        if (e !is ApiException.Http) return AuthErrorMessages.forApi(e)
        return when (e.code) {
            ApiErrorCode.MISSION_NOT_FOUND -> AppText.get(R.string.error_mission_not_found)
            ApiErrorCode.MISSION_EXPIRED -> AppText.get(R.string.error_proof_mission_expired)
            ApiErrorCode.PROOF_NOT_FOUND -> AppText.get(R.string.error_proof_not_found)
            ApiErrorCode.PROOF_ALREADY_SUBMITTED -> AppText.get(R.string.error_proof_already_submitted)
            ApiErrorCode.PROOF_ALREADY_FINALIZED -> AppText.get(R.string.error_proof_finalized)
            ApiErrorCode.INVALID_EMOJI -> AppText.get(R.string.error_invalid_emoji)
            ApiErrorCode.CREATOR_CANNOT_SUBMIT -> AppText.get(R.string.error_creator_cannot_submit)
            ApiErrorCode.NOT_MISSION_ASSIGNEE -> AppText.get(R.string.error_not_assignee)
            ApiErrorCode.NOT_MISSION_APPROVER -> AppText.get(R.string.error_not_approver)
            ApiErrorCode.CANNOT_VOTE_OWN_PROOF -> AppText.get(R.string.error_vote_own_proof)
            ApiErrorCode.FILE_TOO_LARGE -> AppText.get(R.string.error_file_too_large_limits)
            ApiErrorCode.FILE_EMPTY -> AppText.get(R.string.error_file_empty)
            ApiErrorCode.UNSUPPORTED_MEDIA_TYPE -> AppText.get(R.string.error_media_type)
            ApiErrorCode.NOT_A_MEMBER, ApiErrorCode.FORBIDDEN -> AppText.get(R.string.error_proof_members_only)
            ApiErrorCode.VALIDATION_ERROR -> AppText.get(R.string.error_proof_validation)
            else -> when (e.status) {
                403 -> AppText.get(R.string.error_proof_members_only)
                404 -> AppText.get(R.string.error_info_not_found)
                413 -> AppText.get(R.string.error_file_too_large)
                else -> AuthErrorMessages.forApi(e)
            }
        }
    }
}
