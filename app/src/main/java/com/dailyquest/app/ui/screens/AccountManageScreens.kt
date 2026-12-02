package com.dailyquest.app.ui.screens

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dailyquest.app.R
import com.dailyquest.app.navigation.LocalNav
import com.dailyquest.app.navigation.Routes
import com.dailyquest.app.data.settings.AppLocaleManager
import com.dailyquest.app.ui.components.Bold
import com.dailyquest.app.ui.components.Btn
import com.dailyquest.app.ui.components.BtnStyle
import com.dailyquest.app.ui.components.DqConfirmDialog
import com.dailyquest.app.ui.components.DqCard
import com.dailyquest.app.ui.components.DqScreen
import com.dailyquest.app.ui.components.DqTextField
import com.dailyquest.app.ui.components.Medium
import com.dailyquest.app.ui.components.NavHeader
import com.dailyquest.app.ui.components.Txt
import com.dailyquest.app.ui.profile.NicknameEditViewModel
import com.dailyquest.app.ui.profile.PasswordChangeViewModel
import com.dailyquest.app.data.profile.ProfileValidator
import com.dailyquest.app.ui.profile.WITHDRAW_ERROR_AGREE_REQUIRED
import com.dailyquest.app.ui.profile.WithdrawViewModel
import com.dailyquest.app.ui.room.LocalAppContainer
import com.dailyquest.app.ui.theme.DQColors

@Composable
private fun Msg(text: String?, tag: String) {
    if (text != null) Txt(text, size = 12.5f, weight = Medium, color = DQColors.Orange, modifier = Modifier.padding(start = 4.dp, top = 10.dp).testTag(tag))
}

@Composable
private fun Label(text: String) = Txt(text, size = 13f, weight = Bold, modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 6.dp))

/** 닉네임 수정. 이메일은 서버가 수정을 지원하지 않아 읽기 전용으로만 보여 준다. */
@Composable
fun ProfileEditScreen() {
    val nav = LocalNav.current
    val vm: NicknameEditViewModel = viewModel(factory = NicknameEditViewModel.Factory(LocalAppContainer.current))
    val ui by vm.ui.collectAsStateWithLifecycle()
    val email = (LocalAppContainer.current.session.state.value as? com.dailyquest.app.data.auth.SessionState.Authenticated)?.profile?.email
    LaunchedEffect(ui.saved) { if (ui.saved) { vm.consumeSaved(); nav.popBackStack() } }
    DqScreen {
        Column(Modifier.fillMaxSize().imePadding().testTag("profileEditScreen")) {
            NavHeader(stringResource(R.string.my_profile_edit), divider = true)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
                Label(stringResource(R.string.profile_label_nickname))
                DqTextField(ui.input, vm::onInput, stringResource(R.string.profile_hint_nickname_fmt, ProfileValidator.NICKNAME_MIN, ProfileValidator.NICKNAME_MAX), modifier = Modifier.testTag("nicknameInput"), radius = 16.dp, shadow = true)
                Msg(ui.error, "nicknameError")
                Label(stringResource(R.string.profile_label_email))
                Txt(email ?: stringResource(R.string.my_email_missing), size = 14f, color = DQColors.Muted, modifier = Modifier.padding(start = 4.dp).testTag("emailReadOnly"))
                Txt(stringResource(R.string.profile_email_readonly_note), size = 12f, color = DQColors.Muted2, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
                Btn(
                    if (ui.saving) stringResource(R.string.common_saving) else stringResource(R.string.common_save),
                    Modifier.padding(top = 24.dp).fillMaxWidth().height(54.dp).testTag("nicknameSave"),
                    size = 16f, enabled = !ui.saving,
                ) { vm.save() }
            }
        }
    }
}

@Composable
fun PasswordChangeScreen() {
    val vm: PasswordChangeViewModel = viewModel(factory = PasswordChangeViewModel.Factory(LocalAppContainer.current))
    val ui by vm.ui.collectAsStateWithLifecycle()
    var show by remember { mutableStateOf(false) }
    val hasPassword = (LocalAppContainer.current.session.state.collectAsStateWithLifecycle().value as? com.dailyquest.app.data.auth.SessionState.Authenticated)?.profile?.hasPassword
    DqScreen {
        Column(Modifier.fillMaxSize().imePadding().testTag("passwordScreen")) {
            NavHeader(stringResource(R.string.my_change_password), divider = true)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
                if (ui.unsupported || hasPassword == false) {
                    Txt(
                        stringResource(R.string.password_unsupported_social),
                        size = 14f, color = DQColors.Muted, modifier = Modifier.padding(top = 8.dp).testTag("passwordUnsupported"),
                    )
                } else {
                    Label(stringResource(R.string.password_label_current))
                    DqTextField(ui.current, vm::onCurrent, stringResource(R.string.password_hint_current), modifier = Modifier.testTag("currentPasswordInput"), radius = 16.dp, secure = !show, keyboardType = KeyboardType.Password, shadow = true)
                    Label(stringResource(R.string.password_label_new))
                    DqTextField(ui.new, vm::onNew, stringResource(R.string.password_hint_new_fmt, ProfileValidator.PASSWORD_MIN, ProfileValidator.PASSWORD_MAX), modifier = Modifier.testTag("newPasswordInput"), radius = 16.dp, secure = !show, keyboardType = KeyboardType.Password, shadow = true)
                    Label(stringResource(R.string.password_label_confirm))
                    DqTextField(ui.confirm, vm::onConfirm, stringResource(R.string.password_hint_confirm), modifier = Modifier.testTag("confirmPasswordInput"), radius = 16.dp, secure = !show, keyboardType = KeyboardType.Password, shadow = true)
                    Row(Modifier.padding(top = 10.dp).clickable { show = !show }.testTag("passwordToggle"), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(show, { show = it }, colors = CheckboxDefaults.colors(checkedColor = DQColors.Primary))
                        Txt(stringResource(R.string.password_show_toggle), size = 13f)
                    }
                    Msg(ui.error, "passwordError")
                    Txt(stringResource(R.string.password_change_notice), size = 12f, color = DQColors.Muted, modifier = Modifier.padding(start = 4.dp, top = 12.dp))
                    Btn(
                        if (ui.saving) stringResource(R.string.password_changing) else stringResource(R.string.my_change_password),
                        Modifier.padding(top = 20.dp).fillMaxWidth().height(54.dp).testTag("passwordSubmit"),
                        size = 16f, enabled = !ui.saving,
                    ) { vm.submit() }
                }
            }
        }
    }
}

@Composable
fun WithdrawScreen() {
    val nav = LocalNav.current
    val vm: WithdrawViewModel = viewModel(factory = WithdrawViewModel.Factory(LocalAppContainer.current))
    val ui by vm.ui.collectAsStateWithLifecycle()
    val hasPassword = (LocalAppContainer.current.session.state.collectAsStateWithLifecycle().value as? com.dailyquest.app.data.auth.SessionState.Authenticated)?.profile?.hasPassword
    DqScreen {
        Column(Modifier.fillMaxSize().imePadding().testTag("withdrawScreen")) {
            NavHeader(stringResource(R.string.my_withdraw), divider = true)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
                Txt(stringResource(R.string.withdraw_check_title), size = 18f, weight = Bold)
                Txt(
                    stringResource(R.string.withdraw_check_body),
                    size = 13.5f, color = DQColors.Muted, lineHeight = 1.5f, modifier = Modifier.padding(top = 12.dp),
                )
                if (hasPassword != false) {
                    Label(stringResource(R.string.withdraw_label_password_confirm))
                    DqTextField(ui.password, vm::onPassword, stringResource(R.string.withdraw_hint_password), modifier = Modifier.testTag("withdrawPasswordInput"), radius = 16.dp, secure = true, keyboardType = KeyboardType.Password, shadow = true)
                }
                Row(Modifier.padding(top = 12.dp).clickable { vm.onAgreed(!ui.agreed) }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(ui.agreed, { vm.onAgreed(it) }, modifier = Modifier.testTag("withdrawAgree"), colors = CheckboxDefaults.colors(checkedColor = DQColors.Primary))
                    Txt(stringResource(R.string.withdraw_agree), size = 13f)
                }
                Msg(localizeWithdrawMessage(ui.error), "withdrawError")
                if (ui.ownerBlocked) {
                    Txt(
                        stringResource(R.string.withdraw_owner_notice),
                        size = 13f, color = DQColors.Ink, modifier = Modifier.padding(top = 10.dp).testTag("withdrawOwnerNotice"),
                    )
                    Btn(stringResource(R.string.withdraw_go_rooms), Modifier.padding(top = 10.dp).fillMaxWidth().height(48.dp).testTag("withdrawGoRooms"), style = BtnStyle.Outline) {
                        nav.navigate(Routes.HOME) { popUpTo(Routes.HOME) { inclusive = false }; launchSingleTop = true }
                    }
                }
                Btn(
                    if (ui.saving) stringResource(R.string.common_processing) else stringResource(R.string.my_withdraw),
                    Modifier.padding(top = 20.dp).fillMaxWidth().height(54.dp).testTag("withdrawSubmit"),
                    size = 16f, enabled = !ui.saving,
                ) { vm.requestConfirm() }
            }
        }
    }
    if (ui.showConfirm) {
        // 앱 확인 창(QA 디자인): 방 나가기처럼 빨간 나가기 아이콘.
        DqConfirmDialog(
            title = stringResource(R.string.withdraw_confirm_title),
            body = stringResource(R.string.withdraw_confirm_body),
            confirmLabel = stringResource(R.string.withdraw_confirm_action), danger = true, icon = R.drawable.ic_logout,
            confirmTag = "withdrawConfirm", cancelTag = "withdrawCancel",
            onConfirm = vm::confirm, onDismiss = vm::dismissConfirm,
        )
    }
}

@Composable
private fun localizeWithdrawMessage(message: String?): String? = when (message) {
    WITHDRAW_ERROR_AGREE_REQUIRED -> stringResource(R.string.withdraw_error_agree_required)
    else -> message
}

@Composable
fun LanguageSettingsScreen() {
    val context = LocalContext.current
    val current = AppLocaleManager.currentLocaleTag(context)

    DqScreen {
        Column(Modifier.fillMaxSize().testTag("languageScreen")) {
            NavHeader(stringResource(R.string.language_settings_title), divider = true)
            Column(Modifier.padding(16.dp)) {
                Txt(stringResource(R.string.language_settings_description), size = 13.5f, color = DQColors.Muted)
                DqCard(Modifier.padding(top = 12.dp).fillMaxWidth(), soft = true) {
                    Column {
                        LanguageItem(
                            label = stringResource(R.string.language_option_korean),
                            selected = current == "ko",
                            tag = "languageKo",
                        ) { applyLanguage(context, "ko") }
                        LanguageItem(
                            label = stringResource(R.string.language_option_english),
                            selected = current == "en",
                            tag = "languageEn",
                        ) { applyLanguage(context, "en") }
                    }
                }
            }
        }
    }
}

private fun applyLanguage(context: Context, tag: String) {
    AppLocaleManager.setLocale(context, tag)
    (context as? Activity)?.recreate()
}

@Composable
private fun LanguageItem(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(label, size = 15f, weight = if (selected) Bold else Medium, modifier = Modifier.weight(1f))
        Txt(if (selected) "✓" else "", size = 16f, color = DQColors.PrimaryStrong)
    }
}
