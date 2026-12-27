package com.cambuzz.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import kotlin.math.abs

/**
 * Small QR Code encoder that works offline: byte mode, error correction level M, versions 1-10.
 * It follows the QR Code spec (ISO/IEC 18004) like the qrcode package used by the web app.
 */
object QrCode {
    // version -> [ecc codewords per block, blocks group 1, data codewords group 1, blocks group 2, data codewords group 2]
    private val ECC_M = arrayOf(
        intArrayOf(10, 1, 16, 0, 0),
        intArrayOf(16, 1, 28, 0, 0),
        intArrayOf(26, 1, 44, 0, 0),
        intArrayOf(18, 2, 32, 0, 0),
        intArrayOf(24, 2, 43, 0, 0),
        intArrayOf(16, 4, 27, 0, 0),
        intArrayOf(18, 4, 31, 0, 0),
        intArrayOf(22, 2, 38, 2, 39),
        intArrayOf(22, 3, 36, 2, 37),
        intArrayOf(26, 4, 43, 1, 44),
    )

    private val ALIGN = arrayOf(
        intArrayOf(),
        intArrayOf(6, 18),
        intArrayOf(6, 22),
        intArrayOf(6, 26),
        intArrayOf(6, 30),
        intArrayOf(6, 34),
        intArrayOf(6, 22, 38),
        intArrayOf(6, 24, 42),
        intArrayOf(6, 26, 46),
        intArrayOf(6, 28, 50),
    )

    /** Returns a square matrix where true means a dark module. Returns null when the text is too long. */
    fun encode(text: String): Array<BooleanArray>? {
        val bytes = text.toByteArray(Charsets.UTF_8)
        var version = 0
        for (v in 1..10) {
            val countBits = if (v <= 9) 8 else 16
            if (4 + countBits + bytes.size * 8 <= dataCapacityBytes(v) * 8) {
                version = v
                break
            }
        }
        if (version == 0) return null

        val e = ECC_M[version - 1]
        val eccLen = e[0]
        val blocks1 = e[1]
        val data1 = e[2]
        val blocks2 = e[3]
        val data2 = e[4]
        val totalData = blocks1 * data1 + blocks2 * data2

        // Data bit stream: byte mode header, payload, terminator and padding.
        val bits = ArrayList<Boolean>()
        fun append(value: Int, len: Int) {
            for (i in len - 1 downTo 0) bits.add(((value ushr i) and 1) != 0)
        }
        append(4, 4)
        append(bytes.size, if (version <= 9) 8 else 16)
        for (b in bytes) append(b.toInt() and 0xFF, 8)
        append(0, minOf(4, totalData * 8 - bits.size))
        append(0, (8 - bits.size % 8) % 8)
        val data = IntArray(totalData)
        for (i in 0 until bits.size / 8) {
            var b = 0
            for (j in 0 until 8) b = (b shl 1) or if (bits[i * 8 + j]) 1 else 0
            data[i] = b
        }
        var pad = 0xEC
        for (i in bits.size / 8 until totalData) {
            data[i] = pad
            pad = pad xor 0xFD // 0xEC <-> 0x11
        }

        // Split into blocks and add error correction codewords.
        val dataBlocks = ArrayList<IntArray>()
        val eccBlocks = ArrayList<IntArray>()
        val generator = rsGenerator(eccLen)
        var index = 0
        repeat(blocks1) {
            val block = data.copyOfRange(index, index + data1)
            index += data1
            dataBlocks.add(block)
            eccBlocks.add(rsRemainder(block, generator))
        }
        repeat(blocks2) {
            val block = data.copyOfRange(index, index + data2)
            index += data2
            dataBlocks.add(block)
            eccBlocks.add(rsRemainder(block, generator))
        }
        val codewords = ArrayList<Int>()
        val maxData = maxOf(data1, data2)
        for (i in 0 until maxData) for (block in dataBlocks) if (i < block.size) codewords.add(block[i])
        for (i in 0 until eccLen) for (block in eccBlocks) codewords.add(block[i])

        // Draw the function patterns.
        val size = version * 4 + 17
        val modules = Array(size) { BooleanArray(size) }
        val func = Array(size) { BooleanArray(size) }
        fun setFunc(x: Int, y: Int, dark: Boolean) {
            if (x in 0 until size && y in 0 until size) {
                modules[y][x] = dark
                func[y][x] = true
            }
        }
        for (i in 0 until size) {
            setFunc(6, i, i % 2 == 0)
            setFunc(i, 6, i % 2 == 0)
        }
        fun finder(cx: Int, cy: Int) {
            for (dy in -4..4) for (dx in -4..4) {
                val x = cx + dx
                val y = cy + dy
                val dist = maxOf(abs(dx), abs(dy))
                setFunc(x, y, dist != 2 && dist != 4)
            }
        }
        finder(3, 3)
        finder(size - 4, 3)
        finder(3, size - 4)
        val positions = ALIGN[version - 1]
        for (i in positions.indices) for (j in positions.indices) {
            if ((i == 0 && j == 0) || (i == 0 && j == positions.size - 1) || (i == positions.size - 1 && j == 0)) continue
            val cx = positions[i]
            val cy = positions[j]
            for (dy in -2..2) for (dx in -2..2) {
                setFunc(cx + dx, cy + dy, maxOf(abs(dx), abs(dy)) != 1)
            }
        }
        // Reserve the format areas so the data placement skips them.
        drawFormat(modules, func, size, 0, false)
        if (version >= 7) {
            var rem = version
            for (i in 0 until 12) rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25)
            val vbits = (version shl 12) or rem
            for (i in 0 until 18) {
                val c = i % 3
                val r = i / 3
                val bit = ((vbits ushr i) and 1) != 0
                setFunc(size - 11 + c, r, bit)
                setFunc(r, size - 11 + c, bit)
            }
        }

        // Place the codeword bits in a zigzag.
        var bitIndex = 0
        val totalBits = codewords.size * 8
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right = 5
            for (vert in 0 until size) {
                for (j in 0 until 2) {
                    val x = right - j
                    val upward = ((right + 1) and 2) == 0
                    val y = if (upward) size - 1 - vert else vert
                    if (!func[y][x]) {
                        var dark = false
                        if (bitIndex < totalBits) {
                            dark = ((codewords[bitIndex ushr 3] ushr (7 - (bitIndex and 7))) and 1) != 0
                            bitIndex++
                        }
                        modules[y][x] = dark
                    }
                }
            }
            right -= 2
        }

        // Pick the mask with the lowest penalty.
        var best: Array<BooleanArray>? = null
        var bestPenalty = Int.MAX_VALUE
        for (mask in 0 until 8) {
            val candidate = Array(size) { modules[it].copyOf() }
            for (y in 0 until size) for (x in 0 until size) {
                if (!func[y][x] && maskBit(mask, x, y)) candidate[y][x] = !candidate[y][x]
            }
            drawFormat(candidate, func, size, mask, true)
            val penalty = penalty(candidate)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                best = candidate
            }
        }
        return best
    }

    private fun drawFormat(modules: Array<BooleanArray>, func: Array<BooleanArray>, size: Int, mask: Int, write: Boolean) {
        val data = mask // error correction level M is 00
        var rem = data
        for (i in 0 until 10) rem = (rem shl 1) xor ((rem ushr 9) * 0x537)
        val bits = ((data shl 10) or rem) xor 0x5412
        fun bit(i: Int) = ((bits ushr i) and 1) != 0
        fun put(x: Int, y: Int, dark: Boolean) {
            if (x !in 0 until size || y !in 0 until size) return
            if (write || !func[y][x]) modules[y][x] = dark
            func[y][x] = true
        }
        for (i in 0 until 6) put(8, i, bit(i))
        put(8, 7, bit(6))
        put(8, 8, bit(7))
        put(7, 8, bit(8))
        for (i in 9 until 15) put(14 - i, 8, bit(i))
        for (i in 0 until 8) put(size - 1 - i, 8, bit(i))
        for (i in 8 until 15) put(8, size - 15 + i, bit(i))
        put(8, size - 8, true)
    }

    private fun maskBit(mask: Int, x: Int, y: Int): Boolean = when (mask) {
        0 -> (x + y) % 2 == 0
        1 -> y % 2 == 0
        2 -> x % 3 == 0
        3 -> (x + y) % 3 == 0
        4 -> (x / 3 + y / 2) % 2 == 0
        5 -> x * y % 2 + x * y % 3 == 0
        6 -> (x * y % 2 + x * y % 3) % 2 == 0
        else -> ((x + y) % 2 + x * y % 3) % 2 == 0
    }

    private fun penalty(m: Array<BooleanArray>): Int {
        val n = m.size
        var score = 0
        // Rule 1: runs of 5 or more same-colour modules.
        for (y in 0 until n) {
            var run = 1
            for (x in 1 until n) {
                if (m[y][x] == m[y][x - 1]) run++ else {
                    if (run >= 5) score += 3 + (run - 5)
                    run = 1
                }
            }
            if (run >= 5) score += 3 + (run - 5)
        }
        for (x in 0 until n) {
            var run = 1
            for (y in 1 until n) {
                if (m[y][x] == m[y - 1][x]) run++ else {
                    if (run >= 5) score += 3 + (run - 5)
                    run = 1
                }
            }
            if (run >= 5) score += 3 + (run - 5)
        }
        // Rule 2: 2x2 blocks of the same colour.
        for (y in 0 until n - 1) for (x in 0 until n - 1) {
            val c = m[y][x]
            if (c == m[y][x + 1] && c == m[y + 1][x] && c == m[y + 1][x + 1]) score += 3
        }
        // Rule 3: finder-like patterns.
        val pattern = booleanArrayOf(true, false, true, true, true, false, true)
        fun checkLine(line: BooleanArray) {
            val len = line.size
            for (i in 0..len - 7) {
                var match = true
                for (k in 0 until 7) if (line[i + k] != pattern[k]) {
                    match = false
                    break
                }
                if (!match) continue
                val before = i >= 4 && (0 until 4).all { !line[i - 1 - it] }
                val after = i + 11 <= len && (0 until 4).all { !line[i + 7 + it] }
                if (before || after) score += 40
            }
        }
        for (y in 0 until n) checkLine(m[y])
        for (x in 0 until n) checkLine(BooleanArray(n) { y -> m[y][x] })
        // Rule 4: dark and light balance.
        var dark = 0
        for (y in 0 until n) for (x in 0 until n) if (m[y][x]) dark++
        val total = n * n
        val k = (abs(dark * 20 - total * 10) + total - 1) / total - 1
        if (k > 0) score += k * 10
        return score
    }

    private fun rawDataModules(version: Int): Int {
        var result = (16 * version + 128) * version + 64
        if (version >= 2) {
            val numAlign = version / 7 + 2
            result -= (25 * numAlign - 10) * numAlign - 55
            if (version >= 7) result -= 36
        }
        return result
    }

    private fun dataCapacityBytes(version: Int): Int {
        val e = ECC_M[version - 1]
        val blocks = e[1] + e[3]
        return rawDataModules(version) / 8 - e[0] * blocks
    }

    private fun rsMultiply(x: Int, y: Int): Int {
        var z = 0
        for (i in 7 downTo 0) {
            z = (z shl 1) xor ((z ushr 7) * 0x11D)
            z = z xor (((y ushr i) and 1) * x)
        }
        return z
    }

    private fun rsGenerator(degree: Int): IntArray {
        val result = IntArray(degree)
        result[degree - 1] = 1
        var root = 1
        for (i in 0 until degree) {
            for (j in 0 until degree) {
                result[j] = rsMultiply(result[j], root)
                if (j + 1 < degree) result[j] = result[j] xor result[j + 1]
            }
            root = rsMultiply(root, 2)
        }
        return result
    }

    private fun rsRemainder(data: IntArray, generator: IntArray): IntArray {
        val result = IntArray(generator.size)
        for (b in data) {
            val factor = b xor result[0]
            for (i in 0 until result.size - 1) result[i] = result[i + 1]
            result[result.size - 1] = 0
            for (i in generator.indices) result[i] = result[i] xor rsMultiply(generator[i], factor)
        }
        return result
    }
}

/** Draws a QR matrix with dark modules on a transparent background. */
@Composable
fun QrView(matrix: Array<BooleanArray>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val n = matrix.size
        val cell = size.minDimension / n
        for (y in 0 until n) for (x in 0 until n) {
            if (matrix[y][x]) {
                drawRect(
                    color = Color(0xFF1F1E1A),
                    topLeft = Offset(x * cell, y * cell),
                    size = Size(cell + 0.6f, cell + 0.6f),
                )
            }
        }
    }
}
