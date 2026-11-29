package com.dailyquest.app.ui.decor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.dailyquest.app.data.avatar.AvatarModelFetcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 3D 방 불러오기 상태. */
sealed interface RoomLoadStatus {
    data object Loading : RoomLoadStatus
    data object Ready : RoomLoadStatus
    /** [failed] 이름의 모델을 만들지 못했다. 나머지는 보인다. [sync]를 다시 부르면 그것만 다시 한다. */
    data class Failed(val failed: Set<String>) : RoomLoadStatus
}

/**
 * 3D 방의 모델들(방 + 가구)을 목표 목록에 맞춘다 (3D 방 3단계). 모델 타입을 [T]로 두어 3D 엔진 없이 단위 테스트한다.
 * 아바타의 [com.dailyquest.app.ui.avatar.AvatarPartsLoader]와 같은 방식이고, 슬롯 대신 이름(`주소`, `주소#2` …)으로 센다.
 * - 이미 보이는 이름은 다시 만들지 않는다. 새로 놓은 가구만 만든다.
 * - 새 모델이 모두 준비된 뒤 한꺼번에 보이게 한다(하나씩 튀어나오지 않게).
 * - 빠진 모델은 화면에서 뺀 뒤 [releaseModel]로 돌려준다.
 *
 * @param createModel GLB 내용으로 모델을 만든다(Filament는 메인 스레드). [isReady]·[reuseModel]: 이미 만들어 둔 모델이면 파일을 읽지 않는다.
 */
class RoomModelsLoader<T : Any>(
    private val fetcher: AvatarModelFetcher,
    private val createModel: suspend (key: String, bytes: ByteArray) -> T,
    private val releaseModel: suspend (T) -> Unit,
    private val isReady: (key: String) -> Boolean = { false },
    private val reuseModel: suspend (key: String) -> T? = { null },
) {
    /** 이름 → 모델. Compose 상태라 바뀌면 화면이 다시 그려진다. */
    var shown: Map<String, T> by mutableStateOf(emptyMap())
        private set

    var status: RoomLoadStatus by mutableStateOf(RoomLoadStatus.Ready)
        private set

    /** @param target 이름 → GLB 주소 */
    suspend fun sync(target: Map<String, String>) = coroutineScope {
        val removedKeys = shown.keys - target.keys
        if (removedKeys.isNotEmpty()) {
            val removed = removedKeys.mapNotNull { shown[it] }
            shown = shown - removedKeys
            removed.forEach { launch { releaseModel(it) } }
        }
        val toLoad = target.filterKeys { it !in shown }
        if (toLoad.isEmpty()) {
            status = RoomLoadStatus.Ready
            return@coroutineScope
        }
        status = RoomLoadStatus.Loading
        val ready = toLoad.keys.filter(isReady).toSet()
        // 같은 주소(가구 여러 개)는 한 번만 읽는다.
        val fetched = (toLoad - ready).values.distinct()
            .map { url -> async { url to fetcher.fetch(url) } }.awaitAll().toMap()

        // 만든 모델을 화면 상태에 넣기 전에 취소되면 잃어버리므로 이 구간은 끝까지 한다.
        withContext(NonCancellable) {
            var next = shown
            toLoad.forEach { (key, url) ->
                val model = (if (key in ready) runCatching { reuseModel(key) }.getOrNull() else null) ?: run {
                    val bytes = (fetched[url] ?: fetcher.fetch(url)).getOrNull() ?: return@forEach
                    runCatching { createModel(key, bytes) }.getOrNull() ?: return@forEach
                }
                next = next + (key to model)
            }
            shown = next
        }
        val failed = target.keys - shown.keys
        status = if (failed.isEmpty()) RoomLoadStatus.Ready else RoomLoadStatus.Failed(failed)
    }
}
