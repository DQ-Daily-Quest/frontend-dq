package com.dailyquest.app.ui.decor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 3D 방 화면 조종(4단계 4-4): 크게 보기 배율·이동, 방 사진 찍기.
 * [Room3dView]에 넘기면 그 화면의 확대 상태를 바깥에서 보고 되돌릴 수 있다("원래 크기" 버튼).
 */
@Stable
class Room3dController {
    var zoom by mutableDoubleStateOf(1.0)
        internal set
    var panX by mutableDoubleStateOf(0.0)
        internal set
    var panY by mutableDoubleStateOf(0.0)
        internal set

    val isZoomed: Boolean get() = zoom != 1.0 || panX != 0.0 || panY != 0.0

    fun reset() {
        zoom = 1.0
        panX = 0.0
        panY = 0.0
    }

    /** 화면이 붙어 있을 때 [Room3dView]가 채운다: 3D 화면이 있는지, 모델이 다 그려졌는지, 3D 화면(TextureView) 찾기. */
    internal var attached = false
    internal var isReady: () -> Boolean = { false }
    internal var findTexture: () -> TextureView? = { null }

    /**
     * 지금 3D 방을 사진으로 찍는다. 원래 크기로 되돌리고, 방·가구 모델이 다 그려질 때까지(최대 [timeoutMs]) 기다린 뒤
     * 3D 화면만 가져온다. 바닥 칸 표시(초록·빨강)는 3D 위에 따로 그리는 것이라 들어가지 않는다. 배경은 투명하다.
     * 3D 화면이 없거나 못 찍으면 null.
     */
    suspend fun capture(timeoutMs: Long = 10_000): Bitmap? {
        reset()
        if (!attached) return null // 3D 화면이 없음(UI 테스트 앱 등)
        val ready = withTimeoutOrNull(timeoutMs) { snapshotFlow { isReady() }.first { it } } ?: return null
        if (!ready) return null
        // 원래 크기 카메라와 마지막 가구 자리가 화면에 그려지도록 몇 장 기다린다.
        repeat(4) { withFrameNanos { } }
        val texture = findTexture() ?: return null
        return runCatching { texture.bitmap }.getOrNull()
    }
}

/** 방 목록 카드용 방 사진(백엔드 API 8.2, `POST /uploads` purpose=ROOM_THUMBNAIL). */
object RoomThumbnail {
    /** 권장 크기 640×480(4:3). */
    const val WIDTH = 640
    const val HEIGHT = 480
    /** 방 전체가 틀 안에 들어가도록 둘레에 두는 여백(px). */
    const val MARGIN = 24

    /** [srcW]×[srcH] 그림을 틀 안(여백 제외)에 비율을 지켜 가운데 맞출 자리 (left, top, right, bottom). */
    fun fit(srcW: Int, srcH: Int): IntArray {
        val boxW = WIDTH - 2 * MARGIN
        val boxH = HEIGHT - 2 * MARGIN
        val scale = minOf(boxW.toDouble() / srcW, boxH.toDouble() / srcH)
        val w = (srcW * scale).roundToInt()
        val h = (srcH * scale).roundToInt()
        val left = (WIDTH - w) / 2
        val top = (HEIGHT - h) / 2
        return intArrayOf(left, top, left + w, top + h)
    }

    /** 방 그림(3D 방이 가로에 꽉 찰 때 방이 차지하는 부분)의 세로/가로. 묶음 방 그림 1080×617. */
    private const val ROOM_PICTURE_RATIO = 617f / 1080f

    /**
     * [Room3dController.capture]로 찍은 화면(가로 꽉 참)에서 방이 있는 세로 부분만 잘라 [jpeg]로 만든다.
     * 화면이 방 그림보다 세로로 길어 위아래에 빈 곳이 있기 때문이다.
     */
    fun fromRoomView(shot: Bitmap, background: Int): ByteArray {
        val roomH = (shot.width * ROOM_PICTURE_RATIO).toInt().coerceAtMost(shot.height)
        val top = (shot.height - roomH) / 2
        return jpeg(shot, background, Rect(0, top, shot.width, top + roomH))
    }

    /**
     * 찍은 3D 방([room], 투명 배경)을 [background] 색을 깐 640×480 JPG로 만든다.
     * 서버가 만드는 작은 JPG는 투명 부분이 흰색이 되므로 배경색을 미리 깐다.
     * [crop]이 있으면 그 부분만 쓴다(방이 없는 위아래 빈 곳 빼기).
     */
    fun jpeg(room: Bitmap, background: Int, crop: Rect? = null, quality: Int = 90): ByteArray {
        val src = crop ?: Rect(0, 0, room.width, room.height)
        val out = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        Canvas(out).apply {
            drawColor(background)
            val (l, t, r, b) = fit(src.width(), src.height()).toList()
            drawBitmap(room, src, Rect(l, t, r, b), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        }
        return ByteArrayOutputStream().use { stream ->
            out.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            out.recycle()
            stream.toByteArray()
        }
    }
}

/** [root] 아래에서 창 안 위치가 ([left], [top])이고 크기가 [width]×[height]인 TextureView(3D 화면)를 찾는다. */
internal fun findTextureAt(root: View, left: Int, top: Int, width: Int, height: Int): TextureView? {
    val loc = IntArray(2)
    fun search(v: View): TextureView? {
        if (v is TextureView) {
            v.getLocationInWindow(loc)
            if (abs(loc[0] - left) <= 2 && abs(loc[1] - top) <= 2 && abs(v.width - width) <= 2 && abs(v.height - height) <= 2) return v
        }
        if (v is ViewGroup) for (i in 0 until v.childCount) search(v.getChildAt(i))?.let { return it }
        return null
    }
    return search(root)
}
