package com.dailyquest.app.ui.village

import com.dailyquest.app.data.model.Room
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class VillageLayoutTest {
    private fun room(id: Long, name: String = "room$id") =
        Room(roomId = id, name = name, memberCount = 1, isPublic = id % 2 == 0L, joined = true)

    private fun rooms(n: Int, firstId: Long = 100) = (0 until n).map { room(firstId + it) }

    @Test fun houseCountMatchesRoomCount() {
        for (n in listOf(0, 1, 2, 3, 4, 5, 6, 7, 10, 11, 25)) {
            assertEquals("rooms=$n", n, VillageLayout.arrange(rooms(n)).size)
        }
    }

    @Test fun emptyVillageHasNoHousesAndKeepsBackgroundHeight() {
        assertTrue(VillageLayout.arrange(emptyList()).isEmpty())
        assertEquals(0, VillageLayout.extensionUnits(0))
        assertEquals(VillageLayout.BG_HEIGHT_DP, VillageLayout.contentHeightDp(0), 0.001f)
    }

    @Test fun duplicateRoomIdsGetOneHouse() {
        val houses = VillageLayout.arrange(listOf(room(7), room(7, "again"), room(8)))
        assertEquals(listOf(7L, 8L), houses.map { it.room.roomId })
    }

    @Test fun backgroundOnlyGrowsAfterTheBaseCapacity() {
        assertEquals(4, VillageLayout.BASE_CAPACITY)
        assertEquals(0, VillageLayout.extensionUnits(4))
        assertEquals(1, VillageLayout.extensionUnits(5))
        assertEquals(1, VillageLayout.extensionUnits(6))
        assertEquals(2, VillageLayout.extensionUnits(7))
        assertEquals(3, VillageLayout.extensionUnits(10))
        assertEquals(VillageLayout.BG_HEIGHT_DP + 3 * VillageLayout.UNIT_DP, VillageLayout.contentHeightDp(10), 0.001f)
    }

    @Test fun houseVariantIsStableAndUsesAllFourKinds() {
        val first = (1L..200L).map { VillageLayout.houseVariant(it) }
        val second = (1L..200L).map { VillageLayout.houseVariant(it) }
        assertEquals(first, second)
        assertTrue(first.all { it in 0 until VillageLayout.HOUSE_VARIANTS })
        assertEquals((0 until VillageLayout.HOUSE_VARIANTS).toSet(), first.toSet())
        // 방 번호가 듬성듬성(짝수만)해도 한 가지로 쏠리지 않는다.
        assertTrue((1L..100L).map { VillageLayout.houseVariant(it * 2) }.toSet().size >= 3)
        assertTrue(VillageLayout.houseVariant(0) in 0 until VillageLayout.HOUSE_VARIANTS)
        assertTrue(VillageLayout.houseVariant(Long.MAX_VALUE) in 0 until VillageLayout.HOUSE_VARIANTS)
    }

    @Test fun listOrderDoesNotMoveHouses() {
        val a = rooms(6)
        val byId = { l: List<Room> -> VillageLayout.arrange(l).associate { it.room.roomId to (it.slot to it.variant) } }
        assertEquals(byId(a), byId(a.reversed()))
        assertEquals(byId(a), byId(a.shuffled(java.util.Random(7))))
    }

    @Test fun newRoomIsAppendedWithoutMovingExistingHouses() {
        val before = VillageLayout.arrange(rooms(4)).associate { it.room.roomId to it.slot }
        val after = VillageLayout.arrange(rooms(5))
        after.take(4).forEach { assertEquals(before[it.room.roomId], it.slot) }
        assertEquals(104L, after.last().room.roomId)
    }

    @Test fun deletingTheLastRoomLeavesOtherHousesInPlace() {
        val full = VillageLayout.arrange(rooms(6)).associate { it.room.roomId to it.slot }
        val fewer = VillageLayout.arrange(rooms(5))
        fewer.forEach { assertEquals(full[it.room.roomId], it.slot) }
    }

    @Test fun cellsNeverOverlapAndStayInsideTheMap() {
        val n = 40
        val houses = VillageLayout.arrange(rooms(n))
        val height = VillageLayout.contentHeightDp(n)
        houses.forEach {
            val left = it.slot.centerX - VillageLayout.CELL_WIDTH_DP / 2
            assertTrue("x ${it.slot}", left >= 0f && left + VillageLayout.CELL_WIDTH_DP <= VillageLayout.DESIGN_WIDTH)
            assertTrue("y ${it.slot}", it.slot.top >= 0f && it.slot.top + VillageLayout.CELL_HEIGHT_DP <= height)
        }
        for (i in houses.indices) for (j in i + 1 until houses.size) {
            val a = houses[i].slot
            val b = houses[j].slot
            val overlapX = abs(a.centerX - b.centerX) < VillageLayout.CELL_WIDTH_DP
            val overlapY = abs(a.top - b.top) < VillageLayout.CELL_HEIGHT_DP
            assertTrue("cells $i and $j overlap", !(overlapX && overlapY))
        }
    }

    @Test fun lastHouseLabelStaysAboveTheBottomEdgeForEveryRoomCount() {
        for (n in 1..30) {
            val last = VillageLayout.arrange(rooms(n)).last()
            assertTrue("rooms=$n", last.slot.top + VillageLayout.CELL_HEIGHT_DP <= VillageLayout.contentHeightDp(n))
        }
    }

    @Test fun backgroundPiecesAreContiguousAndSeamless() {
        for (units in 0..4) {
            val pieces = VillageLayout.bgPieces(units)
            assertEquals(0f, pieces.first().dstTopDp, 0.001f)
            pieces.zipWithNext().forEach { (p, q) -> assertEquals(p.dstBottomDp, q.dstTopDp, 0.001f) }
            assertEquals(VillageLayout.BG_HEIGHT_DP + units * VillageLayout.UNIT_DP, pieces.last().dstBottomDp, 0.01f)
            assertEquals(units, pieces.count { it.flipped })
            pieces.forEach { assertTrue(it.srcTop in 0 until it.srcBottom && it.srcBottom <= VillageLayout.BG_HEIGHT_PX) }
            // 이음새에서 맞닿는 원본 행이 같아야 길이 끊기지 않는다(뒤집은 조각 앞뒤).
            pieces.zipWithNext().forEach { (p, q) ->
                val pEnd = if (p.flipped) p.srcTop else p.srcBottom - 1
                val qStart = if (q.flipped) q.srcBottom - 1 else q.srcTop
                val continuous = pEnd == qStart || pEnd + 1 == qStart
                assertTrue("seam rows $pEnd -> $qStart", continuous)
            }
        }
    }

    @Test fun skyAndPondAreNotRepeated() {
        val pieces = VillageLayout.bgPieces(5)
        // 하늘(맨 위)은 첫 조각에만, 아랫부분(연못)은 마지막 조각에만 나온다.
        assertEquals(1, pieces.count { it.srcTop == 0 })
        assertEquals(1, pieces.count { it.srcBottom == VillageLayout.BG_HEIGHT_PX })
        assertTrue(pieces.filter { it.flipped }.all { it.srcTop >= VillageLayout.BAND_TOP_PX && it.srcBottom <= VillageLayout.SEAM_PX })
    }

    @Test fun onlyHousesNearTheViewportAreVisible() {
        val houses = VillageLayout.arrange(rooms(20))
        val top = VillageLayout.visibleHouses(houses, 0f, 490f)
        assertTrue(top.size in 4 until 20)
        assertTrue(top.map { it.room.roomId }.containsAll(listOf(100L, 101L, 102L, 103L)))
        val scrolled = VillageLayout.visibleHouses(houses, 400f, 490f)
        assertTrue(scrolled.none { it.slot.top + VillageLayout.CELL_HEIGHT_DP < 400f - VillageLayout.CELL_HEIGHT_DP })
        assertTrue(scrolled.any { it.room.roomId == 105L })
        // 모두 보이는 높이면 전부.
        assertEquals(20, VillageLayout.visibleHouses(houses, 0f, VillageLayout.contentHeightDp(20)).size)
    }
}
