package com.dailyquest.app.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.dailyquest.app.R
import com.dailyquest.app.data.mission.MissionTime
import com.dailyquest.app.data.proof.ProofStatus
import com.dailyquest.app.data.shop.CoinReason
import com.dailyquest.app.data.shop.ItemCategory
import com.dailyquest.app.data.shop.ItemType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val KST: TimeZone = TimeZone.getTimeZone("Asia/Seoul")

@Composable
fun ItemType.localizedLabel(): String = when (this) {
    ItemType.AVATAR -> stringResource(R.string.shop_type_avatar)
    ItemType.FURNITURE -> stringResource(R.string.shop_type_furniture)
    ItemType.UNKNOWN -> stringResource(R.string.shop_type_other)
}

@Composable
fun ItemCategory.localizedLabel(): String = when (this) {
    ItemCategory.HAIR -> stringResource(R.string.shop_category_hair)
    ItemCategory.EYES -> stringResource(R.string.shop_category_eyes)
    ItemCategory.SKIN -> stringResource(R.string.shop_category_skin)
    ItemCategory.TOP -> stringResource(R.string.shop_category_top)
    ItemCategory.BOTTOM -> stringResource(R.string.shop_category_bottom)
    ItemCategory.SHOES -> stringResource(R.string.shop_category_shoes)
    ItemCategory.HAT -> stringResource(R.string.shop_category_hat)
    ItemCategory.DESK -> stringResource(R.string.shop_category_desk)
    ItemCategory.CHAIR -> stringResource(R.string.shop_category_chair)
    ItemCategory.BED -> stringResource(R.string.shop_category_bed)
    ItemCategory.STORAGE -> stringResource(R.string.shop_category_storage)
    ItemCategory.DECO -> stringResource(R.string.shop_category_deco)
    ItemCategory.WALL -> stringResource(R.string.shop_category_wall)
    ItemCategory.FLOOR -> stringResource(R.string.shop_category_floor)
    ItemCategory.UNKNOWN -> stringResource(R.string.shop_category_other)
}

@Composable
fun CoinReason.localizedLabel(): String = when (this) {
    CoinReason.MISSION_REWARD -> stringResource(R.string.shop_coin_reason_mission_reward)
    CoinReason.STREAK_BONUS -> stringResource(R.string.shop_coin_reason_streak_bonus)
    CoinReason.PURCHASE -> stringResource(R.string.shop_coin_reason_purchase)
    CoinReason.UNKNOWN -> stringResource(R.string.shop_coin_reason_unknown)
}

@Composable
fun ProofStatus.localizedLabel(): String = when (this) {
    ProofStatus.PENDING -> stringResource(R.string.proof_status_pending)
    ProofStatus.APPROVED -> stringResource(R.string.proof_status_approved)
    ProofStatus.REJECTED -> stringResource(R.string.proof_status_rejected)
    ProofStatus.EXPIRED -> stringResource(R.string.proof_status_expired)
    ProofStatus.UNKNOWN -> stringResource(R.string.proof_status_unknown)
}

@Composable
fun MissionTime.Remaining.localizedLabel(): String = when (unit) {
    MissionTime.RemainingUnit.EXPIRED -> stringResource(R.string.mission_due_expired)
    MissionTime.RemainingUnit.UNDER_MINUTE -> stringResource(R.string.mission_due_within_minute)
    MissionTime.RemainingUnit.MINUTES -> stringResource(R.string.mission_due_minutes_remaining_fmt, value)
    MissionTime.RemainingUnit.HOURS -> stringResource(R.string.mission_due_hours_remaining_fmt, value)
    MissionTime.RemainingUnit.DAYS -> stringResource(R.string.mission_due_days_remaining_fmt, value)
}

@Composable
fun proofStatusLabel(raw: String?): String = ProofStatus.parse(raw).localizedLabel()

@Composable
fun localizedKstDateTime(epochMs: Long): String {
    val locale = LocalConfiguration.current.locales.get(0) ?: Locale.getDefault()
    val pattern = stringResource(R.string.mission_kst_datetime_pattern)
    return SimpleDateFormat(pattern, locale).apply { timeZone = KST }.format(Date(epochMs))
}