package com.dailyquest.app.ui.room

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import com.dailyquest.app.data.remote.ApiConfig
import com.dailyquest.app.ui.components.DqImage
import com.dailyquest.app.ui.proof.RemoteImage
import com.dailyquest.app.ui.village.villageHouseDrawable

@DrawableRes
fun roomFallbackHouseDrawable(roomId: Long): Int = villageHouseDrawable(roomId)

fun normalizedRoomThumbnailUrl(url: String?): String? = ApiConfig.resolveFileUrl(url)

fun resolveRoomThumbnailUrl(summaryThumbnailUrl: String?, detailThumbnailUrl: String? = null): String? =
    normalizedRoomThumbnailUrl(detailThumbnailUrl) ?: normalizedRoomThumbnailUrl(summaryThumbnailUrl)

@Composable
fun RoomThumbnailImage(
    thumbnailUrl: String?,
    @DrawableRes fallbackHouse: Int,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    fallbackTestTag: String? = null,
) {
    val nullFallbackModifier = if (fallbackTestTag != null) modifier.testTag(fallbackTestTag) else modifier
    val normalizedUrl = normalizedRoomThumbnailUrl(thumbnailUrl)
    if (normalizedUrl == null) {
        DqImage(fallbackHouse, nullFallbackModifier, scale = contentScale)
        return
    }

    RemoteImage(
        url = normalizedUrl,
        modifier = modifier,
        contentScale = contentScale,
        placeholder = "",
        fallback = {
            val taggedFallback = if (fallbackTestTag != null) Modifier.matchParentSize().testTag(fallbackTestTag) else Modifier.matchParentSize()
            DqImage(fallbackHouse, taggedFallback, scale = contentScale)
        },
    )
}
