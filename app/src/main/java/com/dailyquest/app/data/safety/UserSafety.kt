package com.dailyquest.app.data.safety

import com.dailyquest.app.data.remote.ApiResult

/**
 * 신고 사유 (사용자 신고·차단 1단계). 서버에 보낼 값은 백엔드 API가 정해지면 [code]를 맞춘다.
 */
enum class ReportReason(val code: String, val label: String) {
    INAPPROPRIATE("INAPPROPRIATE", "부적절한 방 꾸미기·사진"),
    ABUSE("ABUSE", "욕설·괴롭힘"),
    SPAM("SPAM", "스팸·광고"),
    OTHER("OTHER", "기타"),
}

/**
 * 다른 사용자 신고·차단 (사용자 신고·차단 1단계).
 * 백엔드 API가 아직 없어서 앱은 [NotReadyUserSafety]를 쓴다. API가 생기면 DqApi 호출로 만든 구현을
 * [com.dailyquest.app.data.auth.AppContainer.userSafety]에 넣으면 화면은 그대로 동작한다.
 */
interface UserSafety {
    /** 서버와 연결됐는지. false면 화면은 보내지 않고 "준비 중" 안내만 보여 준다. */
    val ready: Boolean

    suspend fun report(userId: Long, reason: ReportReason): ApiResult<Unit>

    suspend fun block(userId: Long): ApiResult<Unit>
}

/** 백엔드 API가 생기기 전. 버튼과 확인 창은 보이지만 서버로 보내지 않는다. */
object NotReadyUserSafety : UserSafety {
    override val ready: Boolean = false
    override suspend fun report(userId: Long, reason: ReportReason): ApiResult<Unit> = error("신고 API가 아직 연결되지 않았습니다")
    override suspend fun block(userId: Long): ApiResult<Unit> = error("차단 API가 아직 연결되지 않았습니다")
}
