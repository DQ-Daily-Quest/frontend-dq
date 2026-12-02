package com.dailyquest.app.data.remote.dto

import kotlinx.serialization.Serializable

/** 신고 (api.md 13.1, v0.21). [detail]은 선택(500자 이하), null이면 보내지 않는다. */
@Serializable
data class ReportRequest(
    val targetType: String,
    val targetId: Long,
    val reason: String,
    val detail: String? = null,
)

@Serializable
data class ReportDto(
    val reportId: Long,
    val targetType: String,
    val targetId: Long,
    val reason: String,
    val createdAt: String? = null,
)

/** 차단 목록의 한 사람 (api.md 13.3). */
@Serializable
data class BlockedUserDto(
    val userId: Long,
    val nickname: String,
    val avatar: AvatarDto? = null,
    val blockedAt: String? = null,
)
