package com.dailyquest.app.data.decor

import com.dailyquest.app.data.auth.InMemoryTokenStore
import com.dailyquest.app.data.auth.LogoutReason
import com.dailyquest.app.data.auth.SessionManager
import com.dailyquest.app.data.auth.SessionTokens
import com.dailyquest.app.data.auth.TokenPair
import com.dailyquest.app.data.auth.UserProfile
import com.dailyquest.app.data.remote.ApiErrorCode
import com.dailyquest.app.data.remote.ApiException
import com.dailyquest.app.data.remote.ApiResult
import com.dailyquest.app.data.remote.NetworkModule
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.Collections

/** 방 꾸미기 조회·저장을 MockWebServer로 검증한다 (backend api.md 8장 응답 형식, 3D 방 5단계부터 10×8 방만). */
class DecorRepositoryTest {
    private lateinit var server: MockWebServer
    private lateinit var repo: DecorRepository
    private val catalog = FrontRoomCatalog.parse(File("src/main/assets/" + FrontRoomCatalog.ASSET_PATH).readText())

    private val responses = mutableMapOf<String, MockResponse>()
    private val requests: MutableList<RecordedRequest> = Collections.synchronizedList(mutableListOf())

    @Before fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requests += request
                return responses["${request.method} ${request.path}"] ?: MockResponse().setResponseCode(500)
            }
        }
        server.start()
        val tokens = SessionTokens(InMemoryTokenStore(TokenPair("A", "R")))
        val session = SessionManager(tokens, emptyList())
        session.markAuthenticated(UserProfile(12, null, "진영", 100, 0, 0, 0, 0))
        val api = NetworkModule.createApi(
            tokens, { session.expire(LogoutReason.EXPIRED) },
            server.url("/api/v1/").newBuilder().host("127.0.0.1").build().toString(),
        )
        repo = DecorRepository(api)
    }

    @After fun tearDown() = server.shutdown()

    private fun json(body: String, status: Int = 200) =
        MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json").setBody(body)

    private val s3 = "https://dq-uploads-prod.s3.ap-northeast-2.amazonaws.com/items/furniture"
    private fun item(id: Long, code: String?, category: String = "DESK", name: String = code ?: "?") =
        """{"itemId":$id,"name":"$name","category":"$category","imageUrl":"$s3/$code/$code.png","modelUrl":"$s3/$code/$code.glb","code":${code?.let { "\"$it\"" } ?: "null"}}"""

    private val room = item(138, "room_16x16", "FLOOR", "기본 방")
    private fun placement(id: Long, item: String, x: Double, y: Double, rotation: Int = 0, z: Int = 0) =
        """{"placementId":$id,"item":$item,"ownerId":16,"x":$x,"y":$y,"z":$z,"rotation":$rotation}"""

    private fun decorations(background: String?, vararg placements: String) = json(
        """{"roomId":10,"background":${background ?: "null"},"placements":[${placements.joinToString()}],
            "updatedAt":"2026-11-24T03:20:00Z","updatedBy":{"userId":16,"nickname":"test02"}}""",
    )

    private fun error(status: Int, code: String, message: String) =
        json("""{"code":"$code","message":"$message","timestamp":"2026-11-24T00:00:00Z"}""", status)

    private fun <T> ApiResult<T>.ok(): T = (this as ApiResult.Success).value
    private fun ApiResult<*>.err(): ApiException = (this as ApiResult.Failure).error

    // ---- 조회 ----

    @Test fun loadTurnsServerRatiosIntoCells() = runBlocking {
        responses["GET /api/v1/rooms/10/decorations"] = decorations(
            room,
            placement(1, item(142, "desk_oak"), 0.2, 0.375, rotation = 90),
            placement(2, item(150, "rug_sage", "DECO"), 0.4375, 0.1875), // 옛 16칸 값
        )
        val decor = repo.loadFront(10, catalog).ok()

        assertEquals(138L, decor.background?.itemId)
        assertEquals(DecorUser(16, "test02"), decor.updatedBy)
        assertEquals(2, decor.furniture.size)
        val desk = decor.furniture[0]
        assertEquals("desk_oak", desk.placement.spec.code)
        assertEquals(2 to 3, desk.placement.gridX to desk.placement.gridY)
        assertEquals(Rotation.R90, desk.placement.rotation)
        assertFalse("10×8 값은 그대로", desk.moved)
        // 옛 16칸 (0.4375, 0.1875) → 4.375, 1.5 → 가장 가까운 칸 (4, 2)
        assertEquals(4 to 2, decor.furniture[1].placement.let { it.gridX to it.gridY })
        assertTrue(decor.furniture[1].moved)
        assertTrue(decor.kept.isEmpty())
    }

    @Test fun neverSavedRoomHasNoBackground() = runBlocking {
        responses["GET /api/v1/rooms/10/decorations"] = json("""{"roomId":10,"background":null,"placements":[],"updatedAt":null,"updatedBy":null}""")
        val decor = repo.loadFront(10, catalog).ok()
        assertNull(decor.background)
        assertTrue(decor.furniture.isEmpty())
        assertNull(decor.updatedBy)
        assertEquals("room_10x8", decor.roomCode)
    }

    @Test fun placementsTheAppCannotDrawAreKeptNotDropped() = runBlocking {
        responses["GET /api/v1/rooms/10/decorations"] = decorations(
            room,
            placement(1, item(142, "desk_oak"), 0.0, 0.0),
            placement(2, item(900, "new_sofa_2027"), 0.5, 0.5),          // 앱이 모르는 가구
            placement(3, item(143, "chair_sage", "CHAIR"), 0.03125, 0.0),  // 책상과 겹침 → 가까운 빈칸
            placement(4, item(144, "plant_green", "DECO"), 0.5, 0.5, rotation = 45),
        )
        val decor = repo.loadFront(10, catalog).ok()
        assertEquals(listOf(142L, 143L), decor.furniture.map { it.item.itemId })
        assertTrue(decor.furniture[1].moved)
        assertEquals(listOf(900L, 144L), decor.kept.map { it.item.itemId })
        assertTrue(decor.kept[0].reason.contains("모르는 가구"))
        assertEquals(45, decor.kept[1].rotation)
    }

    @Test fun availableSplitsBackgroundFromFurniture() = runBlocking {
        responses["GET /api/v1/rooms/10/decorations/available"] = json(
            """[{"item":$room,"ownerCount":2,"placedCount":0,"owners":[{"userId":16,"nickname":"test02"},{"userId":17,"nickname":"b"}]},
                {"item":${item(142, "desk_oak")},"ownerCount":2,"placedCount":1,"owners":[]},
                {"item":${item(900, "new_sofa_2027", "CHAIR")},"ownerCount":1,"placedCount":0,"owners":[]}]""",
        )
        val choices = repo.available(10, catalog).ok()
        assertEquals(138L, choices.defaultBackground?.itemId)
        assertEquals(listOf(138L), choices.backgrounds.map { it.itemId })
        assertEquals(listOf(142L, 900L), choices.furniture.map { it.item.itemId })
        val desk = choices.furniture[0]
        assertEquals("desk_oak", desk.spec?.code)
        assertEquals(2, desk.ownerCount)
        assertEquals(1, desk.placedCount)
        assertNull("앱이 모르는 가구는 놓을 수 없다", choices.furniture[1].spec)
    }

    // ---- 저장 ----

    private fun placed(id: Long, code: String, x: Int, y: Int, r: Rotation = Rotation.R0) =
        FrontPlacedFurniture(DecorItem(id, code, "DECO", code, "$s3/$code/$code.png"), FrontPlacement(catalog.furniture(code)!!, x, y, r))

    private fun lastBody(): JsonObject = Json.parseToJsonElement(requests.last().body.readUtf8()).jsonObject

    @Test fun saveSendsRatiosRotationDrawOrderAndDefaultBackground() = runBlocking {
        responses["PUT /api/v1/rooms/10/decorations"] = decorations(room)
        val kept = KeptPlacement(DecorItem(900, "새 소파", "CHAIR", "new_sofa_2027", null), 0.5, 0.5, 7, 0, "앱이 모르는 가구")
        val decor = FrontRoomDecor(
            roomId = 10,
            background = null, // 한 번도 저장 안 한 방
            furniture = listOf(placed(143, "chair_sage", 7, 3, Rotation.R270), placed(150, "rug_sage", 6, 2)),
            kept = listOf(kept),
        )
        val defaultRoom = DecorItem(138, "기본 방", "FLOOR", "room_16x16", null)

        repo.saveFront(decor, catalog, defaultRoom).ok()

        assertEquals("PUT", requests.last().method)
        val body = lastBody()
        assertEquals(138L, body["backgroundItemId"]!!.jsonPrimitive.long)
        val p = body["placements"]!!.jsonArray.map { it.jsonObject }
        assertEquals(3, p.size)
        // 의자: (7, 3) → 0.7, 0.375, 270°. 러그보다 나중에 그리므로 z = 1
        assertEquals(143L, p[0]["itemId"]!!.jsonPrimitive.long)
        assertEquals(0.7, p[0]["x"]!!.jsonPrimitive.double, 1e-12)
        assertEquals(0.375, p[0]["y"]!!.jsonPrimitive.double, 0.0)
        assertEquals(270, p[0]["rotation"]!!.jsonPrimitive.int)
        assertEquals(1, p[0]["z"]!!.jsonPrimitive.int)
        // 러그는 먼저 그린다: z = 0
        assertEquals(0, p[1]["z"]!!.jsonPrimitive.int)
        // 앱이 모르는 가구는 받은 값 그대로 다시 보낸다
        assertEquals(900L, p[2]["itemId"]!!.jsonPrimitive.long)
        assertEquals(0.5, p[2]["x"]!!.jsonPrimitive.double, 0.0)
        assertEquals(7, p[2]["z"]!!.jsonPrimitive.int)
    }

    // ---- 방 사진 (API 8.2)

    @Test fun roomPictureUploadsAsRoomThumbnailAndSaveSendsItsAddress() = runBlocking {
        responses["POST /api/v1/uploads?purpose=ROOM_THUMBNAIL"] = json(
            """{"url":"https://s3/rooms/a.jpg","thumbnailUrl":"https://s3/rooms/a_thumb.jpg","mediaType":"IMAGE","width":640,"height":480}""",
            status = 201,
        )
        val url = repo.uploadRoomThumbnail(byteArrayOf(-1, -40, -1)).ok()
        assertEquals("서버가 만든 작은 JPG 주소를 쓴다", "https://s3/rooms/a_thumb.jpg", url)
        val upload = requests.last()
        assertTrue(upload.getHeader("Content-Type")!!.startsWith("multipart/form-data"))
        val body = upload.body.readUtf8()
        assertTrue(body.contains("name=\"file\"; filename=\"room.jpg\""))
        assertTrue(body.contains("Content-Type: image/jpeg"))

        responses["PUT /api/v1/rooms/10/decorations"] = decorations(room)
        repo.saveFront(FrontRoomDecor(10, null, emptyList()), catalog, null, thumbnailUrl = url)
        assertEquals("https://s3/rooms/a_thumb.jpg", lastBody()["thumbnailUrl"]!!.jsonPrimitive.content)
        repo.saveFront(FrontRoomDecor(10, null, emptyList()), catalog, null)
        assertEquals("사진이 없으면 보내지 않는다", null, lastBody()["thumbnailUrl"])
    }

    @Test fun roomPictureFallsBackToOriginalWhenServerMadeNoSmallCopy() = runBlocking {
        responses["POST /api/v1/uploads?purpose=ROOM_THUMBNAIL"] = json("""{"url":"https://s3/rooms/b.jpg","mediaType":"IMAGE"}""", status = 201)
        assertEquals("https://s3/rooms/b.jpg", repo.uploadRoomThumbnail(byteArrayOf(1)).ok())
    }

    @Test fun saveKeepsCurrentBackgroundOverDefault() = runBlocking {
        responses["PUT /api/v1/rooms/10/decorations"] = decorations(room)
        val wall = DecorItem(200, "다른 벽", "WALL", "wall_x", null)
        repo.saveFront(FrontRoomDecor(10, wall, emptyList()), catalog, DecorItem(138, "기본 방", "FLOOR", "room_16x16", null)).ok()
        assertEquals(200L, lastBody()["backgroundItemId"]!!.jsonPrimitive.long)
    }

    @Test fun saveReturnsWhatServerStored() = runBlocking {
        responses["PUT /api/v1/rooms/10/decorations"] = decorations(room, placement(1, item(142, "desk_oak"), 0.7, 0.75))
        val saved = repo.saveFront(FrontRoomDecor(10, null, listOf(placed(142, "desk_oak", 7, 6))), catalog, null).ok()
        assertEquals(138L, saved.background?.itemId)
        assertEquals(7 to 6, saved.furniture.single().placement.let { it.gridX to it.gridY })
    }

    @Test fun everyCellAndDirectionSurvivesSaveAndLoad() {
        // 저장 요청의 x·y·rotation을 그대로 조회 응답으로 돌려받았을 때 같은 칸·방향이 되는지(서버는 소수 4자리로 저장)
        for (x in 0 until 10) for (y in 0 until 8) for (r in Rotation.entries) {
            val f = placed(143, "chair_sage", x, y, r)
            val req = buildFrontSaveRequest(FrontRoomDecor(10, null, listOf(f)), catalog, null).placements.single()
            val stored = { v: Double -> Math.round(v * 10000) / 10000.0 }
            assertEquals(x, FrontLayout.startFromServer(stored(req.x), 10, 1))
            assertEquals(y, FrontLayout.startFromServer(stored(req.y), 8, 1))
            assertEquals(r, Rotation.fromDegrees(req.rotation))
        }
    }

    // ---- 개인 방 (docs/personal-room.md, 백엔드에 제안한 모양) ----

    @Test fun myRoomLoadsWithoutRoomIdAndSavesToMyAddress() = runBlocking {
        // 개인 방 응답에는 roomId가 없다
        responses["GET /api/v1/users/me/decorations"] = json(
            """{"background":null,"placements":[${placement(1, item(142, "desk_oak"), 0.2, 0.25)}],"updatedAt":null,"updatedBy":null,"thumbnailUrl":null}""",
        )
        val mine = repo.loadMine(catalog).ok()
        assertNull("한 번도 저장 안 한 내 방", mine.background)
        assertEquals("room_10x8", mine.roomCode)
        assertEquals(2 to 2, mine.furniture.single().placement.let { it.gridX to it.gridY })

        responses["PUT /api/v1/users/me/decorations"] = json("""{"background":$room,"placements":[]}""")
        val defaultRoom = DecorItem(138, "기본 방", "FLOOR", "room_16x16", null)
        repo.saveMine(mine, catalog, defaultRoom, thumbnailUrl = "https://s3/rooms/me_thumb.jpg").ok()
        assertEquals("PUT", requests.last().method)
        assertEquals("/api/v1/users/me/decorations", requests.last().path)
        val body = lastBody()
        assertEquals(138L, body["backgroundItemId"]!!.jsonPrimitive.long)
        assertEquals(0.2, body["placements"]!!.jsonArray.single().jsonObject["x"]!!.jsonPrimitive.double, 1e-12)
        assertEquals("https://s3/rooms/me_thumb.jpg", body["thumbnailUrl"]!!.jsonPrimitive.content)
    }

    @Test fun myRoomReadsTheRealServerShape() = runBlocking {
        // 실서버 v0.19(8.4) 응답 그대로: roomId 없이 userId, 저장한 적 없으면 모두 null
        responses["GET /api/v1/users/me/decorations"] = json(
            """{"userId":45,"background":null,"placements":[],"thumbnailUrl":null,"updatedAt":null,"updatedBy":null}""",
        )
        val empty = repo.loadMine(catalog).ok()
        assertNull(empty.background)
        assertTrue(empty.furniture.isEmpty())
        assertEquals("room_10x8", empty.roomCode)

        // 개수 초과·안 가진 가구는 ITEM_NOT_OWNED(403), 메시지에 가구 이름
        val msg = "테스트 러그을(를) 보유하고 있지 않습니다."
        responses["PUT /api/v1/users/me/decorations"] = error(403, ApiErrorCode.ITEM_NOT_OWNED, msg)
        assertEquals(msg, DecorErrorMessages.forApi(repo.saveMine(empty, catalog, null).err()))
    }

    @Test fun myAvailableAndOtherUsersRoom() = runBlocking {
        responses["GET /api/v1/users/me/decorations/available"] = json(
            """[{"item":$room,"ownerCount":1},{"item":${item(142, "desk_oak")},"ownerCount":2}]""",
        )
        val choices = repo.availableMine(catalog).ok()
        assertEquals(138L, choices.defaultBackground?.itemId)
        assertEquals("내가 가진 개수", 2, choices.furniture.single().ownerCount)

        responses["GET /api/v1/users/45/decorations"] = json("""{"background":$room,"placements":[${placement(1, item(143, "chair_sage", "CHAIR"), 0.9, 0.875)}]}""")
        val theirs = repo.loadUser(45, catalog).ok()
        assertEquals(9 to 7, theirs.furniture.single().placement.let { it.gridX to it.gridY })

        responses["GET /api/v1/users/99/decorations"] = error(404, ApiErrorCode.USER_NOT_FOUND, "no user")
        assertEquals("사용자를 찾을 수 없어요. 탈퇴했을 수 있어요.", DecorErrorMessages.forApi(repo.loadUser(99, catalog).err()))
    }

    // ---- 오류 ----

    @Test fun tooManyCopiesShowsServerMessageWithItemName() = runBlocking {
        val msg = "오크 서랍 책상은(는) 멤버 보유 수(1)를 넘겨 배치할 수 없습니다."
        responses["PUT /api/v1/rooms/10/decorations"] = error(403, ApiErrorCode.ITEM_NOT_OWNED_IN_ROOM, msg)
        val e = repo.saveFront(FrontRoomDecor(10, null, listOf(placed(142, "desk_oak", 0, 0), placed(142, "desk_oak", 3, 3))), catalog, null).err()
        assertEquals(ApiErrorCode.ITEM_NOT_OWNED_IN_ROOM, e.httpCode)
        assertEquals(msg, DecorErrorMessages.forApi(e))
        // 서버 문구는 한국어로만 오므로 영어 화면에서는 앱 문구를 쓴다.
        assertEquals("방 멤버가 가진 개수보다 많이 놓을 수 없어요.", DecorErrorMessages.forApi(e, language = "en"))
        val mine = ApiException.Http(403, ApiErrorCode.ITEM_NOT_OWNED, "테스트 러그을(를) 보유하고 있지 않습니다.", "")
        assertEquals("가지고 있지 않은 가구가 있어요. 그 가구를 빼고 다시 저장해 주세요.", DecorErrorMessages.forApi(mine, language = "en"))
    }

    @Test fun otherErrorsHaveFriendlyMessages() = runBlocking {
        responses["GET /api/v1/rooms/10/decorations"] = error(403, ApiErrorCode.FORBIDDEN, "forbidden")
        assertEquals("이 방의 멤버만 꾸밀 수 있어요.", DecorErrorMessages.forApi(repo.loadFront(10, catalog).err()))

        responses["GET /api/v1/rooms/10/decorations"] = error(404, ApiErrorCode.ROOM_NOT_FOUND, "no room")
        assertEquals("방을 찾을 수 없어요. 삭제되었을 수 있어요.", DecorErrorMessages.forApi(repo.loadFront(10, catalog).err()))

        responses["PUT /api/v1/rooms/10/decorations"] = error(404, ApiErrorCode.ITEM_NOT_FOUND, "no item")
        val e = repo.saveFront(FrontRoomDecor(10, null, emptyList()), catalog, null).err()
        assertTrue(DecorErrorMessages.forApi(e).contains("판매가 끝난 가구"))
    }

    @Test fun networkFailureIsReportedNotThrown() = runBlocking {
        server.shutdown()
        val e = repo.loadFront(10, catalog).err()
        assertTrue(e is ApiException.Network)
    }
}
