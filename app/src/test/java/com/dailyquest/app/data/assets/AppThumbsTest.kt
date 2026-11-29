package com.dailyquest.app.data.assets

import com.dailyquest.app.data.decor.DecorItem
import com.dailyquest.app.data.remote.dto.ItemDto
import com.dailyquest.app.data.remote.dto.MyItemDto
import com.dailyquest.app.data.shop.toInventoryItem
import com.dailyquest.app.data.shop.toShopItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 앱 안 썸네일 규칙: 파일 이름 + `_thumb.png`. 서버 썸네일 주소와 상관없이 앱 안에서 먼저 찾는다. */
class AppThumbsTest {
    private val s3 = BundledAssets.S3_HOST + "items"

    @Test fun `3D 파일 이름으로 만든다`() {
        assertEquals(
            "$s3/avatar/boy/DQ_Boy_04_Top_thumb.png",
            AppThumbs.urlFor("$s3/avatar/boy/DQ_Boy_04_Top.glb", "$s3/avatar/boy/DQ_Boy_04_Top.png"),
        )
        assertEquals("물음표 뒤는 뺀다", "$s3/a/b_thumb.png", AppThumbs.urlFor("$s3/a/b.GLB?v=1", null))
    }

    @Test fun `3D 파일이 없으면 방 그림 이름으로 만든다`() {
        assertEquals("$s3/furniture/desk_oak/desk_oak_thumb.png", AppThumbs.urlFor(null, "$s3/furniture/desk_oak/desk_oak.png"))
        assertEquals("3D 주소가 glb가 아니면 그림 이름", "$s3/x/y_thumb.png", AppThumbs.urlFor("$s3/x/y.fbx", "$s3/x/y.png"))
    }

    @Test fun `만들 수 없으면 null`() {
        assertNull(AppThumbs.urlFor(null, null))
        assertNull(AppThumbs.urlFor("", " "))
        assertNull("이미 썸네일", AppThumbs.urlFor(null, "$s3/furniture/a/a_thumb.png"))
        assertNull("방향 그림", AppThumbs.urlFor(null, "$s3/furniture/a/a_r090.png"))
        assertNull("png가 아닌 그림", AppThumbs.urlFor(null, "$s3/furniture/a/a.jpg"))
        assertNull("이름 없는 파일", AppThumbs.urlFor("$s3/a/.glb", null))
    }

    @Test fun `상점 상품·보유 아이템·방 꾸미기 가구에 같은 규칙`() {
        val boy = "$s3/avatar/boy"
        val dto = ItemDto(1, "상의", "AVATAR", "TOP", imageUrl = "$boy/DQ_Boy_04_Top.png", modelUrl = "$boy/DQ_Boy_04_Top.glb", thumbnailUrl = "$boy/DQ_Boy_04_Top.png")
        assertEquals("서버 썸네일이 옛 그림이어도 앱 안 새 그림", "$boy/DQ_Boy_04_Top_thumb.png", dto.toShopItem().appThumbUrl)
        assertEquals("앱 안에 없을 때 쓸 서버 그림은 그대로", "$boy/DQ_Boy_04_Top.png", dto.toShopItem().cardImageUrl)

        val mine = MyItemDto(2, "책상", "FURNITURE", "DESK", 300, imageUrl = "$s3/furniture/desk_oak/desk_oak.png")
        assertEquals("$s3/furniture/desk_oak/desk_oak_thumb.png", mine.toInventoryItem().appThumbUrl)

        val decor = DecorItem(3, "책상", "DESK", "desk_oak", "$s3/furniture/desk_oak/desk_oak.png")
        assertEquals("$s3/furniture/desk_oak/desk_oak_thumb.png", decor.appThumbUrl)
        assertNull(DecorItem(4, "x", "DESK", null, null).appThumbUrl)
    }
}
