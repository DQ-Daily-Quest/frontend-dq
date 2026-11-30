package com.dailyquest.app.data.assets

import com.dailyquest.app.data.avatar.AvatarModelFetcher
import com.dailyquest.app.data.avatar.GlbFormat
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

/** 앱 안 파일 1단계: S3 주소 → 앱 안 파일(assets/bundled) 찾기. */
class BundledAssetsTest {
    private val host = BundledAssets.S3_HOST
    private val glb = byteArrayOf('g'.code.toByte(), 'l'.code.toByte(), 'T'.code.toByte(), 'F'.code.toByte(), 2, 0, 0, 0, 1, 2, 3, 4)
    private val pointer = "version https://git-lfs.github.com/spec/v1\noid sha256:abc\nsize 123\n".toByteArray()
    private val files = mutableMapOf(
        "bundled/items/avatar/boy/DQ_Boy_01_Body.glb" to glb,
        "bundled/items/avatar/boy/Pointer.glb" to pointer,
        "bundled/items/furniture/my room/a.png" to byteArrayOf(9),
        "bundled/items/empty.png" to ByteArray(0),
        "bundled/items/big.png" to ByteArray(4096) { 1 },
    )
    private val opened = mutableListOf<String>()
    private val assets = BundledAssets(open = { p -> opened += p; files[p]?.let { ByteArrayInputStream(it) } })

    @Test fun `S3 주소에서 경로만 떼어 bundled 아래 경로로 바꾼다`() {
        assertEquals("bundled/items/avatar/boy/DQ_Boy_01_Body.glb", assets.pathFor(host + "items/avatar/boy/DQ_Boy_01_Body.glb"))
        assertEquals("물음표 뒤는 뺀다", "bundled/items/a.png", assets.pathFor(host + "items/a.png?v=2"))
        assertEquals("주소 인코딩은 푼다", "bundled/items/furniture/my room/a.png", assets.pathFor(host + "items/furniture/my%20room/a.png"))
        assertNull("다른 주소는 앱 안 파일이 아니다", assets.pathFor("https://example.com/items/a.png"))
        assertNull(assets.pathFor(host))
        assertNull("위로 올라가는 경로는 막는다", assets.pathFor(host + "items/../secret"))
    }

    @Test fun `있으면 내용을 주고 없거나 LFS 이름표이거나 형식이 다르면 null`() {
        assertArrayEquals(glb, assets.read(host + "items/avatar/boy/DQ_Boy_01_Body.glb", GlbFormat::isGlb))
        assertNull("앱에 없는 새 상품", assets.read(host + "items/avatar/boy/New.glb", GlbFormat::isGlb))
        assertNull("LFS 없이 빌드해 이름표만 들어간 경우", assets.read(host + "items/avatar/boy/Pointer.glb", GlbFormat::isGlb))
        assertNull("형식이 다르면", assets.read(host + "items/furniture/my%20room/a.png", GlbFormat::isGlb))
        assertTrue(assets.has(host + "items/avatar/boy/DQ_Boy_01_Body.glb"))
        assertFalse(assets.has(host + "items/avatar/boy/Pointer.glb"))
        assertFalse("빈 파일", assets.has(host + "items/empty.png"))
        assertFalse("앱에 없는 파일", assets.has(host + "items/none.png"))
        assertTrue("큰 파일도 앞부분만 보고 안다", assets.has(host + "items/big.png"))
    }

    @Test fun `LFS 이름표 알아보기`() {
        assertTrue(BundledAssets.isLfsPointer(pointer))
        assertFalse(BundledAssets.isLfsPointer(glb))
        assertFalse(BundledAssets.isLfsPointer(ByteArray(0)))
    }

    @Test fun `앱 안 파일이 있으면 받지 않고, 없으면 원래대로 받는다`() = runBlocking {
        val fetched = mutableListOf<String>()
        val fallback = AvatarModelFetcher { url -> fetched += url; Result.success(byteArrayOf(7)) }
        val f = BundledFirstFetcher(assets, GlbFormat::isGlb, fallback)
        assertArrayEquals(glb, f.fetch(host + "items/avatar/boy/DQ_Boy_01_Body.glb").getOrThrow())
        assertTrue(fetched.isEmpty())
        assertArrayEquals(byteArrayOf(7), f.fetch(host + "items/avatar/boy/Pointer.glb").getOrThrow())
        assertArrayEquals(byteArrayOf(7), f.fetch("https://example.com/x.glb").getOrThrow())
        assertEquals(listOf(host + "items/avatar/boy/Pointer.glb", "https://example.com/x.glb"), fetched)
    }
}
