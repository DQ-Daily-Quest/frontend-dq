package com.dailyquest.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dailyquest.app.R
import com.dailyquest.app.navigation.LocalNav
import com.dailyquest.app.navigation.Routes
import com.dailyquest.app.navigation.backOrHome
import com.dailyquest.app.navigation.switchTo
import com.dailyquest.app.ui.theme.DQColors

/** 화면 루트 — 배경색 + (옵션) 상단 상태바 여백 */
@Composable
fun DqScreen(
    modifier: Modifier = Modifier,
    background: Color = DQColors.Bg,
    statusBarPadding: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .fillMaxSize()
            .background(background)
            .then(if (statusBarPadding) Modifier.statusBarsPadding() else Modifier),
        content = content,
    )
}

/** 상단 내비 — 뒤로가기 + 가운데 타이틀 (+ 오른쪽 요소) */
@Composable
fun NavHeader(
    title: String,
    divider: Boolean = false,
    onBack: (() -> Unit)? = null,
    right: (@Composable RowScope.() -> Unit)? = null,
    /** 제목 양쪽 여백. 오른쪽 내용이 넓으면 키워 제목이 겹치지 않게 한다. */
    titlePadding: Dp = 60.dp,
) {
    val nav = LocalNav.current
    Box(
        Modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(DQColors.Bg)
            .then(
                if (divider) Modifier.drawBehind {
                    drawLine(DQColors.Soft, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                } else Modifier
            ),
    ) {
        DqIcon(
            R.drawable.ic_back, 26.dp,
            Modifier
                .offset(14.dp, 12.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button) { onBack?.invoke() ?: nav.backOrHome() },
        )
        Txt(
            title, size = 17f, weight = Bold, align = TextAlign.Center, maxLines = 1,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = titlePadding).offset(y = (-2).dp),
        )
        if (right != null) {
            Row(
                Modifier.align(Alignment.CenterEnd).padding(end = if (titlePadding > 60.dp) 8.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (titlePadding > 60.dp) 4.dp else 8.dp),
                content = right,
            )
        }
    }
}

/** 하단 고정 CTA 영역 */
@Composable
fun BoxScope.BottomCta(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 26.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/* ---------- 탭바 (홈 · 미션 · 쇼핑 · 마이) ---------- */
enum class Tab { Home, Mission, Shop, My }

private data class TabSpec(val tab: Tab, val label: String, @DrawableRes val icon: Int, @DrawableRes val iconActive: Int)

/** set = "a" (01~08 화면) / "b" (12~16 화면) — 탭이 이동할 화면 묶음 */
@Composable
fun TabBar(active: Tab, modifier: Modifier = Modifier, set: String = "a") {
    val nav = LocalNav.current
    val tabs = listOf(
        TabSpec(Tab.Home, stringResource(R.string.tab_home), R.drawable.ic_tab_home, R.drawable.ic_tab_home_active),
        TabSpec(Tab.Mission, stringResource(R.string.tab_mission), R.drawable.ic_tab_mission, R.drawable.ic_tab_mission),
        TabSpec(Tab.Shop, stringResource(R.string.tab_shop), R.drawable.ic_tab_shop, R.drawable.ic_tab_shop_active),
        TabSpec(Tab.My, stringResource(R.string.tab_my), R.drawable.ic_tab_my, R.drawable.ic_tab_my),
    )
    val routes = if (set == "b") {
        mapOf(Tab.Home to Routes.B1_HOME, Tab.Mission to Routes.B3_MISSION_VERIFY, Tab.Shop to Routes.B5_SHOP, Tab.My to Routes.MY)
    } else {
        mapOf(Tab.Home to Routes.HOME, Tab.Mission to Routes.MISSIONS, Tab.Shop to Routes.SHOP, Tab.My to Routes.MY)
    }
    val shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    Row(
        modifier
            .fillMaxWidth()
            .shadow(8.dp, shape, ambientColor = Color.Black.copy(alpha = 0.04f), spotColor = Color.Black.copy(alpha = 0.10f))
            .background(DQColors.White, shape)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 14.dp),
    ) {
        tabs.forEach { t ->
            val on = t.tab == active
            Column(
                Modifier
                    .weight(1f)
                    .testTag("tab${t.tab.name}")
                    .clickable(role = Role.Tab) {
                        if (!on) routes[t.tab]?.let { nav.switchTo(it) }
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box {
                    DqIcon(if (on) t.iconActive else t.icon, 26.dp)
                    if (t.tab == Tab.Mission) {
                        DqIcon(R.drawable.ic_badge_dot, 7.dp, Modifier.align(Alignment.TopEnd).offset(6.dp, (-2).dp))
                    }
                }
                Txt(t.label, size = 11f, weight = if (on) Bold else Medium, color = if (on) DQColors.PrimaryStrong else DQColors.Muted2)
            }
        }
    }
}
