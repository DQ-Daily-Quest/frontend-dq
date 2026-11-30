package com.dailyquest.app.ui.decor

import com.dailyquest.app.data.assets.BundledAssets
import com.dailyquest.app.data.decor.FrontPlacedFurniture
import com.dailyquest.app.data.decor.FrontPlacement
import com.dailyquest.app.data.decor.FrontRoom
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** 3D 방에 놓을 모델 하나: 보관함 이름([key]), 파일 주소, 바닥 위 위치(3D 좌표)와 방향. */
data class RoomModelSpot(val key: String, val url: String, val x: Float, val z: Float, val rotationDeg: Int)

/** 3D 방이 화면에 그려진 모습: 화면 크기(px)와 크게 보기의 배율·이동. 화면 점 ↔ 3D 점 계산에 쓴다. */
data class RoomScreen(val width: Int, val height: Int, val zoom: Double = 1.0, val panX: Double = 0.0, val panY: Double = 0.0) {
    val aspect: Double get() = width.toDouble() / height
}

/**
 * 끌기 시작할 때 잡은 가구(4-2). 잡은 점의 높이([planeY])에서 손가락을 따라가고,
 * 잡은 점과 가구 가운데의 차이([offsetX], [offsetZ], 3D)를 유지한다. 그래서 잡은 곳이 손가락 밑에 계속 있다.
 */
data class RoomGrab(val index: Int, val planeY: Double, val offsetX: Double, val offsetZ: Double)

/** 카메라에서 화면 한 점을 지나 방으로 나가는 시선. [dx]·[dy]·[dz]는 방향(길이 1). */
data class RoomRay(val ox: Double, val oy: Double, val oz: Double, val dx: Double, val dy: Double, val dz: Double) {
    fun at(t: Double): Triple<Double, Double, Double> = Triple(ox + dx * t, oy + dy * t, oz + dz * t)
}

/**
 * 3D 방 계산 (3D 방 3단계). 화면 없이 숫자만 다룬다.
 *
 * 좌표는 새 방 묶음(`DailyQuest_RoomFront_10x8_Pack`)의 GLB 그대로다. 1단위 = 1칸, Y가 위.
 * - 방 GLB: 바닥이 x 0~10, z 0~−8. 뒷벽이 z = 0, 앞쪽이 z = −8. 카메라는 앞쪽(z가 작은 쪽)에서 뒷벽을 본다.
 * - 가구 GLB: 원점 = 차지 칸들의 바닥 가운데, 0°일 때 앞면이 카메라를 본다.
 * - 칸 (gx, gy)의 가운데 = (gx + w/2, 0, −(gy + d/2)). gridX = 0이 화면 오른쪽이다(묶음 안내서와 같음).
 * - 방향: 서버 rotation(도)만큼 Y축으로 돌린다(묶음 Blender 스크립트의 Z축 회전과 같은 방향).
 *
 * 카메라는 묶음의 방 그림(`room_10x8.png`)을 찍은 카메라와 같다(source/rerender.py): 원근, 24° 내려다봄, 맨 뒷줄이 맨 앞줄의 0.72배.
 */
object Room3dLayout {
    const val COLUMNS = 10
    const val ROWS = 8
    private const val PITCH_DEG = 24.0
    private const val BACK_TO_FRONT = 0.72
    private const val WALL_HEIGHT = 4.6
    private const val TARGET_HEIGHT = 1.2

    /** 방 그림을 찍은 원근 카메라의 초점(가로 1080px 기준). 묶음 `room.projection.focalPx`. */
    private val FOCAL_PX: Double
    /** 카메라 위치·바라보는 점(3D 좌표). */
    val cameraPosition: FloatArray
    val cameraTarget: FloatArray
    /** 카메라 방향(길이 1): 앞(화면 안쪽), 화면 오른쪽, 화면 위. */
    private val forward: DoubleArray
    private val right: DoubleArray
    private val up: DoubleArray

    init {
        val p = Math.toRadians(PITCH_DEG)
        val frontDepth = BACK_TO_FRONT / (1 - BACK_TO_FRONT) * ROWS * cos(p)
        val dist = frontDepth + ROWS / 2.0 * cos(p) - TARGET_HEIGHT * sin(p)
        // Blender(Z 위) → GLB(Y 위): (x, y, z) → (x, z, −y)
        cameraPosition = floatArrayOf((COLUMNS / 2.0).toFloat(), (TARGET_HEIGHT + sin(p) * dist).toFloat(), (-(ROWS / 2.0 + cos(p) * dist)).toFloat())
        cameraTarget = floatArrayOf((COLUMNS / 2.0).toFloat(), TARGET_HEIGHT.toFloat(), (-ROWS / 2.0).toFloat())
        FOCAL_PX = 0.49 * IMAGE_WIDTH * (frontDepth - WALL_HEIGHT * sin(p)) / (COLUMNS / 2.0 + 0.30)
        forward = normalize(DoubleArray(3) { (cameraTarget[it] - cameraPosition[it]).toDouble() })
        right = normalize(cross(forward, doubleArrayOf(0.0, 1.0, 0.0))) // 화면 오른쪽 = 3D −x (gridX = 0 쪽)
        up = cross(right, forward)
    }

    /** 방 그림(1080×617)의 크기와, 그 안에서 카메라 중심이 있는 세로 위치(묶음 `room.projection.centerPx`). */
    private const val IMAGE_WIDTH = 1080.0
    private const val IMAGE_HEIGHT = 617.0
    private const val IMAGE_CENTER_Y = 343.0

    /** 방 그림을 찍은 카메라의 초점(px). 테스트용. */
    val focalPx: Double get() = FOCAL_PX

    /**
     * 화면 비율([aspect] = 가로/세로)에서 방 가로가 화면 가로에 꽉 차게 하는 렌즈 초점(mm, Filament 기준: 세로 24mm 필름).
     * [zoom]배 하면 그만큼 확대된다.
     */
    fun focalLengthMm(aspect: Double, zoom: Double = 1.0): Double = 12.0 * aspect * FOCAL_PX / (IMAGE_WIDTH / 2) * zoom

    /**
     * 카메라 렌즈 시프트(Filament `setShift` 값). 방 그림은 카메라 중심 위쪽이 더 넓어서(위 343px, 아래 274px)
     * 그대로 두면 방이 위로 치우친다. 방이 화면 가운데에 오도록 아래로 옮긴다. [panX]·[panY]는 크게 보기에서 손가락으로 옮긴 양(화면 좌표 −1~1).
     * Filament 시프트는 1이 화면 전체 크기만큼이라(에뮬레이터에서 측정) 화면 좌표 값의 절반을 넣는다.
     */
    fun shift(aspect: Double, zoom: Double = 1.0, panX: Double = 0.0, panY: Double = 0.0): Pair<Double, Double> {
        val viewHeightPx = IMAGE_WIDTH / aspect
        val contentCenter = 2 * (IMAGE_CENTER_Y - IMAGE_HEIGHT / 2) / viewHeightPx // 카메라 중심에서 방 가운데까지(화면 좌표, 위가 +)
        return panX / 2 to (panY - zoom * contentCenter) / 2
    }

    /** 크게 보기에서 옮길 수 있는 최대 양(화면 좌표). 방 밖으로 너무 나가지 않게. */
    fun maxPan(aspect: Double, zoom: Double): Pair<Double, Double> {
        val halfH = IMAGE_HEIGHT * aspect / IMAGE_WIDTH // 방 세로 절반(화면 좌표)
        return (zoom - 1).coerceAtLeast(0.0) to (zoom * halfH - 1).coerceAtLeast(0.0)
    }

    // ---- 화면 점 ↔ 3D 점 (4단계: 가구 고르기·끌기)
    // 화면 좌표(NDC, −1~1, 위가 +) = 카메라 투영 + 렌즈 시프트. 시프트는 [shift]가 넣는 값의 두 배만큼 옮긴다.

    /** 카메라 중심에서 렌즈 시프트로 옮긴 양(NDC). */
    private fun shiftNdc(screen: RoomScreen): Pair<Double, Double> {
        val (sx, sy) = shift(screen.aspect, screen.zoom, screen.panX, screen.panY)
        return 2 * sx to 2 * sy
    }

    /** 3D 점이 화면 어디(px, 왼쪽 위가 0)에 보이는지. 카메라 뒤면 null. */
    fun project(x: Double, y: Double, z: Double, screen: RoomScreen): Pair<Float, Float>? {
        val c = doubleArrayOf(x - cameraPosition[0], y - cameraPosition[1], z - cameraPosition[2])
        val depth = dot(c, forward)
        if (depth <= 1e-6) return null
        val k = FOCAL_PX / (IMAGE_WIDTH / 2) * screen.zoom
        val (ox, oy) = shiftNdc(screen)
        val nx = dot(c, right) / depth * k + ox
        val ny = dot(c, up) / depth * k * screen.aspect + oy
        return ((nx + 1) / 2 * screen.width).toFloat() to ((1 - ny) / 2 * screen.height).toFloat()
    }

    /** 화면 한 점(px)을 지나는 시선. */
    fun ray(px: Float, py: Float, screen: RoomScreen): RoomRay {
        val k = FOCAL_PX / (IMAGE_WIDTH / 2) * screen.zoom
        val (ox, oy) = shiftNdc(screen)
        val cx = (2.0 * px / screen.width - 1 - ox) / k
        val cy = (1 - 2.0 * py / screen.height - oy) / (k * screen.aspect)
        val d = normalize(DoubleArray(3) { right[it] * cx + up[it] * cy + forward[it] })
        return RoomRay(cameraPosition[0].toDouble(), cameraPosition[1].toDouble(), cameraPosition[2].toDouble(), d[0], d[1], d[2])
    }

    /** 가구가 차지하는 상자(3D): 차지한 칸 전체 × 모델 높이. (최소 x, y, z) to (최대 x, y, z). */
    fun box(p: FrontPlacement): Pair<DoubleArray, DoubleArray> = doubleArrayOf(p.gridX.toDouble(), 0.0, -(p.gridY + p.depth).toDouble()) to
        doubleArrayOf((p.gridX + p.width).toDouble(), p.spec.height.toDouble(), -p.gridY.toDouble())

    /**
     * 화면 한 점(px)을 눌렀을 때 고른 가구(목록 순번). 시선이 가장 먼저 닿는 가구 상자를 고른다.
     * 러그 위 의자처럼 겹치면 앞(위)에 있는 의자, 뒤 책장 윗부분을 누르면 책장. 빈 바닥이면 null.
     */
    fun pick(px: Float, py: Float, screen: RoomScreen, furniture: List<FrontPlacement>): Int? =
        grab(px, py, screen, furniture)?.index

    /** 화면 한 점(px)을 눌러 가구를 잡는다([pick]과 같은 가구). 빈 곳이면 null. */
    fun grab(px: Float, py: Float, screen: RoomScreen, furniture: List<FrontPlacement>): RoomGrab? {
        val r = ray(px, py, screen)
        var best = -1
        var bestT = Double.MAX_VALUE
        furniture.forEachIndexed { i, p ->
            val (lo, hi) = box(p)
            val t = hitBox(r, lo, hi) ?: return@forEachIndexed
            if (t < bestT) { bestT = t; best = i }
        }
        if (best < 0) return null
        val (hx, hy, hz) = r.at(bestT)
        val p = furniture[best]
        return RoomGrab(best, hy, hx - p.centerX, hz - (-p.centerY))
    }

    /**
     * 잡은 가구를 화면 한 점(px)으로 끌었을 때의 시작 칸(gridX, gridY). 칸에 맞추고 방 안으로 넣는다(겹침은 그대로 둔다).
     * 시선이 잡은 높이에 닿지 않으면(지평선 위) null.
     */
    fun dragTo(grab: RoomGrab, px: Float, py: Float, screen: RoomScreen, p: FrontPlacement): Pair<Int, Int>? {
        val r = ray(px, py, screen)
        if (r.dy > -1e-6) return null
        val t = (grab.planeY - r.oy) / r.dy
        if (t <= 0) return null
        val (x, _, z) = r.at(t)
        val centerX = x - grab.offsetX
        val centerY = -(z - grab.offsetZ)
        val gx = kotlin.math.round(centerX - p.width / 2.0).toInt().coerceIn(0, (COLUMNS - p.width).coerceAtLeast(0))
        val gy = kotlin.math.round(centerY - p.depth / 2.0).toInt().coerceIn(0, (ROWS - p.depth).coerceAtLeast(0))
        return gx to gy
    }

    /** 시선이 상자에 처음 닿는 거리. 안 닿으면 null (slab 방식). */
    private fun hitBox(r: RoomRay, lo: DoubleArray, hi: DoubleArray): Double? {
        val o = doubleArrayOf(r.ox, r.oy, r.oz)
        val d = doubleArrayOf(r.dx, r.dy, r.dz)
        var near = 0.0
        var far = Double.MAX_VALUE
        for (a in 0..2) {
            if (kotlin.math.abs(d[a]) < 1e-12) {
                if (o[a] < lo[a] || o[a] > hi[a]) return null
                continue
            }
            val t1 = (lo[a] - o[a]) / d[a]
            val t2 = (hi[a] - o[a]) / d[a]
            near = max(near, min(t1, t2))
            far = min(far, max(t1, t2))
            if (near > far) return null
        }
        return near
    }

    private fun dot(a: DoubleArray, b: DoubleArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
    private fun cross(a: DoubleArray, b: DoubleArray) =
        doubleArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
    private fun normalize(a: DoubleArray): DoubleArray = sqrt(dot(a, a)).let { n -> DoubleArray(3) { a[it] / n } }

    /** 3D 파일 주소(앱 안 파일과 같은 경로). 서버 가구 code로 만든다. */
    fun furnitureModelUrl(code: String): String = "${BundledAssets.S3_HOST}items/furniture/$code/$code.glb"

    /**
     * 그릴 모델 목록: 방 하나 + 가구들. 같은 가구가 여러 개면 따로 만든다(`주소#2`, `#3` …). 한 모델은 한 자리에만 놓을 수 있기 때문이다.
     * 코드가 없는 가구는 뺀다.
     */
    fun spots(roomCode: String, furniture: List<FrontPlacedFurniture>): List<RoomModelSpot> {
        val room = RoomModelSpot(FrontRoom.modelUrl(roomCode), FrontRoom.modelUrl(roomCode), 0f, 0f, 0)
        val copies = HashMap<String, Int>()
        val items = furniture.mapNotNull { f ->
            val code = f.item.code ?: return@mapNotNull null
            val url = furnitureModelUrl(code)
            val n = (copies[url] ?: 0) + 1
            copies[url] = n
            val p = f.placement
            RoomModelSpot(if (n == 1) url else "$url#$n", url, p.centerX, -p.centerY, p.rotation.degrees)
        }
        return listOf(room) + items
    }

    /** 놓을 자리의 변환 행렬(열 우선 4×4): Y축 회전 후 이동. Filament TransformManager에 그대로 넣는다. */
    fun transform(spot: RoomModelSpot): FloatArray {
        val r = Math.toRadians(spot.rotationDeg.toDouble())
        val c = cos(r).toFloat()
        val s = sin(r).toFloat()
        return floatArrayOf(
            c, 0f, -s, 0f,
            0f, 1f, 0f, 0f,
            s, 0f, c, 0f,
            spot.x, 0f, spot.z, 1f,
        )
    }
}
