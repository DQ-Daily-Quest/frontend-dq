package com.dailyquest.app.data.avatar

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/**
 * 아바타 파츠 GLB 파일의 내용을 가져온다. 실패는 예외 대신 [Result.failure]로 돌려준다.
 * 화면(AvatarView)은 이 인터페이스만 알고, 다운로드·캐시 방식은 구현이 정한다 (STEP 9-5에서 캐시 구현 추가).
 */
fun interface AvatarModelFetcher {
    suspend fun fetch(url: String): Result<ByteArray>
}

/**
 * 캐시 없이 매번 HTTP로 받는 기본 구현.
 * GLB 주소는 S3 공개 주소라 앱 API용 클라이언트(인증 헤더 포함)가 아닌 별도 클라이언트를 쓴다.
 */
class HttpAvatarModelFetcher(
    private val client: OkHttpClient,
    /** 받은 내용 검사. 기본은 GLB. 방 꾸미기 이미지(PNG)도 이 클래스로 받는다(STEP 10-4). */
    private val isValid: (ByteArray) -> Boolean = GlbFormat::isGlb,
    private val formatName: String = "GLB",
) : AvatarModelFetcher {

    override suspend fun fetch(url: String): Result<ByteArray> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                val bytes = response.body?.bytes() ?: throw IOException("응답 본문이 없습니다")
                if (!isValid(bytes)) throw IOException("$formatName 파일이 아닙니다 (${bytes.size}바이트)")
                Result.success(bytes)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        /** 앱 전체에서 하나만 쓴다. OkHttp 클라이언트는 연결·스레드를 공유하도록 재사용하는 것이 권장된다. */
        val shared: HttpAvatarModelFetcher by lazy { HttpAvatarModelFetcher(OkHttpClient()) }
    }
}

object PngFormat {
    private val SIGNATURE = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 0x0D, 0x0A, 0x1A, 0x0A)

    /** PNG 헤더: 앞 8바이트가 89 50 4E 47 0D 0A 1A 0A. */
    fun isPng(bytes: ByteArray): Boolean = bytes.size >= 8 && (0 until 8).all { bytes[it] == SIGNATURE[it] }
}

object GlbFormat {
    /** GLB 헤더: 앞 4바이트가 ASCII "glTF", 그다음 4바이트(리틀엔디언)가 버전 2. */
    fun isGlb(bytes: ByteArray): Boolean =
        bytes.size >= 12 &&
            bytes[0] == 'g'.code.toByte() && bytes[1] == 'l'.code.toByte() &&
            bytes[2] == 'T'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
            bytes[4].toInt() == 2 && bytes[5].toInt() == 0 && bytes[6].toInt() == 0 && bytes[7].toInt() == 0

    /**
     * GLB 안에 그림(텍스처)이 있는지. 첫 덩어리(JSON)에 `"images"`가 있으면 있다고 본다. GLB가 아니거나 읽을 수 없으면 true(기다리는 쪽이 안전).
     * 방·가구 GLB는 그림 없이 색만 있어서, 텍스처를 기다릴 필요가 없다(3D 방 3단계).
     */
    fun hasImages(bytes: ByteArray): Boolean {
        if (!isGlb(bytes) || bytes.size < 20) return true
        val length = (bytes[12].toInt() and 0xFF) or ((bytes[13].toInt() and 0xFF) shl 8) or
            ((bytes[14].toInt() and 0xFF) shl 16) or ((bytes[15].toInt() and 0xFF) shl 24)
        val isJson = bytes[16] == 'J'.code.toByte() && bytes[17] == 'S'.code.toByte() && bytes[18] == 'O'.code.toByte() && bytes[19] == 'N'.code.toByte()
        if (!isJson || length <= 0 || 20L + length > bytes.size) return true
        return String(bytes, 20, length, Charsets.UTF_8).contains("\"images\"")
    }
}
