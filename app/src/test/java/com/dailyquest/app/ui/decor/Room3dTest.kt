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
        val spots = Room3dLayout.spots("room_10x8", listOf(placed(1, "desk_oak", 0, 0), placed(2, "bed_lilac", 8, 6), placed(3, "desk_oak", 3, 5, Rotation.R90)))
        assertEquals("맨 앞은 방", "items/furniture/room_10x8/room_10x8.glb", spots[0].url.substringAfter(".com/"))
        assertEquals(0f to 0f, spots[0].x to spots[0].z)
        // 책상 2×1 시작 (0,0) → 가운데 (1, 0.5) → 3D (1, -0.5)
        assertEquals(1f to -0.5f, spots[1].x to spots[1].z)
        // 침대 2×2 시작 (8,6) → 가운데 (9, 7) → 3D (9, -7): 앞·왼쪽 구석
        assertEquals(9f to -7f, spots[2].x to spots[2].z)
        // 90° 책상은 1×2 → 가운데 (3.5, 6)
        assertEquals(3.5f to -6f, spots[3].x to spots[3].z)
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
