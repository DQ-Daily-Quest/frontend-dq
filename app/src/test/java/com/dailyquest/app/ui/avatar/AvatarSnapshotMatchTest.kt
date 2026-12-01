package com.dailyquest.app.ui.avatar

import com.dailyquest.app.ui.avatar.AvatarSnapshot.Box
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 얼굴 찍기에서 어느 3D 화면을 찍을지 고르는 점수.
 * 버그: 3D 방이 숨긴 얼굴 화면을 통째로 덮으면 "겹친 넓이"가 똑같아 방이 찍혔다(멤버 얼굴 자리에 방 사진).
 */
class AvatarSnapshotMatchTest {
    // 숨긴 얼굴 화면(128dp ≈ 336px)과, 그 자리를 통째로 덮는 방 화면(가로 꽉 참)
    private val studio = Box(0, 2000, 336, 2336)
    private val room = Box(0, 1800, 1080, 2500)

    @Test fun `같은 자리·크기면 1, 큰 화면이 덮기만 하면 낮다`() {
        assertEquals(1.0, AvatarSnapshot.matchScore(studio, studio), 1e-9)
        val roomScore = AvatarSnapshot.matchScore(room, studio)
        assertTrue("방 화면 점수 $roomScore", roomScore < AvatarSnapshot.MIN_MATCH)
        // 예전 방식(겹친 넓이)으로는 둘이 같았다
        fun overlap(a: Box, b: Box) = (minOf(a.right, b.right) - maxOf(a.left, b.left)).toLong() * (minOf(a.bottom, b.bottom) - maxOf(a.top, b.top))
        assertEquals(overlap(studio, studio), overlap(room, studio))
    }

    @Test fun `방 화면이 먼저 있어도 얼굴 화면을 고른다`() {
        val views = listOf("room" to room, "studio" to studio)
        val best = views.maxByOrNull { AvatarSnapshot.matchScore(it.second, studio) }!!.first
        assertEquals("studio", best)
    }

    @Test fun `안 겹치면 0, 조금 어긋나도 높다`() {
        assertEquals(0.0, AvatarSnapshot.matchScore(Box(0, 0, 100, 100), Box(200, 200, 300, 300)), 1e-9)
        assertEquals(0.0, AvatarSnapshot.matchScore(Box(0, 0, 100, 100), Box(100, 0, 200, 100)), 1e-9)
        // 반올림으로 1px 어긋남
        assertTrue(AvatarSnapshot.matchScore(Box(0, 2000, 336, 2336), Box(1, 2001, 337, 2337)) > 0.98)
    }
}
