package com.dailyquest.app.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.alpha
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailyquest.app.data.auth.social.SocialProvider
import com.dailyquest.app.ui.auth.LocalAuth
import com.dailyquest.app.ui.auth.SignupOutcome
import com.dailyquest.app.ui.auth.AUTH_ERROR_PASSWORD_REQUIRED
import com.dailyquest.app.ui.auth.AUTH_NOTICE_SIGNUP_COMPLETE_LOGIN
import com.dailyquest.app.data.auth.AuthValidator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.dailyquest.app.R
import com.dailyquest.app.ui.room.LocalAppContainer
import com.dailyquest.app.ui.avatar.CharacterCreateViewModel
import com.dailyquest.app.ui.avatar.AvatarView
import com.dailyquest.app.data.avatar.AvatarGender
import com.dailyquest.app.data.avatar.AvatarDefaults
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dailyquest.app.navigation.LocalNav
import com.dailyquest.app.navigation.Routes
import com.dailyquest.app.ui.components.Black
import com.dailyquest.app.ui.components.Bold
import com.dailyquest.app.ui.components.Chip
import com.dailyquest.app.ui.components.BottomCta
import com.dailyquest.app.ui.components.Btn
import com.dailyquest.app.ui.components.BtnStyle
import com.dailyquest.app.ui.components.DqAvatar
import com.dailyquest.app.ui.components.DqIcon
import com.dailyquest.app.ui.components.DqImage
import com.dailyquest.app.ui.components.DqProgress
import com.dailyquest.app.ui.components.DqScreen
import com.dailyquest.app.ui.components.DqTextField
import com.dailyquest.app.ui.components.FormBody
import com.dailyquest.app.ui.components.LanguageSwitcher
import com.dailyquest.app.ui.components.Medium
import com.dailyquest.app.ui.components.NavHeader
import com.dailyquest.app.ui.components.Scaled
import com.dailyquest.app.ui.components.Txt
import com.dailyquest.app.ui.components.at
import com.dailyquest.app.ui.common.PolicyLinks
import com.dailyquest.app.ui.common.openExternalLink
import com.dailyquest.app.ui.theme.DQColors

/** 09 · A1 로그인 */
@Composable
fun LoginScreen() {
    val nav = LocalNav.current
    val auth = LocalAuth.current
    val context = LocalContext.current
    val ui by auth.ui.collectAsStateWithLifecycle()
    var email by remember { mutableStateOf("") }
    var pw by remember { mutableStateOf("") }
    var showPw by remember { mutableStateOf(false) }
    val session by auth.session.collectAsStateWithLifecycle()
    val logoutNotice = when ((session as? com.dailyquest.app.data.auth.SessionState.Unauthenticated)?.reason) {
        com.dailyquest.app.data.auth.LogoutReason.PASSWORD_CHANGED -> stringResource(R.string.auth_logout_notice_password_changed)
        com.dailyquest.app.data.auth.LogoutReason.WITHDRAWN -> stringResource(R.string.auth_logout_notice_withdrawn)
        com.dailyquest.app.data.auth.LogoutReason.WITHDRAW_UNCONFIRMED -> stringResource(R.string.auth_logout_notice_withdraw_unconfirmed)
        else -> null
    }

    DqScreen(statusBarPadding = false) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 32.dp)) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                val s = maxWidth.value / 390f
                Box(Modifier.fillMaxWidth().height((296 * s).dp)) {
                    DqImage(R.drawable.img_village_map, Modifier.fillMaxSize())
                    Column(
                        Modifier.padding(horizontal = 24.dp).offset(y = (105 * s).dp).fillMaxWidth().height(112.dp)
                            .shadow(12.dp, RoundedCornerShape(22.dp), spotColor = Color(0xFF14331F).copy(alpha = 0.3f))
                            .background(Color(0xF0FFFFF7), RoundedCornerShape(22.dp)),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DqIcon(R.drawable.ic_logo_mark, 34.dp, width = 38.dp, height = 34.dp)
                            Txt(stringResource(R.string.app_name), size = 28f, weight = Black, color = Color(0xFF144029))
                        }
                        Txt(stringResource(R.string.splash_slogan), size = 13f, weight = Medium, color = Color(0xFF335442), modifier = Modifier.padding(top = 12.dp))
                    }
                    DqImage(R.drawable.img_avatar_story_md_1, Modifier.offset((98 * s).dp, (222 * s).dp).size(40.dp))
                    DqAvatar(R.drawable.img_avatar_girl, 40.dp, Modifier.offset((254 * s).dp, (222 * s).dp))
                }
                }

                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
                Txt(stringResource(R.string.auth_login_email_label), size = 13f, weight = Bold, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
                DqTextField(email, { email = it.trim() }, stringResource(R.string.auth_login_email_hint), radius = 16.dp, keyboardType = KeyboardType.Email, leading = R.drawable.ic_mail, shadow = true)
                Txt(stringResource(R.string.auth_login_password_label), size = 13f, weight = Bold, modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 6.dp))
                DqTextField(
                    pw, { pw = it }, stringResource(R.string.auth_login_password_hint), radius = 16.dp, secure = !showPw, keyboardType = KeyboardType.Password,
                    leading = R.drawable.ic_lock_gray, shadow = true,
                    trailing = { DqIcon(R.drawable.ic_eye, 20.dp, Modifier.clip(CircleShape).clickable { showPw = !showPw }) },
                )
                FormMessage(ui.error, ui.notice ?: logoutNotice)
                Btn(
                    if (ui.loading) stringResource(R.string.auth_login_loading) else stringResource(R.string.auth_login_action),
                    Modifier.padding(top = 18.dp).fillMaxWidth().height(54.dp), size = 16f, enabled = !ui.loading,
                ) { auth.login(email, pw) }

                Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(110.dp).testTag("forgotPassword").clickable { nav.navigate(Routes.PASSWORD_RESET) { launchSingleTop = true } }, contentAlignment = Alignment.Center) { Txt(stringResource(R.string.auth_login_forgot_password), size = 13f, color = DQColors.Muted) }
                    Box(Modifier.padding(horizontal = 14.dp).size(1.dp, 14.dp).background(DQColors.Soft))
                    Box(Modifier.width(110.dp).clickable { nav.navigate(Routes.SIGNUP_INFO) }, contentAlignment = Alignment.Center) {
                        Txt(stringResource(R.string.auth_login_sign_up), size = 13f, weight = Bold, color = DQColors.Green)
                    }
                }

                Row(Modifier.padding(top = 25.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(1.dp).background(DQColors.Soft))
                    Txt(stringResource(R.string.auth_login_social_title), size = 12f, color = DQColors.Muted, modifier = Modifier.padding(horizontal = 18.dp))
                    Box(Modifier.weight(1f).height(1.dp).background(DQColors.Soft))
                }
                Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SocialButton(stringResource(R.string.auth_login_with_kakao), R.drawable.ic_brand_kakao, Color(0xFFFEE500), enabled = !ui.loading) {
                        auth.socialLogin(SocialProvider.KAKAO, context)
                    }
                    SocialButton(stringResource(R.string.auth_login_with_google), R.drawable.ic_brand_google, Color.White, border = true, enabled = !ui.loading) {
                        auth.socialLogin(SocialProvider.GOOGLE, context)
                    }
                }
                }
            }
            LanguageSwitcher(
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 8.dp, end = 12.dp),
                tagPrefix = "loginLanguage",
            )
        }
    }
}

/** 서버 인증 오류/안내 문구 (오류는 주황, 안내는 초록) */
@Composable
private fun FormMessage(error: String?, notice: String?) {
    val text = localizeAuthMessage(error ?: notice) ?: return
    Txt(
        text, size = 12.5f, weight = Medium, color = if (error != null) DQColors.Orange else DQColors.Green,
        modifier = Modifier.padding(start = 4.dp, top = 12.dp),
    )
}

@Composable
private fun localizeAuthMessage(message: String?): String? = when (message) {
    AUTH_ERROR_PASSWORD_REQUIRED -> stringResource(R.string.auth_error_password_required)
    AUTH_NOTICE_SIGNUP_COMPLETE_LOGIN -> stringResource(R.string.auth_notice_signup_complete_login)
    else -> message
}

@Composable
private fun SocialButton(label: String, @DrawableRes icon: Int, bg: Color, text: Color = DQColors.Ink, border: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.fillMaxWidth().height(50.dp).clip(shape).background(bg)
            .then(if (border) Modifier.border(1.dp, DQColors.Line, shape) else Modifier)
            .alpha(if (enabled) 1f else 0.5f).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        DqIcon(icon, 20.dp, Modifier.align(Alignment.CenterStart).padding(start = 18.dp).size(20.dp))
        Txt(label, size = 14.5f, weight = Bold, color = text)
    }
}

/* ---------- 회원가입 공통 헤더 ---------- */
@Composable
private fun SignupHeader(step: Int) {
    NavHeader(stringResource(R.string.auth_signup_title), right = { Txt("$step / 2", size = 13f, weight = Bold, color = DQColors.Green) })
    DqProgress(step / 2f, Modifier.padding(horizontal = 16.dp).offset(y = (-2).dp), height = 4.dp)
}

@Composable
private fun SignupTitle(text: String) {
    Txt(text, size = 22f, weight = Bold, lineHeight = 1.35f, modifier = Modifier.padding(start = 4.dp, top = 20.dp))
}

private data class Term(val labelRes: Int, val required: Boolean = true, val url: String? = null)

private val TERMS = listOf(
    Term(R.string.auth_signup_term_required_service, url = PolicyLinks.TERMS),
    Term(R.string.auth_signup_term_required_privacy, url = PolicyLinks.PRIVACY),
    Term(R.string.auth_signup_term_required_age_14),
)

/** 10 · A2 회원가입 · 정보 입력 */
@Composable
fun SignupInfoScreen() {
    val nav = LocalNav.current
    val auth = LocalAuth.current
    val context = LocalContext.current
    val ui by auth.ui.collectAsStateWithLifecycle()
    var email by remember { mutableStateOf("") }
    var pw by remember { mutableStateOf("") }
    var pw2 by remember { mutableStateOf("") }
    var nick by remember { mutableStateOf("") }
    var show1 by remember { mutableStateOf(false) }
    var show2 by remember { mutableStateOf(false) }
    val agree = remember { mutableStateListOf(*List(TERMS.size) { false }.toTypedArray()) }
    val all = TERMS.indices.all { i -> !TERMS[i].required || agree[i] }
    var localError by remember { mutableStateOf<String?>(null) }
    val passwordMismatchMessage = stringResource(R.string.auth_signup_error_password_mismatch)
    val requiredTermsMessage = stringResource(R.string.auth_signup_error_required_terms)

    LaunchedEffect(ui.signupOutcome) {
        when (ui.signupOutcome) {
            SignupOutcome.LOGGED_IN -> nav.navigate(Routes.SIGNUP_AVATAR)
            SignupOutcome.NEEDS_LOGIN -> nav.navigate(Routes.LOGIN) { popUpTo(Routes.LOGIN) { inclusive = true } }
            null -> return@LaunchedEffect
        }
        auth.consumeSignupOutcome()
    }
    DisposableEffect(Unit) {
        onDispose { if (auth.ui.value.signupOutcome == null && auth.ui.value.notice == null) auth.clearMessages() }
    }

    DqScreen {
        Column(Modifier.fillMaxSize()) {
            SignupHeader(1)
            FormBody(top = 0.dp) {
                SignupTitle(stringResource(R.string.auth_signup_welcome_title))

                Label(stringResource(R.string.auth_login_email_label), top = 16.dp)
                DqTextField(email, { email = it.trim() }, stringResource(R.string.auth_login_email_hint), radius = 16.dp, weight = FontWeight.Medium, keyboardType = KeyboardType.Email, shadow = true)
                Hint(stringResource(R.string.auth_signup_email_note))
                Label(stringResource(R.string.auth_login_password_label))
                DqTextField(pw, { pw = it }, stringResource(R.string.auth_signup_password_hint), radius = 16.dp, secure = !show1, keyboardType = KeyboardType.Password, shadow = true,
                    trailing = { DqIcon(R.drawable.ic_eye, 20.dp, Modifier.clip(CircleShape).clickable { show1 = !show1 }) })
                Hint(stringResource(R.string.auth_signup_password_format_hint))
                Label(stringResource(R.string.auth_signup_password_confirm_label), top = 6.dp)
                DqTextField(pw2, { pw2 = it }, stringResource(R.string.auth_signup_password_confirm_hint), radius = 16.dp, secure = !show2, keyboardType = KeyboardType.Password, shadow = true,
                    trailing = { DqIcon(R.drawable.ic_eye, 20.dp, Modifier.clip(CircleShape).clickable { show2 = !show2 }) })
                Label(stringResource(R.string.profile_label_nickname))
                DqTextField(nick, { nick = it }, stringResource(R.string.auth_signup_nickname_hint), radius = 16.dp, maxLength = 12, shadow = true)
                Hint(stringResource(R.string.auth_signup_nickname_note))

                SignupTermsCard(agree = agree, all = all, context = context)
                FormMessage(localError ?: ui.error, null)
            }
        }
        BottomCta {
            Btn(if (ui.loading) stringResource(R.string.auth_signup_loading) else stringResource(R.string.auth_signup_next), Modifier.weight(1f).height(54.dp), size = 16f, enabled = !ui.loading) {
                localError = when {
                    AuthValidator.email(email) != null -> AuthValidator.email(email)
                    AuthValidator.password(pw) != null -> AuthValidator.password(pw)
                    pw != pw2 -> passwordMismatchMessage
                    AuthValidator.nickname(nick) != null -> AuthValidator.nickname(nick)
                    !TERMS.indices.all { i -> !TERMS[i].required || agree[i] } -> requiredTermsMessage
                    else -> null
                }
                if (localError == null) {
                    auth.clearMessages()
                    auth.signup(email, pw, nick)
                }
            }
        }
    }
}

@Composable
private fun Label(text: String, top: androidx.compose.ui.unit.Dp = 12.dp) =
    Txt(text, size = 13f, weight = Bold, modifier = Modifier.padding(start = 4.dp, top = top, bottom = 6.dp))

@Composable
private fun Hint(text: String) = Txt(text, size = 11.5f, color = DQColors.Muted, modifier = Modifier.padding(start = 4.dp, top = 6.dp))

@Composable
private fun SignupTermsCard(agree: MutableList<Boolean>, all: Boolean, context: android.content.Context) {
    Column(
        Modifier.padding(top = 12.dp).fillMaxWidth().background(DQColors.Soft, RoundedCornerShape(16.dp))
            .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 6.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { val v = !all; for (i in agree.indices) agree[i] = v }.padding(bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(22.dp).background(if (all) DQColors.Primary else Color(0xFFC9D3CB), CircleShape), contentAlignment = Alignment.Center) {
                DqIcon(R.drawable.ic_check_white_12, 12.dp)
            }
            Txt(stringResource(R.string.auth_signup_agree_all), size = 15f, weight = Bold)
        }
        TERMS.forEachIndexed { i, t ->
            val checked = agree[i]
            Row(
                Modifier.fillMaxWidth().height(32.dp).padding(start = 2.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DqIcon(
                    if (checked) R.drawable.ic_check_on else R.drawable.ic_check_off,
                    18.dp,
                    Modifier.clickable { agree[i] = !checked }.testTag("signupTermCheck-$i"),
                )
                Txt(
                    stringResource(t.labelRes),
                    size = 13f,
                    color = if (checked) DQColors.Ink else DQColors.Muted,
                    modifier = Modifier.weight(1f).clickable {
                        if (t.url != null) openExternalLink(context, t.url) else agree[i] = !checked
                    }.testTag("signupTermLabel-$i"),
                )
                if (t.url != null) {
                    DqIcon(R.drawable.ic_chevron_right, 16.dp, Modifier.clickable { openExternalLink(context, t.url) }.testTag("signupTermLink-$i"))
                }
            }
        }
    }
}

@Composable
fun SocialSignupConsentScreen() {
    val nav = LocalNav.current
    val auth = LocalAuth.current
    val ui by auth.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val agree = remember { mutableStateListOf(*List(TERMS.size) { false }.toTypedArray()) }
    val all = TERMS.indices.all { i -> !TERMS[i].required || agree[i] }
    var localError by remember { mutableStateOf<String?>(null) }
    val requiredTermsMessage = stringResource(R.string.auth_signup_error_required_terms)

    DqScreen {
        Column(Modifier.fillMaxSize()) {
            SignupHeader(1)
            FormBody(top = 0.dp) {
                SignupTitle(stringResource(R.string.auth_social_consent_title))
                Hint(stringResource(R.string.auth_social_consent_description))
                SignupTermsCard(agree = agree, all = all, context = context)
                FormMessage(localError ?: ui.error, null)
            }
        }
        BottomCta {
            Btn(stringResource(R.string.auth_signup_next), Modifier.weight(1f).height(54.dp), size = 16f, enabled = !ui.loading) {
                localError = if (TERMS.indices.all { i -> !TERMS[i].required || agree[i] }) null else requiredTermsMessage
                if (localError == null) {
                    auth.consumeSocialSignupGate()
                    nav.navigate(Routes.SIGNUP_AVATAR) { launchSingleTop = true }
                }
            }
        }
    }
}

/**
 * 11 · A3 회원가입 · 캐릭터 만들기 (STEP 9-9)
 *
 * 남/여와 피부 3톤을 고르면 그 체형의 기본 한 벌을 3D로 미리 보여 주고, "Daily Quest 시작하기"로 서버에 확정한다
 * (`PUT /users/me/gender` → 서버가 기본 한 벌 지급·착용, 고른 피부가 첫 톤이 아니면 피부만 바꿔 입힘).
 * 캐릭터는 **필수**다. 성별이 없는 계정은 로그인할 때마다 이 화면으로 온다(AuthViewModel.consumePostLoginRoute).
 * 성별은 한 번 정하면 바꿀 수 없으므로 화면에 안내한다. 헤어·옷은 기본으로 시작하고 상점에서 꾸민다.
 */
@Composable
fun SignupAvatarScreen() {
    val nav = LocalNav.current
    val auth = LocalAuth.current
    val vm: CharacterCreateViewModel = viewModel(factory = CharacterCreateViewModel.Factory(LocalAppContainer.current))
    val ui by vm.ui.collectAsStateWithLifecycle()
    val render3d = LocalAppContainer.current.avatar3dEnabled
    LaunchedEffect(ui.done) { if (ui.done) startApp(nav, auth.startAfterAuth) }

    DqScreen {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
                Txt(stringResource(R.string.auth_avatar_create_title), size = 17f, weight = Bold)
            }
            FormBody(top = 0.dp, bottomSpace = 140.dp) {
                SignupTitle(stringResource(R.string.auth_avatar_create_heading))
                Box(
                    Modifier.padding(top = 15.dp).fillMaxWidth().height(260.dp).clip(RoundedCornerShape(22.dp))
                        .background(DQColors.Soft).testTag("characterPreview"),
                ) {
                    if (render3d) AvatarView(parts = ui.previewParts, modifier = Modifier.fillMaxSize())
                    else Txt(stringResource(R.string.auth_avatar_preview_test), size = 12f, color = DQColors.Muted, modifier = Modifier.align(Alignment.Center))
                }
                Txt(stringResource(R.string.auth_avatar_gender_label), size = 14f, weight = Bold, modifier = Modifier.padding(start = 4.dp, top = 24.dp, bottom = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        AvatarGender.MALE to stringResource(R.string.auth_avatar_gender_male),
                        AvatarGender.FEMALE to stringResource(R.string.auth_avatar_gender_female),
                    ).forEach { (g, label) ->
                        Chip(label, ui.gender == g, Modifier.testTag("characterGender_${g.name}")) { vm.selectGender(g) }
                    }
                }
                Txt(stringResource(R.string.auth_avatar_skin_label), size = 14f, weight = Bold, modifier = Modifier.padding(start = 4.dp, top = 20.dp, bottom = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AvatarDefaults.SkinTone.entries.forEach { tone ->
                        val on = ui.skin == tone
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(48.dp).clip(CircleShape).background(Color(tone.argb))
                                    .border(if (on) 3.dp else 1.dp, if (on) DQColors.PrimaryStrong else DQColors.Line, CircleShape)
                                    .clickable { vm.selectSkin(tone) }.testTag("characterSkin_${tone.name}"),
                            )
                            Txt(skinToneLabel(tone), size = 11f, color = if (on) DQColors.Ink else DQColors.Muted, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
                Txt(
                    stringResource(R.string.auth_avatar_notice_locked_gender),
                    size = 12f, color = DQColors.Muted, modifier = Modifier.padding(start = 4.dp, top = 20.dp),
                )
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(DQColors.Bg).navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ui.error?.let { Txt(it, size = 12.5f, color = DQColors.Orange, modifier = Modifier.padding(bottom = 10.dp).testTag("characterError")) }
            Btn(
                if (ui.saving) stringResource(R.string.auth_avatar_creating) else stringResource(R.string.auth_avatar_start_app),
                Modifier.fillMaxWidth().height(54.dp).testTag("characterStart"), size = 16f, enabled = !ui.saving,
            ) { vm.submit() }
        }
    }
}

private fun startApp(nav: androidx.navigation.NavHostController, route: String) {
    nav.navigate(route) { popUpTo(0) { inclusive = true } }
}

@Composable
private fun skinToneLabel(tone: AvatarDefaults.SkinTone): String = when (tone) {
    AvatarDefaults.SkinTone.IVORY -> stringResource(R.string.avatar_skin_ivory)
    AvatarDefaults.SkinTone.PEACH -> stringResource(R.string.avatar_skin_peach)
    AvatarDefaults.SkinTone.BROWN -> stringResource(R.string.avatar_skin_brown)
}
