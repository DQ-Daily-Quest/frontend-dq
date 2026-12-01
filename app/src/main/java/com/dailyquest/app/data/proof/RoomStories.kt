package com.dailyquest.app.data.proof

import com.dailyquest.app.data.remote.ApiResult
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.util.concurrent.ConcurrentHashMap

/**
 * 홈 지도 핀의 분홍 테두리: 방마다 **내가 아직 안 본 인증을 올린 사람**(userId).
 * 방 화면의 스토리 링(QA 디자인 2-1단계)과 같은 기준이다. 방 피드(최근 24시간 인증) 첫 페이지의 `viewed`를 쓴다.
 * - 지도 한 페이지(보이는 방들)를 **동시에** 받는다.
 * - 받은 결과는 기억해 두고, 홈에 다시 올 때 새로 받는다(그 사이에는 기억한 결과로 그린다).
 * - 실패한 방은 예전 결과(없으면 없음)를 그대로 둔다.
 */
class RoomStoryRepository(private val proofs: ProofRepository) {
    private val posters = ConcurrentHashMap<Long, Set<Long>>()

    /** 기억해 둔 결과. 아직 받은 적 없으면 null. */
    fun cached(roomId: Long): Set<Long>? = posters[roomId]

    /** [roomIds]의 피드를 새로 받는다. 성공한 방만 돌려준다. */
    suspend fun refresh(roomIds: List<Long>): Map<Long, Set<Long>> = coroutineScope {
        roomIds.distinct().map { id -> async { id to proofs.feed(id) } }.awaitAll()
            .mapNotNull { (id, r) -> (r as? ApiResult.Success)?.value?.let { id to newPosters(it.items) } }
            .toMap()
            .also { posters.putAll(it) }
    }

    /** 계정이 바뀌면 비운다. */
    fun clear() = posters.clear()

    companion object {
        /** 안 본 인증이 하나라도 있는 사람. */
        fun newPosters(items: List<PendingProof>): Set<Long> = items.filter { !it.viewed }.map { it.user.userId }.toSet()
    }
}
