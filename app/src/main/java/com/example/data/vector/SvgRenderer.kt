package com.example.data.vector

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import com.example.data.model.VectorLayerBlock
import com.example.data.model.VectorPathData

/**
 * Native Android Canvas SVG path renderer.
 * Supports crisp pixel-aligned rect fast-path (zero seam bleed, ultra-fast for exact 1:1 mode)
 * and smooth even-odd closed contour polygon paths.
 */
object SvgRenderer {

    fun renderLayersToBitmap(
        layers: List<VectorLayerBlock>,
        coordWidth: Int,
        coordHeight: Int,
        outputWidth: Int,
        outputHeight: Int,
        onlyLayerId: String? = null,
        useAntiAlias: Boolean = false
    ): Bitmap {
        val safeW = outputWidth.coerceAtLeast(1)
        val safeH = outputHeight.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val sx = safeW.toFloat() / coordWidth.coerceAtLeast(1)
        val sy = safeH.toFloat() / coordHeight.coerceAtLeast(1)
        canvas.scale(sx, sy)

        val paint = Paint().apply {
            style = Paint.Style.FILL
            isAntiAlias = useAntiAlias
            isDither = false
        }

        val sorted = layers.sortedBy { it.zOrder }
        for (layer in sorted) {
            if (onlyLayerId != null) {
                if (layer.id != onlyLayerId) continue
            } else if (!layer.isVisible) {
                continue
            }

            if (layer.backgroundRectFillHex != null) {
                paint.isAntiAlias = false
                paint.color = ColorQuantizer.parseHexColor(layer.backgroundRectFillHex, Color.TRANSPARENT)
                canvas.drawRect(0f, 0f, coordWidth.toFloat(), coordHeight.toFloat(), paint)
            }

            for (pathData in layer.paths) {
                paint.color = pathData.fillColorInt
                if (!pathData.useEvenOdd) {
                    // Fast exact non-overlapping rect rendering for pixel-perfect crisp edges
                    paint.isAntiAlias = false
                    drawRunLengthRects(canvas, pathData.d, paint)
                } else {
                    paint.isAntiAlias = useAntiAlias
                    val androidPath = parseSvgPath(pathData)
                    canvas.drawPath(androidPath, paint)
                }
            }
        }
        return bitmap
    }

    fun renderLayerThumbnail(
        layer: VectorLayerBlock,
        coordWidth: Int,
        coordHeight: Int,
        thumbSize: Int = 96
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(thumbSize, thumbSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bounds = layer.actualBounds
        val bw = ((bounds.right - bounds.left) * coordWidth).coerceAtLeast(1f)
        val bh = ((bounds.bottom - bounds.top) * coordHeight).coerceAtLeast(1f)
        val minX = bounds.left * coordWidth
        val minY = bounds.top * coordHeight

        val pad = thumbSize * 0.1f
        val avail = thumbSize - pad * 2f
        val scale = minOf(avail / bw, avail / bh)
        val offsetX = (thumbSize - bw * scale) * 0.5f - minX * scale
        val offsetY = (thumbSize - bh * scale) * 0.5f - minY * scale

        canvas.translate(offsetX, offsetY)
        canvas.scale(scale, scale)

        val paint = Paint().apply {
            style = Paint.Style.FILL
            isAntiAlias = false
        }

        if (layer.backgroundRectFillHex != null) {
            paint.color = ColorQuantizer.parseHexColor(layer.backgroundRectFillHex, Color.TRANSPARENT)
            canvas.drawRect(0f, 0f, coordWidth.toFloat(), coordHeight.toFloat(), paint)
        }

        for (pathData in layer.paths) {
            paint.color = pathData.fillColorInt
            if (!pathData.useEvenOdd) {
                drawRunLengthRects(canvas, pathData.d, paint)
            } else {
                paint.isAntiAlias = true
                canvas.drawPath(parseSvgPath(pathData), paint)
            }
        }
        return bitmap
    }

    /**
     * Direct Canvas.drawRect fast path for exact run-length SVG sequences: `M x y h w v h h -w Z`.
     * ~50x faster than Skia EVEN_ODD path rasterization and produces zero translucent seam artifacts.
     */
    private fun drawRunLengthRects(canvas: Canvas, d: String, paint: Paint) {
        val len = d.length
        var i = 0
        while (i < len) {
            while (i < len && d[i] != 'M') i++
            if (i >= len) break
            i++ // skip 'M'
            val xR = readFloat(d, i); i = xR.nextIndex
            val yR = readFloat(d, i); i = yR.nextIndex
            while (i < len && (d[i] == ' ' || d[i] == ',')) i++
            if (i < len && d[i] == 'h') {
                i++
                val wR = readFloat(d, i); i = wR.nextIndex
                while (i < len && (d[i] == ' ' || d[i] == ',')) i++
                if (i < len && d[i] == 'v') {
                    i++
                    val hR = readFloat(d, i); i = hR.nextIndex
                    canvas.drawRect(
                        xR.value,
                        yR.value,
                        xR.value + wR.value,
                        yR.value + hR.value,
                        paint
                    )
                }
            }
            while (i < len && d[i] != 'Z' && d[i] != 'z') i++
            i++
        }
    }

    /**
     * Fast, allocation-light parser for M/m, L/l, H/h, V/v, Z/z SVG path commands.
     */
    fun parseSvgPath(pathData: VectorPathData): Path {
        val path = Path()
        path.fillType = if (pathData.useEvenOdd) {
            Path.FillType.EVEN_ODD
        } else {
            Path.FillType.WINDING
        }

        val d = pathData.d
        val len = d.length
        var i = 0
        var cmd = ' '
        var curX = 0f
        var curY = 0f
        var startX = 0f
        var startY = 0f

        while (i < len) {
            while (i < len && (d[i] == ' ' || d[i] == ',' || d[i] == '\n' || d[i] == '\t' || d[i] == '\r')) {
                i++
            }
            if (i >= len) break

            val ch = d[i]
            if (ch.isLetter()) {
                cmd = ch
                i++
                if (cmd == 'Z' || cmd == 'z') {
                    path.close()
                    curX = startX
                    curY = startY
                    continue
                }
            }

            when (cmd) {
                'M', 'm' -> {
                    val x = readFloat(d, i)
                    i = x.nextIndex
                    val y = readFloat(d, i)
                    i = y.nextIndex
                    if (cmd == 'M') {
                        curX = x.value
                        curY = y.value
                        cmd = 'L'
                    } else {
                        curX += x.value
                        curY += y.value
                        cmd = 'l'
                    }
                    path.moveTo(curX, curY)
                    startX = curX
                    startY = curY
                }
                'L', 'l' -> {
                    val x = readFloat(d, i)
                    i = x.nextIndex
                    val y = readFloat(d, i)
                    i = y.nextIndex
                    if (cmd == 'L') {
                        curX = x.value
                        curY = y.value
                    } else {
                        curX += x.value
                        curY += y.value
                    }
                    path.lineTo(curX, curY)
                }
                'H', 'h' -> {
                    val x = readFloat(d, i)
                    i = x.nextIndex
                    curX = if (cmd == 'H') x.value else curX + x.value
                    path.lineTo(curX, curY)
                }
                'V', 'v' -> {
                    val y = readFloat(d, i)
                    i = y.nextIndex
                    curY = if (cmd == 'V') y.value else curY + y.value
                    path.lineTo(curX, curY)
                }
                else -> i++
            }
        }
        return path
    }

    private data class FloatRead(val value: Float, val nextIndex: Int)

    private fun readFloat(s: String, startIndex: Int): FloatRead {
        val len = s.length
        var i = startIndex
        while (i < len && (s[i] == ' ' || s[i] == ',' || s[i] == '\n' || s[i] == '\t' || s[i] == '\r')) {
            i++
        }
        val numStart = i
        if (i < len && (s[i] == '-' || s[i] == '+')) i++
        while (i < len && (s[i].isDigit() || s[i] == '.')) i++
        val value = if (i > numStart) s.substring(numStart, i).toFloatOrNull() ?: 0f else 0f
        return FloatRead(value, i)
    }
}
