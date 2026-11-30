package com.dailyquest.app.data.decor

import com.dailyquest.app.data.remote.dto.DecorationsDto
import com.dailyquest.app.data.remote.dto.PlacementRequest
import com.dailyquest.app.data.remote.dto.SaveDecorationsRequest

/**
 * 10×8 방에 놓인 가구 하나: 서버 아이템 + 칸 위치.
 * [moved]: 서버 값 그대로가 아니라 앱이 자리를 맞춘 가구(옛 16칸 위치를 옮김, 겹쳐서 빈칸으로 옮김). 저장하면 이 자리로 바뀐다.
 */
data class FrontPlacedFurniture(
    val item: DecorItem,
    val placement: FrontPlacement,
    val ownerId: Long? = null,
    val moved: Boolean = false,
)

/** 10×8 방 하나의 꾸미기 상태. [kept]는 [RoomDecor.kept]와 같다(그릴 수 없어 그대로 두었다가 저장할 때 다시 보냄). */
data class FrontRoomDecor(
    val roomId: Long,
    /** 서버 배경. null = 한 번도 저장하지 않은 방. */
    val background: DecorItem?,
    val furniture: List<FrontPlacedFurniture>,
    val kept: List<KeptPlacement> = emptyList(),
    val updatedAt: String? = null,
    val updatedBy: DecorUser? = null,
) {
    /** 앱이 그릴 방 코드. 서버 기본 방이거나 배경이 없으면 새 방([FrontRoom.CODE]). */
    val roomCode: String get() = FrontRoom.drawCode(background?.code)
}

/**
 * 서버 배치 → 10×8 방.
 * - 위치는 가장 가까운 칸으로 맞추고 방 안으로 넣는다([FrontLayout.startFromServer]). 10×8에서 저장한 값은 그대로다.
 * - 앞 가구와 칸이 겹치면 가장 가까운 빈칸으로 옮긴다(서버 순서대로). 빈칸이 없으면 그리지 않고 [FrontRoomDecor.kept]에 둔다.
 * - 앱이 모르는 가구, 90도 단위가 아닌 방향, 숫자가 아닌 위치도 [FrontRoomDecor.kept]에 둔다.
 */
internal fun DecorationsDto.toFrontRoomDecor(catalog: FrontRoomCatalog): FrontRoomDecor {
    val placed = mutableListOf<FrontPlacedFurniture>()
    val kept = mutableListOf<KeptPlacement>()
    val taken = HashSet<Cell>()
    placements.forEach { p ->
        val item = p.item.toItem()
        fun keep(reason: String) { kept += KeptPlacement(item, p.x, p.y, p.z, p.rotation, reason) }
        val spec = catalog.furniture(p.item.code) ?: return@forEach keep("앱이 모르는 가구(code=${p.item.code})")
        val rot = Rotation.fromDegrees(p.rotation) ?: return@forEach keep("90도 단위가 아닌 방향(${p.rotation})")
        val (w, d) = spec.size(rot)
        val gx = FrontLayout.startFromServer(p.x, catalog.columns, w) ?: return@forEach keep("위치가 숫자가 아님(x=${p.x})")
        val gy = FrontLayout.startFromServer(p.y, catalog.rows, d) ?: return@forEach keep("위치가 숫자가 아님(y=${p.y})")
        var grid = FrontPlacement(spec, gx, gy, rot)
        if (spec.blocksPlacement && grid.cells.any(taken::contains)) {
            grid = FrontLayout.nearestFreeSpot(catalog, taken, spec, gx.toFloat(), gy.toFloat(), rot)
                ?: return@forEach keep("빈자리가 없음")
        }
        val exact = FrontLayout.toServerRatio(grid.gridX, catalog.columns).sameAs(p.x) &&
            FrontLayout.toServerRatio(grid.gridY, catalog.rows).sameAs(p.y) && grid.rotation == rot
        if (spec.blocksPlacement) taken += grid.cells
        placed += FrontPlacedFurniture(item, grid, p.ownerId, moved = !exact)
    }
    return FrontRoomDecor(roomId, background?.toItem(), placed, kept, updatedAt, updatedBy?.toUser())
}

/** 서버는 소수 4자리로 저장한다. 10×8 칸 값(0.1, 0.125 단위)은 정확히 들어가므로 계산 오차만 허용한다. */
private fun Double.sameAs(other: Double) = kotlin.math.abs(this - other) < 0.0005

/**
 * 10×8 방 저장 요청. 배경은 서버 값 그대로([FrontRoomDecor.background], 없으면 [defaultBackground] = 서버 기본 방).
 * z는 [FrontLayout.drawOrder] 순서(서버 범위 0~100). [FrontRoomDecor.kept]는 받은 값 그대로 다시 보낸다.
 * [thumbnailUrl]은 방 사진 주소(4-4). null이면 보내지 않는다(예전 사진 유지).
 */
fun buildFrontSaveRequest(
    decor: FrontRoomDecor,
    catalog: FrontRoomCatalog,
    defaultBackground: DecorItem?,
    thumbnailUrl: String? = null,
): SaveDecorationsRequest {
    val grid = decor.furniture.map { it.placement }
    val rank = IntArray(grid.size)
    FrontLayout.drawOrder(grid).forEachIndexed { order, index -> rank[index] = minOf(order, MAX_Z) }
    val placed = decor.furniture.mapIndexed { i, f ->
        PlacementRequest(
            itemId = f.item.itemId,
            x = FrontLayout.toServerRatio(f.placement.gridX, catalog.columns),
            y = FrontLayout.toServerRatio(f.placement.gridY, catalog.rows),
            z = rank[i],
            rotation = f.placement.rotation.degrees,
        )
    }
    val kept = decor.kept.map { PlacementRequest(it.item.itemId, it.x, it.y, it.z, it.rotation) }
    return SaveDecorationsRequest(
        backgroundItemId = (decor.background ?: defaultBackground)?.itemId,
        placements = placed + kept,
        thumbnailUrl = thumbnailUrl,
    )
}

private const val MAX_Z = 100
