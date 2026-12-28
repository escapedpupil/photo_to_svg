package com.example.data.vector

import android.graphics.Color
import kotlin.math.pow
import kotlin.math.sqrt

data class QuantizedImage(
    val width: Int,
    val height: Int,
    val palette: IntArray,
    val paletteHex: List<String>,
    val indices: IntArray,
    val backgroundColorIndex: Int,
    val backgroundHex: String
)

object ColorQuantizer {

    fun quantize(
        pixels: IntArray,
        width: Int,
        height: Int,
        maxColors: Int,
        mergeDistance: Float
    ): QuantizedImage {
        val total = pixels.size
        // Build frequency map using 5-bit per channel key for fast, crisp flat-color clustering
        val freqMap = HashMap<Int, ColorBucket>(4096)
        for (i in 0 until total) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val key = ((r shr 3) shl 10) or ((g shr 3) shl 5) or (b shr 3)
            val bucket = freqMap[key]
            if (bucket == null) {
                freqMap[key] = ColorBucket(r.toLong(), g.toLong(), b.toLong(), 1)
            } else {
                bucket.sumR += r
                bucket.sumG += g
                bucket.sumB += b
                bucket.count++
            }
        }

        val sortedBuckets = freqMap.values.sortedByDescending { it.count }
        val mergeDistSq = mergeDistance * mergeDistance
        val paletteList = ArrayList<Int>(maxColors)

        // Stage 1: Pick dominant frequent colors (up to 60% of palette budget)
        val dominantLimit = (maxColors * 0.6f).toInt().coerceAtLeast(1)
        for (bucket in sortedBuckets) {
            if (paletteList.size >= dominantLimit) break
            val avgColor = bucket.averageColor()
            if (paletteList.all { colorDistSq(avgColor, it) > mergeDistSq }) {
                paletteList.add(avgColor)
            }
        }

        // Stage 2: Contrast-weighted farthest-point seeding so small crisp high-contrast colors
        // (black QR codes, red cherries, yellow logos, dark shadows, pure white text) are preserved
        val candidates = sortedBuckets.take(700).map { it.averageColor() to it.count }
        while (paletteList.size < maxColors) {
            var bestColor = -1
            var bestScore = 0.0
            for ((color, count) in candidates) {
                var minDistSq = Float.MAX_VALUE
                for (existing in paletteList) {
                    val d = colorDistSq(color, existing)
                    if (d < minDistSq) minDistSq = d
                }
                if (minDistSq <= mergeDistSq) continue
                val score = count.toDouble().pow(0.35) * minDistSq.toDouble()
                if (score > bestScore) {
                    bestScore = score
                    bestColor = color
                }
            }
            if (bestColor == -1) break
            paletteList.add(bestColor)
        }

        if (paletteList.isEmpty()) {
            paletteList.add(Color.WHITE)
        }

        // Flat 32K 5-bit RGB lookup table (zero boxing, ~10x faster than HashMap)
        val lut = IntArray(1 shl 15) { -1 }

        // One refinement iteration using actual pixels to nail exact poster hues
        val k = paletteList.size
        val sumR = LongArray(k)
        val sumG = LongArray(k)
        val sumB = LongArray(k)
        val counts = IntArray(k)
        val stride = if (total > 220_000) 2 else 1

        var idx = 0
        while (idx < total) {
            val c = pixels[idx]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val key = ((r shr 3) shl 10) or ((g shr 3) shl 5) or (b shr 3)
            var nearest = lut[key]
            if (nearest < 0) {
                nearest = findNearest(c, paletteList)
                lut[key] = nearest
            }
            sumR[nearest] += r
            sumG[nearest] += g
            sumB[nearest] += b
            counts[nearest]++
            idx += stride
        }

        val palette = IntArray(k) { i ->
            if (counts[i] > 0) {
                Color.rgb(
                    (sumR[i] / counts[i]).toInt().coerceIn(0, 255),
                    (sumG[i] / counts[i]).toInt().coerceIn(0, 255),
                    (sumB[i] / counts[i]).toInt().coerceIn(0, 255)
                )
            } else {
                paletteList[i]
            }
        }

        // Assign every pixel using a fresh flat 32K LUT against the refined palette
        lut.fill(-1)
        val indices = IntArray(total)
        val edgeCounts = IntArray(k)
        val borderMarginX = (width * 0.04f).toInt().coerceAtLeast(2)
        val borderMarginY = (height * 0.04f).toInt().coerceAtLeast(2)

        for (y in 0 until height) {
            val rowOffset = y * width
            val inYEdge = y < borderMarginY || y >= height - borderMarginY
            for (x in 0 until width) {
                val c = pixels[rowOffset + x]
                val key = (((c shr 16) and 0xFF) shr 3 shl 10) or
                    (((c shr 8) and 0xFF) shr 3 shl 5) or
                    ((c and 0xFF) shr 3)
                var pIdx = lut[key]
                if (pIdx < 0) {
                    pIdx = findNearestArray(c, palette)
                    lut[key] = pIdx
                }
                indices[rowOffset + x] = pIdx
                if (inYEdge || x < borderMarginX || x >= width - borderMarginX) {
                    edgeCounts[pIdx]++
                }
            }
        }

        // Despeckle isolated 1-pixel compression noise while preserving all lines, dots, QR modules
        despeckleIsolatedPixels(indices, width, height)

        // Detect dominant background color from poster edges
        var bgIndex = 0
        var maxEdge = -1
        for (i in 0 until k) {
            if (edgeCounts[i] > maxEdge) {
                maxEdge = edgeCounts[i]
                bgIndex = i
            }
        }

        val paletteHex = palette.map { colorToHex(it) }
        return QuantizedImage(
            width = width,
            height = height,
            palette = palette,
            paletteHex = paletteHex,
            indices = indices,
            backgroundColorIndex = bgIndex,
            backgroundHex = paletteHex[bgIndex]
        )
    }

    /**
     * Replaces single isolated pixels only when all 4 cardinal neighbors share the exact same color.
     * Eliminates flat-region JPEG mosquito noise without blurring any 1px text, dot, or QR edge.
     */
    private fun despeckleIsolatedPixels(indices: IntArray, width: Int, height: Int) {
        if (width < 3 || height < 3) return
        for (y in 1 until height - 1) {
            val row = y * width
            for (x in 1 until width - 1) {
                val i = row + x
                val c = indices[i]
                val top = indices[i - width]
                val bot = indices[i + width]
                val left = indices[i - 1]
                val right = indices[i + 1]
                if (c != top && top == bot && top == left && top == right) {
                    indices[i] = top
                }
            }
        }
    }

    private fun findNearest(color: Int, palette: List<Int>): Int {
        var best = 0
        var bestDist = Float.MAX_VALUE
        for (i in palette.indices) {
            val d = colorDistSq(color, palette[i])
            if (d < bestDist) {
                bestDist = d
                best = i
            }
        }
        return best
    }

    private fun findNearestArray(color: Int, palette: IntArray): Int {
        var best = 0
        var bestDist = Float.MAX_VALUE
        for (i in palette.indices) {
            val d = colorDistSq(color, palette[i])
            if (d < bestDist) {
                bestDist = d
                best = i
            }
        }
        return best
    }

    /** Redmean-weighted RGB distance for accurate perceptual color matching. */
    fun colorDistSq(c1: Int, c2: Int): Float {
        val r1 = (c1 shr 16) and 0xFF
        val g1 = (c1 shr 8) and 0xFF
        val b1 = c1 and 0xFF
        val r2 = (c2 shr 16) and 0xFF
        val g2 = (c2 shr 8) and 0xFF
        val b2 = c2 and 0xFF
        val rMean = (r1 + r2) * 0.5f
        val dr = (r1 - r2).toFloat()
        val dg = (g1 - g2).toFloat()
        val db = (b1 - b2).toFloat()
        val wr = 2f + rMean / 256f
        val wg = 4f
        val wb = 2f + (255f - rMean) / 256f
        return wr * dr * dr + wg * dg * dg + wb * db * db
    }

    fun colorDist(c1: Int, c2: Int): Float = sqrt(colorDistSq(c1, c2))

    fun colorToHex(color: Int): String = String.format(
        "#%02X%02X%02X",
        (color shr 16) and 0xFF,
        (color shr 8) and 0xFF,
        color and 0xFF
    )

    fun parseHexColor(hex: String, fallback: Int = Color.CYAN): Int {
        return try {
            Color.parseColor(hex.trim())
        } catch (_: Exception) {
            fallback
        }
    }

    private class ColorBucket(
        var sumR: Long,
        var sumG: Long,
        var sumB: Long,
        var count: Int
    ) {
        fun averageColor(): Int = Color.rgb(
            (sumR / count).toInt().coerceIn(0, 255),
            (sumG / count).toInt().coerceIn(0, 255),
            (sumB / count).toInt().coerceIn(0, 255)
        )
    }
}
