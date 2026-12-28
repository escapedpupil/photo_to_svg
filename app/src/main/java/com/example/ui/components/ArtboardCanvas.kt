package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.outlined.GridOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.model.PreviewMode
import com.example.data.model.VectorProject
import com.example.ui.theme.CheckerDark
import com.example.ui.theme.CheckerLight
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioGraphite
import com.example.ui.theme.StudioLime
import com.example.ui.theme.StudioPanel
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import kotlin.math.roundToInt

private class LeftFractionShape(private val fraction: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) =
        androidx.compose.ui.graphics.Outline.Rectangle(
            androidx.compose.ui.geometry.Rect(0f, 0f, size.width * fraction.coerceIn(0f, 1f), size.height)
        )
}

private class RightFractionShape(private val fraction: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) =
        androidx.compose.ui.graphics.Outline.Rectangle(
            androidx.compose.ui.geometry.Rect(size.width * fraction.coerceIn(0f, 1f), 0f, size.width, size.height)
        )
}

@Composable
fun ArtboardCanvas(
    project: VectorProject,
    selectedLayerId: String?,
    previewMode: PreviewMode,
    splitPosition: Float,
    showBoundingBoxes: Boolean,
    isRevectorizing: Boolean,
    onPreviewModeChange: (PreviewMode) -> Unit,
    onSplitPositionChange: (Float) -> Unit,
    onToggleBoundingBoxes: () -> Unit,
    onTapNormalizedPoint: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var scale by remember(project.id) { mutableFloatStateOf(1f) }
    var offset by remember(project.id) { mutableStateOf(Offset.Zero) }

    val density = LocalDensity.current
    val vectorBitmap = remember(project.renderedSvgBitmap) { project.renderedSvgBitmap.asImageBitmap() }
    val sourceBitmap = remember(project.sourceBitmap) { project.sourceBitmap.asImageBitmap() }
    val aspect = project.originalWidth.toFloat() / project.originalHeight.coerceAtLeast(1).toFloat()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StudioGraphite)
            .clipToBounds()
    ) {
        // Subtle background studio dot grid
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 22.dp.toPx()
            val dotColor = Color.White.copy(alpha = 0.045f)
            var y = step / 2f
            while (y < size.height) {
                var x = step / 2f
                while (x < size.width) {
                    drawCircle(color = dotColor, radius = 1.dp.toPx(), center = Offset(x, y))
                    x += step
                }
                y += step
            }
        }

        // Main interactive artboard container
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 56.dp, bottom = 14.dp, start = 14.dp, end = 14.dp)
                .pointerInput(previewMode) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 5f)
                        scale = nextScale
                        offset = if (nextScale <= 1.02f) {
                            Offset.Zero
                        } else {
                            Offset(
                                x = (offset.x + pan.x).coerceIn(-size.width * 1.4f, size.width * 1.4f),
                                y = (offset.y + pan.y).coerceIn(-size.height * 1.4f, size.height * 1.4f)
                            )
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val maxW = maxWidth
            val maxH = maxHeight
            val boardW = if (maxW / maxH > aspect) maxH * aspect else maxW
            val boardH = boardW / aspect
            val boardWPx = with(density) { boardW.toPx() }.coerceAtLeast(1f)
            val boardHPx = with(density) { boardH.toPx() }.coerceAtLeast(1f)

            Box(
                modifier = Modifier
                    .width(boardW)
                    .height(boardH)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
                    .clip(RoundedCornerShape(6.dp))
                    .border(1.dp, StudioBorder, RoundedCornerShape(6.dp))
                    .pointerInput(project.id, previewMode) {
                        detectTapGestures(
                            onDoubleTap = {
                                scale = 1f
                                offset = Offset.Zero
                            },
                            onTap = { pos ->
                                if (previewMode != PreviewMode.SPLIT) {
                                    onTapNormalizedPoint(
                                        (pos.x / boardWPx).coerceIn(0f, 1f),
                                        (pos.y / boardHPx).coerceIn(0f, 1f)
                                    )
                                }
                            }
                        )
                    }
            ) {
                // Transparency checkerboard underneath
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cell = 8.dp.toPx()
                    val cols = (size.width / cell).toInt() + 1
                    val rows = (size.height / cell).toInt() + 1
                    for (r in 0 until rows) {
                        for (c in 0 until cols) {
                            val colColor = if ((r + c) % 2 == 0) CheckerDark else CheckerLight
                            drawRect(
                                color = colColor,
                                topLeft = Offset(c * cell, r * cell),
                                size = Size(cell, cell)
                            )
                        }
                    }
                }

                when (previewMode) {
                    PreviewMode.VECTOR -> {
                        Image(
                            bitmap = vectorBitmap,
                            contentDescription = "SVG 矢量重构图",
                            contentScale = ContentScale.FillBounds,
                            filterQuality = FilterQuality.High,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    PreviewMode.ORIGINAL -> {
                        Image(
                            bitmap = sourceBitmap,
                            contentDescription = "原始位图图片",
                            contentScale = ContentScale.FillBounds,
                            filterQuality = FilterQuality.High,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    PreviewMode.SPLIT -> {
                        // Left side: original PNG
                        Image(
                            bitmap = sourceBitmap,
                            contentDescription = "原图对比侧",
                            contentScale = ContentScale.FillBounds,
                            filterQuality = FilterQuality.High,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(LeftFractionShape(splitPosition))
                        )
                        // Right side: reconstructed SVG
                        Image(
                            bitmap = vectorBitmap,
                            contentDescription = "SVG 矢量对比侧",
                            contentScale = ContentScale.FillBounds,
                            filterQuality = FilterQuality.High,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RightFractionShape(splitPosition))
                        )

                        // Floating labels
                        SplitTag(
                            label = "原图",
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                        )
                        SplitTag(
                            label = "SVG 矢量",
                            color = StudioCyan,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                        )

                        // Draggable split divider
                        val dividerXPx = boardWPx * splitPosition
                        Box(
                            modifier = Modifier
                                .offset { IntOffset((dividerXPx - with(density) { 24.dp.toPx() }).roundToInt(), 0) }
                                .width(48.dp)
                                .fillMaxHeight()
                                .pointerInput(boardWPx) {
                                    detectHorizontalDragGestures { change, dragAmount ->
                                        change.consume()
                                        onSplitPositionChange(splitPosition + dragAmount / boardWPx)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .fillMaxHeight()
                                    .background(StudioCyan)
                            )
                            Surface(
                                modifier = Modifier.size(32.dp),
                                shape = CircleShape,
                                color = StudioPanel,
                                shadowElevation = 4.dp,
                                border = androidx.compose.foundation.BorderStroke(1.5.dp, StudioCyan)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.CompareArrows,
                                        contentDescription = "拖动对比分割线",
                                        tint = StudioCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Bounding box overlays for semantic layers
                if (previewMode != PreviewMode.SPLIT) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        for (layer in project.layers) {
                            if (!layer.isVisible) continue
                            val isSelected = layer.id == selectedLayerId
                            if (!showBoundingBoxes && !isSelected) continue
                            val b = layer.actualBounds
                            val left = b.left * size.width
                            val top = b.top * size.height
                            val w = (b.right - b.left) * size.width
                            val h = (b.bottom - b.top) * size.height
                            val strokeColor = if (isSelected) StudioCyan else Color.White.copy(alpha = 0.28f)
                            val strokeWidth = if (isSelected) 2.dp.toPx() / scale else 0.9.dp.toPx() / scale
                            drawRect(
                                color = strokeColor,
                                topLeft = Offset(left, top),
                                size = Size(w, h),
                                style = Stroke(width = strokeWidth)
                            )
                            if (isSelected) {
                                val r = 3.5.dp.toPx() / scale
                                listOf(
                                    Offset(left, top),
                                    Offset(left + w, top),
                                    Offset(left, top + h),
                                    Offset(left + w, top + h)
                                ).forEach { corner ->
                                    drawCircle(color = Color.White, radius = r, center = corner)
                                    drawCircle(color = StudioCyan, radius = r, center = corner, style = Stroke(1.2.dp.toPx() / scale))
                                }
                            }
                        }
                    }
                }

                // Loading scrim when switching precision
                if (isRevectorizing) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(StudioGraphite.copy(alpha = 0.65f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = StudioCyan,
                            modifier = Modifier.size(32.dp),
                            strokeWidth = 3.dp
                        )
                    }
                }
            }
        }

        // Top floating mode bar inside artboard
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp, start = 12.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = StudioPanel.copy(alpha = 0.94f),
                shape = RoundedCornerShape(999.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PreviewMode.entries.forEach { mode ->
                        val active = previewMode == mode
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .testTag("mode_${mode.name.lowercase()}")
                                .clickable { onPreviewModeChange(mode) },
                            color = if (active) StudioCyan else Color.Transparent,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) StudioGraphite else StudioTextSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            Surface(
                color = StudioPanel.copy(alpha = 0.94f),
                shape = CircleShape,
                border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder)
            ) {
                IconButton(
                    onClick = onToggleBoundingBoxes,
                    modifier = Modifier.testTag("toggle_bounds_button")
                ) {
                    Icon(
                        imageVector = if (showBoundingBoxes) Icons.Filled.GridOn else Icons.Outlined.GridOff,
                        contentDescription = "显示或隐藏图块边框",
                        tint = if (showBoundingBoxes) StudioLime else StudioTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (scale > 1.05f) {
                Surface(
                    color = StudioPanel.copy(alpha = 0.94f),
                    shape = CircleShape,
                    border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder)
                ) {
                    IconButton(
                        onClick = {
                            scale = 1f
                            offset = Offset.Zero
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FitScreen,
                            contentDescription = "重置画布缩放",
                            tint = StudioCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Bottom subtle similarity pill
        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = 10.dp),
            color = StudioPanel.copy(alpha = 0.9f),
            shape = RoundedCornerShape(8.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder)
        ) {
            Text(
                text = "还原度 ${String.format("%.1f", project.similarityPercent)}% · ${project.layers.count { it.isVisible }}/${project.layers.size} 层 · ${(scale * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = StudioLime,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun SplitTag(label: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = StudioGraphite.copy(alpha = 0.82f),
        shape = RectangleShape
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}
