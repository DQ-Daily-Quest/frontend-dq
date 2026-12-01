package com.dailyquest.app.data.decor

import com.dailyquest.app.data.avatar.GlbFormat
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * 가구 크기 조정(v2): 앱에 넣은 가구 GLB의 실제 크기와 정보 파일(room10x8_catalog.json)의 차지 칸·높이가 맞는지.
 * GLB를 새로 받으면 이 테스트로 칸 수·높이를 바꿔야 하는 가구를 찾는다.
 * 크기는 노드의 위치·회전·배율을 모두 곱한 월드 크기다(수정본은 자식 노드에 배율이 걸려 있다).
 * Git LFS 파일을 받지 않은 곳(포인터 파일)에서는 건너뛴다.
 */
class FurnitureGlbSizeTest {
    private val catalog = FrontRoomCatalog.parse(File("src/main/assets/" + FrontRoomCatalog.ASSET_PATH).readText())
    private fun glb(code: String) = File("src/main/assets/bundled/items/furniture/$code/$code.glb").readBytes()

    @Test fun `차지 칸은 GLB 바닥 크기를 덮고 가구는 칸 가운데, 높이는 GLB와 같다`() {
        val files = catalog.furniture.associate { it.code to glb(it.code) }
        assumeTrue("Git LFS 파일이 없다", files.values.all(GlbFormat::isGlb))
        val wrong = catalog.furniture.mapNotNull { spec ->
            val b = Bounds.of(files.getValue(spec.code))
            val problems = buildList {
                if (b.width > spec.gridWidth + 0.01 || b.depth > spec.gridDepth + 0.01) add("칸 ${spec.gridWidth}×${spec.gridDepth} < 크기 ${b.width.f()}×${b.depth.f()}")
                // 칸이 한 칸 이상 남으면 너무 크게 잡은 것(줄여야 함)
                if (b.width < spec.gridWidth - 1 || b.depth < spec.gridDepth - 1) add("칸 ${spec.gridWidth}×${spec.gridDepth} > 크기 ${b.width.f()}×${b.depth.f()}")
                if (abs(b.centerX) > 0.02 || abs(b.centerZ) > 0.02) add("가운데가 아님 (${b.centerX.f()}, ${b.centerZ.f()})")
                if (b.minY < -0.01) add("바닥 아래 ${b.minY.f()}")
                if (spec.height < b.height - 0.001 || spec.height > b.height + 0.011) add("높이 ${spec.height} ≠ ${b.height.f()}")
            }
            problems.takeIf { it.isNotEmpty() }?.let { "${spec.code}: ${it.joinToString()}" }
        }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test fun `크기 조정한 가구는 예전보다 크다`() {
        assumeTrue("Git LFS 파일이 없다", GlbFormat.isGlb(glb("sofa_oat")))
        // 예전 소파 폭 1.892 → 1.5배 2.838
        assertEquals(2.838, Bounds.of(glb("sofa_oat")).width, 0.005)
        assertEquals(2.76, Bounds.of(glb("bed_lilac")).width, 0.005)
    }

    @Test fun `가구 GLB에는 그림이 없다`() {
        val files = catalog.furniture.map { glb(it.code) }
        assumeTrue("Git LFS 파일이 없다", files.all(GlbFormat::isGlb))
        assertTrue(files.none(GlbFormat::hasImages))
    }

    @Test fun `노드 배율과 위치를 곱해 크기를 잰다`() {
        // 위치 (1, 0, 0), 배율 2인 부모 아래 [-0.5, 0.5] 상자 → x 0~2, 폭 2
        val json = """{"scene":0,"scenes":[{"nodes":[0]}],
            "nodes":[{"translation":[1,0,0],"scale":[2,2,2],"children":[1]},{"mesh":0}],
            "meshes":[{"primitives":[{"attributes":{"POSITION":0}}]}],
            "accessors":[{"min":[-0.5,0,-0.5],"max":[0.5,1,0.5]}]}"""
        val b = Bounds.of(Json.parseToJsonElement(json).jsonObject)
        assertEquals(2.0, b.width, 1e-9)
        assertEquals(2.0, b.height, 1e-9)
        assertEquals(1.0, b.centerX, 1e-9)
        assertFalse(b.minY < 0)
    }

    private fun Double.f() = "%.3f".format(this)

    /** GLB 장면 전체의 월드 상자(축 정렬). */
    private class Bounds(val min: DoubleArray, val max: DoubleArray) {
        val width get() = max[0] - min[0]
        val height get() = max[1] - min[1]
        val depth get() = max[2] - min[2]
        val centerX get() = (max[0] + min[0]) / 2
        val centerZ get() = (max[2] + min[2]) / 2
        val minY get() = min[1]

        companion object {
            fun of(bytes: ByteArray): Bounds {
                val length = (bytes[12].toInt() and 0xFF) or ((bytes[13].toInt() and 0xFF) shl 8) or
                    ((bytes[14].toInt() and 0xFF) shl 16) or ((bytes[15].toInt() and 0xFF) shl 24)
                return of(Json.parseToJsonElement(String(bytes, 20, length, Charsets.UTF_8)).jsonObject)
            }

            fun of(gltf: JsonObject): Bounds {
                val nodes = gltf["nodes"]!!.jsonArray
                val meshes = gltf["meshes"]?.jsonArray ?: JsonArray(emptyList())
                val accessors = gltf["accessors"]!!.jsonArray
                val min = DoubleArray(3) { Double.MAX_VALUE }
                val max = DoubleArray(3) { -Double.MAX_VALUE }
                fun walk(i: Int, parent: Array<DoubleArray>) {
                    val node = nodes[i].jsonObject
                    val m = mul(parent, local(node))
                    node["mesh"]?.jsonPrimitive?.int?.let { mesh ->
                        meshes[mesh].jsonObject["primitives"]!!.jsonArray.forEach { p ->
                            val a = accessors[p.jsonObject["attributes"]!!.jsonObject["POSITION"]!!.jsonPrimitive.int].jsonObject
                            val lo = a["min"]!!.jsonArray.map { it.jsonPrimitive.double }
                            val hi = a["max"]!!.jsonArray.map { it.jsonPrimitive.double }
                            for (x in listOf(lo[0], hi[0])) for (y in listOf(lo[1], hi[1])) for (z in listOf(lo[2], hi[2])) {
                                for (r in 0..2) {
                                    val v = m[r][0] * x + m[r][1] * y + m[r][2] * z + m[r][3]
                                    min[r] = minOf(min[r], v); max[r] = maxOf(max[r], v)
                                }
                            }
                        }
                    }
                    node["children"]?.jsonArray?.forEach { walk(it.jsonPrimitive.int, m) }
                }
                val scene = gltf["scene"]?.jsonPrimitive?.int ?: 0
                gltf["scenes"]!!.jsonArray[scene].jsonObject["nodes"]!!.jsonArray.forEach { walk(it.jsonPrimitive.int, identity()) }
                return Bounds(min, max)
            }

            private fun identity() = Array(4) { r -> DoubleArray(4) { c -> if (r == c) 1.0 else 0.0 } }

            private fun mul(a: Array<DoubleArray>, b: Array<DoubleArray>) =
                Array(4) { r -> DoubleArray(4) { c -> (0..3).sumOf { k -> a[r][k] * b[k][c] } } }

            /** 노드의 로컬 변환(matrix 또는 위치·회전(쿼터니언)·배율). */
            private fun local(node: JsonObject): Array<DoubleArray> {
                node["matrix"]?.jsonArray?.map { it.jsonPrimitive.double }?.let { m -> return Array(4) { r -> DoubleArray(4) { c -> m[c * 4 + r] } } }
                fun vec(key: String, default: List<Double>) = node[key]?.jsonArray?.map { it.jsonPrimitive.double } ?: default
                val t = vec("translation", listOf(0.0, 0.0, 0.0))
                val (x, y, z, w) = vec("rotation", listOf(0.0, 0.0, 0.0, 1.0))
                val s = vec("scale", listOf(1.0, 1.0, 1.0))
                val rot = arrayOf(
                    doubleArrayOf(1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)),
                    doubleArrayOf(2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)),
                    doubleArrayOf(2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)),
                )
                return Array(4) { r -> if (r == 3) doubleArrayOf(0.0, 0.0, 0.0, 1.0) else DoubleArray(4) { c -> if (c == 3) t[r] else rot[r][c] * s[c] } }
            }
        }
    }
}
