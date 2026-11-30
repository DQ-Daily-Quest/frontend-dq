package com.dailyquest.app.data.decor

import android.content.Context
import com.dailyquest.app.data.assets.BundledAssets
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

/**
 * 새 정면 방(10×8칸) 정보 (3D 방 2단계).
 *
 * 에셋 팩 `DailyQuest_RoomFront_10x8_Pack`의 `assets_manifest.json`에서 칸 수와 가구가 차지하는 칸만 골라
 * `assets/decor/room10x8_catalog.json`으로 넣어 두었다. 가구 높이는 4단계에서 GLB 경계를 재어 더했다. 3D로 그리므로 2D 그림 정보(기준점 등)는 없다.
 * 서버 아이템과는 `code`로 연결한다. 가구 50개의 차지 칸은 옛 16칸 방과 같다.
 *
 * 칸 좌표: (0, 0)부터 가로 [columns] × 세로 [rows]. gridY = 0이 뒷벽 쪽이다.
 */
class FrontRoomCatalog(val code: String, val columns: Int, val rows: Int, furniture: List<FrontFurnitureSpec>) {
    private val byCode: Map<String, FrontFurnitureSpec> = furniture.associateBy { it.code }

    val furniture: Collection<FrontFurnitureSpec> get() = byCode.values

    /** 서버 아이템의 `code`로 찾는다. 앱이 모르는 가구면 null. */
    fun furniture(code: String?): FrontFurnitureSpec? = code?.let(byCode::get)

    companion object {
        const val ASSET_PATH = "decor/room10x8_catalog.json"

        private val json = Json { ignoreUnknownKeys = true }

        /** 형식이 틀리면 [IllegalArgumentException]. */
        fun parse(text: String): FrontRoomCatalog {
            val file = json.decodeFromString<FrontCatalogFile>(text)
            require(file.schemaVersion == 1) { "모르는 배치 정보 형식: ${file.schemaVersion}" }
            val room = file.room
            require(room.columns > 0 && room.rows > 0) { "방 크기가 잘못됨: ${room.code}" }
            val furniture = file.furniture.map { it.toSpec(room.columns, room.rows) }
            require(furniture.map { it.code }.toSet().size == furniture.size) { "같은 가구가 두 번 있음" }
            return FrontRoomCatalog(room.code, room.columns, room.rows, furniture)
        }
    }
}

/** 앱 전체에서 한 번만 읽는다. */
object FrontRoomCatalogs {
    @Volatile private var cached: FrontRoomCatalog? = null

    fun load(context: Context): FrontRoomCatalog = cached ?: synchronized(this) {
        cached ?: context.applicationContext.assets.open(FrontRoomCatalog.ASSET_PATH)
            .bufferedReader().use { FrontRoomCatalog.parse(it.readText()) }
            .also { cached = it }
    }
}

/** 가구 하나가 차지하는 칸. 0°일 때 가로 [gridWidth] × 세로 [gridDepth]. */
data class FrontFurnitureSpec(
    val code: String,
    val gridWidth: Int,
    val gridDepth: Int,
    val layer: PlacementLayer,
    /** false면 다른 가구와 칸이 겹쳐도 된다(러그). */
    val blocksPlacement: Boolean,
    /** 3D 모델 높이(칸 단위, 바닥에서 꼭대기까지). 3D 방에서 누른 가구를 찾을 때 쓴다. GLB 경계에서 재어 넣었다. */
    val height: Float = 1f,
) {
    /** [rotation] 방향에서 (가로, 세로) 칸 수. 90°·270°에서는 바뀐다. */
    fun size(rotation: Rotation): Pair<Int, Int> =
        if (rotation == Rotation.R90 || rotation == Rotation.R270) gridDepth to gridWidth else gridWidth to gridDepth
}

/** 방에 놓인 가구 하나. 위치는 차지한 칸들 중 시작 칸(가장 작은 x, y). */
data class FrontPlacement(val spec: FrontFurnitureSpec, val gridX: Int, val gridY: Int, val rotation: Rotation) {
    val width: Int get() = spec.size(rotation).first
    val depth: Int get() = spec.size(rotation).second

    val cells: Set<Cell>
        get() = buildSet { for (x in gridX until gridX + width) for (y in gridY until gridY + depth) add(Cell(x, y)) }

    /** 차지한 칸들의 가운데 (칸 좌표, 소수). 3D 모델은 여기에 놓는다. */
    val centerX: Float get() = gridX + width / 2f
    val centerY: Float get() = gridY + depth / 2f
}

/** 10×8 방 안 가구 위치 계산. 화면 없이 숫자만 다룬다. */
object FrontLayout {

    fun fitsInRoom(room: FrontRoomCatalog, p: FrontPlacement): Boolean =
        p.gridX >= 0 && p.gridY >= 0 && p.gridX + p.width <= room.columns && p.gridY + p.depth <= room.rows

    /** 놓을 수 없는 가구(목록 순번): 방 밖이거나 다른 가구와 칸이 겹침. 러그는 겹침 검사에서 빠진다. */
    fun problems(room: FrontRoomCatalog, placements: List<FrontPlacement>): Set<Int> {
        val result = mutableSetOf<Int>()
        val owner = HashMap<Cell, Int>()
        placements.forEachIndexed { i, p ->
            if (!fitsInRoom(room, p)) result += i
            if (!p.spec.blocksPlacement) return@forEachIndexed
            p.cells.forEach { c ->
                val other = owner.putIfAbsent(c, i)
                if (other != null && other != i) {
                    result += i
                    result += other
                }
            }
        }
        return result
    }

    /**
     * 그리는(저장하는) 순서(목록 순번). 러그 먼저, 그다음 뒷줄(가운데 Y가 작은 것)부터. 같으면 목록 순서.
     * 3D는 깊이를 알아서 처리하지만, 서버 z에 같은 순서를 적어 두기 위해 쓴다.
     */
    fun drawOrder(placements: List<FrontPlacement>): List<Int> =
        placements.indices.sortedWith(
            compareBy<Int> { if (placements[it].spec.layer == PlacementLayer.FLOOR_DECOR) 0 else 1 }
                .thenBy { placements[it].centerY },
        )

    /**
     * [taken] 칸을 피해 ([wantX], [wantY]) 시작 칸에서 가장 가까운 빈자리. [rotation]을 먼저 보고, 안 되면 다른 방향도 본다.
     * 러그처럼 겹쳐도 되는 가구는 방 안에만 들어가면 된다. 자리가 없으면 null.
     */
    fun nearestFreeSpot(
        room: FrontRoomCatalog, taken: Set<Cell>, spec: FrontFurnitureSpec,
        wantX: Float, wantY: Float, rotation: Rotation = Rotation.R0,
    ): FrontPlacement? {
        val rotations = listOf(rotation) + Rotation.entries.filter { it != rotation }
        for (r in rotations) {
            val (w, d) = spec.size(r)
            if (w > room.columns || d > room.rows) continue
            val starts = buildList { for (y in 0..room.rows - d) for (x in 0..room.columns - w) add(Cell(x, y)) }
            val best = starts
                .map { FrontPlacement(spec, it.x, it.y, r) }
                .filter { !spec.blocksPlacement || it.cells.none(taken::contains) }
                .minWithOrNull(compareBy<FrontPlacement> { (it.gridX - wantX).sq() + (it.gridY - wantY).sq() }.thenBy { it.gridY }.thenBy { it.gridX })
            if (best != null) return best
        }
        return null
    }

    /**
     * 90도 돌린 자리(4단계 4-3). [clockwise]는 위에서 내려다볼 때 시계 방향("오른쪽으로 돌리기" ↻, 각도 −90),
     * 아니면 반시계 방향("왼쪽으로 돌리기" ↺, 각도 +90). 0°일 때 앞면이 카메라를 보고, +90°면 화면 오른쪽을 본다. 차지한 칸들의 가운데를 되도록 그대로 두고, 방 밖으로 나가면 방 안으로 밀어 넣는다.
     * 겹침은 그대로 둔다(화면에 빨갛게 보여 줌).
     * 2×1 → 1×2처럼 반 칸 어긋나면 0°·180° → 90°·270°는 큰 쪽, 반대는 작은 쪽으로 맞춘다.
     * 그래서 계속 돌려도 0°와 180°, 90°와 270°가 같은 칸이고 가구가 방 안을 걸어가지 않는다.
     */
    fun rotate(room: FrontRoomCatalog, p: FrontPlacement, clockwise: Boolean = false): FrontPlacement {
        val r = if (clockwise) p.rotation.previous() else p.rotation.next()
        val (w, d) = p.spec.size(r)
        val up = r.degrees % 180 != 0
        fun snap(v: Float) = if (up) kotlin.math.floor(v + 0.5f).toInt() else kotlin.math.ceil(v - 0.5f).toInt()
        val gx = snap(p.centerX - w / 2f).coerceIn(0, (room.columns - w).coerceAtLeast(0))
        val gy = snap(p.centerY - d / 2f).coerceIn(0, (room.rows - d).coerceAtLeast(0))
        return FrontPlacement(p.spec, gx, gy, r)
    }

    /** 새 가구를 놓을 빈자리: 방 가운데에서 가까운 칸부터. */
    fun findFreeSpot(room: FrontRoomCatalog, existing: List<FrontPlacement>, spec: FrontFurnitureSpec): FrontPlacement? {
        val taken = existing.filter { it.spec.blocksPlacement }.flatMapTo(HashSet()) { it.cells }
        val (w, d) = spec.size(Rotation.R0)
        return nearestFreeSpot(room, taken, spec, (room.columns - w) / 2f, (room.rows - d) / 2f)
    }

    // ---- 서버 값 변환 ----
    // 서버는 위치를 0~1 비율(시작 칸 / 칸 수)로 저장한다. 10×8 방은 x = gridX / 10, y = gridY / 8.

    fun toServerRatio(gridIndex: Int, count: Int): Double = gridIndex.toDouble() / count

    /**
     * 서버 비율 → 가장 가까운 시작 칸. 가구가 방 안에 들어가게 [span](차지 칸 수)만큼 안쪽으로 맞춘다.
     * 10×8 방에서 저장한 값은 그대로 같은 칸이 되고, 옛 16칸 방 값(1/16 단위)은 가장 가까운 칸이 된다.
     * 숫자가 아니면 null.
     */
    fun startFromServer(ratio: Double, count: Int, span: Int): Int? {
        if (!ratio.isFinite() || span > count) return null
        return (ratio * count).roundToInt().coerceIn(0, count - span)
    }

    private fun Float.sq() = this * this
}

/**
 * 서버 배경 → 앱이 그릴 방 (3D 방 2단계).
 * 서버에는 지금처럼 기본 방(`room_16x16`) 아이템 번호를 저장하고, 앱은 그 자리에 새 방(`room_10x8`)을 그린다.
 * 백엔드가 새 방을 등록하지 않아도 되고, 모두가 가진 기본 아이템이라 구매·소유 문제도 없다.
 */
object FrontRoom {
    const val CODE = "room_10x8"

    /** 서버의 기본 방. 앱은 이 방 대신 [CODE]를 그린다. */
    const val SERVER_DEFAULT_CODE = DecorRepository.DEFAULT_ROOM_CODE

    /** 서버 배경 코드에 대해 앱이 그릴 방 코드. 배경이 없거나 기본 방이면 새 방. */
    fun drawCode(backgroundCode: String?): String =
        backgroundCode?.takeUnless { it.isBlank() || it == SERVER_DEFAULT_CODE } ?: CODE

    /** 방 3D 파일 주소(앱 안 파일과 같은 경로). */
    fun modelUrl(code: String): String = "${BundledAssets.S3_HOST}items/furniture/$code/$code.glb"

    /**
     * 3D가 그려지기 전에 깔아 두는 방 그림 주소(앱 안 파일만, S3에는 없음). 앱의 3D 방 화면을 그대로 찍은 것이라 색이 같다.
     * 묶음의 `room_10x8.png`는 Blender로 찍어 색이 달라서 쓰지 않는다. 만드는 법은 `docs/bundle-assets-3d-room.md` 3단계.
     */
    fun pictureUrl(code: String): String = "${BundledAssets.S3_HOST}items/furniture/$code/${code}_3d.png"

    private const val OLD_PATH = "/items/furniture/$SERVER_DEFAULT_CODE/$SERVER_DEFAULT_CODE"
    private const val NEW_PATH = "/items/furniture/$CODE/$CODE"

    /** 기본 방의 파일 주소를 새 방 파일 주소로 바꾼다(상점 "기본 방" 그림 등). 다른 주소는 그대로. */
    fun swapDefaultRoomUrl(url: String): String = url.replace(OLD_PATH, NEW_PATH)
}

// ---- JSON 파일 형식 ----

@Serializable
private class FrontCatalogFile(val schemaVersion: Int, val room: FrontRoomJson, val furniture: List<FrontFurnitureJson>)

@Serializable
private class FrontRoomJson(val code: String, val columns: Int, val rows: Int)

@Serializable
private class FrontFurnitureJson(
    val code: String,
    val gridWidth: Int,
    val gridDepth: Int,
    val layer: String,
    val blocksPlacement: Boolean,
    val height: Float = 1f,
) {
    fun toSpec(columns: Int, rows: Int): FrontFurnitureSpec {
        require(gridWidth > 0 && gridDepth > 0) { "$code: 차지하는 칸 수가 잘못됨" }
        require(maxOf(gridWidth, gridDepth) <= minOf(columns, rows)) { "$code: 방보다 큼" }
        require(height > 0f) { "$code: 높이가 잘못됨" }
        val layer = when (layer) {
            "floor_decor" -> PlacementLayer.FLOOR_DECOR
            "furniture" -> PlacementLayer.FURNITURE
            else -> throw IllegalArgumentException("$code: 모르는 층 '$layer'")
        }
        return FrontFurnitureSpec(code, gridWidth, gridDepth, layer, blocksPlacement, height)
    }
}
