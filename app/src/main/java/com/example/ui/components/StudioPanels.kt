package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.export.SvgExportManager
import com.example.data.model.StudioTab
import com.example.data.model.VectorLayerBlock
import com.example.data.model.VectorPrecision
import com.example.data.model.VectorProject
import com.example.data.vector.ColorQuantizer
import com.example.ui.theme.CheckerLight
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioCyanContainer
import com.example.ui.theme.StudioGraphite
import com.example.ui.theme.StudioLime
import com.example.ui.theme.StudioPanel
import com.example.ui.theme.StudioTextMuted
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary

@Composable
fun StudioInspectorPanel(
    project: VectorProject,
    activeTab: StudioTab,
    selectedLayerId: String?,
    isolatedLayerId: String?,
    isRevectorizing: Boolean,
    onTabChange: (StudioTab) -> Unit,
    onSelectLayer: (String) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleIsolate: (String) -> Unit,
    onShowAllLayers: () -> Unit,
    onSwitchPrecision: (VectorPrecision) -> Unit,
    onOpenMergedExport: () -> Unit,
    onOpenSingleExport: (VectorLayerBlock, Boolean) -> Unit,
    onCopySvg: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = StudioPanel,
        border = BorderStroke(1.dp, StudioBorder)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TabRow(
                selectedTabIndex = activeTab.ordinal,
                containerColor = StudioPanel,
                contentColor = StudioCyan,
                divider = { HorizontalDivider(color = StudioBorder) },
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[activeTab.ordinal]),
                        color = StudioCyan,
                        height = 2.5.dp
                    )
                }
            ) {
                StudioTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    Tab(
                        selected = selected,
                        onClick = { onTabChange(tab) },
                        modifier = Modifier.testTag("tab_${tab.name.lowercase()}"),
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val icon = when (tab) {
                                    StudioTab.LAYERS -> Icons.Filled.Layers
                                    StudioTab.COMPARE -> Icons.Filled.Compare
                                    StudioTab.EXPORT -> Icons.Filled.Download
                                }
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (selected) StudioCyan else StudioTextSecondary
                                )
                                Text(
                                    text = if (tab == StudioTab.LAYERS) "${tab.label} (${project.layers.size})" else tab.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) StudioCyan else StudioTextSecondary
                                )
                            }
                        }
                    )
                }
            }

            when (activeTab) {
                StudioTab.LAYERS -> LayersTabContent(
                    layers = project.layers,
                    selectedLayerId = selectedLayerId,
                    isolatedLayerId = isolatedLayerId,
                    onSelectLayer = onSelectLayer,
                    onToggleVisibility = onToggleVisibility,
                    onToggleIsolate = onToggleIsolate,
                    onShowAllLayers = onShowAllLayers,
                    onExportLayer = { layer -> onOpenSingleExport(layer, true) }
                )

                StudioTab.COMPARE -> CompareTabContent(
                    project = project,
                    isRevectorizing = isRevectorizing,
                    onSwitchPrecision = onSwitchPrecision
                )

                StudioTab.EXPORT -> ExportTabContent(
                    project = project,
                    selectedLayer = project.layers.firstOrNull { it.id == selectedLayerId },
                    onOpenMergedExport = onOpenMergedExport,
                    onOpenSingleExport = onOpenSingleExport,
                    onCopySvg = onCopySvg
                )
            }
        }
    }
}

@Composable
private fun LayersTabContent(
    layers: List<VectorLayerBlock>,
    selectedLayerId: String?,
    isolatedLayerId: String?,
    onSelectLayer: (String) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleIsolate: (String) -> Unit,
    onShowAllLayers: () -> Unit,
    onExportLayer: (VectorLayerBlock) -> Unit
) {
    val hasHidden = layers.any { !it.isVisible } || isolatedLayerId != null
    val displayLayers = remember(layers) { layers.sortedByDescending { it.zOrder } }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "按层级自顶向下排列 · 点击图块联动画布",
                style = MaterialTheme.typography.labelSmall,
                color = StudioTextSecondary
            )
            if (hasHidden) {
                Surface(
                    color = StudioCyanContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable(onClick = onShowAllLayers)
                ) {
                    Text(
                        text = "全部显示",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(displayLayers, key = { it.id }) { layer ->
                LayerRowCard(
                    layer = layer,
                    isSelected = layer.id == selectedLayerId,
                    isIsolated = layer.id == isolatedLayerId,
                    onClick = { onSelectLayer(layer.id) },
                    onToggleVisibility = { onToggleVisibility(layer.id) },
                    onToggleIsolate = { onToggleIsolate(layer.id) },
                    onExport = { onExportLayer(layer) }
                )
            }
        }
    }
}

@Composable
private fun LayerRowCard(
    layer: VectorLayerBlock,
    isSelected: Boolean,
    isIsolated: Boolean,
    onClick: () -> Unit,
    onToggleVisibility: () -> Unit,
    onToggleIsolate: () -> Unit,
    onExport: () -> Unit
) {
    val bgColor = when {
        isSelected -> StudioCyanContainer.copy(alpha = 0.72f)
        else -> StudioCard
    }
    val borderColor = when {
        isSelected -> StudioCyan
        isIsolated -> StudioLime
        else -> StudioBorder
    }

    val swatchColor = remember(layer.dominantHex) {
        Color(ColorQuantizer.parseHexColor(layer.dominantHex))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("layer_row_${layer.id}")
            .clickable(onClick = onClick),
        color = bgColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Vector layer thumbnail
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CheckerLight)
                    .border(1.dp, StudioBorder, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                layer.thumbnail?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = layer.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = layer.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (layer.isVisible) StudioTextPrimary else StudioTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = layer.category.badgeColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = layer.category.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = layer.category.badgeColor,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(0.8.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                    )
                    Text(
                        text = "${layer.pathCount} 路径",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioTextSecondary
                    )
                }
            }

            // Isolate button (48dp touch target)
            IconButton(onClick = onToggleIsolate) {
                Icon(
                    imageVector = if (isIsolated) Icons.Filled.CenterFocusStrong else Icons.Outlined.CenterFocusWeak,
                    contentDescription = "独显图层 ${layer.name}",
                    tint = if (isIsolated) StudioLime else StudioTextSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }

            // Visibility toggle (48dp touch target)
            IconButton(onClick = onToggleVisibility) {
                Icon(
                    imageVector = if (layer.isVisible) Icons.Filled.Visibility else Icons.Outlined.VisibilityOff,
                    contentDescription = if (layer.isVisible) "隐藏图层 ${layer.name}" else "显示图层 ${layer.name}",
                    tint = if (layer.isVisible) StudioTextPrimary else StudioTextMuted,
                    modifier = Modifier.size(19.dp)
                )
            }

            // Single layer export SVG button (48dp touch target)
            IconButton(
                onClick = onExport,
                modifier = Modifier.testTag("export_layer_${layer.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.FileDownload,
                    contentDescription = "单独导出 ${layer.name} SVG",
                    tint = StudioCyan,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun CompareTabContent(
    project: VectorProject,
    isRevectorizing: Boolean,
    onSwitchPrecision: (VectorPrecision) -> Unit
) {
    val svgSizeText = remember(project.fullSvg) { SvgExportManager.formatByteSize(project.fullSvg) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Fidelity score card
        Surface(
            color = StudioCard,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, StudioBorder)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = "原图与 SVG 像素还原度",
                            style = MaterialTheme.typography.labelLarge,
                            color = StudioTextSecondary
                        )
                        Text(
                            text = if (project.usedAiSemantics) "AI 语义识别 + 本地矢量描摹" else "本地离线色彩分层描摹",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioCyan
                        )
                    }
                    Text(
                        text = "${String.format("%.1f", project.similarityPercent)}%",
                        style = MaterialTheme.typography.headlineSmall,
                        color = StudioLime,
                        fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { (project.similarityPercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = StudioLime,
                    trackColor = StudioGraphite
                )
            }
        }

        // Precision tier switcher
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "矢量描摹精度（切换后即时重算）",
                style = MaterialTheme.typography.labelLarge,
                color = StudioTextPrimary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VectorPrecision.entries.forEach { preset ->
                    val active = project.precision == preset
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("precision_${preset.name.lowercase()}")
                            .clickable(enabled = !isRevectorizing) { onSwitchPrecision(preset) },
                        color = if (active) StudioCyanContainer else StudioCard,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) StudioCyan else StudioBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) StudioCyan else StudioTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = preset.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Metrics grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricChip("语义图块", "${project.layers.size}", StudioCyan, Modifier.weight(1f))
            MetricChip("SVG 路径", "${project.totalPathCount}", StudioLime, Modifier.weight(1f))
            MetricChip("文件体积", svgSizeText, StudioTextPrimary, Modifier.weight(1f))
        }

        // Palette strip
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "提取主色板（共 ${project.dominantPalette.size} 色）",
                style = MaterialTheme.typography.labelLarge,
                color = StudioTextPrimary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                project.dominantPalette.forEach { hex ->
                    val swatch = remember(hex) { Color(ColorQuantizer.parseHexColor(hex)) }
                    Surface(
                        color = StudioCard,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, StudioBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(swatch)
                                    .border(0.8.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
                            )
                            Text(
                                text = hex,
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioTextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportTabContent(
    project: VectorProject,
    selectedLayer: VectorLayerBlock?,
    onOpenMergedExport: () -> Unit,
    onOpenSingleExport: (VectorLayerBlock, Boolean) -> Unit,
    onCopySvg: (String) -> Unit
) {
    val fullSize = remember(project.fullSvg) { SvgExportManager.formatByteSize(project.fullSvg) }
    val snippet = remember(project.fullSvg) {
        project.fullSvg.take(420) + if (project.fullSvg.length > 420) "\n  ... (完整代码请在导出弹窗查看)" else ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Merged full SVG export card
        Surface(
            color = StudioCard,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, StudioCyan.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "合并导出完整分层 SVG",
                    style = MaterialTheme.typography.titleMedium,
                    color = StudioTextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "保留全部 ${project.layers.count { it.isVisible }} 个可见图块的 <g> 分组结构，尺寸 ${project.svgCoordWidth}×${project.svgCoordHeight} · 约 $fullSize。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudioTextSecondary
                )
                Button(
                    onClick = onOpenMergedExport,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("export_merged_svg_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioCyan,
                        contentColor = StudioGraphite
                    )
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("保存 / 分享完整 SVG", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Single selected layer export card
        if (selectedLayer != null) {
            val layerSize = remember(selectedLayer.standaloneSvgTight) {
                SvgExportManager.formatByteSize(selectedLayer.standaloneSvgTight)
            }
            Surface(
                color = StudioCard,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, StudioBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "单独导出当前图块：${selectedLayer.name}",
                        style = MaterialTheme.typography.titleMedium,
                        color = StudioTextPrimary
                    )
                    Text(
                        text = "透明背景独立矢量文件 · ${selectedLayer.pathCount} 条路径 · 约 $layerSize。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudioTextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onOpenSingleExport(selectedLayer, true) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_single_tight_button"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, StudioLime),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StudioLime)
                        ) {
                            Text("紧凑裁切导出", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = { onOpenSingleExport(selectedLayer, false) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, StudioBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StudioTextPrimary)
                        ) {
                            Text("保留原位导出", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // SVG source code snippet
        Surface(
            color = StudioGraphite,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, StudioBorder)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SVG 源码预览",
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioCyan
                    )
                    IconButton(onClick = { onCopySvg(project.fullSvg) }) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "复制完整 SVG 代码",
                            tint = StudioTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Text(
                    text = snippet,
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioTextSecondary
                )
            }
        }
    }
}

@Composable
private fun MetricChip(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = StudioCard,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, StudioBorder)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = valueColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = StudioTextSecondary
            )
        }
    }
}
