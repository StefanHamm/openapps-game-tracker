package com.scoredeck.cast

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code encoder (Byte mode, Error Correction Level L,
 * Versions 1–6, up to 134 UTF-8 bytes) — zero third-party dependencies.
 */
internal class QrCodeMatrix(
    val size: Int,
    private val modules: BooleanArray
) {
    operator fun get(x: Int, y: Int): Boolean = modules[y * size + x]

    companion object {
        // Version 1..6 parameters for EC Level L (single block for V1..V5, 2 blocks for V6)
        private data class VersionSpec(
            val version: Int,
            val totalDataCodewords: Int,
            val ecPerBlock: Int,
            val blocks: Int,
            val alignmentCenters: IntArray
        )

        private val SPECS = arrayOf(
            VersionSpec(1, totalDataCodewords = 19, ecPerBlock = 7, blocks = 1, alignmentCenters = intArrayOf()),
            VersionSpec(2, totalDataCodewords = 34, ecPerBlock = 10, blocks = 1, alignmentCenters = intArrayOf(6, 18)),
            VersionSpec(3, totalDataCodewords = 55, ecPerBlock = 15, blocks = 1, alignmentCenters = intArrayOf(6, 22)),
            VersionSpec(4, totalDataCodewords = 80, ecPerBlock = 20, blocks = 1, alignmentCenters = intArrayOf(6, 26)),
            VersionSpec(5, totalDataCodewords = 108, ecPerBlock = 26, blocks = 1, alignmentCenters = intArrayOf(6, 30)),
            VersionSpec(6, totalDataCodewords = 136, ecPerBlock = 18, blocks = 2, alignmentCenters = intArrayOf(6, 34))
        )

        fun encode(text: String): QrCodeMatrix? {
            val payload = text.toByteArray(Charsets.UTF_8)
            val spec = SPECS.firstOrNull { payload.size + 2 <= it.totalDataCodewords } ?: return null
            val dataCodewords = buildDataCodewords(payload, spec.totalDataCodewords)
            val allCodewords = interleaveWithEc(dataCodewords, spec)
            return renderMatrix(spec, allCodewords)
        }

        private fun buildDataCodewords(payload: ByteArray, capacityBytes: Int): IntArray {
            val bits = ArrayList<Int>(capacityBytes * 8)
            fun appendBits(value: Int, count: Int) {
                for (shift in count - 1 downTo 0) {
                    bits.add((value ushr shift) and 1)
                }
            }
            // Mode indicator: Byte mode (0100)
            appendBits(0b0100, 4)
            // Character count indicator: 8 bits for Versions 1..9
            appendBits(payload.size, 8)
            for (b in payload) {
                appendBits(b.toInt() and 0xFF, 8)
            }
            val capacityBits = capacityBytes * 8
            val terminator = minOf(4, capacityBits - bits.size)
            repeat(terminator) { bits.add(0) }
            while (bits.size % 8 != 0) bits.add(0)

            val codewords = IntArray(capacityBytes)
            val byteCount = bits.size / 8
            for (i in 0 until byteCount) {
                var v = 0
                for (b in 0 until 8) {
                    v = (v shl 1) or bits[i * 8 + b]
                }
                codewords[i] = v
            }
            val padBytes = intArrayOf(0xEC, 0x11)
            var padIdx = 0
            for (i in byteCount until capacityBytes) {
                codewords[i] = padBytes[padIdx]
                padIdx = 1 - padIdx
            }
            return codewords
        }

        private fun interleaveWithEc(data: IntArray, spec: VersionSpec): IntArray {
            val blockDataLen = spec.totalDataCodewords / spec.blocks
            val dataBlocks = Array(spec.blocks) { b ->
                data.copyOfRange(b * blockDataLen, (b + 1) * blockDataLen)
            }
            val ecBlocks = Array(spec.blocks) { b ->
                reedSolomonRemainder(dataBlocks[b], spec.ecPerBlock)
            }
            val out = IntArray(spec.totalDataCodewords + spec.blocks * spec.ecPerBlock)
            var pos = 0
            for (i in 0 until blockDataLen) {
                for (b in 0 until spec.blocks) {
                    out[pos++] = dataBlocks[b][i]
                }
            }
            for (i in 0 until spec.ecPerBlock) {
                for (b in 0 until spec.blocks) {
                    out[pos++] = ecBlocks[b][i]
                }
            }
            return out
        }

        internal fun reedSolomonRemainder(data: IntArray, degree: Int): IntArray {
            val gen = reedSolomonGenerator(degree)
            val result = IntArray(degree)
            for (b in data) {
                val factor = b xor result[0]
                System.arraycopy(result, 1, result, 0, degree - 1)
                result[degree - 1] = 0
                if (factor != 0) {
                    for (i in 0 until degree) {
                        result[i] = result[i] xor gfMul(gen[i], factor)
                    }
                }
            }
            return result
        }

        private fun reedSolomonGenerator(degree: Int): IntArray {
            var poly = intArrayOf(1)
            var root = 1
            for (i in 0 until degree) {
                val next = IntArray(poly.size + 1)
                for (j in poly.indices) {
                    next[j] = next[j] xor poly[j]
                    next[j + 1] = next[j + 1] xor gfMul(poly[j], root)
                }
                poly = next
                root = gfMul(root, 2)
            }
            // Drop leading monic x^degree coefficient
            return poly.copyOfRange(1, poly.size)
        }

        private fun gfMul(a: Int, b: Int): Int {
            var x = a
            var y = b
            var z = 0
            while (y > 0) {
                if ((y and 1) != 0) z = z xor x
                x = x shl 1
                if ((x and 0x100) != 0) x = x xor 0x11D
                y = y ushr 1
            }
            return z
        }

        private fun renderMatrix(spec: VersionSpec, codewords: IntArray): QrCodeMatrix {
            val size = spec.version * 4 + 17
            val modules = BooleanArray(size * size)
            val isFunction = BooleanArray(size * size)

            fun setFunc(x: Int, y: Int, dark: Boolean) {
                if (x in 0 until size && y in 0 until size) {
                    modules[y * size + x] = dark
                    isFunction[y * size + x] = true
                }
            }

            // Timing patterns
            for (i in 0 until size) {
                setFunc(6, i, i % 2 == 0)
                setFunc(i, 6, i % 2 == 0)
            }

            // Finder patterns + separators
            fun drawFinder(cx: Int, cy: Int) {
                for (dy in -4..4) {
                    for (dx in -4..4) {
                        val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                        val dark = dist != 2 && dist != 4
                        setFunc(cx + dx, cy + dy, dark)
                    }
                }
            }
            drawFinder(3, 3)
            drawFinder(size - 4, 3)
            drawFinder(3, size - 4)

            // Alignment patterns
            val centers = spec.alignmentCenters
            for (cy in centers) {
                for (cx in centers) {
                    // Skip corners overlapping finders
                    val nearTopLeft = cx == centers.first() && cy == centers.first()
                    val nearTopRight = cx == centers.last() && cy == centers.first()
                    val nearBottomLeft = cx == centers.first() && cy == centers.last()
                    if (nearTopLeft || nearTopRight || nearBottomLeft) continue
                    for (dy in -2..2) {
                        for (dx in -2..2) {
                            val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                            setFunc(cx + dx, cy + dy, dist != 1)
                        }
                    }
                }
            }

            // Reserve format info areas (filled after mask selection)
            for (i in 0..8) {
                if (i != 6) {
                    setFunc(8, i, false)
                    setFunc(i, 8, false)
                }
            }
            for (i in 0 until 8) {
                setFunc(size - 1 - i, 8, false)
            }
            for (i in 0 until 7) {
                setFunc(8, size - 1 - i, false)
            }
            // Dark module at (8, 4*version + 9)
            setFunc(8, size - 8, true)

            // Place data bits in upward/downward 2-column zigzags
            var bitIndex = 0
            val totalBits = codewords.size * 8
            var upward = true
            var right = size - 1
            while (right >= 1) {
                if (right == 6) right-- // Skip vertical timing column
                for (step in 0 until size) {
                    val y = if (upward) size - 1 - step else step
                    for (offset in 0..1) {
                        val x = right - offset
                        if (!isFunction[y * size + x]) {
                            val dark = if (bitIndex < totalBits) {
                                ((codewords[bitIndex ushr 3] ushr (7 - (bitIndex and 7))) and 1) != 0
                            } else {
                                false
                            }
                            modules[y * size + x] = dark
                            bitIndex++
                        }
                    }
                }
                upward = !upward
                right -= 2
            }

            // Pick lowest-penalty mask among 0..7
            var bestMask = 0
            var bestPenalty = Int.MAX_VALUE
            var bestModules = modules
            for (mask in 0..7) {
                val candidate = modules.copyOf()
                applyMask(size, candidate, isFunction, mask)
                drawFormatBits(size, candidate, ecLevelBits = 0b01 /* L */, mask = mask)
                val penalty = computePenalty(size, candidate)
                if (penalty < bestPenalty) {
                    bestPenalty = penalty
                    bestMask = mask
                    bestModules = candidate
                }
            }
            @Suppress("UNUSED_VARIABLE")
            val chosen = bestMask
            return QrCodeMatrix(size, bestModules)
        }

        private fun applyMask(size: Int, modules: BooleanArray, isFunction: BooleanArray, mask: Int) {
            for (y in 0 until size) {
                for (x in 0 until size) {
                    if (isFunction[y * size + x]) continue
                    val invert = when (mask) {
                        0 -> (x + y) % 2 == 0
                        1 -> y % 2 == 0
                        2 -> x % 3 == 0
                        3 -> (x + y) % 3 == 0
                        4 -> (y / 2 + x / 3) % 2 == 0
                        5 -> (x * y) % 2 + (x * y) % 3 == 0
                        6 -> ((x * y) % 2 + (x * y) % 3) % 2 == 0
                        else -> ((x + y) % 2 + (x * y) % 3) % 2 == 0
                    }
                    if (invert) {
                        modules[y * size + x] = !modules[y * size + x]
                    }
                }
            }
        }

        internal fun formatBits(ecLevelBits: Int, mask: Int): Int {
            val data = (ecLevelBits shl 3) or mask
            var rem = data
            repeat(10) {
                rem = (rem shl 1) xor ((rem ushr 9) * 0x537)
            }
            return ((data shl 10) or rem) xor 0x5412
        }

        private fun drawFormatBits(size: Int, modules: BooleanArray, ecLevelBits: Int, mask: Int) {
            val bits = formatBits(ecLevelBits, mask)
            // First copy (around top-left finder)
            for (i in 0..5) modules[i * size + 8] = ((bits ushr i) and 1) != 0
            modules[7 * size + 8] = ((bits ushr 6) and 1) != 0
            modules[8 * size + 8] = ((bits ushr 7) and 1) != 0
            modules[8 * size + 7] = ((bits ushr 8) and 1) != 0
            for (i in 9..14) modules[8 * size + (14 - i)] = ((bits ushr i) and 1) != 0

            // Second copy (split between top-right and bottom-left)
            for (i in 0..7) modules[8 * size + (size - 1 - i)] = ((bits ushr i) and 1) != 0
            for (i in 8..14) modules[(size - 15 + i) * size + 8] = ((bits ushr i) and 1) != 0
            modules[(size - 8) * size + 8] = true
        }

        private fun computePenalty(size: Int, m: BooleanArray): Int {
            var penalty = 0
            // Adjacent modules in row/column
            for (y in 0 until size) {
                var runColor = m[y * size]
                var runLen = 1
                for (x in 1 until size) {
                    val c = m[y * size + x]
                    if (c == runColor) {
                        runLen++
                    } else {
                        if (runLen >= 5) penalty += 3 + (runLen - 5)
                        runColor = c
                        runLen = 1
                    }
                }
                if (runLen >= 5) penalty += 3 + (runLen - 5)
            }
            for (x in 0 until size) {
                var runColor = m[x]
                var runLen = 1
                for (y in 1 until size) {
                    val c = m[y * size + x]
                    if (c == runColor) {
                        runLen++
                    } else {
                        if (runLen >= 5) penalty += 3 + (runLen - 5)
                        runColor = c
                        runLen = 1
                    }
                }
                if (runLen >= 5) penalty += 3 + (runLen - 5)
            }
            // 2x2 blocks
            for (y in 0 until size - 1) {
                for (x in 0 until size - 1) {
                    val c = m[y * size + x]
                    if (c == m[y * size + x + 1] &&
                        c == m[(y + 1) * size + x] &&
                        c == m[(y + 1) * size + x + 1]
                    ) {
                        penalty += 3
                    }
                }
            }
            // Dark balance
            var dark = 0
            for (v in m) if (v) dark++
            val total = size * size
            val k = kotlin.math.abs(dark * 20 - total * 10) / total
            penalty += k * 10
            return penalty
        }
    }
}
