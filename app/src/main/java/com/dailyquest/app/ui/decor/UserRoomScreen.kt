package com.dailyquest.app.ui.decor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailyquest.app.data.auth.SessionState
import com.dailyquest.app.ui.auth.LocalAuth
import com.dailyquest.app.R
import com.dailyquest.app.navigation.LocalNav
import com.dailyquest.app.ui.avatar.ProfileFace
import com.dailyquest.app.ui.avatar.rememberUserFaces
import com.dailyquest.app.ui.components.Bold
import com.dailyquest.app.ui.components.Btn
import com.dailyquest.app.ui.components.BtnStyle
import com.dailyquest.app.ui.components.DqScreen
import com.dailyquest.app.ui.components.NavHeader
import com.dailyquest.app.ui.components.Txt
import com.dailyquest.app.data.safety.ReportTarget
import com.dailyquest.app.ui.safety.SafetyDone
import com.dailyquest.app.ui.safety.rememberSafety
import com.dailyquest.app.ui.theme.DQColors

/**
 * 다른 사람 방 보기 (개인 방 P-3). 방 화면의 멤버 얼굴, 인증 상세의 작성자를 누르면 연다.
 * 그 사람 얼굴·이름과 3D 방을 보여 준다. 보기만 하고(꾸미기 버튼 없음), 방을 누르면 크게 보기.
 * 방 아래에 "신고하기"(사용자 신고)·"차단하기"(사용자 신고·차단, api.md 13장). 내 방이면 두지 않는다.
 */
@Composable
fun UserRoomScreen(userId: Long, name: String) {
    val nav = LocalNav.current
    val face = rememberUserFaces(listOf(userId))[userId]
    val session by LocalAuth.current.session.collectAsStateWithLifecycle()
    val isMe = (session as? SessionState.Authenticated)?.profile?.userId == userId
    val reportTitle = stringResource(R.string.safety_report_user_confirm_title_fmt, name)
    // 신고·차단(공용 창). 차단했으면 그 사람 방에 머물지 않는다. 신고만 하면 그대로 있다.
    val safety = rememberSafety("user-$userId") { if (it is SafetyDone.Blocked) nav.popBackStack() }

    DqScreen {
        Column(Modifier.fillMaxSize().testTag("userRoom")) {
            NavHeader(stringResource(R.string.user_room_title_fmt, name), onBack = { nav.popBackStack() })
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ProfileFace(face, 48.dp, contentDescription = stringResource(R.string.room_manage_member_avatar_desc_fmt, name))
                    Txt(name, size = 18f, weight = Bold, maxLines = 1, modifier = Modifier.testTag("userRoomName"))
                }
                UserRoomCard(userId, Modifier.fillMaxWidth())
                Txt(stringResource(R.string.user_room_hint_tap_to_expand), size = 12f, color = DQColors.Muted)
                if (!isMe) {
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Btn(stringResource(R.string.safety_report_action), Modifier.weight(1f).height(46.dp).testTag("userReport"), style = BtnStyle.Report, size = 14f, onClick = { safety.openReport(ReportTarget.USER, userId, reportTitle) })
                        Btn(stringResource(R.string.safety_block_action), Modifier.weight(1f).height(46.dp).testTag("userBlock"), style = BtnStyle.Danger, size = 14f, onClick = { safety.openBlock(userId, name) })
                    }
                }
            }
        }
    }

}
