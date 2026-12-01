package com.dailyquest.app.ui.decor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.dailyquest.app.navigation.LocalNav
import com.dailyquest.app.ui.avatar.ProfileFace
import com.dailyquest.app.ui.avatar.rememberUserFaces
import com.dailyquest.app.ui.components.Bold
import com.dailyquest.app.ui.components.DqScreen
import com.dailyquest.app.ui.components.NavHeader
import com.dailyquest.app.ui.components.Txt
import com.dailyquest.app.ui.theme.DQColors

/**
 * 다른 사람 방 보기 (개인 방 P-3). 방 화면의 멤버 얼굴, 인증 상세의 작성자를 누르면 연다.
 * 그 사람 얼굴·이름과 3D 방을 보여 준다. 보기만 하고(꾸미기 버튼 없음), 방을 누르면 크게 보기.
 */
@Composable
fun UserRoomScreen(userId: Long, name: String) {
    val nav = LocalNav.current
    val face = rememberUserFaces(listOf(userId))[userId]
    DqScreen {
        Column(Modifier.fillMaxSize().testTag("userRoom")) {
            NavHeader("${name}님의 방", onBack = { nav.popBackStack() })
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ProfileFace(face, 48.dp, contentDescription = "$name 아바타")
                    Txt(name, size = 18f, weight = Bold, maxLines = 1, modifier = Modifier.testTag("userRoomName"))
                }
                UserRoomCard(userId, Modifier.fillMaxWidth())
                Txt("방을 누르면 크게 볼 수 있어요.", size = 12f, color = DQColors.Muted)
            }
        }
    }
}
