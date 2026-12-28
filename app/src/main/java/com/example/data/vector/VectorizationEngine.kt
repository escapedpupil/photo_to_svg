package com.example.data.vector

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.model.LayerCategory
import com.example.data.model.NormalizedRect
import com.example.data.model.SemanticLayerSpec
import com.example.data.model.VectorLayerBlock
import com.example.data.model.VectorPathData
import com.example.data.model.VectorPrecision
import com.example.data.model.VectorProject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

object VectorizationEngine {

    fun vectorize(
        projectId: String,
        title: String,
        sourceLabel: String,
        isDemo: Boolean,
        sourceBitmap: Bitmap,
        specs: List<SemanticLayerSpec>,
        precision: VectorPrecision,
        usedAiSemantics: Boolean
    ): VectorProject {
        val origW = sourceBitmap.width
        val origH = sourceBitmap.height

        // Prepare scaled working bitmap for crisp, fast vector tracing
        val workW = min(origW, precision.workingMaxWidth).coerceAtLeast(64)
        val workH = ((origH.toFloat() / origW.toFloat()) * workW).roundToInt().coerceAtLeast(64)
        val workingBitmap = if (origW == workW && origH == workH) {
            sourceBitmap
        } else {
            Bitmap.createScaledBitmap(sourceBitmap, workW, workH, true)
        }

        val pixels = IntArray(workW * workH)
        workingBitmap.getPixels(pixels, 0, workW, 0, 0, workW, workH)

        // Quantize colors perceptually
        val quantized = ColorQuantizer.quantize(
            pixels = pixels,
            width = workW,
            height = workH,
            maxColors = precision.maxColors,
            mergeDistance = precision.colorMergeDistance
        )

        val orderedSpecs = if (specs.isEmpty()) {
            buildFallbackColorSpecs(quantized)
        } else {
            specs.sortedBy { it.zOrder }
        }

        val backgroundSpec = orderedSpecs.firstOrNull { it.category == LayerCategory.BACKGROUND && it.zOrder == 0 }
            ?: orderedSpecs.minByOrNull { it.zOrder }
        val foregroundSpecs = orderedSpecs
            .filter { it.id != backgroundSpec?.id }
            .sortedByDescending { it.zOrder }

        val bgColorInt = quantized.palette[quantized.backgroundColorIndex]
        val bgThresholdSq = 46f * 46f

        // Pre-parse excluded backdrop hex hints for foreground layers
        val excludedColorMap = HashMap<String, IntArray>()
        for (spec in foregroundSpecs) {
            if (spec.excludeHexHints.isNotEmpty()) {
                excludedColorMap[spec.id] = spec.excludeHexHints.map {
                    ColorQuantizer.parseHexColor(it)
                }.toIntArray()
            }
        }

        // Partition every pixel to exactly ONE owning layer ID index for zero-gap, zero-overlap fidelity
        val specIdToIndex = HashMap<String, Int>(orderedSpecs.size)
        orderedSpecs.forEachIndexed { index, spec -> specIdToIndex[spec.id] = index }
        val bgSpecIndex = backgroundSpec?.let { specIdToIndex[it.id] } ?: 0
        val ownerMap = IntArray(workW * workH) { bgSpecIndex }
        val bgLikeThresholdSq = if (precision == VectorPrecision.ULTRA_FINE) 34f * 34f else 42f * 42f
        val excludeHintThresholdSq = 42f * 42f

        // Precompute bg-like palette flags once instead of per-pixel color distance
        val isPaletteBgLike = BooleanArray(quantized.palette.size) { pIdx ->
            pIdx == quantized.backgroundColorIndex ||
                ColorQuantizer.colorDistSq(quantized.palette[pIdx], bgColorInt) <= bgLikeThresholdSq
        }

        // Stamp foreground specs in ascending zOrder (only iterates inside each bounding box!)
        val ascendingForeground = foregroundSpecs.sortedBy { it.zOrder }
        for (spec in ascendingForeground) {
            val sIdx = specIdToIndex[spec.id] ?: continue
            val b = spec.bounds
            val x0 = (b.left * workW).toInt().coerceIn(0, workW - 1)
            val x1 = ((b.right * workW).roundToInt()).coerceIn(x0, workW - 1)
            val y0 = (b.top * workH).toInt().coerceIn(0, workH - 1)
            val y1 = ((b.bottom * workH).roundToInt()).coerceIn(y0, workH - 1)
            val excludes = excludedColorMap[spec.id]
            val isPaletteExcluded = if (excludes != null) {
                BooleanArray(quantized.palette.size) { pIdx ->
                    val pc = quantized.palette[pIdx]
                    excludes.any { ColorQuantizer.colorDistSq(pc, it) <= excludeHintThresholdSq }
                }
            } else null
            val skipBg = !spec.keepAllColorsInBounds && spec.category != LayerCategory.BACKGROUND
            val ringLeft = x0 + (workW * 0.032f).toInt()
            val ringRight = x1 - (workW * 0.032f).toInt()
            val ringTop = y0 + (workH * 0.025f).toInt()
            val ringBottom = y1 - (workH * 0.025f).toInt()

            for (y in y0..y1) {
                val rowOffset = y * workW
                val inYRing = !spec.isBorderRing || y < ringTop || y > ringBottom
                for (x in x0..x1) {
                    if (spec.isBorderRing && !inYRing && x >= ringLeft && x <= ringRight) continue
                    val idx = rowOffset + x
                    val pIndex = quantized.indices[idx]
                    if (skipBg && isPaletteBgLike[pIndex]) continue
                    if (isPaletteExcluded != null && isPaletteExcluded[pIndex]) continue
                    ownerMap[idx] = sIdx
                }
            }
        }

        // Convert each semantic layer's owned pixels into real SVG <path> elements
        val scaleX = origW.toFloat() / workW.toFloat()
        val scaleY = origH.toFloat() / workH.toFloat()
        val layers = ArrayList<VectorLayerBlock>(orderedSpecs.size)

        for ((specIdx, spec) in orderedSpecs.withIndex()) {
            val isMainBackground = specIdx == bgSpecIndex
            val colorPixelsMap = HashMap<Int, Boolean>()

            var minPx = workW
            var minPy = workH
            var maxPx = -1
            var maxPy = -1

            // Gather present colors and tight bounds
            for (y in 0 until workH) {
                val rowOffset = y * workW
                for (x in 0 until workW) {
                    if (ownerMap[rowOffset + x] != specIdx) continue
                    val ci = quantized.indices[rowOffset + x]
                    // For base background layer, the base <rect> already paints bgColorIndex
                    if (isMainBackground && ci == quantized.backgroundColorIndex) {
                        if (x < minPx) minPx = x
                        if (x > maxPx) maxPx = x
                        if (y < minPy) minPy = y
                        if (y > maxPy) maxPy = y
                        continue
                    }
                    colorPixelsMap[ci] = true
                    if (x < minPx) minPx = x
                    if (x > maxPx) maxPx = x
                    if (y < minPy) minPy = y
                    if (y > maxPy) maxPy = y
                }
            }

            if (maxPx < 0 && !isMainBackground) continue

            val paths = ArrayList<VectorPathData>(colorPixelsMap.size)
            var layerNodeCount = 0

            // Sort colors deterministically by brightness/index
            val sortedColorIndices = colorPixelsMap.keys.sorted()
            for (ci in sortedColorIndices) {
                val pathPair = if (precision.useRunLengthExact) {
                    buildRunMergedPath(
                        ownerMap = ownerMap,
                        colorIndices = quantized.indices,
                        targetOwner = specIdx,
                        targetColor = ci,
                        width = workW,
                        height = workH,
                        scaleX = scaleX,
                        scaleY = scaleY
                    )
                } else {
                    buildContourLoopPath(
                        ownerMap = ownerMap,
                        colorIndices = quantized.indices,
                        targetOwner = specIdx,
                        targetColor = ci,
                        width = workW,
                        height = workH,
                        scaleX = scaleX,
                        scaleY = scaleY,
                        simplifyTolerance = precision.simplifyTolerance
                    )
                }

                if (pathPair != null && pathPair.first.isNotBlank()) {
                    val colorInt = quantized.palette[ci]
                    paths.add(
                        VectorPathData(
                            d = pathPair.first,
                            fillHex = quantized.paletteHex[ci],
                            fillColorInt = colorInt,
                            useEvenOdd = !precision.useRunLengthExact,
                            nodeCount = pathPair.second
                        )
                    )
                    layerNodeCount += pathPair.second
                }
            }

            if (paths.isEmpty() && !isMainBackground) continue

            val actualBounds = if (isMainBackground) {
                NormalizedRect(0f, 0f, 1f, 1f)
            } else {
                NormalizedRect(
                    left = (minPx.toFloat() / workW).coerceIn(0f, 1f),
                    top = (minPy.toFloat() / workH).coerceIn(0f, 1f),
                    right = ((maxPx + 1).toFloat() / workW).coerceIn(0f, 1f),
                    bottom = ((maxPy + 1).toFloat() / workH).coerceIn(0f, 1f)
                )
            }

            val baseRectFill = if (isMainBackground) quantized.backgroundHex else null
            val dominantHex = if (isMainBackground) {
                quantized.backgroundHex
            } else {
                pickMostFrequentColorHex(ownerMap, quantized, specIdx) ?: spec.dominantHex
            }

            val tempLayer = VectorLayerBlock(
                id = spec.id,
                name = spec.name,
                category = spec.category,
                zOrder = spec.zOrder,
                specBounds = spec.bounds,
                actualBounds = actualBounds,
                dominantHex = dominantHex,
                description = spec.description,
                paths = paths,
                pathCount = paths.size + if (baseRectFill != null) 1 else 0,
                nodeCount = layerNodeCount + if (baseRectFill != null) 4 else 0,
                backgroundRectFillHex = baseRectFill,
                standaloneSvgFullCanvas = "",
                standaloneSvgTight = "",
                thumbnail = null,
                isVisible = true
            )

            val fullCanvasSvg = buildSingleLayerSvg(tempLayer, origW, origH, tightCrop = false)
            val tightSvg = buildSingleLayerSvg(tempLayer, origW, origH, tightCrop = true)
            val finalized = tempLayer.copy(
                standaloneSvgFullCanvas = fullCanvasSvg,
                standaloneSvgTight = tightSvg
            )
            val thumb = SvgRenderer.renderLayerThumbnail(finalized, origW, origH, thumbSize = 96)
            layers.add(finalized.copy(thumbnail = thumb))
        }

        // Compute top palette swatches by overall coverage
        val totalCounts = IntArray(quantized.palette.size)
        for (i in quantized.indices) {
            totalCounts[quantized.indices[i]]++
        }
        val dominantPalette = totalCounts.indices
            .sortedByDescending { totalCounts[it] }
            .take(8)
            .map { quantized.paletteHex[it] }

        val fullSvg = buildMergedSvg(layers, origW, origH, includeHidden = false)

        val useSmoothAA = !precision.useRunLengthExact && precision.simplifyTolerance > 0.05f
        // Render composite bitmap from genuine SVG paths and measure real similarity
        val renderedBitmap = SvgRenderer.renderLayersToBitmap(
            layers = layers,
            coordWidth = origW,
            coordHeight = origH,
            outputWidth = workW,
            outputHeight = workH,
            useAntiAlias = useSmoothAA
        )
        val similarity = computeSimilarityPercent(pixels, renderedBitmap)

        // Render razor-sharp display preview at full native resolution (up to 1200px)
        val displayW = min(origW, 1200)
        val displayH = ((origH.toFloat() / origW.toFloat()) * displayW).roundToInt()
        val displaySvgBitmap = if (displayW == workW && displayH == workH) {
            renderedBitmap
        } else {
            SvgRenderer.renderLayersToBitmap(
                layers = layers,
                coordWidth = origW,
                coordHeight = origH,
                outputWidth = displayW,
                outputHeight = displayH,
                useAntiAlias = useSmoothAA
            )
        }

        return VectorProject(
            id = projectId,
            title = title,
            sourceLabel = sourceLabel,
            isDemo = isDemo,
            originalWidth = origW,
            originalHeight = origH,
            svgCoordWidth = origW,
            svgCoordHeight = origH,
            sourceBitmap = sourceBitmap,
            workingBitmap = workingBitmap,
            precision = precision,
            dominantPalette = dominantPalette,
            specs = orderedSpecs,
            layers = layers,
            similarityPercent = similarity,
            totalPathCount = layers.sumOf { it.pathCount },
            totalNodeCount = layers.sumOf { it.nodeCount },
            fullSvg = fullSvg,
            renderedSvgBitmap = displaySvgBitmap,
            usedAiSemantics = usedAiSemantics
        )
    }

    /**
     * Exact boundary-edge loop extractor producing clean closed SVG polygons with evenodd holes.
     */
    private fun buildContourLoopPath(
        ownerMap: IntArray,
        colorIndices: IntArray,
        targetOwner: Int,
        targetColor: Int,
        width: Int,
        height: Int,
        scaleX: Float,
        scaleY: Float,
        simplifyTolerance: Float
    ): Pair<String, Int>? {
        val adj = HashMap<Long, MutableList<Long>>()

        fun isMatch(x: Int, y: Int): Boolean {
            if (x < 0 || y < 0 || x >= width || y >= height) return false
            val idx = y * width + x
            return ownerMap[idx] == targetOwner && colorIndices[idx] == targetColor
        }

        fun pack(x: Int, y: Int): Long = (x.toLong() shl 32) or (y.toLong() and 0xFFFFFFFFL)
        fun unpackX(p: Long): Int = (p ushr 32).toInt()
        fun unpackY(p: Long): Int = p.toInt()

        fun addEdge(x1: Int, y1: Int, x2: Int, y2: Int) {
            val from = pack(x1, y1)
            val to = pack(x2, y2)
            val list = adj[from]
            if (list == null) {
                adj[from] = mutableListOf(to)
            } else {
                list.add(to)
            }
        }

        // Emit clockwise boundary edges keeping interior pixel on the RIGHT side
        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                val idx = rowOffset + x
                if (ownerMap[idx] != targetOwner || colorIndices[idx] != targetColor) continue
                if (!isMatch(x, y - 1)) addEdge(x, y, x + 1, y)
                if (!isMatch(x + 1, y)) addEdge(x + 1, y, x + 1, y + 1)
                if (!isMatch(x, y + 1)) addEdge(x + 1, y + 1, x, y + 1)
                if (!isMatch(x - 1, y)) addEdge(x, y + 1, x, y)
            }
        }

        if (adj.isEmpty()) return null

        val sb = StringBuilder(256)
        var totalNodes = 0

        val iter = adj.entries.iterator()
        while (iter.hasNext()) {
            val entry = iter.next()
            while (entry.value.isNotEmpty()) {
                val start = entry.key
                val loopX = ArrayList<Int>(16)
                val loopY = ArrayList<Int>(16)
                loopX.add(unpackX(start))
                loopY.add(unpackY(start))

                var prev = start
                var curr = entry.value.removeAt(entry.value.lastIndex)

                var safety = 0
                while (curr != start && safety < 100_000) {
                    safety++
                    loopX.add(unpackX(curr))
                    loopY.add(unpackY(curr))
                    val nextList = adj[curr] ?: break
                    if (nextList.isEmpty()) break

                    val next = if (nextList.size == 1) {
                        nextList.removeAt(0)
                    } else {
                        // Prefer right-most turn to keep diagonal pixel corners cleanly separated
                        val dx = unpackX(curr) - unpackX(prev)
                        val dy = unpackY(curr) - unpackY(prev)
                        val bestIdx = pickPreferredTurn(nextList, unpackX(curr), unpackY(curr), dx, dy)
                        nextList.removeAt(bestIdx)
                    }
                    prev = curr
                    curr = next
                }

                if (loopX.size < 3) continue
                val simplified = simplifyLoop(loopX, loopY, simplifyTolerance)
                if (simplified.size < 3) continue

                totalNodes += simplified.size
                sb.append('M')
                sb.append(formatCoord(simplified[0].first * scaleX))
                sb.append(' ')
                sb.append(formatCoord(simplified[0].second * scaleY))

                var prevX = simplified[0].first * scaleX
                var prevY = simplified[0].second * scaleY
                for (i in 1 until simplified.size) {
                    val nx = simplified[i].first * scaleX
                    val ny = simplified[i].second * scaleY
                    when {
                        abs(ny - prevY) < 0.05f -> {
                            sb.append('H').append(formatCoord(nx))
                        }
                        abs(nx - prevX) < 0.05f -> {
                            sb.append('V').append(formatCoord(ny))
                        }
                        else -> {
                            sb.append('L').append(formatCoord(nx)).append(' ').append(formatCoord(ny))
                        }
                    }
                    prevX = nx
                    prevY = ny
                }
                sb.append('Z')
            }
        }

        return if (totalNodes > 0) sb.toString() to totalNodes else null
    }

    private fun pickPreferredTurn(
        candidates: List<Long>,
        cx: Int,
        cy: Int,
        inDx: Int,
        inDy: Int
    ): Int {
        // Desired order: turn right, straight, turn left
        val rightX = -inDy
        val rightY = inDx
        for (i in candidates.indices) {
            val nx = (candidates[i] ushr 32).toInt() - cx
            val ny = candidates[i].toInt() - cy
            if (nx == rightX && ny == rightY) return i
        }
        for (i in candidates.indices) {
            val nx = (candidates[i] ushr 32).toInt() - cx
            val ny = candidates[i].toInt() - cy
            if (nx == inDx && ny == inDy) return i
        }
        return 0
    }

    private fun simplifyLoop(
        xs: List<Int>,
        ys: List<Int>,
        tolerance: Float
    ): List<Pair<Float, Float>> {
        // Step 1: Drop strictly collinear intermediate vertices
        val n = xs.size
        val col = ArrayList<Pair<Float, Float>>(n)
        for (i in 0 until n) {
            val prev = (i + n - 1) % n
            val next = (i + 1) % n
            val dx1 = xs[i] - xs[prev]
            val dy1 = ys[i] - ys[prev]
            val dx2 = xs[next] - xs[i]
            val dy2 = ys[next] - ys[i]
            if (dx1 * dy2 != dy1 * dx2) {
                col.add(xs[i].toFloat() to ys[i].toFloat())
            }
        }
        if (tolerance <= 0.05f || col.size <= 4) return col

        // Step 2: Light Douglas-Peucker pass for smooth compact vector outlines
        val keep = BooleanArray(col.size)
        val half = col.size / 2
        keep[0] = true
        keep[half] = true
        douglasPeucker(col, 0, half, tolerance, keep)
        douglasPeucker(col, half, col.size - 1, tolerance, keep)
        val result = ArrayList<Pair<Float, Float>>(col.size)
        for (i in col.indices) {
            if (keep[i]) result.add(col[i])
        }
        return if (result.size >= 3) result else col
    }

    private fun douglasPeucker(
        pts: List<Pair<Float, Float>>,
        start: Int,
        end: Int,
        tol: Float,
        keep: BooleanArray
    ) {
        if (end <= start + 1) return
        val ax = pts[start].first
        val ay = pts[start].second
        val bx = pts[end].first
        val by = pts[end].second
        val dx = bx - ax
        val dy = by - ay
        val denom = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-6f)

        var maxDist = 0f
        var maxIdx = start
        for (i in start + 1 until end) {
            val px = pts[i].first
            val py = pts[i].second
            val d = abs(dy * px - dx * py + bx * ay - by * ax) / denom
            if (d > maxDist) {
                maxDist = d
                maxIdx = i
            }
        }
        if (maxDist > tol) {
            keep[maxIdx] = true
            douglasPeucker(pts, start, maxIdx, tol, keep)
            douglasPeucker(pts, maxIdx, end, tol, keep)
        }
    }

    /**
     * Ultra-fine lossless run-length rectangle merging into a single compact SVG <path> per color.
     */
    private fun buildRunMergedPath(
        ownerMap: IntArray,
        colorIndices: IntArray,
        targetOwner: Int,
        targetColor: Int,
        width: Int,
        height: Int,
        scaleX: Float,
        scaleY: Float
    ): Pair<String, Int>? {
        // Track active horizontal spans so identical spans merge vertically
        data class ActiveRect(val x0: Int, val x1: Int, val y0: Int, var y1: Int)
        val active = HashMap<Long, ActiveRect>()
        val finished = ArrayList<ActiveRect>(64)

        for (y in 0 until height) {
            val rowOffset = y * width
            val nextActive = HashMap<Long, ActiveRect>()
            var x = 0
            while (x < width) {
                val idx = rowOffset + x
                if (ownerMap[idx] == targetOwner && colorIndices[idx] == targetColor) {
                    val startX = x
                    x++
                    while (x < width) {
                        val i2 = rowOffset + x
                        if (ownerMap[i2] == targetOwner && colorIndices[i2] == targetColor) {
                            x++
                        } else {
                            break
                        }
                    }
                    val key = (startX.toLong() shl 32) or (x.toLong() and 0xFFFFFFFFL)
                    val prev = active.remove(key)
                    if (prev != null) {
                        prev.y1 = y + 1
                        nextActive[key] = prev
                    } else {
                        nextActive[key] = ActiveRect(startX, x, y, y + 1)
                    }
                } else {
                    x++
                }
            }
            finished.addAll(active.values)
            active.clear()
            active.putAll(nextActive)
        }
        finished.addAll(active.values)

        if (finished.isEmpty()) return null

        val sb = StringBuilder(finished.size * 24)
        for (r in finished) {
            val x = formatCoord(r.x0 * scaleX)
            val y = formatCoord(r.y0 * scaleY)
            val w = formatCoord((r.x1 - r.x0) * scaleX)
            val h = formatCoord((r.y1 - r.y0) * scaleY)
            sb.append('M').append(x).append(' ').append(y)
                .append('h').append(w)
                .append('v').append(h)
                .append('h').append('-').append(w)
                .append('Z')
        }
        return sb.toString() to finished.size * 4
    }

    fun buildMergedSvg(
        layers: List<VectorLayerBlock>,
        coordWidth: Int,
        coordHeight: Int,
        includeHidden: Boolean = false
    ): String {
        val sb = StringBuilder(32_768)
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" ")
        sb.append("width=\"").append(coordWidth).append("\" ")
        sb.append("height=\"").append(coordHeight).append("\" ")
        sb.append("viewBox=\"0 0 ").append(coordWidth).append(' ').append(coordHeight).append("\">\n")

        val ordered = layers.sortedBy { it.zOrder }
        for (layer in ordered) {
            if (!includeHidden && !layer.isVisible) continue
            val safeId = sanitizeSvgId(layer.id)
            sb.append("  <g id=\"").append(safeId)
                .append("\" data-name=\"").append(escapeXml(layer.name))
                .append("\" data-category=\"").append(escapeXml(layer.category.label))
                .append("\">\n")
            if (layer.backgroundRectFillHex != null) {
                sb.append("    <rect width=\"").append(coordWidth)
                    .append("\" height=\"").append(coordHeight)
                    .append("\" fill=\"").append(layer.backgroundRectFillHex).append("\"/>\n")
            }
            for (path in layer.paths) {
                sb.append("    <path fill=\"").append(path.fillHex).append('"')
                if (path.useEvenOdd) sb.append(" fill-rule=\"evenodd\"")
                sb.append(" d=\"").append(path.d).append("\"/>\n")
            }
            sb.append("  </g>\n")
        }
        sb.append("</svg>\n")
        return sb.toString()
    }

    fun buildSingleLayerSvg(
        layer: VectorLayerBlock,
        coordWidth: Int,
        coordHeight: Int,
        tightCrop: Boolean
    ): String {
        val minX = if (tightCrop) (layer.actualBounds.left * coordWidth).toInt().coerceAtLeast(0) else 0
        val minY = if (tightCrop) (layer.actualBounds.top * coordHeight).toInt().coerceAtLeast(0) else 0
        val maxX = if (tightCrop) (layer.actualBounds.right * coordWidth).roundToInt().coerceIn(minX + 1, coordWidth) else coordWidth
        val maxY = if (tightCrop) (layer.actualBounds.bottom * coordHeight).roundToInt().coerceIn(minY + 1, coordHeight) else coordHeight
        val vw = max(1, maxX - minX)
        val vh = max(1, maxY - minY)

        val sb = StringBuilder(4_096)
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" ")
        sb.append("width=\"").append(vw).append("\" ")
        sb.append("height=\"").append(vh).append("\" ")
        sb.append("viewBox=\"").append(minX).append(' ').append(minY).append(' ').append(vw).append(' ').append(vh).append("\">\n")
        sb.append("  <g id=\"").append(sanitizeSvgId(layer.id))
            .append("\" data-name=\"").append(escapeXml(layer.name))
            .append("\" data-category=\"").append(escapeXml(layer.category.label))
            .append("\">\n")
        if (layer.backgroundRectFillHex != null) {
            sb.append("    <rect width=\"").append(coordWidth)
                .append("\" height=\"").append(coordHeight)
                .append("\" fill=\"").append(layer.backgroundRectFillHex).append("\"/>\n")
        }
        for (path in layer.paths) {
            sb.append("    <path fill=\"").append(path.fillHex).append('"')
            if (path.useEvenOdd) sb.append(" fill-rule=\"evenodd\"")
            sb.append(" d=\"").append(path.d).append("\"/>\n")
        }
        sb.append("  </g>\n")
        sb.append("</svg>\n")
        return sb.toString()
    }

    /** Fallback automatic region/color decomposition when running strictly locally without AI. */
    fun buildFallbackColorSpecs(quantized: QuantizedImage): List<SemanticLayerSpec> {
        val counts = IntArray(quantized.palette.size)
        val minXs = IntArray(quantized.palette.size) { quantized.width }
        val minYs = IntArray(quantized.palette.size) { quantized.height }
        val maxXs = IntArray(quantized.palette.size) { -1 }
        val maxYs = IntArray(quantized.palette.size) { -1 }

        for (y in 0 until quantized.height) {
            val row = y * quantized.width
            for (x in 0 until quantized.width) {
                val ci = quantized.indices[row + x]
                counts[ci]++
                if (x < minXs[ci]) minXs[ci] = x
                if (x > maxXs[ci]) maxXs[ci] = x
                if (y < minYs[ci]) minYs[ci] = y
                if (y > maxYs[ci]) maxYs[ci] = y
            }
        }

        val specs = ArrayList<SemanticLayerSpec>()
        specs.add(
            SemanticLayerSpec(
                id = "bg_base",
                name = "主背景底色",
                category = LayerCategory.BACKGROUND,
                zOrder = 0,
                bounds = NormalizedRect(0f, 0f, 1f, 1f),
                dominantHex = quantized.backgroundHex,
                description = "自动识别的画面主背景色层"
            )
        )

        var z = 1
        val sortedColors = counts.indices
            .filter { it != quantized.backgroundColorIndex && counts[it] >= (quantized.width * quantized.height * 0.002f) }
            .sortedByDescending { counts[it] }
            .take(14)

        for (ci in sortedColors) {
            val hex = quantized.paletteHex[ci]
            specs.add(
                SemanticLayerSpec(
                    id = "color_block_$z",
                    name = "色块图层 $z ($hex)",
                    category = LayerCategory.OTHER,
                    zOrder = z,
                    bounds = NormalizedRect(
                        left = minXs[ci].toFloat() / quantized.width,
                        top = minYs[ci].toFloat() / quantized.height,
                        right = (maxXs[ci] + 1).toFloat() / quantized.width,
                        bottom = (maxYs[ci] + 1).toFloat() / quantized.height
                    ),
                    dominantHex = hex,
                    description = "本地色彩聚类自动提取的矢量图块",
                    keepAllColorsInBounds = false
                )
            )
            z++
        }
        return specs
    }

    private fun pickMostFrequentColorHex(
        ownerMap: IntArray,
        quantized: QuantizedImage,
        targetOwner: Int
    ): String? {
        val counts = IntArray(quantized.palette.size)
        for (i in ownerMap.indices) {
            if (ownerMap[i] == targetOwner) {
                counts[quantized.indices[i]]++
            }
        }
        var best = -1
        var maxCount = 0
        for (i in counts.indices) {
            if (counts[i] > maxCount) {
                maxCount = counts[i]
                best = i
            }
        }
        return if (best >= 0) quantized.paletteHex[best] else null
    }

    private fun computeSimilarityPercent(originalPixels: IntArray, renderedBitmap: Bitmap): Float {
        val w = renderedBitmap.width
        val h = renderedBitmap.height
        val rendered = IntArray(w * h)
        renderedBitmap.getPixels(rendered, 0, w, 0, 0, w, h)
        val n = min(originalPixels.size, rendered.size)
        if (n == 0) return 100f

        var sumDiff = 0.0
        for (i in 0 until n) {
            val c1 = originalPixels[i]
            val c2 = rendered[i]
            sumDiff += abs(((c1 shr 16) and 0xFF) - ((c2 shr 16) and 0xFF))
            sumDiff += abs(((c1 shr 8) and 0xFF) - ((c2 shr 8) and 0xFF))
            sumDiff += abs((c1 and 0xFF) - (c2 and 0xFF))
        }
        val avgChannelError = sumDiff / (n * 3.0)
        return ((1.0 - avgChannelError / 255.0) * 100.0).toFloat().coerceIn(0f, 100f)
    }

    private fun formatCoord(v: Float): String {
        val rounded = (v * 10f).roundToInt() / 10f
        return if (abs(rounded - rounded.toInt()) < 0.05f) {
            rounded.toInt().toString()
        } else {
            rounded.toString()
        }
    }

    private fun sanitizeSvgId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "layer" }

    private fun escapeXml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("\"", "&quot;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}
