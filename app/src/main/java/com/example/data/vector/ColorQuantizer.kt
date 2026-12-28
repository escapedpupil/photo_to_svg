package com.example.data.vector

import android.graphics.Color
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

        val sortedBuckets = freqMap.values
            .sortedByDescending { it.count }
            .toMutableList()

        // Greedy perceptually-aware palette selection from most frequent buckets
        val paletteList = ArrayList<Int>(maxColors)
        val mergeDistSq = mergeDistance * mergeDistance

        for (bucket in sortedBuckets) {
            if (paletteList.size >= maxColors) break
            val avgColor = bucket.averageColor()
            var isClose = false
            for (existing in paletteList) {
                if (colorDistSq(avgColor, existing) <= mergeDistSq) {
                    isClose = true
                    break
                }
            }
            if (!isClose) {
                paletteList.add(avgColor)
            }
        }

        if (paletteList.isEmpty()) {
            paletteList.add(Color.WHITE)
        }

        // One fast refinement iteration using actual pixels (sampled if huge) to nail exact hues
        val k = paletteList.size
        val sumR = LongArray(k)
        val sumG = LongArray(k)
        val sumB = LongArray(k)
        val counts = IntArray(k)

        val stride = if (total > 180_000) 2 else 1
        val lookupCache = HashMap<Int, Int>(4096)

        var idx = 0
        while (idx < total) {
            val c = pixels[idx]
            val key = c and 0x00F8F8F8
            val nearest = lookupCache.getOrPut(key) {
                findNearest(c, paletteList)
            }
            sumR[nearest] += (c shr 16) and 0xFF
            sumG[nearest] += (c shr 8) and 0xFF
            sumB[nearest] += c and 0xFF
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

        // Assign every pixel to nearest refined palette entry
        val assignCache = HashMap<Int, Int>(8192)
        val indices = IntArray(total)
        val edgeCounts = IntArray(k)

        val borderMarginX = (width * 0.04f).toInt().coerceAtLeast(2)
        val borderMarginY = (height * 0.04f).toInt().coerceAtLeast(2)

        for (y in 0 until height) {
            val rowOffset = y * width
            val inYEdge = y < borderMarginY || y >= height - borderMarginY
            for (x in 0 until width) {
                val c = pixels[rowOffset + x]
                val key = c and 0x00FCFCFC
                val pIdx = assignCache.getOrPut(key) {
                    findNearestArray(c, palette)
                }
                indices[rowOffset + x] = pIdx
                if (inYEdge || x < borderMarginX || x >= width - borderMarginX) {
                    edgeCounts[pIdx]++
                }
            }
        }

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
