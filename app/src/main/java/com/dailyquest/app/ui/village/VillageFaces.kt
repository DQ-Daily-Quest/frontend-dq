package com.dailyquest.app.ui.village

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.dailyquest.app.data.avatar.MapFaces
import com.dailyquest.app.data.avatar.pickMapFaces
import com.dailyquest.app.data.model.Room
import com.dailyquest.app.data.remote.dto.RoomMemberDto
import com.dailyquest.app.ui.avatar.rememberMyProfile
import com.dailyquest.app.ui.room.LocalAppContainer

/**
 * 마을에 지금 보이는([rooms]) 집들의 멤버 얼굴. 방 ID → 보여줄 멤버와 "+N".
 *
 * 방이 많아도 멤버 목록(`/rooms/{id}/members`)을 모든 방에 한꺼번에 요청하지 않도록, 화면에 보이는 방만 받는다.
 * - 이 화면이 열려 있는 동안 한 번 새로 받은 방은 스크롤로 다시 보여도 다시 요청하지 않는다(홈에 다시 올 때는 새로 받는다).
 * - 받은 적 있는 방은 기억해 둔 목록으로 바로 그려 깜빡이지 않는다. 못 받은 방은 목록에 없다(인원 수만큼 사람 아이콘).
 */
@Composable
internal fun rememberVillageFaces(rooms: List<Room>): Map<Long, MapFaces> {
    val me = rememberMyProfile()
    val repo = LocalAppContainer.current.roomMemberFaceRepository
    val ids = rooms.map { it.roomId }
    val requested = remember { mutableSetOf<Long>() }
    var fresh by remember { mutableStateOf<Map<Long, List<RoomMemberDto>>>(emptyMap()) }

    LaunchedEffect(ids) {
        val missing = ids.filter { it !in requested }
        if (missing.isEmpty()) return@LaunchedEffect
        val received = repo.refresh(missing)
        // 요청이 끝까지 간 뒤에만 "받았다"고 표시한다. 스크롤로 취소되면 다음에 다시 받는다.
        requested += missing
        if (received.isNotEmpty()) fresh = fresh + received
    }

    return rooms.mapNotNull { room ->
        val members = fresh[room.roomId] ?: repo.cached(room.roomId) ?: return@mapNotNull null
        room.roomId to pickMapFaces(members, room.memberCount, me?.userId, me?.avatar)
    }.toMap()
}
