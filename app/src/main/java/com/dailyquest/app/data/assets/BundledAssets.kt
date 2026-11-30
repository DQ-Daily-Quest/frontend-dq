package com.dailyquest.app.data.assets

import android.content.Context
import com.dailyquest.app.data.avatar.AvatarModelFetcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.InputStream
import java.net.URLDecoder

/**
 * 앱 안에 넣어 둔 아이템 파일(`assets/bundled/<S3 경로>`) (앱 안 파일 1단계).
 *
 * 서버가 알려준 S3 주소에서 경로만 떼어 같은 경로의 앱 안 파일을 찾는다. 예:
 * `https://dq-uploads-prod.s3.ap-northeast-2.amazonaws.com/items/avatar/boy/DQ_Boy_01_Body.glb`
 * → `assets/bundled/items/avatar/boy/DQ_Boy_01_Body.glb`
 *
 * - 앱에 없는 파일(새 상품 등)은 null → 부르는 쪽이 지금처럼 S3에서 받는다.
 * - Git LFS를 설치하지 않은 PC에서 빌드하면 진짜 파일 대신 LFS 이름표(작은 글자 파일)가 들어간다.
 *   이름표나 형식이 맞지 않는 파일은 null로 보고 S3에서 받게 해 화면이 깨지지 않게 한다.
 *
 * @param open 앱 안 경로(`bundled/...`)를 연다. 없으면 null. 앱에서는 [android.content.res.AssetManager.open]
 */
class BundledAssets(private val open: (path: String) -> InputStream?, private val host: String = S3_HOST) {

    /** [url]에 해당하는 앱 안 경로. S3 주소가 아니면 null. */
    fun pathFor(url: String): String? {
        if (!url.startsWith(host)) return null
        val key = url.substring(host.length).substringBefore('?').substringBefore('#')
        if (key.isBlank() || key.contains("..")) return null
        return ROOT + runCatching { URLDecoder.decode(key, "UTF-8") }.getOrDefault(key)
    }

    /** [url]의 앱 안 파일 내용. 없거나, LFS 이름표이거나, [isValid]가 아니면 null. 디스크를 읽으므로 화면 스레드에서 부르지 않는다. */
    fun read(url: String, isValid: (ByteArray) -> Boolean = { true }): ByteArray? {
        val path = pathFor(url) ?: return null
        val bytes = runCatching { open(path)?.use { it.readBytes() } }.getOrNull() ?: return null
        if (isLfsPointer(bytes) || !isValid(bytes)) return null
        return bytes
    }

    /**
     * [url]의 앱 안 파일이 있는지(빈 파일·LFS 이름표 제외). 미리 받기에서 건너뛸지 정할 때 쓴다.
     * 파일 앞부분만 읽어 빠르지만 디스크를 쓰므로 화면 스레드에서 부르지 않는다.
     */
    fun has(url: String): Boolean {
        val path = pathFor(url) ?: return false
        val head = runCatching { open(path)?.use { readHead(it) } }.getOrNull() ?: return false
        // PNG·GLB는 LFS 이름표 글자로 시작하지 않으므로 앞부분만 보면 된다.
        return head.isNotEmpty() && !head.startsWithLfsHead()
    }

    private fun readHead(input: InputStream): ByteArray {
        val buf = ByteArray(LFS_HEAD.length)
        var n = 0
        while (n < buf.size) {
            val r = input.read(buf, n, buf.size - n)
            if (r < 0) break
            n += r
        }
        return buf.copyOf(n)
    }

    private fun ByteArray.startsWithLfsHead(): Boolean =
        size >= LFS_HEAD.length && String(this, 0, LFS_HEAD.length, Charsets.US_ASCII) == LFS_HEAD

    companion object {
        const val S3_HOST = "https://dq-uploads-prod.s3.ap-northeast-2.amazonaws.com/"
        const val ROOT = "bundled/"

        /** Git LFS 이름표 파일인지(`version https://git-lfs.github.com/spec/v1` 로 시작). */
        fun isLfsPointer(bytes: ByteArray): Boolean {
            if (bytes.size < LFS_HEAD.length || bytes.size > 1024) return false
            return String(bytes, 0, LFS_HEAD.length, Charsets.US_ASCII) == LFS_HEAD
        }

        private const val LFS_HEAD = "version https://git-lfs"

        @Volatile private var instance: BundledAssets? = null

        fun get(context: Context): BundledAssets = instance ?: synchronized(this) {
            instance ?: run {
                val assets = context.applicationContext.assets
                BundledAssets(open = { path -> try { assets.open(path) } catch (e: FileNotFoundException) { null } })
            }.also { instance = it }
        }
    }
}

/** 앱 안 파일이 있으면 그것을, 없으면 [fallback](디스크 캐시 → S3)으로 가져온다. 앱 안 파일은 디스크 캐시에 다시 저장하지 않는다. */
class BundledFirstFetcher(
    private val bundled: BundledAssets,
    private val isValid: (ByteArray) -> Boolean,
    private val fallback: AvatarModelFetcher,
) : AvatarModelFetcher {
    override suspend fun fetch(url: String): Result<ByteArray> {
        withContext(Dispatchers.IO) { bundled.read(url, isValid) }?.let { return Result.success(it) }
        return fallback.fetch(url)
    }
}
