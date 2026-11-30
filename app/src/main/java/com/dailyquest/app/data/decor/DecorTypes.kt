package com.dailyquest.app.data.decor

/** 방 안 칸 하나(0부터). gridY = 0이 뒷벽 쪽이다. */
data class Cell(val x: Int, val y: Int)

/** 가구 방향. 서버 `rotation`(도)과 같고, 3D 방은 이 각도만큼 Y축으로 돌린다. */
enum class Rotation(val degrees: Int) {
    R0(0), R90(90), R180(180), R270(270);

    /** 각도 +90(3D 방 "왼쪽으로 돌리기", 위에서 볼 때 반시계). */
    fun next(): Rotation = entries[(ordinal + 1) % entries.size]

    /** 각도 −90(3D 방 "오른쪽으로 돌리기", 위에서 볼 때 시계). */
    fun previous(): Rotation = entries[(ordinal + entries.size - 1) % entries.size]

    companion object {
        /** 서버 `rotation`(0~359)을 방향으로. 90도 단위가 아니면 null. 360·-90처럼 한 바퀴 넘는 값도 받는다. */
        fun fromDegrees(degrees: Int): Rotation? = entries.firstOrNull { it.degrees == Math.floorMod(degrees, 360) }
    }
}

/** 바닥에 까는 것(러그)은 다른 가구와 겹쳐 놓을 수 있다. */
enum class PlacementLayer { FLOOR_DECOR, FURNITURE }
