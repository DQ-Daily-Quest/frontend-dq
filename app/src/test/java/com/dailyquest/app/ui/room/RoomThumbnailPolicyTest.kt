package com.dailyquest.app.ui.room

import com.dailyquest.app.ui.village.villageHouseDrawable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomThumbnailPolicyTest {

    @Test
    fun `detail thumbnail is preferred over list thumbnail`() {
        val selected = resolveRoomThumbnailUrl(
            summaryThumbnailUrl = "https://cdn.example.com/list.jpg",
            detailThumbnailUrl = "https://cdn.example.com/detail.jpg",
        )
        assertEquals("https://cdn.example.com/detail.jpg", selected)
    }

    @Test
    fun `list thumbnail is used when detail thumbnail is missing`() {
        val selected = resolveRoomThumbnailUrl(
            summaryThumbnailUrl = "https://cdn.example.com/list.jpg",
            detailThumbnailUrl = null,
        )
        assertEquals("https://cdn.example.com/list.jpg", selected)
    }

    @Test
    fun `backend default room thumbnail url is treated as normal thumbnail`() {
        val selected = resolveRoomThumbnailUrl(
            summaryThumbnailUrl = "https://cdn.example.com/rooms/default/empty-room.png",
            detailThumbnailUrl = null,
        )
        assertEquals("https://cdn.example.com/rooms/default/empty-room.png", selected)
    }

    @Test
    fun `invalid detail url falls back to valid summary thumbnail`() {
        val selected = resolveRoomThumbnailUrl(
            summaryThumbnailUrl = "https://cdn.example.com/list.jpg",
            detailThumbnailUrl = "not-a-url",
        )
        assertEquals("https://cdn.example.com/list.jpg", selected)
    }

    @Test
    fun `blank urls are normalized to null`() {
        assertNull(resolveRoomThumbnailUrl(summaryThumbnailUrl = "  ", detailThumbnailUrl = null))
        assertNull(resolveRoomThumbnailUrl(summaryThumbnailUrl = null, detailThumbnailUrl = "\n\t"))
    }

    @Test
    fun `non file relative garbage url is normalized to null`() {
        assertNull(normalizedRoomThumbnailUrl("thumbnail-only"))
    }

    @Test
    fun `both summary and detail null resolve to null`() {
        assertNull(resolveRoomThumbnailUrl(summaryThumbnailUrl = null, detailThumbnailUrl = null))
    }

    @Test
    fun `relative file path is resolved to absolute image url`() {
        val resolved = normalizedRoomThumbnailUrl("/files/rooms/thumb-1.png")
        assertEquals("https://54-116-59-224.sslip.io/files/rooms/thumb-1.png", resolved)
    }

    @Test
    fun `absolute thumbnail url stays unchanged`() {
        val resolved = normalizedRoomThumbnailUrl("https://cdn.example.com/room.png")
        assertEquals("https://cdn.example.com/room.png", resolved)
    }

    @Test
    fun `fallback house selection stays stable by roomId`() {
        val id = 9102L
        assertEquals(roomFallbackHouseDrawable(id), roomFallbackHouseDrawable(id))
        assertEquals(villageHouseDrawable(id), roomFallbackHouseDrawable(id))
        val drawables = setOf(
            com.dailyquest.app.R.drawable.img_village_house_1,
            com.dailyquest.app.R.drawable.img_village_house_2,
            com.dailyquest.app.R.drawable.img_village_house_3,
            com.dailyquest.app.R.drawable.img_village_house_4,
        )
        assertTrue(drawables.contains(roomFallbackHouseDrawable(id)))
    }
}
