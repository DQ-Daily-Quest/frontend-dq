package com.dailyquest.app.data.assets

import com.dailyquest.app.data.decor.FrontRoom

/**
 * 상점·목록 썸네일의 앱 안 주소 (앱 안 썸네일 규칙).
 *
 * 서버가 알려준 썸네일 주소와 상관없이, 아이템 파일 이름에 `_thumb.png`를 붙인 그림을 앱 안에서 먼저 찾는다.
 * 그래서 썸네일 그림을 바꿔도 백엔드(S3 업로드·`thumbnailUrl` 변경)가 할 일이 없다.
 * - 3D 파일이 있으면 그 이름: `…/boy/DQ_Boy_04_Top.glb` → `…/boy/DQ_Boy_04_Top_thumb.png`
 * - 없으면 방 그림 이름: `…/desk_oak/desk_oak.png` → `…/desk_oak/desk_oak_thumb.png`
 *
 * 이 주소는 **앱 안에서만** 찾는다(S3에 없을 수 있어 받지 않는다). 앱 안에 없으면 지금처럼 서버 주소의 그림을 쓴다.
 */
object AppThumbs {
    private const val SUFFIX = "_thumb.png"
    /** 방향별 방 그림(`_r090` 등)은 썸네일 이름의 바탕이 아니다. */
    private val ROTATED = Regex("_r\\d{3}$")

    /**
     * [modelUrl]·[imageUrl]로 만든 앱 안 썸네일 주소. 만들 수 없으면 null.
     * 서버 기본 방(`room_16x16`)은 앱이 새 방을 그리므로 새 방 썸네일(`room_10x8_thumb.png`)로 바꾼다([FrontRoom]).
     */
    fun urlFor(modelUrl: String?, imageUrl: String?): String? =
        (fromFile(modelUrl, ".glb") ?: fromFile(imageUrl, ".png"))?.let(FrontRoom::swapDefaultRoomUrl)

    private fun fromFile(url: String?, ext: String): String? {
        val path = url?.substringBefore('?')?.substringBefore('#')?.takeIf { it.isNotBlank() } ?: return null
        if (!path.endsWith(ext, ignoreCase = true)) return null
        val base = path.dropLast(ext.length)
        if (base.endsWith("_thumb") || ROTATED.containsMatchIn(base) || base.endsWith("/")) return null
        return base + SUFFIX
    }
}
