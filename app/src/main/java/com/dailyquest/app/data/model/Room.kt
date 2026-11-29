
package com.dailyquest.app.data.model

data class Room(
    val roomId: Long,
    val name: String,
    val memberCount: Long,
    val isPublic: Boolean,
    val description: String? = null,
    val maxMembers: Int = 10,
    val thumbnailUrl: String? = null,
    val isHot: Boolean = false,
    val joined: Boolean = false,
    val todayMissionDone: Boolean? = null,
    val pendingProofCount: Long? = null,
    /** 서버가 내려준 조회수(API v0.15). 표시용이며 클라이언트 정렬에는 쓰지 않는다. */
    val viewCount: Long = 0,
)
