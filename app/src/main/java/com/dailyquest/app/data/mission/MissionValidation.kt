package com.dailyquest.app.data.mission

import com.dailyquest.app.R
import com.dailyquest.app.data.settings.AppText

/** 서버 CreateMemberMissionRequest 기준: content 2~100(trim), rewardCoins 10~500 · 10 단위, dueAt 미래, 본인 지정 불가. */
object MissionValidation {
    const val CONTENT_MIN = 2
    const val CONTENT_MAX = 100
    const val REWARD_MIN = 10
    const val REWARD_MAX = 500
    const val REWARD_STEP = 10
    const val DEFAULT_REWARD = 50

    fun contentError(raw: String): String? {
        val n = raw.trim()
        return when {
            n.isEmpty() -> AppText.get(R.string.validation_mission_content)
            n.length !in CONTENT_MIN..CONTENT_MAX -> AppText.get(R.string.validation_mission_content_length_fmt, CONTENT_MIN, CONTENT_MAX)
            else -> null
        }
    }

    fun rewardError(coins: Int): String? =
        if (coins !in REWARD_MIN..REWARD_MAX || coins % REWARD_STEP != 0) {
            AppText.get(R.string.validation_mission_reward_fmt, REWARD_MIN, REWARD_MAX, REWARD_STEP)
        } else null

    /** 서버(v0.13): 멤버 미션 마감은 미래이면서 30일 이내. */
    const val DUE_MAX_DAYS = 30L

    fun dueError(dueAtMs: Long, nowMs: Long): String? = when {
        dueAtMs <= nowMs -> AppText.get(R.string.validation_mission_due_past)
        dueAtMs > nowMs + DUE_MAX_DAYS * 86_400_000L -> AppText.get(R.string.validation_mission_due_max_fmt, DUE_MAX_DAYS)
        else -> null
    }

    fun assigneeError(assigneeUserId: Long?, myUserId: Long?): String? =
        if (assigneeUserId != null && assigneeUserId == myUserId) AppText.get(R.string.validation_mission_self) else null

    fun stepReward(current: Int, delta: Int): Int =
        (current + delta).coerceIn(REWARD_MIN, REWARD_MAX)
}
