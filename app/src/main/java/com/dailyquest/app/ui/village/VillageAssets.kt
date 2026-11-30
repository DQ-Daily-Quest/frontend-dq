package com.dailyquest.app.ui.village

import androidx.annotation.DrawableRes
import com.dailyquest.app.R

/** 비공개/공개 홈에서 공통으로 쓰는 새 마을 배경. */
@DrawableRes
fun villageBackgroundDrawable(): Int = R.drawable.img_village_bg_main

private val VILLAGE_HOUSES = intArrayOf(
    R.drawable.img_village_house_1,
    R.drawable.img_village_house_2,
    R.drawable.img_village_house_3,
    R.drawable.img_village_house_4,
)

/** roomId 기준으로 집 에셋을 고른다(비공개 동적 마을과 동일 규칙). */
@DrawableRes
fun villageHouseDrawable(roomId: Long): Int = VILLAGE_HOUSES[VillageLayout.houseVariant(roomId)]
