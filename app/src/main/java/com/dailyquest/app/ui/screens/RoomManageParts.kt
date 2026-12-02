package com.dailyquest.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailyquest.app.R
import com.dailyquest.app.data.avatar.PersonFace
import com.dailyquest.app.data.remote.dto.RoomDetailDto
import com.dailyquest.app.data.remote.dto.RoomMemberDto
import com.dailyquest.app.data.room.RoomValidation
import com.dailyquest.app.ui.avatar.ProfileFace
import com.dailyquest.app.ui.components.Bold
import com.dailyquest.app.ui.components.DqConfirmDialog
import com.dailyquest.app.ui.components.DqDialogButton
import com.dailyquest.app.ui.components.DqIcon
import com.dailyquest.app.ui.components.DqNameChip
import com.dailyquest.app.ui.components.DqPopup
import com.dailyquest.app.ui.components.DqTextArea
import com.dailyquest.app.ui.components.DqTextField
import com.dailyquest.app.ui.components.Txt
import com.dailyquest.app.ui.room.ROLE_OWNER
import com.dailyquest.app.ui.room.RoomDetailUiState
import com.dailyquest.app.ui.room.MANAGE_NOTICE_REGENERATED
import com.dailyquest.app.ui.room.MANAGE_UNKNOWN_MESSAGE
import com.dailyquest.app.ui.room.RoomManageViewModel
import com.dailyquest.app.ui.theme.DQColors

internal sealed interface RoomDialog {
    data object Edit : RoomDialog
    data object Delete : RoomDialog
    data object Leave : RoomDialog
    data object LeaveBlocked : RoomDialog
    data object Regenerate : RoomDialog
    data object Members : RoomDialog
    data class Kick(val member: RoomMemberDto) : RoomDialog
    data class Transfer(val member: RoomMemberDto) : RoomDialog
}

/** 방 관리 창 상태. 헤더의 ⋮ 메뉴([RoomManageMenu])가 열고, 본문([RoomManageSection])이 창을 그린다. */
@Stable
class RoomManageState {
    internal var dialog by mutableStateOf<RoomDialog?>(null)
}

@Composable
fun rememberRoomManageState(): RoomManageState = remember { RoomManageState() }

/** 현재 사용자가 수정할 때 서버에 보낼 변경 필드. 바뀌지 않은 필드는 null로 두어 보내지 않는다. */
internal data class RoomEdit(val name: String?, val description: String?, val isPublic: Boolean?, val maxMembers: Int?) {
    val isEmpty get() = name == null && description == null && isPublic == null && maxMembers == null
}

internal fun diffRoomEdit(d: RoomDetailDto, name: String, description: String, isPublic: Boolean, maxMembers: Int): RoomEdit = RoomEdit(
    name = name.trim().takeIf { it != d.name },
    // 설명을 지우려면 빈 문자열을 보낸다(서버가 공백을 null로 저장). 원래 비어 있었다면 보내지 않는다.
    description = description.trim().takeIf { it != d.description.orEmpty() },
    isPublic = isPublic.takeIf { it != d.isPublic },
    maxMembers = maxMembers.takeIf { it != d.maxMembers },
)

/**
 * 방 헤더의 ⋮ 메뉴 (QA 디자인): 아이콘 + 방 설정 · 멤버 관리 · (코드 재발급) · 방 신고하기 · 방 나가기 · 방 삭제(빨강).
 * 표시 여부는 서버가 준 myRole 기준이며 최종 검사는 서버가 한다. 멤버가 아니면 메뉴가 없다.
 * "방 신고하기"(api.md 13장)는 방장이 아닐 때만([onReport]). 방장이 자기 방을 신고하면 서버가 막는다(409).
 */
@Composable
fun RoomManageMenu(ui: RoomDetailUiState, manage: RoomManageViewModel, state: RoomManageState, onReport: (() -> Unit)? = null) {
    val detail = ui.detail ?: return
    if (!ui.isMember) return
    val m by manage.ui.collectAsStateWithLifecycle()
    val busy = m.busy != null
    var open by remember { mutableStateOf(false) }
    val others = ui.members.filter { it.userId != m.myUserId }
    val menuDesc = stringResource(R.string.room_manage_menu_desc)

    Box {
        Box(
            Modifier.size(32.dp).clip(CircleShape).clickable(role = Role.Button) { open = true }.testTag("roomMenu")
                .semantics { contentDescription = menuDesc },
            contentAlignment = Alignment.Center,
        ) { DqIcon(R.drawable.ic_more, 22.dp, Modifier.rotate(90f)) }
        DropdownMenu(
            expanded = open, onDismissRequest = { open = false },
            containerColor = DQColors.White, shape = RoundedCornerShape(16.dp),
        ) {
            val item: @Composable (Int, String, String, Boolean, () -> RoomDialog) -> Unit = { icon, label, tag, danger, next ->
                val color = if (danger) DQColors.Danger else DQColors.Ink
                DropdownMenuItem(
                    text = { Txt(label, size = 14.5f, weight = Bold, color = color) },
                    leadingIcon = { Image(painterResource(icon), null, Modifier.size(20.dp), colorFilter = ColorFilter.tint(if (danger) DQColors.Danger else DQColors.InkGreen)) },
                    onClick = { open = false; state.dialog = next() },
                    enabled = !busy,
                    modifier = Modifier.testTag(tag),
                )
            }
            if (ui.isOwner) {
                item(R.drawable.ic_settings, stringResource(R.string.room_manage_menu_edit), "menuEdit", false) { RoomDialog.Edit }
                if (ui.membersLoaded && others.isNotEmpty()) item(R.drawable.ic_users, stringResource(R.string.room_manage_menu_members), "menuMembers", false) { RoomDialog.Members }
                if (!detail.isPublic) item(R.drawable.ic_refresh, stringResource(R.string.room_manage_menu_regenerate), "menuRegenerate", false) { RoomDialog.Regenerate }
            }
            if (!ui.isOwner && onReport != null) {
                DropdownMenuItem(
                    text = { Txt(stringResource(R.string.room_manage_menu_report), size = 14.5f, weight = Bold, color = DQColors.Ink) },
                    leadingIcon = { Image(painterResource(R.drawable.ic_alert), null, Modifier.size(20.dp), colorFilter = ColorFilter.tint(DQColors.InkGreen)) },
                    onClick = { open = false; onReport() },
                    enabled = !busy,
                    modifier = Modifier.testTag("menuReport"),
                )
            }
            item(R.drawable.ic_logout, stringResource(R.string.room_manage_menu_leave), "menuLeave", false) { if (ui.isOwner && detail.memberCount > 1) RoomDialog.LeaveBlocked else RoomDialog.Leave }
            if (ui.isOwner) item(R.drawable.ic_delete, stringResource(R.string.room_manage_menu_delete), "menuDelete", true) { RoomDialog.Delete }
        }
    }
}

/**
 * 방 본문의 관리 안내(오류·처리 중)와 ⋮ 메뉴가 연 팝업들 (QA 디자인: 모두 가운데 팝업).
 * @param faceOf 멤버 관리 팝업의 얼굴(방 화면이 멤버 목록으로 계산한 것)
 */
@Composable
fun RoomManageSection(
    ui: RoomDetailUiState, manage: RoomManageViewModel, state: RoomManageState,
    faceOf: (Long) -> PersonFace? = { null },
) {
    val detail = ui.detail ?: return
    if (!ui.isMember) return
    val m by manage.ui.collectAsStateWithLifecycle()
    val busy = m.busy != null
    var dialog by state::dialog

    Column(Modifier.padding(horizontal = 18.dp, vertical = 2.dp).testTag("roomManage")) {
        m.error?.let { Txt(localizeRoomManageMessage(it), size = 11.5f, color = DQColors.Orange, modifier = Modifier.padding(vertical = 4.dp).testTag("manageError")) }
        if (busy) Txt(stringResource(R.string.room_manage_processing), size = 11.5f, color = DQColors.Muted, modifier = Modifier.padding(vertical = 4.dp))
    }

    val close = { dialog = null }
    when (val d = dialog) {
        null -> Unit
        RoomDialog.Edit -> EditRoomDialog(detail, onDismiss = close) { e ->
            dialog = null
            if (!e.isEmpty) manage.update(e.name, e.description, e.isPublic, e.maxMembers)
        }
        RoomDialog.Delete -> DqConfirmDialog(
            title = stringResource(R.string.room_manage_delete_title),
            body = stringResource(R.string.room_manage_delete_body),
            confirmLabel = stringResource(R.string.room_manage_delete_confirm), danger = true, icon = R.drawable.ic_delete, confirmTag = "confirmAction",
            onConfirm = { dialog = null; manage.delete() }, onDismiss = close,
            content = { DqNameChip(detail.name) },
        )
        RoomDialog.Leave -> DqConfirmDialog(
            title = stringResource(R.string.room_manage_leave_title),
            body = if (detail.memberCount <= 1) stringResource(R.string.room_manage_leave_body_last) else stringResource(R.string.room_manage_leave_body_member),
            confirmLabel = stringResource(R.string.room_manage_leave_confirm), danger = true, icon = R.drawable.ic_logout, confirmTag = "confirmAction",
            onConfirm = { dialog = null; manage.leave() }, onDismiss = close,
            content = { DqNameChip(detail.name) },
        )
        RoomDialog.LeaveBlocked -> DqConfirmDialog(
            title = stringResource(R.string.room_manage_leave_blocked_title),
            body = stringResource(R.string.room_manage_leave_blocked_body),
            confirmLabel = stringResource(R.string.room_manage_menu_members), icon = R.drawable.ic_crown, dismissLabel = stringResource(R.string.common_close), confirmTag = "leaveBlockedMembers",
            onConfirm = { dialog = RoomDialog.Members }, onDismiss = close,
        )
        RoomDialog.Regenerate -> DqConfirmDialog(
            title = stringResource(R.string.room_manage_regenerate_title),
            body = stringResource(R.string.room_manage_regenerate_body),
            confirmLabel = stringResource(R.string.room_manage_regenerate_confirm), icon = R.drawable.ic_refresh, confirmTag = "confirmAction",
            onConfirm = { dialog = null; manage.regenerateInviteCode() }, onDismiss = close,
        )
        RoomDialog.Members -> MembersDialog(
            members = ui.members, myUserId = m.myUserId, isOwner = ui.isOwner,
            count = detail.memberCount, max = detail.maxMembers, busy = busy, faceOf = faceOf,
            onDismiss = close,
            onTransfer = { dialog = RoomDialog.Transfer(it) },
            onKick = { dialog = RoomDialog.Kick(it) },
        )
        is RoomDialog.Kick -> DqConfirmDialog(
            title = stringResource(R.string.room_manage_kick_title_fmt, d.member.nickname),
            body = stringResource(R.string.room_manage_kick_body),
            confirmLabel = stringResource(R.string.room_manage_kick_confirm), danger = true, icon = R.drawable.ic_logout, confirmTag = "confirmAction",
            onConfirm = { dialog = null; manage.kick(d.member.userId) }, onDismiss = { dialog = RoomDialog.Members },
            content = { DqNameChip(detail.name) },
        )
        is RoomDialog.Transfer -> DqConfirmDialog(
            title = stringResource(R.string.room_manage_transfer_title_fmt, d.member.nickname),
            body = stringResource(R.string.room_manage_transfer_body),
            confirmLabel = stringResource(R.string.room_manage_transfer_confirm), icon = R.drawable.ic_crown, confirmTag = "confirmAction",
            onConfirm = { dialog = null; manage.transferOwner(d.member.userId) }, onDismiss = { dialog = RoomDialog.Members },
            content = { DqNameChip(detail.name) },
        )
    }

    m.notice?.let {
        DqConfirmDialog(
            title = stringResource(R.string.room_manage_notice_title), body = localizeRoomManageMessage(it), confirmLabel = stringResource(R.string.common_confirm), dismissLabel = null, icon = R.drawable.ic_info, bodyTag = "manageNotice",
            onConfirm = { manage.dismissMessages() }, onDismiss = { manage.dismissMessages() },
        )
    }
}

@Composable
private fun localizeRoomManageMessage(message: String): String = when (message) {
    MANAGE_UNKNOWN_MESSAGE -> stringResource(R.string.room_manage_unknown_outcome)
    MANAGE_NOTICE_REGENERATED -> stringResource(R.string.room_manage_notice_regenerated)
    else -> message
}

/**
 * 멤버 관리 팝업 (QA 디자인): "멤버 관리 2/10", 안내 문구, 멤버마다 얼굴·이름·방장/나 표시.
 * 방장이면 다른 멤버 줄에 방장 위임(초록 테두리)·내보내기(빨강 테두리). 누르면 확인 팝업으로 넘어간다.
 */
@Composable
private fun MembersDialog(
    members: List<RoomMemberDto>, myUserId: Long?, isOwner: Boolean, count: Long, max: Int, busy: Boolean,
    faceOf: (Long) -> PersonFace?, onDismiss: () -> Unit,
    onTransfer: (RoomMemberDto) -> Unit, onKick: (RoomMemberDto) -> Unit,
) {
    val closeDesc = stringResource(R.string.room_manage_members_close_desc)
    DqPopup(onDismiss, tag = "membersDialog") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Txt(stringResource(R.string.room_manage_members_title), size = 19f, weight = Bold, color = DQColors.InkGreen)
            Txt("$count/$max", size = 15f, weight = Bold, color = DQColors.Green, modifier = Modifier.padding(start = 8.dp).weight(1f))
            Box(
                Modifier.size(32.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onDismiss)
                    .semantics { contentDescription = closeDesc }.testTag("membersClose"),
                contentAlignment = Alignment.Center,
            ) { Image(painterResource(R.drawable.ic_close), null, Modifier.size(22.dp)) }
        }
        Txt(stringResource(R.string.room_manage_members_subtitle), size = 13f, color = DQColors.Muted, modifier = Modifier.padding(top = 2.dp))
        // 방장 → 나 → 나머지 순서.
        val sorted = members.sortedWith(compareBy({ it.role != ROLE_OWNER }, { it.userId != myUserId }))
        Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            sorted.forEach { mem ->
                val me = mem.userId == myUserId
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.dp, DQColors.Line, RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ProfileFace(faceOf(mem.userId), 44.dp, contentDescription = stringResource(R.string.room_manage_member_avatar_desc_fmt, mem.nickname))
                    Column(Modifier.weight(1f)) {
                        Txt(mem.nickname, size = 15f, weight = Bold, maxLines = 1)
                        if (mem.role == ROLE_OWNER || me) Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (mem.role == ROLE_OWNER) {
                                Row(
                                    Modifier.clip(RoundedCornerShape(8.dp)).background(DQColors.Gold.copy(alpha = 0.12f)).padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Image(painterResource(R.drawable.ic_crown), null, Modifier.size(12.dp), colorFilter = ColorFilter.tint(DQColors.Gold))
                                    Txt(stringResource(R.string.room_manage_owner_badge), size = 11.5f, weight = Bold, color = DQColors.Gold)
                                }
                            }
                            if (me) Txt(if (mem.role == ROLE_OWNER) stringResource(R.string.room_manage_me_badge_with_dot) else stringResource(R.string.room_manage_me_badge), size = 11.5f, weight = Bold, color = DQColors.Muted)
                        }
                    }
                    if (isOwner && !me) {
                        SmallOutlineButton(
                            stringResource(R.string.room_manage_transfer_confirm),
                            DQColors.Green,
                            enabled = !busy,
                            tag = "memberTransfer-${mem.userId}",
                        ) { onTransfer(mem) }
                        SmallOutlineButton(
                            stringResource(R.string.room_manage_kick_confirm),
                            DQColors.Danger,
                            enabled = !busy,
                            tag = "memberKick-${mem.userId}",
                        ) { onKick(mem) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallOutlineButton(label: String, color: androidx.compose.ui.graphics.Color, enabled: Boolean, tag: String? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.height(32.dp).clip(shape).border(1.dp, color.copy(alpha = 0.6f), shape)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Txt(label, size = 12.5f, weight = Bold, color = color) }
}

/**
 * 방 설정 팝업 (QA 디자인): "방 설정" + X, 방 이름, 방 소개(100자), 공개 설정(공개/비공개 큰 카드), 최대 인원(− N명 +), "변경사항 저장".
 * 최대 인원은 2~30명이고 지금 멤버 수보다 적게 내릴 수 없다(− 버튼이 멈춘다). 바뀐 필드만 서버에 보낸다([diffRoomEdit]).
 */
@Composable
private fun EditRoomDialog(detail: RoomDetailDto, onDismiss: () -> Unit, onSave: (RoomEdit) -> Unit) {
    var name by rememberSaveable(detail.roomId) { mutableStateOf(detail.name) }
    var description by rememberSaveable(detail.roomId) { mutableStateOf(detail.description.orEmpty()) }
    var isPublic by rememberSaveable(detail.roomId) { mutableStateOf(detail.isPublic) }
    var capacity by rememberSaveable(detail.roomId) { mutableIntStateOf(detail.maxMembers) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var descError by remember { mutableStateOf<String?>(null) }
    var capError by remember { mutableStateOf<String?>(null) }
    val minCapacity = maxOf(MIN_ROOM_CAPACITY, detail.memberCount.toInt())
    val closeDesc = stringResource(R.string.room_manage_members_close_desc)
    val capLimitNote = stringResource(R.string.room_manage_capacity_limit_note_fmt, detail.memberCount)

    DqPopup(onDismiss, tag = "editRoomDialog") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Txt(stringResource(R.string.room_manage_edit_title), size = 19f, weight = Bold, color = DQColors.InkGreen, modifier = Modifier.weight(1f))
            Box(
                Modifier.size(32.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onDismiss)
                    .semantics { contentDescription = closeDesc }.testTag("editRoomClose"),
                contentAlignment = Alignment.Center,
            ) { Image(painterResource(R.drawable.ic_close), null, Modifier.size(22.dp)) }
        }
        FieldTitle(stringResource(R.string.room_manage_field_room_name))
        DqTextField(name, { name = it; nameError = null }, stringResource(R.string.room_manage_hint_room_name), maxLength = 20)
        nameError?.let { Txt(it, size = 12f, color = DQColors.Danger, modifier = Modifier.padding(top = 4.dp)) }
        FieldTitle(stringResource(R.string.room_manage_field_description))
        DqTextArea(description, { description = it; descError = null }, stringResource(R.string.room_manage_hint_description), height = 96.dp)
        descError?.let { Txt(it, size = 12f, color = DQColors.Danger, modifier = Modifier.padding(top = 4.dp)) }

        FieldTitle(stringResource(R.string.room_manage_field_visibility))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            VisibilityCard(R.drawable.ic_globe, stringResource(R.string.scope_public), isPublic, Modifier.weight(1f).testTag("editPublic")) { isPublic = true }
            VisibilityCard(R.drawable.ic_lock, stringResource(R.string.scope_private), !isPublic, Modifier.weight(1f).testTag("editPrivate")) { isPublic = false }
        }
        Txt(
            when {
                isPublic != detail.isPublic && isPublic -> stringResource(R.string.room_manage_visibility_public_note_change)
                isPublic != detail.isPublic -> stringResource(R.string.room_manage_visibility_private_note_change)
                isPublic -> stringResource(R.string.room_manage_visibility_public_note)
                else -> stringResource(R.string.room_manage_visibility_private_note)
            },
            size = 12f, color = DQColors.Muted, modifier = Modifier.padding(top = 6.dp),
        )

        FieldTitle(stringResource(R.string.room_manage_field_capacity))
        Row(
            Modifier.fillMaxWidth().height(50.dp).border(1.dp, DQColors.Line, RoundedCornerShape(14.dp)).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepButton(R.drawable.ic_minus, stringResource(R.string.room_manage_decrease_capacity_desc), capacity > minCapacity, "capacityMinus") { capacity--; capError = null }
            Txt(stringResource(R.string.room_manage_capacity_value_fmt, capacity), size = 16f, weight = Bold, align = TextAlign.Center, modifier = Modifier.weight(1f).testTag("capacityValue"))
            StepButton(R.drawable.ic_plus, stringResource(R.string.room_manage_increase_capacity_desc), capacity < MAX_ROOM_CAPACITY, "capacityPlus") { capacity++; capError = null }
        }
        if (detail.memberCount > MIN_ROOM_CAPACITY) {
            Txt(capLimitNote, size = 11.5f, color = DQColors.Muted, modifier = Modifier.padding(top = 4.dp))
        }
        capError?.let { Txt(it, size = 12f, color = DQColors.Danger, modifier = Modifier.padding(top = 4.dp)) }

        DqDialogButton(stringResource(R.string.room_manage_save_changes), Modifier.padding(top = 20.dp).fillMaxWidth().testTag("editRoomSave")) {
            nameError = RoomValidation.nameError(name)
            descError = RoomValidation.descriptionError(description)
            capError = RoomValidation.maxMembersError(capacity.toString())
                ?: capacity.takeIf { it < detail.memberCount.toInt() }?.let { capLimitNote }
            if (nameError == null && descError == null && capError == null) {
                onSave(diffRoomEdit(detail, name, description, isPublic, capacity))
            }
        }
    }
}

private const val MIN_ROOM_CAPACITY = 2
private const val MAX_ROOM_CAPACITY = 30

@Composable
private fun FieldTitle(text: String) = Txt(text, size = 13.5f, weight = Bold, color = DQColors.Ink, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))

/** 공개/비공개 선택 카드: 고르면 초록 테두리·연한 초록 바탕·오른쪽 위 체크. */
@Composable
private fun VisibilityCard(icon: Int, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val selectedState = stringResource(R.string.room_manage_visibility_selected)
    val unselectedState = stringResource(R.string.room_manage_visibility_not_selected)
    Box(
        modifier.height(64.dp).clip(shape)
            .background(if (selected) DQColors.Soft else DQColors.White)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) DQColors.Primary else DQColors.Line, shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { stateDescription = if (selected) selectedState else unselectedState },
    ) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painterResource(icon), null, Modifier.size(20.dp), colorFilter = ColorFilter.tint(if (selected) DQColors.InkGreen else DQColors.Muted))
            Txt(label, size = 14f, weight = Bold, color = if (selected) DQColors.InkGreen else DQColors.Muted, modifier = Modifier.padding(top = 3.dp))
        }
        if (selected) Box(
            Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp).clip(CircleShape).background(DQColors.Primary),
            contentAlignment = Alignment.Center,
        ) { Image(painterResource(R.drawable.ic_check_white), null, Modifier.size(10.dp)) }
    }
}

@Composable
private fun StepButton(icon: Int, label: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.size(38.dp).clip(CircleShape).background(if (enabled) DQColors.Soft else DQColors.White)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }.testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(icon), null, Modifier.size(18.dp), colorFilter = ColorFilter.tint(if (enabled) DQColors.InkGreen else DQColors.Line))
    }
}
