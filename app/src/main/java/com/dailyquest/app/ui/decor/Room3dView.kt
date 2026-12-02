package com.dailyquest.app.ui.decor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.dailyquest.app.R
import com.dailyquest.app.data.avatar.AvatarModelFetcher
import com.dailyquest.app.data.avatar.AvatarModels
import com.dailyquest.app.data.decor.FrontPlacedFurniture
import com.dailyquest.app.data.decor.FrontPlacement
import com.dailyquest.app.data.decor.FrontRoom
import com.dailyquest.app.ui.avatar.AvatarEngine
import com.dailyquest.app.ui.avatar.BorrowedModels
import com.dailyquest.app.ui.avatar.allowEmptyBounds
import com.dailyquest.app.ui.avatar.createModelSafely
import com.dailyquest.app.ui.proof.RemoteImage
import com.dailyquest.app.ui.theme.DQColors
import io.github.sceneview.SceneView
import io.github.sceneview.SurfaceType
import io.github.sceneview.math.Position
import io.github.sceneview.model.ModelInstance
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberScene
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 새 방(10×8)을 3D로 그린다 (3D 방 3단계). 방 GLB 위에 가구 GLB를 칸 가운데에 놓는다.
 *
 * - 카메라는 고정이다. 방 가로가 화면 가로에 꽉 차고, 방이 세로 가운데에 온다([Room3dLayout]).
 * - [zoomable]이면 두 손가락으로 확대·이동, 두 번 탭하면 원래대로(크게 보기 창). 아니면 [onTap]만 받는다(방 화면 카드).
 * - [onSelect]가 있으면 가구를 눌러 고른다(4단계 꾸미기). 누른 곳에 보이는 가구, 빈 곳이면 null. 고른 가구([selectedIndex])는 바닥 칸을 초록으로 표시한다.
 * - [problemIndices](겹친 가구)는 바닥 칸을 빨강으로 표시한다(4-3). 고른 가구가 겹쳐 있으면 빨강을 굵게.
 * - [onMove]가 있으면 가구를 한 손가락으로 잡고 끌어 옮긴다(4-2). 칸에 맞춰, 방 안에서만. 빈 곳을 끌면 크게 보기 화면 이동, 두 손가락은 확대.
 * - 엔진·모델 보관함은 아바타와 같은 것을 쓴다([AvatarEngine]). 방을 다시 열면 만들어 둔 모델을 바로 쓴다.
 * - 배경은 투명하다. 바깥 [modifier]의 배경색이 보인다.
 * - UI 테스트용: 태그 `roomView`, 설명 "방, 가구 N개".
 *   UI 테스트 앱은 3D를 끈다([render3d] = false, `AppContainer.avatar3dEnabled`). 3D는 매 프레임 그려서 테스트가 화면이 멈추길 기다리다 끝나지 않기 때문이다.
 *   그때는 같은 태그·설명을 단 빈 상자만 그린다(누르기 [onTap]은 받음). 방 사진도 찍지 않는다.
 *
 * @param roomCode 그릴 방([com.dailyquest.app.data.decor.FrontRoomDecor.roomCode])
 * @param fetcher GLB 가져오기. 기본은 앱 안 파일 → 기기 캐시 → S3([AvatarModels.fetcher])
 */
@Composable
fun Room3dView(
    roomCode: String,
    furniture: List<FrontPlacedFurniture>,
    modifier: Modifier = Modifier,
    zoomable: Boolean = false,
    onTap: (() -> Unit)? = null,
    fetcher: AvatarModelFetcher = AvatarModels.fetcher(LocalContext.current),
    /** 3D가 그려지기 전 방 그림을 깔지. 방 그림을 새로 찍을 때(디버그)만 끈다. */
    showPicture: Boolean = true,
    /** 고른 가구([furniture] 순번). */
    selectedIndex: Int? = null,
    /** 놓을 수 없는 가구(겹침·방 밖, [furniture] 순번). */
    problemIndices: Set<Int> = emptySet(),
    /** 가구를 눌렀을 때(빈 곳이면 null). 있으면 [onTap] 대신 쓴다. */
    onSelect: ((Int?) -> Unit)? = null,
    /** 가구를 끌어 시작 칸이 바뀔 때마다(순번, gridX, gridY). 잡을 때 [onSelect]로 그 가구를 고른다. */
    onMove: ((Int, Int, Int) -> Unit)? = null,
    /** 확대 상태를 바깥에서 보거나 되돌리고, 방 사진을 찍을 때(4-4). */
    controller: Room3dController? = null,
    /** false면 3D 대신 빈 상자(UI 테스트 앱). 화면 쪽에서 `LocalAppContainer.current.avatar3dEnabled`를 넘긴다. */
    render3d: Boolean = true,
) {
    // 3D 엔진을 처음 만들 때 화면이 잠깐 멈추므로, 진행 표시를 먼저 그린 뒤 3D 화면을 만든다(AvatarView와 같음).
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        withFrameNanos { }
        started = true
    }
    val roomDesc = stringResource(R.string.room_view_content_desc_fmt, furniture.size)
    val described = modifier.semantics { contentDescription = roomDesc }.testTag("roomView")
    if (!render3d) {
        Box(if (onTap != null && onSelect == null) described.clickable(onClick = onTap) else described)
        return
    }
    if (!started) {
        Box(described) {
            if (showPicture) RoomPicture(roomCode)
            CircularProgressIndicator(Modifier.align(Alignment.Center).testTag("roomViewLoading"))
        }
        return
    }
    Room3dScene(roomCode, furniture, described, zoomable, onTap, fetcher, showPicture, selectedIndex, problemIndices, onSelect, onMove, controller)
}

@Composable
private fun Room3dScene(
    roomCode: String,
    furniture: List<FrontPlacedFurniture>,
    modifier: Modifier,
    zoomable: Boolean,
    onTap: (() -> Unit)?,
    fetcher: AvatarModelFetcher,
    showPicture: Boolean,
    selectedIndex: Int?,
    problemIndices: Set<Int>,
    onSelect: ((Int?) -> Unit)?,
    onMove: ((Int, Int, Int) -> Unit)?,
    controller: Room3dController?,
) {
    val context = LocalContext.current
    val shared = remember { AvatarEngine.get(context) }
    val engine = shared.engine
    val modelLoader = shared.modelLoader
    // 모델은 장면에 직접 넣고 뺀다(아바타와 같음). 장면을 지워도 모델은 보관함에 남는다.
    val filamentScene = rememberScene(engine)
    val borrowed = remember { BorrowedModels(shared.roomModels) }
    val inScene = remember { mutableSetOf<ModelInstance>() }
    DisposableEffect(Unit) {
        onDispose {
            inScene.forEach { runCatching { filamentScene.removeEntities(it.entities) } }
            inScene.clear()
            borrowed.returnAll()
        }
    }

    val loader = remember(modelLoader, fetcher) {
        RoomModelsLoader<ModelInstance>(
            fetcher = fetcher,
            // Filament 모델 생성·삭제는 메인 스레드에서만 한다.
            createModel = { key, bytes ->
                withContext(Dispatchers.Main) {
                    val made = shared.roomModels.acquire(key) { createModelSafely(modelLoader, bytes) }
                    borrowed.keep(made ?: error("모델을 만들지 못했습니다: $key"))
                }
            },
            isReady = shared.roomModels::has,
            reuseModel = { key -> withContext(Dispatchers.Main) { shared.roomModels.acquire(key) { null }?.let(borrowed::keep) } },
            releaseModel = { instance ->
                withContext(Dispatchers.Main) {
                    withFrameNanos { }
                    withFrameNanos { }
                    borrowed.giveBack(instance)
                }
            },
        )
    }

    val spots = remember(roomCode, furniture) { Room3dLayout.spots(roomCode, furniture) }
    var retry by remember { mutableIntStateOf(0) }
    // 끄는 동안은 자리만 바뀌고 모델 목록은 같다. 목록이 같으면 다시 맞추지 않는다(Map 비교).
    val targets = remember(spots) { spots.associate { it.key to it.url } }
    LaunchedEffect(loader, targets, retry) { loader.sync(targets) }

    // 장면을 지금 보일 모델에 맞추고, 모델마다 자리를 정한다. 같은 이름이면 같은 모델이라 자리만 바뀐다.
    val shown = loader.shown
    SideEffect {
        val want = shown.values.toSet()
        (inScene - want).forEach { filamentScene.removeEntities(it.entities); inScene -= it }
        val tm = engine.transformManager
        spots.forEach { spot ->
            val model = shown[spot.key] ?: return@forEach
            tm.setTransform(tm.getInstance(model.root), Room3dLayout.transform(spot))
            if (model !in inScene) { allowEmptyBounds(engine, model); filamentScene.addEntities(model.entities); inScene += model }
        }
    }

    val cameraNode = rememberCameraNode(engine) {
        val p = Room3dLayout.cameraPosition
        val t = Room3dLayout.cameraTarget
        position = Position(p[0], p[1], p[2])
        lookAt(Position(t[0], t[1], t[2]))
        // 카메라가 방에서 약 25칸 떨어져 있다. 가까운 면을 1로 두어 바닥 판자와 가구가 겹쳐 보이지 않게 한다.
        near = 1f
        far = 100f
    }
    var aspect by remember { mutableDoubleStateOf(0.0) }
    val ctrl = controller ?: remember { Room3dController() }
    var zoom by ctrl::zoom
    var panX by ctrl::panX
    var panY by ctrl::panY
    LaunchedEffect(cameraNode, aspect, zoom, panX, panY) {
        if (aspect <= 0.0) return@LaunchedEffect
        cameraNode.focalLength = Room3dLayout.focalLengthMm(aspect, zoom)
        val (sx, sy) = Room3dLayout.shift(aspect, zoom, panX, panY)
        cameraNode.setShift(sx, sy)
    }

    var widthPx by remember { mutableIntStateOf(0) }
    var heightPx by remember { mutableIntStateOf(0) }
    // 방 사진 찍기용: 모델이 다 그려졌는지, 이 화면 자리에 있는 3D 화면(TextureView).
    val hostView = LocalView.current
    var windowLeft by remember { mutableIntStateOf(0) }
    var windowTop by remember { mutableIntStateOf(0) }
    val currentSpots by rememberUpdatedState(spots)
    DisposableEffect(ctrl) {
        ctrl.attached = true
        ctrl.isReady = { loader.status == RoomLoadStatus.Ready && currentSpots.all { it.key in loader.shown } }
        ctrl.findTexture = { findTextureAt(hostView.rootView, windowLeft, windowTop, widthPx, heightPx) }
        onDispose {
            ctrl.attached = false
            ctrl.isReady = { false }
            ctrl.findTexture = { null }
        }
    }
    Box(
        modifier
            .onSizeChanged { widthPx = it.width; heightPx = it.height; if (it.height > 0) aspect = it.width.toDouble() / it.height }
            .onGloballyPositioned { c -> c.boundsInWindow().let { windowLeft = it.left.toInt(); windowTop = it.top.toInt() } },
    ) {
        // 3D가 처음 그려지기 전(에뮬레이터에서 가끔 몇 초)에도 방이 보이게, 이 3D 방을 그대로 찍어 둔 그림을 뒤에 깐다.
        // 색·자리가 같아서 3D가 그려져도 바뀌어 보이지 않는다. 확대하면 맞지 않으므로 원래 크기일 때만 보인다.
        if (showPicture && zoom == 1.0 && panX == 0.0 && panY == 0.0) RoomPicture(roomCode)
        SceneView(
            modifier = Modifier.matchParentSize(),
            surfaceType = SurfaceType.TextureSurface,
            engine = engine,
            modelLoader = modelLoader,
            scene = filamentScene,
            materialLoader = shared.materialLoader,
            environmentLoader = shared.environmentLoader,
            environment = shared.environment,
            isOpaque = false,
            autoCenterContent = false,
            cameraNode = cameraNode,
            cameraManipulator = null,
        )
        val screen = if (widthPx > 0 && heightPx > 0) RoomScreen(widthPx, heightPx, zoom, panX, panY) else null
        // 바닥 칸 표시(3D 위에 겹쳐 그림): 겹친 가구는 빨강, 고른 가구는 초록(겹쳐 있으면 굵은 빨강).
        if (screen != null) {
            val marks = buildList {
                problemIndices.filter { it != selectedIndex }.forEach { i ->
                    furniture.getOrNull(i)?.let { add(FloorMarkSpec(it.placement, DQColors.Danger, selected = false)) }
                }
                selectedIndex?.let { furniture.getOrNull(it) }?.let {
                    add(FloorMarkSpec(it.placement, if (selectedIndex in problemIndices) DQColors.Danger else DQColors.Green, selected = true))
                }
            }
            if (marks.isNotEmpty()) FloorMarks(marks, screen)
        }

        // 3D 화면 위 투명한 층이 손가락을 받는다. 제스처 안에서는 늘 최신 가구 목록·고르기 함수를 쓴다.
        val placements by rememberUpdatedState(furniture.map { it.placement })
        val select by rememberUpdatedState(onSelect)
        val move by rememberUpdatedState(onMove)
        val pickAt: (Offset) -> Unit = { o ->
            if (widthPx > 0 && heightPx > 0) {
                select?.invoke(Room3dLayout.pick(o.x, o.y, RoomScreen(widthPx, heightPx, zoom, panX, panY), placements))
            }
        }
        val touch = when {
            zoomable -> Modifier
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoomChange, _ ->
                        if (aspect <= 0.0 || widthPx == 0 || heightPx == 0) return@detectTransformGestures
                        zoom = (zoom * zoomChange).coerceIn(1.0, MAX_ZOOM)
                        val (mx, my) = Room3dLayout.maxPan(aspect, zoom)
                        panX = (panX + 2.0 * pan.x / widthPx).coerceIn(-mx, mx)
                        panY = (panY - 2.0 * pan.y / heightPx).coerceIn(-my, my)
                    }
                }
                .pointerInput(onSelect != null) {
                    detectTapGestures(
                        onDoubleTap = { zoom = 1.0; panX = 0.0; panY = 0.0 },
                        onTap = if (onSelect != null) pickAt else null,
                    )
                }
            onSelect != null -> Modifier.pointerInput(Unit) { detectTapGestures(onTap = pickAt) }
            onTap != null -> Modifier.clickable(onClick = onTap)
            else -> Modifier
        }
        // 가구 끌기. 아래에 붙여 확대·탭보다 먼저 손가락을 받는다. 끄는 동안 손가락을 써 버려서 화면 이동·탭은 취소된다.
        val dragFurniture = if (onMove == null) Modifier else Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (widthPx == 0 || heightPx == 0) return@awaitEachGesture
                val grab = Room3dLayout.grab(down.position.x, down.position.y, RoomScreen(widthPx, heightPx, zoom, panX, panY), placements)
                    ?: return@awaitEachGesture
                var dragging = false
                var last = placements.getOrNull(grab.index)?.let { it.gridX to it.gridY }
                while (true) {
                    val event = awaitPointerEvent()
                    // 두 손가락이면 확대에 맡긴다.
                    if (event.changes.count { it.pressed } > 1) break
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    if (!dragging && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                        dragging = true
                        select?.invoke(grab.index)
                    }
                    if (!dragging) continue
                    change.consume()
                    val p = placements.getOrNull(grab.index) ?: break
                    val cell = Room3dLayout.dragTo(grab, change.position.x, change.position.y, RoomScreen(widthPx, heightPx, zoom, panX, panY), p)
                    if (cell != null && cell != last) {
                        last = cell
                        move?.invoke(grab.index, cell.first, cell.second)
                    }
                }
            }
        }
        Box(Modifier.matchParentSize().then(touch).then(dragFurniture))

        val roomShown = spots.firstOrNull()?.key?.let { it in shown } == true
        when (loader.status) {
            is RoomLoadStatus.Failed -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.room_view_load_failed), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { retry++ }, modifier = Modifier.testTag("roomViewRetry")) { Text(stringResource(R.string.common_retry)) }
            }
            else -> if (!roomShown) CircularProgressIndicator(Modifier.align(Alignment.Center).testTag("roomViewLoading"))
        }
    }
}

private class FloorMarkSpec(val placement: FrontPlacement, val color: androidx.compose.ui.graphics.Color, val selected: Boolean)

/** 가구가 차지한 바닥 칸을 화면에 표시한다(옅은 색 + 테두리, 고른 가구는 테두리가 굵다). */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.FloorMarks(marks: List<FloorMarkSpec>, screen: RoomScreen) {
    val shapes = marks.mapNotNull { m ->
        val (lo, hi) = Room3dLayout.box(m.placement)
        val corners = listOf(lo[0] to lo[2], hi[0] to lo[2], hi[0] to hi[2], lo[0] to hi[2])
            .map { (x, z) -> Room3dLayout.project(x, 0.0, z, screen) ?: return@mapNotNull null }
        m to corners
    }
    val tag = if (marks.any { it.selected }) "roomViewSelected" else "roomViewProblems"
    Canvas(Modifier.matchParentSize().testTag(tag)) {
        shapes.forEach { (m, corners) ->
            val path = Path().apply {
                moveTo(corners[0].first, corners[0].second)
                corners.drop(1).forEach { (x, y) -> lineTo(x, y) }
                close()
            }
            drawPath(path, m.color.copy(alpha = 0.18f))
            drawPath(path, m.color, style = Stroke(width = (if (m.selected) 2.5f else 1.5f).dp.toPx()))
        }
    }
}

/** 크게 보기 최대 배율. */
private const val MAX_ZOOM = 3.0

/** 3D 방을 찍어 둔 그림(앱 안 파일, [FrontRoom.pictureUrl]). 가로에 꽉 차게, 세로 가운데. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.RoomPicture(roomCode: String) {
    RemoteImage(FrontRoom.pictureUrl(roomCode), Modifier.matchParentSize(), placeholder = "", contentScale = ContentScale.Fit)
}
