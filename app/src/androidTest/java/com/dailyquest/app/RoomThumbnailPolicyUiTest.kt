package com.dailyquest.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.dailyquest.app.ui.room.RoomThumbnailImage
import org.junit.Rule
import org.junit.Test

class RoomThumbnailPolicyUiTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun nullThumbnailUsesHouseFallback() {
        compose.setContent {
            Box(Modifier.size(96.dp)) {
                RoomThumbnailImage(
                    thumbnailUrl = null,
                    fallbackHouse = R.drawable.img_village_house_1,
                    modifier = Modifier.fillMaxSize(),
                    fallbackTestTag = "roomThumbFallback",
                )
            }
        }

        compose.onNodeWithTag("roomThumbFallback", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun imageLoadingFailureKeepsHouseFallback() {
        compose.setContent {
            Box(Modifier.size(96.dp)) {
                RoomThumbnailImage(
                    // Unreachable host/port to simulate load failure for an absolute URL.
                    thumbnailUrl = "https://127.0.0.1:1/rooms/default/fail.png",
                    fallbackHouse = R.drawable.img_village_house_2,
                    modifier = Modifier.fillMaxSize(),
                    fallbackTestTag = "roomThumbFallback",
                )
            }
        }

        compose.onNodeWithTag("roomThumbFallback", useUnmergedTree = true).assertIsDisplayed()
    }
}

