package com.dailyquest.app.data.shop

import com.dailyquest.app.R
import com.dailyquest.app.data.settings.AppText
import com.dailyquest.app.data.auth.AuthErrorMessages
import com.dailyquest.app.data.remote.ApiErrorCode
import com.dailyquest.app.data.remote.ApiException

/** 상점·인벤토리 서버 오류 코드를 지금 앱 언어의 안내로 바꾼다. 분기는 message가 아니라 code로 한다. */
object ShopErrorMessages {
    fun forApi(e: ApiException): String {
        if (e !is ApiException.Http) return AuthErrorMessages.forApi(e)
        return when (e.code) {
            ApiErrorCode.INSUFFICIENT_COINS -> AppText.get(R.string.error_insufficient_coins)
            ApiErrorCode.ITEM_ALREADY_OWNED -> AppText.get(R.string.shop_msg_already_owned)
            ApiErrorCode.ITEM_NOT_FOUND -> AppText.get(R.string.error_item_not_found)
            else -> if (e.status == 404) AppText.get(R.string.error_shop_item_missing) else AuthErrorMessages.forApi(e)
        }
    }

    /** 구매 요청의 결과를 알 수 없을 때(응답 유실·타임아웃·서버 오류) 쓰는 안내. */
    val PURCHASE_UNCONFIRMED: String get() = AppText.get(R.string.error_purchase_unconfirmed)
    val PURCHASE_NOT_APPLIED: String get() = AppText.get(R.string.error_purchase_not_applied)
}
