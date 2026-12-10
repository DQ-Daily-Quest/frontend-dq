package com.dailyquest.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailyquest.app.data.auth.SessionState
import com.dailyquest.app.ui.auth.LocalAuth
import com.dailyquest.app.ui.components.Black
import com.dailyquest.app.ui.components.Bold
import com.dailyquest.app.ui.components.Btn
import com.dailyquest.app.ui.components.BtnStyle
import com.dailyquest.app.ui.components.DqScreen
import com.dailyquest.app.ui.components.Tab
import com.dailyquest.app.ui.components.TabBar
import com.dailyquest.app.ui.components.Txt
import com.dailyquest.app.ui.theme.DQColors
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dailyquest.app.data.auth.UserProfile
import com.dailyquest.app.navigation.LocalNav
import com.dailyquest.app.navigation.Routes
import com.dailyquest.app.navigation.switchTo
import com.dailyquest.app.ui.decor.MyRoomCard
import com.dailyquest.app.ui.components.DqCard
import com.dailyquest.app.ui.components.LanguageCoinActions
import com.dailyquest.app.ui.components.Medium
import com.dailyquest.app.ui.profile.ProfileViewModel
import com.dailyquest.app.ui.room.LocalAppContainer
import com.dailyquest.app.data.avatar.AvatarGender
import com.dailyquest.app.R
import com.dailyquest.app.ui.common.PolicyLinks
import com.dailyquest.app.ui.common.openExternalLink
import com.dailyquest.app.ui.avatar.ProfileFace
import com.dailyquest.app.ui.components.DqConfirmDialog
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/** 앱 시작 화면: 저장된 세션을 확인하는 동안 표시하고, 서버 확인에 실패하면 재시도를 안내한다. */
@Composable
fun SplashScreen() {
    val auth = LocalAuth.current
    val session by auth.session.collectAsStateWithLifecycle()

    DqScreen {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Txt(stringResource(R.string.app_name), size = 28f, weight = Black, color = DQColors.InkGreen)
            // 홈에서 옮겨 온 슬로건. 세션 확인 중에만 보이는 이 화면에 함께 그리므로 시작이 늦어지지 않는다.
            Txt(
                stringResource(R.string.splash_slogan), size = 14f, weight = Medium, color = Color(0xFF335442), align = TextAlign.Center,
                lineHeight = 1.5f, modifier = Modifier.padding(top = 10.dp).testTag("splashSlogan"),
            )
            val failed = session as? SessionState.BootstrapFailed
            if (failed == null) {
                CircularProgressIndicator(Modifier.padding(top = 24.dp), color = DQColors.Primary)
            } else {
                Txt(
                    if (failed.isNetwork) stringResource(R.string.splash_network_error)
                    else stringResource(R.string.splash_bootstrap_error),
                    size = 14f, color = DQColors.Muted, align = TextAlign.Center, modifier = Modifier.padding(top = 20.dp),
                )
                Btn(stringResource(R.string.common_retry), Modifier.padding(top = 20.dp).fillMaxWidth().height(50.dp)) { auth.retryBootstrap() }
                Btn(stringResource(R.string.common_logout), Modifier.padding(top = 10.dp).fillMaxWidth().height(50.dp), style = BtnStyle.Outline) { auth.logout() }
            }
        }
    }
}

/**
 * 마이페이지. 모든 값은 세션의 /users/me 응답이며, 서버가 주지 않는 값(누적 획득 코인·로그인 방식 등)은 표시하지 않는다.
 * 아바타 영역은 STEP 9에서 3D 모델로 바뀔 예정이라 닉네임 이니셜 플레이스홀더만 둔다.
 */
@Composable
fun AccountScreen() {
    val auth = LocalAuth.current
    val nav = LocalNav.current
    val context = LocalContext.current
    val vm: ProfileViewModel = viewModel(factory = ProfileViewModel.Factory(LocalAppContainer.current))
    val session by auth.session.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val profile = (session as? SessionState.Authenticated)?.profile
    val userId = profile?.userId
    // 화면에 들어올 때와 계정이 바뀔 때마다 서버 값을 다시 읽는다(다른 계정에서 승인된 보상 등 반영).
    LaunchedEffect(userId) { if (userId != null) vm.refresh() }
    var showLogoutConfirm by rememberSaveable { mutableStateOf(false) }

    DqScreen {
        Column(Modifier.fillMaxSize().testTag("myScreen")) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(start = 20.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt(stringResource(R.string.tab_my), size = 26f, weight = Black, modifier = Modifier.weight(1f))
                LanguageCoinActions(coinTag = "myCoin")
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp).testTag("myScroll")) {
                if (profile != null) {
                    ProfileCard(profile)
                    if (ui.error != null) {
                        Row(Modifier.padding(top = 10.dp).testTag("myError"), verticalAlignment = Alignment.CenterVertically) {
                            Txt(stringResource(R.string.my_refresh_failed_fmt, ui.error ?: ""), size = 12f, color = DQColors.Orange, modifier = Modifier.weight(1f))
                            Btn(stringResource(R.string.common_retry), Modifier.padding(start = 8.dp).width(88.dp).height(34.dp), style = BtnStyle.Outline, size = 12f) { vm.refresh() }
                        }
                    } else if (ui.refreshing && !ui.loaded) {
                        Txt(stringResource(R.string.common_loading), size = 12f, color = DQColors.Muted, modifier = Modifier.padding(top = 10.dp, start = 4.dp))
                    }
                    MyRoomSection(
                        onAvatar = { nav.switchTo(Routes.SHOP) },
                        onRoom = { nav.navigate(Routes.MY_ROOM_DECOR) { launchSingleTop = true } },
                    )
                    StatsRow(profile)
                    MenuGroup {
                        MenuItem(stringResource(R.string.my_profile_edit), "myEditProfile") { nav.navigate(Routes.PROFILE_EDIT) { launchSingleTop = true } }
                        if (profile.hasPassword != false) {
                            MenuItem(stringResource(R.string.my_change_password), "myChangePassword") { nav.navigate(Routes.PASSWORD_CHANGE) { launchSingleTop = true } }
                        }
                        MenuItem(stringResource(R.string.my_inventory), "myInventory") { nav.navigate(Routes.INVENTORY) { launchSingleTop = true } }
                        MenuItem(stringResource(R.string.my_coin_history), "myCoinHistory") { nav.navigate(Routes.COIN_HISTORY) { launchSingleTop = true } }
                        MenuItem(stringResource(R.string.my_blocked_users), "myBlocks") { nav.navigate(Routes.BLOCKED_USERS) { launchSingleTop = true } }
                        MenuItem(stringResource(R.string.language_settings_title), "myLanguage") { nav.navigate(Routes.LANGUAGE_SETTINGS) { launchSingleTop = true } }
                        MenuItem(stringResource(R.string.policy_terms), "myTerms") { openExternalLink(context, PolicyLinks.TERMS) }
                        MenuItem(stringResource(R.string.policy_privacy), "myPrivacy") { openExternalLink(context, PolicyLinks.PRIVACY) }
                    }
                    MenuGroup {
                        MenuItem(stringResource(R.string.common_logout), "myLogout") { showLogoutConfirm = true }
                        MenuItem(stringResource(R.string.account_deletion_guide), "myAccountDeletionGuide") { openExternalLink(context, PolicyLinks.ACCOUNT_DELETION) }
                        MenuItem(stringResource(R.string.my_withdraw), "myWithdraw", color = DQColors.Orange) { nav.navigate(Routes.WITHDRAW) { launchSingleTop = true } }
                    }
                }
            }
            TabBar(Tab.My)
        }
    }
    if (showLogoutConfirm) {
        // 메뉴를 실수로 눌러 바로 로그아웃되지 않도록 한 번 더 묻는다(QA).
        DqConfirmDialog(
            title = stringResource(R.string.logout_confirm_title),
            body = stringResource(R.string.logout_confirm_body),
            confirmLabel = stringResource(R.string.common_logout), icon = R.drawable.ic_logout,
            confirmTag = "logoutConfirm", cancelTag = "logoutCancel",
            onConfirm = { showLogoutConfirm = false; auth.logout() },
            onDismiss = { showLogoutConfirm = false },
        )
    }
}

@Composable
private fun ProfileCard(profile: UserProfile) {
    DqCard(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            // 내 아바타 얼굴. 착용을 바꾸면 세션의 내 정보가 갱신되어 바로 바뀐다(프로필 얼굴 5단계).
            ProfileFace(
                avatar = profile.avatar,
                size = 64.dp,
                modifier = Modifier.testTag("myProfileFace"),
                contentDescription = stringResource(R.string.my_avatar_face_desc),
                genderHint = AvatarGender.parse(profile.gender),
            )
            Column(Modifier.padding(start = 16.dp).weight(1f)) {
                Txt(profile.nickname, size = 20f, weight = Bold, maxLines = 1, modifier = Modifier.testTag("myNickname"))
                Txt(profile.email ?: stringResource(R.string.my_email_missing), size = 13f, color = DQColors.Muted, maxLines = 1, modifier = Modifier.padding(top = 3.dp).testTag("myEmail"))
                formatJoinDate(profile.createdAt)?.let {
                    Txt(stringResource(R.string.my_joined_date_fmt, it), size = 12f, color = DQColors.Muted, modifier = Modifier.padding(top = 2.dp).testTag("myJoinedAt"))
                }
            }
        }
    }
}

/**
 * 내 방(개인 방 P-2): 3D로 그린 내 방 카드와 "아바타 꾸미기"·"방 꾸미기" 버튼.
 * 아바타 꾸미기는 상점 아바타 탭(입어 보기·착용), 방 꾸미기는 내 방 편집 화면을 연다.
 */
@Composable
private fun MyRoomSection(onAvatar: () -> Unit, onRoom: () -> Unit) {
    Column(Modifier.padding(top = 16.dp).fillMaxWidth().testTag("myRoomSection")) {
        Txt(stringResource(R.string.my_room_section_title), size = 17f, weight = Bold, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        MyRoomCard()
        Row(Modifier.padding(top = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn(stringResource(R.string.my_avatar_customize), Modifier.weight(1f).height(44.dp).testTag("myAvatarDecorate"), style = BtnStyle.Outline, size = 14f, onClick = onAvatar)
            Btn(stringResource(R.string.my_room_customize), Modifier.weight(1f).height(44.dp).testTag("myRoomDecorate"), size = 14f, onClick = onRoom)
        }
    }
}

@Composable
private fun StatsRow(profile: UserProfile) {
    Row(Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatBox(stringResource(R.string.my_stat_streak_current), stringResource(R.string.days_count_fmt, profile.streakCurrent), "myStreak", Modifier.weight(1f))
        StatBox(stringResource(R.string.my_stat_streak_longest), stringResource(R.string.days_count_fmt, profile.streakLongest), "myLongestStreak", Modifier.weight(1f))
    }
    Row(Modifier.padding(top = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatBox(stringResource(R.string.my_stat_room_count), stringResource(R.string.rooms_count_fmt, profile.roomCount), "myRoomCount", Modifier.weight(1f))
        StatBox(stringResource(R.string.my_stat_completed_proofs), stringResource(R.string.proofs_count_fmt, profile.completedMissionCount), "myCompleted", Modifier.weight(1f))
    }
}

@Composable
private fun StatBox(label: String, value: String, tag: String, modifier: Modifier) {
    DqCard(modifier, soft = true) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp).semantics(mergeDescendants = true) {}.testTag(tag)) {
            Txt(label, size = 12f, color = DQColors.Muted)
            Txt(value, size = 20f, weight = Bold, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun MenuGroup(content: @Composable ColumnScope.() -> Unit) {
    DqCard(Modifier.padding(top = 12.dp).fillMaxWidth(), soft = true) { Column(content = content) }
}

@Composable
private fun MenuItem(label: String, tag: String, color: androidx.compose.ui.graphics.Color = DQColors.Ink, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(52.dp).clickable(onClick = onClick).padding(horizontal = 18.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(label, size = 15f, weight = Medium, color = color, modifier = Modifier.weight(1f))
        Txt("›", size = 18f, color = DQColors.Muted)
    }
}

/** 서버 가입 시각(ISO)에서 날짜만 보여 준다. 형식을 모르면 표시하지 않는다. */
internal fun formatJoinDate(iso: String?): String? {
    val m = Regex("""^(\d{4})-(\d{2})-(\d{2})""").find(iso.orEmpty()) ?: return null
    val (y, mo, d) = m.destructured
    return "$y.$mo.$d"
}
