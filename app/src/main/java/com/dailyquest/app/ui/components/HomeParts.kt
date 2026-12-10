package com.dailyquest.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.ui.platform.testTag
import com.dailyquest.app.ui.room.LocalAppContainer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailyquest.app.data.auth.SessionState
import com.dailyquest.app.ui.auth.LocalAuth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.dailyquest.app.R
import com.dailyquest.app.navigation.LocalNav
import com.dailyquest.app.navigation.Routes
import com.dailyquest.app.navigation.switchTo
import com.dailyquest.app.ui.theme.DQColors

enum class Scope { Public, Private }

/** 홈 헤더 (01 · 02 · 12 공통) — 로고, 알림, 코인, 공개/비공개 토글 */
@Composable
fun HomeHeader(scope: Scope, variantB: Boolean = false) {
    val nav = LocalNav.current
    val onScope: (Scope) -> Unit = { s ->
        val target = when {
            s == Scope.Public -> Routes.HOME_PUBLIC
            variantB -> Routes.B1_HOME
            else -> Routes.HOME
        }
        nav.switchTo(target)
    }
    val unread by LocalAppContainer.current.unreadTracker.count.collectAsStateWithLifecycle()
    val openNotifications = { nav.navigate(Routes.NOTIFICATIONS) { launchSingleTop = true }; Unit }
    Column(Modifier.fillMaxWidth().statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 16.dp, top = 10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            // 오른쪽(알림·언어·코인)이 먼저 자리를 잡고 로고·제목이 남은 폭을 쓴다.
            // 좁은 화면이나 큰 글자 설정에서는 제목 글자가 16sp까지 줄어 앱 이름을 끝까지 보여 주고(그래도 넘치면 말줄임),
            // 코인 숫자는 세로로 꺾이지 않는다(갤럭시 QA).
            Row(
                Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (variantB) DqIcon(R.drawable.ic_logo_mark_sm, 30.dp, width = 34.dp, height = 30.dp)
                else DqIcon(R.drawable.ic_logo_mark, 34.dp, width = 38.dp, height = 34.dp)
                Txt(stringResource(R.string.app_name), size = 24f, weight = Black, maxLines = 1, minSize = 12f, modifier = Modifier.weight(1f, fill = false).offset(y = (-3).dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(start = 8.dp, top = 2.dp)) {
                Box(Modifier.size(38.dp)) {
                    Box(
                        Modifier.fillMaxSize().shadow(3.dp, CircleShape, spotColor = Color.Black.copy(alpha = 0.12f))
                            .background(DQColors.White, CircleShape).clip(CircleShape).clickable { openNotifications() }.testTag("homeBell"),
                        contentAlignment = Alignment.Center,
                    ) { DqIcon(R.drawable.ic_bell_plain, 20.dp) }
                    // 배지는 서버 미확인 개수가 있을 때만 보인다.
                    UnreadBadge(unread)
                }
                // 실제 서버 코인. 쇼핑(Mock)의 가짜 잔액과 섞지 않는다.
                LanguageCoinActions(coinTag = "homeCoin")
            }
        }
        ScopeToggle(
            scope = scope,
            wide = variantB,
            onScope = onScope,
            modifier = if (variantB) Modifier.padding(top = 14.dp) else Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
fun ScopeToggle(scope: Scope, wide: Boolean, onScope: (Scope) -> Unit, modifier: Modifier = Modifier) {
    val publicLabel = stringResource(R.string.scope_public)
    val privateLabel = stringResource(R.string.scope_private)
    val outer = RoundedCornerShape(if (wide) 21.dp else 20.dp)
    Box(Modifier.fillMaxWidth().then(modifier), contentAlignment = Alignment.Center) {
        Row(
            (if (wide) Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(42.dp) else Modifier.width(168.dp).height(40.dp))
                .shadow(4.dp, outer, spotColor = Color.Black.copy(alpha = 0.14f))
                .background(DQColors.White, outer)
                .padding(4.dp),
        ) {
            listOf(Scope.Public to publicLabel, Scope.Private to privateLabel).forEach { (s, label) ->
                val on = s == scope
                val icon = when {
                    s == Scope.Public && on -> R.drawable.ic_globe_white
                    s == Scope.Public -> if (wide) R.drawable.ic_globe_gray else R.drawable.ic_globe
                    on -> R.drawable.ic_lock_white
                    else -> R.drawable.ic_lock
                }
                val shape = RoundedCornerShape(if (wide) 17.dp else 16.dp)
                Row(
                    Modifier.weight(1f).fillMaxHeight().clip(shape)
                        .background(if (on) DQColors.Primary else Color.Transparent)
                        .testTag(if (s == Scope.Public) "scopePublic" else "scopePrivate")
                        .clickable(role = Role.Tab) { if (!on) onScope(s) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                ) {
                    DqIcon(icon, if (on) 14.dp else 16.dp)
                    Txt(
                        label, size = if (wide) 14f else 13f, weight = if (on) Bold else Medium,
                        color = if (on) DQColors.White else if (wide) DQColors.Muted else DQColors.Ink,
                    )
                }
            }
        }
    }
}

/** 서버 미확인 알림 수 배지. 0이면 그리지 않는다. */
@Composable
private fun BoxScope.UnreadBadge(count: Int) {
    if (count <= 0) return
    Box(
        Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp).defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
            .background(DQColors.Orange, CircleShape).testTag("notificationBadge"),
        contentAlignment = Alignment.Center,
    ) { Txt(if (count > 99) "99+" else count.toString(), size = 9.5f, weight = Bold, color = DQColors.White, modifier = Modifier.padding(horizontal = 3.dp)) }
}
