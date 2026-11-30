package com.dailyquest.app.ui.village

import com.dailyquest.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VillageAssetsTest {
    @Test fun roomIdUsesSameHouseSelectionAsVillageLayout() {
        val drawables = intArrayOf(
            R.drawable.img_village_house_1,
            R.drawable.img_village_house_2,
            R.drawable.img_village_house_3,
            R.drawable.img_village_house_4,
        )
        for (id in listOf(1L, 2L, 3L, 4L, 9L, 9101L, 9102L, 9999999L)) {
            assertEquals(drawables[VillageLayout.houseVariant(id)], villageHouseDrawable(id))
        }
    }

    @Test fun sameRoomIdAlwaysMapsToSameHouse() {
        val ids = listOf(7L, 8L, 9L, 9101L, 9102L, Long.MAX_VALUE)
        ids.forEach { id ->
            val a = villageHouseDrawable(id)
            val b = villageHouseDrawable(id)
            assertEquals(a, b)
        }
    }

    @Test fun sparseIdsStillUseAllFourHouses() {
        val used = (1L..400L).map { villageHouseDrawable(it * 11) }.toSet()
        assertEquals(4, used.size)
        assertTrue(used.containsAll(listOf(
            R.drawable.img_village_house_1,
            R.drawable.img_village_house_2,
            R.drawable.img_village_house_3,
            R.drawable.img_village_house_4,
        )))
    }
}
