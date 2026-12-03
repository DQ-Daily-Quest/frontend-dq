package com.dailyquest.app.data.decor

import com.dailyquest.app.R
import com.dailyquest.app.data.settings.AppText
import com.dailyquest.app.data.assets.AppThumbs
import com.dailyquest.app.data.auth.AuthErrorMessages
import com.dailyquest.app.data.remote.ApiErrorCode
import com.dailyquest.app.data.remote.ApiException
import com.dailyquest.app.data.remote.ApiResult
import com.dailyquest.app.data.remote.DqApi
import com.dailyquest.app.data.remote.apiCall
import com.dailyquest.app.data.remote.dto.AvailableItemDto
import com.dailyquest.app.data.remote.dto.DecorItemDto
import com.dailyquest.app.data.remote.dto.DecorUserDto
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

/** 서버 가구 요약. [code]로 [FrontRoomCatalog]의 배치 정보를 찾는다. */
data class DecorItem(
    val itemId: Long,
    val name: String,
    val category: String,
    val code: String?,
    /** 서버의 가구 그림(0°) 주소. 앱 안 목록 썸네일 이름을 여기서 만든다([appThumbUrl]). 방은 3D(GLB)로 그린다. */
    val imageUrl: String?,
    /** 가구 고르기 목록용 512×512 썸네일. 없으면 null → [imageUrl] (STEP 10-8). 방에 그릴 때는 쓰지 않는다. */
    val thumbnailUrl: String? = null,
) {
    /** 가구 고르기 목록에 보여 줄 그림. */
    val listImageUrl: String? get() = thumbnailUrl ?: imageUrl

    /** 앱 안에서 먼저 찾을 목록 썸네일(방 그림 이름 + `_thumb.png`). 앱 안에 없으면 [listImageUrl]. */
    val appThumbUrl: String? get() = AppThumbs.urlFor(null, imageUrl)

    /** 배경(방 자체)으로 쓰는 아이템. 가구 목록에서는 뺀다(연동 규칙 11-7). */
    val isBackground: Boolean get() = category in BACKGROUND_CATEGORIES

    companion object {
        val BACKGROUND_CATEGORIES = setOf("WALL", "FLOOR")
    }
}

data class DecorUser(val userId: Long, val nickname: String)

/**
 * 앱이 그릴 수 없어 **건드리지 않고 그대로 두는** 배치. 저장할 때 받은 값 그대로 다시 보낸다.
 * 저장은 방 전체를 바꾸는 방식이라, 빼고 보내면 서버에서 지워지기 때문이다.
 * - 앱의 배치 정보에 없는 새 가구(서버에 먼저 올라온 경우)
 * - 90도 단위가 아닌 방향, 숫자가 아닌 위치
 * - 옛 16칸 위치를 10×8로 맞췄더니 겹치고 빈자리도 없는 가구([toFrontRoomDecor])
 */
data class KeptPlacement(val item: DecorItem, val x: Double, val y: Double, val z: Int, val rotation: Int, val reason: String)

/** 방에 놓을 수 있는 가구 하나. 같은 가구는 [ownerCount]개까지 놓을 수 있다(멤버 중 가진 사람 수). */
data class AvailableFurniture(
    val item: DecorItem,
    /** 앱 배치 정보(10×8 방). null이면 앱이 아직 모르는 가구라 놓을 수 없다. */
    val spec: FrontFurnitureSpec?,
    val ownerCount: Int,
    /** 마지막으로 저장된 방에 놓인 개수. 편집 중 개수는 화면에서 따로 센다. */
    val placedCount: Int,
    val owners: List<DecorUser>,
)

/** 배치 가능 목록을 배경과 가구로 나눈 것. */
data class DecorChoices(
    /** 기본 방(`room_16x16`). 서버가 회원가입 때 모두에게 준다. 목록에 없으면 null. */
    val defaultBackground: DecorItem?,
    val backgrounds: List<DecorItem>,
    val furniture: List<AvailableFurniture>,
)

/**
 * 방 꾸미기 조회·저장 (api.md 8장, STEP 10-3).
 * 배치 정보([FrontRoomCatalog])는 앱 assets에서 읽으므로 화면 쪽에서 [FrontRoomCatalogs.load]로 받아 넘긴다.
 */
class DecorRepository(private val api: DqApi) {

    /** 10×8 방으로 읽기(3D 방 2단계). 옛 16칸 위치는 가장 가까운 칸으로 맞춘다([toFrontRoomDecor]). */
    suspend fun loadFront(roomId: Long, catalog: FrontRoomCatalog): ApiResult<FrontRoomDecor> =
        apiCall { api.getDecorations(roomId) }.map { it.toFrontRoomDecor(catalog) }

    /** 10×8 방 전체 저장. [thumbnailUrl]은 방 사진([uploadRoomThumbnail], null이면 예전 사진 유지). 응답(서버가 저장한 결과)으로 바꾼 상태를 돌려준다. */
    suspend fun saveFront(
        decor: FrontRoomDecor,
        catalog: FrontRoomCatalog,
        defaultBackground: DecorItem?,
        thumbnailUrl: String? = null,
    ): ApiResult<FrontRoomDecor> {
        val request = buildFrontSaveRequest(decor, catalog, defaultBackground, thumbnailUrl)
        return apiCall { api.saveDecorations(decor.roomId, request) }.map { it.toFrontRoomDecor(catalog) }
    }

    /**
     * 방 사진(JPG)을 올린다(`POST /uploads` purpose=ROOM_THUMBNAIL, API 8.2). 저장할 때만 올린다(올리고 저장하지 않은 파일은 서버가 지우지 않음).
     * 돌려주는 주소는 서버가 만든 작은 JPG(`thumbnailUrl`, 400px)이고, 없으면 올린 원본(`url`).
     */
    suspend fun uploadRoomThumbnail(jpeg: ByteArray): ApiResult<String> = apiCall {
        val part = MultipartBody.Part.createFormData("file", "room.jpg", jpeg.toRequestBody("image/jpeg".toMediaType()))
        val r = api.upload(part, PURPOSE_ROOM_THUMBNAIL)
        r.thumbnailUrl ?: r.url
    }

    suspend fun available(roomId: Long, catalog: FrontRoomCatalog): ApiResult<DecorChoices> =
        apiCall { api.listAvailableDecor(roomId) }.map { it.toChoices(catalog) }

    // ---- 개인 방 (사람마다 하나, docs/personal-room.md) ----
    // 그룹 방과 같은 모양으로 읽고 쓴다. [FrontRoomDecor.roomId]는 쓰지 않으므로 0이다.

    /** 내 방. 한 번도 저장하지 않았으면 빈 방(배경 null). */
    suspend fun loadMine(catalog: FrontRoomCatalog): ApiResult<FrontRoomDecor> =
        apiCall { api.getMyDecorations() }.map { it.toFrontRoomDecor(catalog) }

    /** 내 방 전체 저장. [thumbnailUrl]은 방 사진(null이면 보내지 않아 예전 사진 유지). */
    suspend fun saveMine(
        decor: FrontRoomDecor,
        catalog: FrontRoomCatalog,
        defaultBackground: DecorItem?,
        thumbnailUrl: String? = null,
    ): ApiResult<FrontRoomDecor> {
        val request = buildFrontSaveRequest(decor, catalog, defaultBackground, thumbnailUrl)
        return apiCall { api.saveMyDecorations(request) }.map { it.toFrontRoomDecor(catalog) }
    }

    /** 내 방에 놓을 수 있는 것: 내가 가진 가구·배경([AvailableFurniture.ownerCount] = 내가 가진 개수). */
    suspend fun availableMine(catalog: FrontRoomCatalog): ApiResult<DecorChoices> =
        apiCall { api.listMyAvailableDecor() }.map { it.toChoices(catalog) }

    /** 다른 사람 방 보기(읽기만). */
    suspend fun loadUser(userId: Long, catalog: FrontRoomCatalog): ApiResult<FrontRoomDecor> =
        apiCall { api.getUserDecorations(userId) }.map { it.toFrontRoomDecor(catalog) }

    companion object {
        const val DEFAULT_ROOM_CODE = "room_16x16"
        const val PURPOSE_ROOM_THUMBNAIL = "ROOM_THUMBNAIL"
    }
}

// ---- 서버 응답 → 앱 모델 ----

private fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(value))
    is ApiResult.Failure -> this
}

internal fun DecorItemDto.toItem() = DecorItem(itemId, name, category, code, imageUrl, thumbnailUrl)

internal fun DecorUserDto.toUser() = DecorUser(userId, nickname)

internal fun List<AvailableItemDto>.toChoices(catalog: FrontRoomCatalog): DecorChoices {
    val (bg, furniture) = partition { it.item.category in DecorItem.BACKGROUND_CATEGORIES }
    val backgrounds = bg.map { it.item.toItem() }
    return DecorChoices(
        defaultBackground = backgrounds.firstOrNull { it.code == DecorRepository.DEFAULT_ROOM_CODE },
        backgrounds = backgrounds,
        furniture = furniture.map {
            AvailableFurniture(it.item.toItem(), catalog.furniture(it.item.code), it.ownerCount, it.placedCount, it.owners.map { o -> o.toUser() })
        },
    )
}

/** 방 꾸미기 오류 안내 문구. */
object DecorErrorMessages {
    /** [language]: 지금 화면 언어("ko"/"en"). 테스트에서 영어를 확인할 때만 넘긴다. */
    fun forApi(e: ApiException, language: String = AppText.language()): String {
        if (e !is ApiException.Http) return AuthErrorMessages.forApi(e)
        // 서버 문구에는 가구 이름과 개수가 들어 있지만 한국어로만 온다. 영어 화면이면 앱 문구를 쓴다.
        val detail = e.serverMessage.takeIf { language == "ko" }
        return when (e.code) {
            ApiErrorCode.ITEM_NOT_OWNED_IN_ROOM -> detail ?: AppText.get(R.string.error_decor_over_room_owned)
            ApiErrorCode.ITEM_NOT_FOUND -> AppText.get(R.string.error_decor_item_gone)
            ApiErrorCode.FORBIDDEN -> AppText.get(R.string.error_decor_members_only)
            ApiErrorCode.ROOM_NOT_FOUND -> AppText.get(R.string.error_decor_room_not_found)
            ApiErrorCode.USER_NOT_FOUND -> AppText.get(R.string.safety_error_user_not_found)
            ApiErrorCode.ITEM_NOT_OWNED -> detail ?: AppText.get(R.string.error_decor_not_owned)
            else -> AuthErrorMessages.forApi(e)
        }
    }
}