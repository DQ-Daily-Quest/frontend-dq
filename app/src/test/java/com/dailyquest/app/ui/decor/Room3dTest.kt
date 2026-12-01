package com.dailyquest.app.ui.decor

import com.dailyquest.app.data.avatar.AvatarModelFetcher
import com.dailyquest.app.data.avatar.GlbFormat
import com.dailyquest.app.data.decor.DecorItem
import com.dailyquest.app.data.decor.FrontPlacedFurniture
import com.dailyquest.app.data.decor.FrontPlacement
import com.dailyquest.app.data.decor.FrontRoomCatalog
import com.dailyquest.app.data.decor.Rotation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.atan

/** 3D 방 3단계: 칸 → 3D 위치·방향, 카메라, 모델 목록 맞추기, 그림 없는 GLB. */
class Room3dTest {
    private val catalog = FrontRoomCatalog.parse(File("src/main/assets/" + FrontRoomCatalog.ASSET_PATH).readText())
    private fun placed(id: Long, code: String, x: Int, y: Int, r: Rotation = Rotation.R0) =
        FrontPlacedFurniture(DecorItem(id, code, "DESK", code, null), FrontPlacement(catalog.furniture(code)!!, x, y, r))

    // ---- 위치·방향

    @Test fun `칸 가운데가 3D 바닥 위치가 된다`() {
        val spots = Room3dLayout.spots("room_10x8", listOf(placed(1, "desk_oak", 0, 0), placed(2, "bed_lilac", 7, 5), placed(3, "desk_oak", 3, 5, Rotation.R90)))
        assertEquals("맨 앞은 방", "items/furniture/room_10x8/room_10x8.glb", spots[0].url.substringAfter(".com/"))
        assertEquals(0f to 0f, spots[0].x to spots[0].z)
        // 책상 3×2 시작 (0,0) → 가운데 (1.5, 1) → 3D (1.5, -1)
        assertEquals(1.5f to -1f, spots[1].x to spots[1].z)
        // 침대 3×3 시작 (7,5) → 가운데 (8.5, 6.5) → 3D (8.5, -6.5): 앞·왼쪽 구석
        assertEquals(8.5f to -6.5f, spots[2].x to spots[2].z)
        // 90° 책상은 2×3 → 가운데 (4, 6.5)
        assertEquals(4f to -6.5f, spots[3].x to spots[3].z)
        assertEquals(90, spots[3].rotationDeg)
        assertTrue("가구 GLB 주소는 code 규칙", spots[1].url.endsWith("items/furniture/desk_oak/desk_oak.glb"))
    }

    @Test fun `같은 가구가 여러 개면 이름을 나눠 따로 만든다`() {
        val spots = Room3dLayout.spots("room_10x8", listOf(placed(1, "chair_sage", 0, 0), placed(2, "chair_sage", 1, 0), placed(3, "chair_sage", 2, 0)))
        val chairUrl = spots[1].url
        assertEquals(listOf(chairUrl, "$chairUrl#2", "$chairUrl#3"), spots.drop(1).map { it.key })
        assertEquals(setOf(chairUrl), spots.drop(1).map { it.url }.toSet())
    }

    @Test fun `변환 행렬은 Y축 회전 후 이동`() {
        val m = Room3dLayout.transform(RoomModelSpot("k", "u", 3f, -2f, 90))
        // 열 우선: 앞면 방향(-z, 카메라 쪽)이 90°면 -x(화면 오른쪽 = gridX 작은 쪽)로. 팩 Blender Z축 +90°와 같다.
        fun apply(x: Float, z: Float) = (m[0] * x + m[8] * z + m[12]) to (m[2] * x + m[10] * z + m[14])
        val (fx, fz) = apply(0f, -1f)
        assertEquals(3f - 1f, fx, 1e-5f)
        assertEquals(-2f, fz, 1e-5f)
        assertEquals("이동", 3f to -2f, m[12] to m[14])
        assertEquals("높이는 바닥 그대로", 0f, m[13])
    }

    // ---- 카메라

    @Test fun `카메라는 팩 방 그림과 같다`() {
        assertEquals("초점(px) = 묶음 room.projection.focalPx", 1689.64, Room3dLayout.focalPx, 0.05)
        val p = Room3dLayout.cameraPosition
        val t = Room3dLayout.cameraTarget
        assertEquals(5f, p[0], 1e-4f); assertEquals(5f, t[0], 1e-4f)
        // 24° 내려다봄
        val pitch = Math.toDegrees(atan(((p[1] - t[1]) / abs(p[2] - t[2])).toDouble()))
        assertEquals(24.0, pitch, 0.01)
        assertTrue("카메라는 방 앞쪽(z가 작은 쪽)", p[2] < -8f)
    }

    @Test fun `화면 비율이 달라도 방 가로가 화면 가로에 꽉 찬다`() {
        for (aspect in listOf(1080.0 / 617, 358.0 / 252, 1080.0 / 760)) {
            val mm = Room3dLayout.focalLengthMm(aspect)
            // Filament: 세로 24mm 필름 → 가로 절반 tan = (12 / mm) × 비율 = 540 / focalPx
            assertEquals(540 / Room3dLayout.focalPx, 12 / mm * aspect, 1e-9)
        }
        assertEquals("확대하면 초점이 길어진다", 2 * Room3dLayout.focalLengthMm(1.5), Room3dLayout.focalLengthMm(1.5, zoom = 2.0), 1e-9)
    }

    @Test fun `방이 세로 가운데에 오도록 아래로 옮긴다`() {
        val (x, y) = Room3dLayout.shift(aspect = 358.0 / 252)
        assertEquals(0.0, x, 1e-12)
        assertTrue("아래로(음수)", y < 0)
        // 방 그림 카메라 중심이 위에서 343px(전체 617) → 가운데보다 34.5px 아래. 화면 좌표의 절반을 넣는다.
        assertEquals(-(2 * 34.5 / (1080 / (358.0 / 252))) / 2, y, 1e-12)
        val (px, py) = Room3dLayout.shift(aspect = 1.5, zoom = 1.0, panX = 0.4, panY = -0.2)
        assertEquals(0.2, px, 1e-12)
        assertEquals((-0.2 + Room3dLayout.shift(1.5).second * 2) / 2, py, 1e-12)
        assertEquals("원래 크기면 옮길 수 없다", 0.0 to 0.0, Room3dLayout.maxPan(1.5, 1.0))
        assertTrue(Room3dLayout.maxPan(1.5, 2.0).first > 0)
    }

    // ---- 화면 점 ↔ 3D 점, 가구 고르기 (4단계)

    /** 방 그림과 같은 비율(1080×617)이면 방 그림 픽셀과 같다. */
    private val picture = RoomScreen(1080, 617)

    @Test fun `3D 바닥 점이 묶음 방 그림의 같은 픽셀에 보인다`() {
        // 묶음 assets_manifest.json room.rowsTable: gridY 0 → y 308.65, gridX 0의 x 863.67, 칸당 −64.73px
        val (x0, y0) = Room3dLayout.project(0.0, 0.0, 0.0, picture)!!
        assertEquals(863.67f, x0, 0.05f)
        assertEquals(308.65f, y0, 0.05f)
        val (x1, _) = Room3dLayout.project(1.0, 0.0, 0.0, picture)!!
        assertEquals(-64.73f, x1 - x0, 0.05f)
        // gridY 4 → y 425.52, 칸당 −75.27px
        val (x4, y4) = Room3dLayout.project(0.0, 0.0, -4.0, picture)!!
        assertEquals(916.36f, x4, 0.05f)
        assertEquals(425.52f, y4, 0.05f)
    }

    @Test fun `화면 점의 시선은 그 점에 보이는 3D 점을 지난다`() {
        for (screen in listOf(picture, RoomScreen(1080, 760), RoomScreen(716, 504, zoom = 2.0, panX = 0.3, panY = -0.4))) {
            for ((x, y, z) in listOf(Triple(3.0, 0.0, -2.0), Triple(9.5, 1.7, -7.5), Triple(0.2, 0.5, -0.1))) {
                val (px, py) = Room3dLayout.project(x, y, z, screen)!!
                val r = Room3dLayout.ray(px, py, screen)
                // 시선 위에서 그 점과 가장 가까운 곳까지의 거리
                val t = (x - r.ox) * r.dx + (y - r.oy) * r.dy + (z - r.oz) * r.dz
                val (qx, qy, qz) = r.at(t)
                val miss = kotlin.math.sqrt((qx - x) * (qx - x) + (qy - y) * (qy - y) + (qz - z) * (qz - z))
                assertTrue("$screen ($x,$y,$z) 빗나감 $miss", miss < 1e-3)
            }
        }
    }

    private fun place(code: String, x: Int, y: Int, r: Rotation = Rotation.R0) = FrontPlacement(catalog.furniture(code)!!, x, y, r)

    /** 3D 점을 눌렀을 때 고른 가구. */
    private fun tap(furniture: List<FrontPlacement>, x: Double, y: Double, z: Double, screen: RoomScreen = picture): Int? {
        val (px, py) = Room3dLayout.project(x, y, z, screen)!!
        return Room3dLayout.pick(px, py, screen, furniture)
    }

    @Test fun `누른 곳에 보이는 가구를 고른다`() {
        val room = listOf(place("desk_oak", 0, 0), place("rug_sage", 4, 3), place("chair_sage", 4, 3), place("bookshelf_oak", 6, 0))
        // 책상 윗면 가운데
        assertEquals(0, tap(room, 1.0, 0.85, -0.5))
        // 러그 위 의자(같은 칸)를 누르면 의자
        assertEquals(2, tap(room, 4.5, 0.5, -3.5))
        // 러그만 있는 곳
        assertEquals(1, tap(room, 5.5, 0.03, -4.5))
        // 빈 바닥
        assertEquals(null, tap(room, 8.5, 0.0, -6.5))
        // 확대·이동해도 같다
        val zoomed = RoomScreen(1080, 760, zoom = 2.5, panX = -0.5, panY = 0.6)
        assertEquals(2, tap(room, 4.5, 0.5, -3.5, zoomed))
    }

    @Test fun `앞 가구에 가려진 곳은 앞 가구, 뒤 가구 윗부분은 뒤 가구`() {
        // 뒷줄 책장(높이 1.79) 바로 앞에 의자
        val room = listOf(place("bookshelf_oak", 5, 2), place("chair_sage", 5, 3))
        // 의자 등받이 위쪽: 의자 앞면 쪽에서 보이는 점 → 의자
        assertEquals(1, tap(room, 5.5, 0.9, -3.0))
        // 책장 꼭대기 근처(의자보다 높음) → 책장
        assertEquals(0, tap(room, 5.5, 1.7, -3.0 + 0.01))
    }

    // ---- 끌기 (4-2)

    /** 3D 점 [from]에서 잡아 3D 점 [to]로 끈 화면 위치로 옮겼을 때 시작 칸. */
    private fun drag(furniture: List<FrontPlacement>, from: Triple<Double, Double, Double>, to: Triple<Double, Double, Double>, screen: RoomScreen = picture): Pair<Int, Int>? {
        val (ax, ay) = Room3dLayout.project(from.first, from.second, from.third, screen)!!
        val g = Room3dLayout.grab(ax, ay, screen, furniture) ?: return null
        val (bx, by) = Room3dLayout.project(to.first, to.second, to.third, screen)!!
        return Room3dLayout.dragTo(g, bx, by, screen, furniture[g.index])
    }

    @Test fun `잡은 높이 그대로 끌면 그만큼 칸이 옮겨진다`() {
        val room = listOf(place("desk_oak", 0, 0), place("chair_sage", 4, 3))
        // 의자 앉는 면(높이 0.5)을 잡고 오른쪽(gridX −2 = 3D x −2)·앞(gridY +3 = 3D z −3)으로
        assertEquals(2 to 6, drag(room, Triple(4.5, 0.5, -3.5), Triple(2.5, 0.5, -6.5)))
        // 칸 가운데에서 0.4칸 덜 가도 가장 가까운 칸
        assertEquals(2 to 6, drag(room, Triple(4.5, 0.5, -3.5), Triple(2.9, 0.5, -6.1)))
        // 확대·이동한 화면에서도 같다
        val zoomed = RoomScreen(1080, 760, zoom = 2.0, panX = 0.2, panY = 0.3)
        assertEquals(3 to 4, drag(room, Triple(4.5, 0.5, -3.5), Triple(3.5, 0.5, -4.5), zoomed))
    }

    @Test fun `잡은 곳이 가구 가운데가 아니어도 잡은 점이 손가락을 따라간다`() {
        // 책상(3×2, 높이 1.34) 왼쪽 끝 윗면을 잡고 4칸 왼쪽(3D x +4)으로
        val room = listOf(place("desk_oak", 2, 0))
        assertEquals(6 to 0, drag(room, Triple(4.9, 1.34, -1.0), Triple(8.9, 1.34, -1.0)))
        // 키 큰 책장 꼭대기를 잡고 한 줄 앞으로
        val shelf = listOf(place("bookshelf_oak", 5, 2))
        assertEquals(5 to 3, drag(shelf, Triple(5.5, 1.7, -3.0), Triple(5.5, 1.7, -4.0)))
    }

    @Test fun `방 밖으로 끌면 벽 앞에서 멈춘다`() {
        val room = listOf(place("bed_lilac", 4, 3))
        assertEquals("3×3 침대는 (7, 5)까지", 7 to 5, drag(room, Triple(5.0, 0.6, -4.0), Triple(14.0, 0.6, -12.0)))
        assertEquals(0 to 0, drag(room, Triple(5.0, 0.6, -4.0), Triple(-3.0, 0.6, 3.0)))
    }

    @Test fun `빈 곳을 잡으면 끌 가구가 없다`() {
        assertEquals(null, drag(listOf(place("desk_oak", 0, 0)), Triple(6.5, 0.0, -5.5), Triple(3.5, 0.0, -5.5)))
    }

    @Test fun `가구 높이는 모두 있고 러그는 얇다`() {
        assertTrue(catalog.furniture.all { it.height > 0.4f || it.code == "rug_sage" })
        assertTrue(catalog.furniture("rug_sage")!!.height < 0.1f)
        assertTrue(catalog.furniture("wardrobe_cream")!!.height > 2f)
    }

    // ---- 모델 목록 맞추기

    private class FakeFetcher : AvatarModelFetcher {
        val requested = mutableListOf<String>()
        var fail = emptySet<String>()
        override suspend fun fetch(url: String): Result<ByteArray> {
            requested += url
            return if (url in fail) Result.failure(java.io.IOException("x")) else Result.success(url.toByteArray())
        }
    }

    private val fetcher = FakeFetcher()
    private val created = mutableListOf<String>()
    private val released = mutableListOf<String>()
    private val loader = RoomModelsLoader<String>(
        fetcher = fetcher,
        createModel = { key, bytes -> created += key; "model:$key:${String(bytes)}" },
        releaseModel = { released += it },
    )

    @Test fun `처음에는 모두 만들고 같은 주소는 한 번만 읽는다`() = runBlocking {
        loader.sync(mapOf("room" to "u/room", "chair" to "u/chair", "chair#2" to "u/chair"))
        assertEquals(RoomLoadStatus.Ready, loader.status)
        assertEquals(setOf("room", "chair", "chair#2"), loader.shown.keys)
        assertEquals(2, fetcher.requested.size)
        assertEquals(setOf("u/room", "u/chair"), fetcher.requested.toSet())
        assertEquals(3, created.size)
    }

    @Test fun `가구를 하나 더하면 그것만 만들고 뺀 가구는 돌려준다`() = runBlocking {
        loader.sync(mapOf("room" to "u/room", "chair" to "u/chair"))
        fetcher.requested.clear(); created.clear()
        loader.sync(mapOf("room" to "u/room", "desk" to "u/desk"))
        assertEquals(listOf("u/desk"), fetcher.requested)
        assertEquals(listOf("desk"), created)
        assertEquals(listOf("model:chair:u/chair"), released)
        assertEquals(setOf("room", "desk"), loader.shown.keys)
    }

    @Test fun `받지 못한 모델은 실패로 알리고 다시 하면 그것만 한다`() = runBlocking {
        fetcher.fail = setOf("u/desk")
        loader.sync(mapOf("room" to "u/room", "desk" to "u/desk"))
        assertEquals(RoomLoadStatus.Failed(setOf("desk")), loader.status)
        assertEquals(setOf("room"), loader.shown.keys)
        fetcher.fail = emptySet(); fetcher.requested.clear()
        loader.sync(mapOf("room" to "u/room", "desk" to "u/desk"))
        assertEquals(listOf("u/desk"), fetcher.requested)
        assertEquals(RoomLoadStatus.Ready, loader.status)
    }

    @Test fun `이미 만들어 둔 모델은 파일을 읽지 않는다`() = runBlocking {
        val cached = RoomModelsLoader<String>(
            fetcher = fetcher,
            createModel = { key, _ -> "new:$key" },
            releaseModel = {},
            isReady = { it == "room" },
            reuseModel = { "kept:$it" },
        )
        cached.sync(mapOf("room" to "u/room", "chair" to "u/chair"))
        assertEquals(listOf("u/chair"), fetcher.requested)
        assertEquals("kept:room", cached.shown["room"])
    }

    // ---- 그림 없는 GLB

    @Test fun `방·가구 GLB는 그림이 없고 아바타 GLB는 있다`() {
        val room = File("src/main/assets/bundled/items/furniture/room_10x8/room_10x8.glb").readBytes()
        val desk = File("src/main/assets/bundled/items/furniture/desk_oak/desk_oak.glb").readBytes()
        val avatar = File("src/main/assets/bundled/items/avatar/boy").listFiles { f -> f.name.endsWith(".glb") }!!.first().readBytes()
        assertFalse(GlbFormat.hasImages(room))
        assertFalse(GlbFormat.hasImages(desk))
        assertTrue(GlbFormat.hasImages(avatar))
        assertTrue("GLB가 아니면 기다리는 쪽으로", GlbFormat.hasImages(byteArrayOf(1, 2, 3)))
    }
}
