package com.dailyquest.app.ui.decor

import com.dailyquest.app.data.assets.BundledAssets
import com.dailyquest.app.data.decor.FrontPlacedFurniture
import com.dailyquest.app.data.decor.FrontRoom
import kotlin.math.cos
import kotlin.math.sin

/** 3D 방에 놓을 모델 하나: 보관함 이름([key]), 파일 주소, 바닥 위 위치(3D 좌표)와 방향. */
data class RoomModelSpot(val key: String, val url: String, val x: Float, val z: Float, val rotationDeg: Int)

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

    init {
        val p = Math.toRadians(PITCH_DEG)
        val frontDepth = BACK_TO_FRONT / (1 - BACK_TO_FRONT) * ROWS * cos(p)
        val dist = frontDepth + ROWS / 2.0 * cos(p) - TARGET_HEIGHT * sin(p)
        // Blender(Z 위) → GLB(Y 위): (x, y, z) → (x, z, −y)
        cameraPosition = floatArrayOf((COLUMNS / 2.0).toFloat(), (TARGET_HEIGHT + sin(p) * dist).toFloat(), (-(ROWS / 2.0 + cos(p) * dist)).toFloat())
        cameraTarget = floatArrayOf((COLUMNS / 2.0).toFloat(), TARGET_HEIGHT.toFloat(), (-ROWS / 2.0).toFloat())
        FOCAL_PX = 0.49 * IMAGE_WIDTH * (frontDepth - WALL_HEIGHT * sin(p)) / (COLUMNS / 2.0 + 0.30)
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
