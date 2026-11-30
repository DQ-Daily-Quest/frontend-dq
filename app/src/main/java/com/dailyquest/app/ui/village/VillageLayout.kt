package com.dailyquest.app.ui.village

import com.dailyquest.app.data.model.Room

/** 마을 지도에서 집 한 채가 놓이는 자리(디자인 좌표 dp, 폭 390 기준). [centerX]는 집 가운데, [top]은 집 그림의 위쪽. */
data class HouseSlot(val centerX: Float, val top: Float)

/** 방 하나에 대응하는 집. [variant]는 [VillageLayout.houseVariant] 값(0 until [VillageLayout.HOUSE_VARIANTS]). */
data class VillageHouse(val room: Room, val slot: HouseSlot, val variant: Int)

/** 배경 그림에서 잘라 그릴 한 조각. [srcTop, srcBottom)은 원본 픽셀 행, [flipped]면 위아래를 뒤집어 그린다. */
data class BgPiece(val srcTop: Int, val srcBottom: Int, val flipped: Boolean, val dstTopDp: Float, val dstBottomDp: Float)

/**
 * 비공개 홈 마을 지도의 배치 규칙(순수 계산, UI 없음).
 *
 * - 배경(`img_village_bg_main`, 1086x1448)은 폭 390dp로 맞춘다(높이 약 520dp).
 * - 처음 [BASE_CAPACITY]채는 배경의 산책로 양쪽 잔디에 놓는다.
 * - 그보다 방이 많으면 배경의 평평한 잔디 구간(원본 행 [BAND_TOP_PX, SEAM_PX))을 "위아래 뒤집은 것 + 그대로"로 이어 붙여 늘린다.
 *   뒤집어 붙이면 이음새 행이 서로 같아 길이 끊기지 않고, 하늘·연못은 반복되지 않는다. 한 번 늘릴 때마다 [UNIT_DP]만큼 길어지고 집 2채가 늘어난다.
 *   (임시 확장이다. 전용 확장 배경 에셋이 생기면 [bgPieces]만 바꾸면 된다.)
 * - 집 자리는 방 번호(roomId) 오름차순으로 채운다. 서버가 목록 순서를 바꿔도 집 위치가 바뀌지 않고, 새 방은 맨 뒤에 붙는다.
 */
object VillageLayout {
    const val DESIGN_WIDTH = 390f

    const val BG_WIDTH_PX = 1086
    const val BG_HEIGHT_PX = 1448
    const val DP_PER_PX = DESIGN_WIDTH / BG_WIDTH_PX

    /** 이 행 아래(연못이 있는 아랫부분)는 늘리지 않고 마지막에 붙인다. */
    const val SEAM_PX = 1040

    /** 늘릴 때 반복하는 평평한 잔디 구간의 시작 행. */
    const val BAND_TOP_PX = 800

    const val BG_HEIGHT_DP = BG_HEIGHT_PX * DP_PER_PX
    const val UNIT_DP = 2 * (SEAM_PX - BAND_TOP_PX) * DP_PER_PX
    private const val SEAM_DP = SEAM_PX * DP_PER_PX

    /** 집 그림 한 변(정사각 PNG). */
    const val HOUSE_SIZE_DP = 80f

    /** 집 + 멤버 얼굴 + 방 이름표를 합친 한 칸의 크기. */
    const val CELL_WIDTH_DP = 144f
    const val FACES_OVERLAP_DP = 16f
    private const val FACES_HEIGHT_DP = 44f
    private const val LABEL_GAP_DP = 3f
    private const val LABEL_HEIGHT_DP = 24f
    const val CELL_HEIGHT_DP = HOUSE_SIZE_DP - FACES_OVERLAP_DP + FACES_HEIGHT_DP + LABEL_GAP_DP + LABEL_HEIGHT_DP

    const val HOUSE_VARIANTS = 4

    /** 배경 그림 안에 놓는 집 자리. 산책로 왼쪽/오른쪽 잔디, 위쪽 줄부터. */
    private val BASE_SLOTS = listOf(
        HouseSlot(115f, 130f),
        HouseSlot(279f, 140f),
        HouseSlot(122f, 290f),
        HouseSlot(270f, 284f),
    )
    val BASE_CAPACITY: Int = BASE_SLOTS.size

    /** 늘린 구간의 왼쪽/오른쪽 집 자리(구간 맨 위에서 아래로의 거리, 가운데 x). */
    private val EXT_CENTER_X = floatArrayOf(122f, 270f)
    private val EXT_TOP_OFFSET = floatArrayOf(66f, 60f)

    /** [roomCount]채를 놓기 위해 이어 붙이는 확장 구간 수. */
    fun extensionUnits(roomCount: Int): Int =
        if (roomCount <= BASE_CAPACITY) 0 else (roomCount - BASE_CAPACITY + 1) / 2

    /** 마을 전체 높이(dp). 방이 [BASE_CAPACITY]채 이하면 배경 한 장 높이 그대로다. */
    fun contentHeightDp(roomCount: Int): Float = BG_HEIGHT_DP + extensionUnits(roomCount) * UNIT_DP

    /** [index]번째 집 자리(0부터). */
    fun slot(index: Int): HouseSlot {
        require(index >= 0) { "index must be >= 0" }
        if (index < BASE_SLOTS.size) return BASE_SLOTS[index]
        val j = index - BASE_SLOTS.size
        val side = j % 2
        return HouseSlot(EXT_CENTER_X[side], SEAM_DP + (j / 2) * UNIT_DP + EXT_TOP_OFFSET[side])
    }

    /** roomId로 집 종류를 고른다. 같은 roomId는 언제나 같은 종류이고, 방 번호가 듬성듬성해도 네 종류가 고르게 나온다. */
    fun houseVariant(roomId: Long): Int {
        var h = roomId * -7046029254386353131L
        h = h xor (h ushr 32)
        return Math.floorMod(h, HOUSE_VARIANTS.toLong()).toInt()
    }

    /** 방 목록을 집으로 바꾼다. roomId가 겹치면 하나만 남기고, roomId 오름차순으로 자리를 준다. */
    fun arrange(rooms: List<Room>): List<VillageHouse> =
        rooms.distinctBy { it.roomId }
            .sortedBy { it.roomId }
            .mapIndexed { i, room -> VillageHouse(room, slot(i), houseVariant(room.roomId)) }

    /** 배경을 그리는 조각들. 위에서 아래로 이어 붙이며 마지막 dst 끝이 [contentHeightDp]다. */
    fun bgPieces(extensionUnits: Int): List<BgPiece> {
        val pieces = mutableListOf<BgPiece>()
        var y = 0f
        fun add(srcTop: Int, srcBottom: Int, flipped: Boolean) {
            val h = (srcBottom - srcTop) * DP_PER_PX
            pieces += BgPiece(srcTop, srcBottom, flipped, y, y + h)
            y += h
        }
        add(0, SEAM_PX, flipped = false)
        repeat(extensionUnits) {
            add(BAND_TOP_PX, SEAM_PX, flipped = true)
            add(BAND_TOP_PX, SEAM_PX, flipped = false)
        }
        add(SEAM_PX, BG_HEIGHT_PX, flipped = false)
        return pieces
    }

    /** 화면(스크롤 [scrollTopDp] ~ +[viewportDp])과 위아래 [marginDp] 안에 걸치는 집만 고른다. */
    fun visibleHouses(
        houses: List<VillageHouse>,
        scrollTopDp: Float,
        viewportDp: Float,
        marginDp: Float = CELL_HEIGHT_DP,
    ): List<VillageHouse> = houses.filter {
        it.slot.top + CELL_HEIGHT_DP >= scrollTopDp - marginDp && it.slot.top <= scrollTopDp + viewportDp + marginDp
    }
}
