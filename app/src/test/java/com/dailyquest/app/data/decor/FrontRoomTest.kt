package com.dailyquest.app.data.decor

import com.dailyquest.app.data.assets.AppThumbs
import com.dailyquest.app.data.assets.BundledAssets
import com.dailyquest.app.data.remote.dto.DecorItemDto
import com.dailyquest.app.data.remote.dto.DecorationsDto
import com.dailyquest.app.data.remote.dto.PlacementDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 3D 방 2단계: 새 방(10×8) 정보, 서버 배치 → 10×8 칸(옛 16칸 값 포함), 저장, 기본 방 → 새 방. */
class FrontRoomTest {
    private val catalog = FrontRoomCatalog.parse(File("src/main/assets/" + FrontRoomCatalog.ASSET_PATH).readText())
    private val bg = DecorItemDto(1, "기본 방", "FLOOR", code = "room_16x16")

    private fun item(id: Long, code: String?) = DecorItemDto(id, code ?: "?", "DESK", code = code)
    private fun placed(id: Long, code: String?, x: Double, y: Double, rotation: Int = 0, z: Int = 0) =
        PlacementDto(id, item(id, code), ownerId = 7, x = x, y = y, z = z, rotation = rotation)
    private fun decor(vararg p: PlacementDto) = DecorationsDto(9, bg, p.toList())

    // ---- 돌리기 (4-3)

    private fun at(code: String, x: Int, y: Int, r: Rotation = Rotation.R0) = FrontPlacement(catalog.furniture(code)!!, x, y, r)

    @Test fun `돌리면 90도씩 돌고 가운데를 지킨다`() {
        // 1×1은 그 자리에서
        assertEquals(at("chair_sage", 3, 4, Rotation.R90), FrontLayout.rotate(catalog, at("chair_sage", 3, 4)))
        // 2×1 (3,4) 가운데 (4, 4.5) → 1×2 가운데 (4, 5) 쪽: 시작 (4 − 0.5 → 4, 4.5 − 1 → 4)
        assertEquals(at("bookshelf_oak", 4, 4, Rotation.R90), FrontLayout.rotate(catalog, at("bookshelf_oak", 3, 4)))
        // 계속 돌려도 0°·180°는 같은 칸, 90°·270°는 같은 칸(가구가 걸어가지 않음)
        var p = at("bookshelf_oak", 3, 4)
        val seen = (1..8).map { p = FrontLayout.rotate(catalog, p); p }
        assertEquals(listOf(90, 180, 270, 0, 90, 180, 270, 0), seen.map { it.rotation.degrees })
        assertEquals(setOf(4 to 4, 3 to 4), seen.map { it.gridX to it.gridY }.toSet())
        assertEquals(at("bookshelf_oak", 3, 4), seen.last())
    }

    @Test fun `오른쪽으로 돌리면 반대 방향, 왼쪽·오른쪽을 섞어도 두 자리만 오간다`() {
        // 0° → 오른쪽(시계) = 270°, 왼쪽(반시계) = 90°. 같은 1×2라 같은 칸.
        assertEquals(at("bookshelf_oak", 4, 4, Rotation.R270), FrontLayout.rotate(catalog, at("bookshelf_oak", 3, 4), clockwise = true))
        assertEquals(at("bookshelf_oak", 4, 4, Rotation.R90), FrontLayout.rotate(catalog, at("bookshelf_oak", 3, 4), clockwise = false))
        // 왼쪽 → 오른쪽이면 제자리
        val back = FrontLayout.rotate(catalog, FrontLayout.rotate(catalog, at("bookshelf_oak", 3, 4)), clockwise = true)
        assertEquals(at("bookshelf_oak", 3, 4), back)
        var p = at("bookshelf_oak", 3, 4)
        val seen = listOf(true, true, false, true, false, false, false, true).map { cw -> p = FrontLayout.rotate(catalog, p, cw); p }
        assertEquals(setOf(4 to 4, 3 to 4), seen.map { it.gridX to it.gridY }.toSet())
    }

    @Test fun `벽에 붙은 가구를 돌리면 방 안으로 들어온다`() {
        // 맨 앞줄(gridY 7) 2×1 → 1×2는 7~8줄이 되므로 6~7줄로
        assertEquals(at("bookshelf_oak", 4, 6, Rotation.R90), FrontLayout.rotate(catalog, at("bookshelf_oak", 3, 7)))
        // 맨 왼쪽(gridX 9) 1×2(90°) → 2×1(180°)은 9~10칸이 되므로 8~9칸으로
        assertEquals(at("bookshelf_oak", 8, 3, Rotation.R180), FrontLayout.rotate(catalog, at("bookshelf_oak", 9, 3, Rotation.R90)))
    }

    // ---- 정보 파일

    @Test fun `앱에 넣은 10x8 정보 파일을 읽는다`() {
        assertEquals("room_10x8", catalog.code)
        assertEquals(10, catalog.columns)
        assertEquals(8, catalog.rows)
        assertEquals(50, catalog.furniture.size)
        // 가구 크기 조정(v2) 뒤 차지 칸: 커진 GLB의 바닥 크기를 모두 덮는다(GLB 검사는 FurnitureGlbSizeTest)
        val sizes = catalog.furniture.groupingBy { it.gridWidth to it.gridDepth }.eachCount()
        assertEquals(
            mapOf((1 to 1) to 13, (1 to 2) to 1, (2 to 1) to 5, (2 to 2) to 10, (3 to 1) to 2, (3 to 2) to 17, (3 to 3) to 2),
            sizes,
        )
        assertEquals("소파·책상·옷장 3×2", setOf(3 to 2), listOf("sofa_oat", "desk_oak", "wardrobe_cream").map { catalog.furniture(it)!!.size(Rotation.R0) }.toSet())
        assertEquals("침대 3×3", 3 to 3, catalog.furniture("bed_lilac")!!.size(Rotation.R0))
        val rug = catalog.furniture("rug_sage")!!
        assertEquals(PlacementLayer.FLOOR_DECOR, rug.layer)
        assertFalse(rug.blocksPlacement)
        assertEquals("90°면 가로·세로가 바뀐다", 1 to 2, catalog.furniture("bookshelf_oak")!!.size(Rotation.R90))
    }

    @Test fun `정보 파일 형식이 틀리면 거부한다`() {
        val room = """"room":{"code":"r","columns":10,"rows":8}"""
        fun parse(furniture: String, version: Int = 1) =
            FrontRoomCatalog.parse("""{"schemaVersion":$version,$room,"furniture":[$furniture]}""")
        val ok = """{"code":"a","gridWidth":1,"gridDepth":1,"layer":"furniture","blocksPlacement":true}"""
        assertEquals(1, parse(ok).furniture.size)
        assertThrows(IllegalArgumentException::class.java) { parse(ok, version = 2) }
        assertThrows(IllegalArgumentException::class.java) { parse("$ok,$ok") }
        assertThrows(IllegalArgumentException::class.java) { parse(ok.replace("\"furniture\"", "\"wall\"")) }
        assertThrows(IllegalArgumentException::class.java) { parse(ok.replace("\"gridWidth\":1", "\"gridWidth\":0")) }
        assertThrows("세로 8칸보다 크다", IllegalArgumentException::class.java) { parse(ok.replace("\"gridWidth\":1", "\"gridWidth\":9")) }
    }

    // ---- 서버 비율 → 칸

    @Test fun `10x8에서 저장한 값은 그대로, 옛 16칸 값은 가장 가까운 칸`() {
        for (i in 0 until 10) assertEquals(i, FrontLayout.startFromServer(FrontLayout.toServerRatio(i, 10), 10, 1))
        for (i in 0 until 8) assertEquals(i, FrontLayout.startFromServer(FrontLayout.toServerRatio(i, 8), 8, 1))
        assertEquals("3/16 = 0.1875 → 1.875 → 2", 2, FrontLayout.startFromServer(0.1875, 10, 1))
        assertEquals("8/16 = 0.5 → 5", 5, FrontLayout.startFromServer(0.5, 10, 1))
        assertEquals("15/16 → 9.375 → 9", 9, FrontLayout.startFromServer(0.9375, 10, 1))
        assertEquals("2칸 가구는 방 안으로(최대 8)", 8, FrontLayout.startFromServer(0.9375, 10, 2))
        assertEquals("방 밖 값도 안으로", 0, FrontLayout.startFromServer(-0.3, 10, 1))
        assertNull(FrontLayout.startFromServer(Double.NaN, 10, 1))
        assertNull("방보다 큰 가구", FrontLayout.startFromServer(0.0, 1, 2))
    }

    @Test fun `10x8 배치는 그대로 읽고 옮겼다고 표시하지 않는다`() {
        val d = decor(placed(1, "bookshelf_oak", 0.3, 0.25), placed(2, "chair_sage", 0.9, 0.875, rotation = 270)).toFrontRoomDecor(catalog)
        assertEquals(listOf(3 to 2, 9 to 7), d.furniture.map { it.placement.gridX to it.placement.gridY })
        assertEquals(Rotation.R270, d.furniture[1].placement.rotation)
        assertTrue(d.furniture.none { it.moved })
        assertTrue(d.kept.isEmpty())
        assertEquals("room_10x8", d.roomCode)
    }

    @Test fun `옛 16칸 배치는 가장 가까운 칸으로 옮긴다`() {
        // 16칸: 책장(2×1) 시작 (14, 3), 의자 (4, 12)
        val d = decor(placed(1, "bookshelf_oak", 14 / 16.0, 3 / 16.0), placed(2, "chair_sage", 4 / 16.0, 12 / 16.0)).toFrontRoomDecor(catalog)
        assertEquals("책장: x 8.75→9지만 2칸이라 8, y 1.5→2", 8 to 2, d.furniture[0].placement.let { it.gridX to it.gridY })
        assertEquals("의자: x 2.5→3(반올림), y 6", 3 to 6, d.furniture[1].placement.let { it.gridX to it.gridY })
        assertTrue(d.furniture.all { it.moved })
    }

    @Test fun `겹치면 앞 가구는 그대로, 뒤 가구는 가장 가까운 빈칸으로`() {
        // 16칸에서는 이웃이었지만 10칸으로 줄이면 같은 칸이 되는 두 의자
        val d = decor(placed(1, "chair_sage", 6 / 16.0, 6 / 16.0), placed(2, "chair_sage", 7 / 16.0, 6 / 16.0)).toFrontRoomDecor(catalog)
        val (a, b) = d.furniture.map { it.placement }
        assertEquals("x 3.75→4, y 3", 4 to 3, a.gridX to a.gridY)
        assertTrue("빈칸으로 옮긴 가구", d.furniture[1].moved)
        assertTrue("겹치지 않는다", a.cells.intersect(b.cells).isEmpty())
        assertEquals("바로 옆 칸", 1, kotlin.math.abs(a.gridX - b.gridX) + kotlin.math.abs(a.gridY - b.gridY))
        assertTrue(FrontLayout.problems(catalog, listOf(a, b)).isEmpty())
    }

    @Test fun `러그는 겹쳐도 그대로 둔다`() {
        val d = decor(placed(1, "rug_sage", 0.4, 0.375), placed(2, "chair_sage", 0.4, 0.375)).toFrontRoomDecor(catalog)
        assertEquals(listOf(4 to 3, 4 to 3), d.furniture.map { it.placement.gridX to it.placement.gridY })
        assertTrue(d.furniture.none { it.moved })
    }

    @Test fun `그릴 수 없는 배치는 받은 값 그대로 남긴다`() {
        val full = (0 until 10).flatMap { x -> (0 until 8).map { y -> placed(100L + x * 8 + y, "chair_sage", x / 10.0, y / 8.0) } }
        val d = decor(
            *full.toTypedArray(),
            placed(1, "new_sofa", 0.1, 0.1),
            placed(2, "bookshelf_oak", 0.2, 0.25, rotation = 45),
            placed(3, "bookshelf_oak", Double.NaN, 0.25),
            placed(4, "lamp_x", 0.5, 0.5, z = 3),
            placed(5, "floor_lamp", 0.5, 0.5),
        ).toFrontRoomDecor(catalog)
        assertEquals(80, d.furniture.size)
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), d.kept.map { it.item.itemId })
        assertEquals("빈자리가 없음", d.kept.last().reason)
        assertEquals("받은 값 그대로", 0.5 to 3, d.kept[3].let { it.x to it.z })
    }

    // ---- 저장

    @Test fun `저장한 값을 다시 읽으면 같은 자리이고 옮김 표시가 없다`() {
        val old = decor(
            placed(1, "bookshelf_oak", 14 / 16.0, 3 / 16.0, rotation = 90),
            placed(2, "chair_sage", 6 / 16.0, 6 / 16.0),
            placed(3, "chair_sage", 7 / 16.0, 6 / 16.0),
            placed(4, "rug_sage", 0.0, 0.0),
            placed(5, "new_sofa", 0.3, 0.3, z = 5, rotation = 90),
        ).toFrontRoomDecor(catalog)
        val req = buildFrontSaveRequest(old, catalog, defaultBackground = null)
        assertEquals("배경은 서버 기본 방 번호 그대로", 1L, req.backgroundItemId)
        assertEquals(5, req.placements.size)
        assertEquals("남긴 배치는 받은 값 그대로", listOf(5L to 0.3), req.placements.filter { it.itemId == 5L }.map { it.itemId to it.x })
        assertEquals("러그가 맨 먼저(z=0)", 0, req.placements.first { it.itemId == 4L }.z)
        req.placements.filter { it.itemId != 5L }.forEach { p ->
            assertEquals(0.0, (p.x * 10) - Math.round(p.x * 10), 1e-9)
            assertEquals(0.0, (p.y * 8) - Math.round(p.y * 8), 1e-9)
        }

        val again = DecorationsDto(9, bg, req.placements.mapIndexed { i, p ->
            val code = old.furniture.firstOrNull { it.item.itemId == p.itemId }?.item?.code ?: "new_sofa"
            PlacementDto(i.toLong(), item(p.itemId, code), 7, p.x, p.y, p.z, p.rotation)
        }).toFrontRoomDecor(catalog)
        assertEquals(old.furniture.map { it.placement }, again.furniture.map { it.placement })
        assertTrue(again.furniture.none { it.moved })
        assertEquals(1, again.kept.size)
    }

    @Test fun `한 번도 저장하지 않은 방은 기본 방 번호로 저장`() {
        val d = DecorationsDto(9, null, emptyList()).toFrontRoomDecor(catalog)
        assertEquals("room_10x8", d.roomCode)
        assertEquals(1L, buildFrontSaveRequest(d, catalog, defaultBackground = DecorItem(1, "기본 방", "FLOOR", "room_16x16", null)).backgroundItemId)
    }

    @Test fun `방 사진 주소는 있을 때만 보낸다`() {
        val d = FrontRoomDecor(9, null, emptyList())
        val json = com.dailyquest.app.data.remote.NetworkModule.json
        val without = json.encodeToString(com.dailyquest.app.data.remote.dto.SaveDecorationsRequest.serializer(), buildFrontSaveRequest(d, catalog, null))
        assertFalse("없으면 빠져야 예전 사진이 남는다(null을 보내면 서버가 지움)", without.contains("thumbnailUrl"))
        val with = json.encodeToString(
            com.dailyquest.app.data.remote.dto.SaveDecorationsRequest.serializer(),
            buildFrontSaveRequest(d, catalog, null, thumbnailUrl = "https://s3/rooms/a_thumb.jpg"),
        )
        assertTrue(with.contains("\"thumbnailUrl\":\"https://s3/rooms/a_thumb.jpg\""))
    }

    // ---- 빈자리

    @Test fun `새 가구는 방 가운데에서 가까운 빈자리`() {
        val shelf = catalog.furniture("bookshelf_oak")!!
        val first = FrontLayout.findFreeSpot(catalog, emptyList(), shelf)!!
        assertEquals(4 to 3, first.gridX to first.gridY)
        val second = FrontLayout.findFreeSpot(catalog, listOf(first), shelf)!!
        assertTrue(first.cells.intersect(second.cells).isEmpty())
        assertTrue(FrontLayout.fitsInRoom(catalog, second))
    }

    @Test fun `빈자리가 없으면 null, 러그는 가구 위에도 놓인다`() {
        val chair = catalog.furniture("chair_sage")!!
        val full = buildList { for (y in 0 until 8) for (x in 0 until 10) add(FrontPlacement(chair, x, y, Rotation.R0)) }
        assertNull(FrontLayout.findFreeSpot(catalog, full, chair))
        val bed = FrontLayout.findFreeSpot(catalog, full.drop(1), catalog.furniture("bed_lilac")!!)
        assertNull("1칸 비어도 3×3 침대는 못 놓음", bed)
        val rug = FrontLayout.findFreeSpot(catalog, full, catalog.furniture("rug_sage")!!)
        assertTrue("러그는 겹쳐도 됨", rug != null && FrontLayout.fitsInRoom(catalog, rug))
        // 빈 1칸이 있으면 의자는 들어간다
        assertEquals(0 to 0, FrontLayout.findFreeSpot(catalog, full.drop(1), chair)!!.let { it.gridX to it.gridY })
    }

    @Test fun `방 밖과 겹침을 찾는다`() {
        val chair = catalog.furniture("chair_sage")!!
        val shelf = catalog.furniture("bookshelf_oak")!!
        val list = listOf(
            FrontPlacement(shelf, 9, 0, Rotation.R0),
            FrontPlacement(chair, 0, 0, Rotation.R0),
            FrontPlacement(chair, 0, 0, Rotation.R0),
            FrontPlacement(shelf, 0, 6, Rotation.R90),
        )
        assertEquals(setOf(0, 1, 2), FrontLayout.problems(catalog, list))
    }

    // ---- 기본 방 → 새 방

    @Test fun `서버 기본 방이나 빈 배경은 새 방을 그린다`() {
        assertEquals("room_10x8", FrontRoom.drawCode(null))
        assertEquals("room_10x8", FrontRoom.drawCode("room_16x16"))
        assertEquals("room_10x8", FrontRoom.drawCode("room_10x8"))
        assertEquals("다른 방은 그대로", "room_pink", FrontRoom.drawCode("room_pink"))
        assertEquals(BundledAssets.S3_HOST + "items/furniture/room_10x8/room_10x8.glb", FrontRoom.modelUrl("room_10x8"))
    }

    @Test fun `상점 기본 방 그림은 새 방 썸네일`() {
        val s3 = BundledAssets.S3_HOST + "items/furniture"
        assertEquals("$s3/room_10x8/room_10x8_thumb.png", AppThumbs.urlFor(null, "$s3/room_16x16/room_16x16.png"))
        assertEquals("$s3/room_10x8/room_10x8_thumb.png", AppThumbs.urlFor("$s3/room_16x16/room_16x16.glb", null))
        assertEquals("가구는 그대로", "$s3/desk_oak/desk_oak_thumb.png", AppThumbs.urlFor(null, "$s3/desk_oak/desk_oak.png"))
        assertTrue("앱 안에 새 방 썸네일이 있다", File("src/main/assets/bundled/items/furniture/room_10x8/room_10x8_thumb.png").length() > 1000)
        assertTrue("앱 안에 새 방 3D 파일이 있다", File("src/main/assets/bundled/items/furniture/room_10x8/room_10x8.glb").length() > 1000)
    }
}
