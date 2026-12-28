package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.OfflineBolt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PreviewMode
import com.example.data.model.StudioTab
import com.example.data.model.StudioUiState
import com.example.data.model.VectorLayerBlock
import com.example.data.model.VectorPrecision
import com.example.ui.components.ArtboardCanvas
import com.example.ui.components.StudioInspectorPanel
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCoral
import com.example.ui.theme.StudioCoralContainer
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioGraphite
import com.example.ui.theme.StudioLime
import com.example.ui.theme.StudioPanel
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(
    uiState: StudioUiState,
    onNavigateBack: () -> Unit,
    onPickNewImage: () -> Unit,
    onReanalyzeWithAi: () -> Unit,
    onFallbackLocal: (android.graphics.Bitmap, String) -> Unit,
    onPreviewModeChange: (PreviewMode) -> Unit,
    onSplitPositionChange: (Float) -> Unit,
    onToggleBoundingBoxes: () -> Unit,
    onTapNormalizedPoint: (Float, Float) -> Unit,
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
    BackHandler(onBack = onNavigateBack)

    val titleText = when (uiState) {
        is StudioUiState.Ready -> uiState.project.title
        is StudioUiState.Analyzing -> uiState.stageTitle
        is StudioUiState.Error -> "解析提示"
        StudioUiState.Idle -> "矢析工作台"
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = StudioGraphite,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = StudioPanel,
                    titleContentColor = StudioTextPrimary
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("studio_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回首页",
                            tint = StudioTextPrimary
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (uiState is StudioUiState.Ready) {
                            Text(
                                text = "${uiState.project.originalWidth}×${uiState.project.originalHeight} · ${uiState.project.precision.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioTextSecondary
                            )
                        }
                    }
                },
                actions = {
                    if (uiState is StudioUiState.Ready) {
                        IconButton(
                            onClick = onPickNewImage,
                            modifier = Modifier.testTag("toolbar_import_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddPhotoAlternate,
                                contentDescription = "导入其他图片",
                                tint = StudioTextSecondary
                            )
                        }
                        IconButton(
                            onClick = onReanalyzeWithAi,
                            modifier = Modifier.testTag("toolbar_ai_reanalyze_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "使用 AI 重新智能解析",
                                tint = StudioLime
                            )
                        }
                        Button(
                            onClick = onOpenMergedExport,
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .height(48.dp)
                                .testTag("toolbar_export_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StudioCyan,
                                contentColor = StudioGraphite
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "导出 SVG",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (uiState) {
                StudioUiState.Idle -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("请选择图片或示例海报开始解析", color = StudioTextSecondary)
                    }
                }

                is StudioUiState.Analyzing -> {
                    AnalyzingOverlay(state = uiState)
                }

                is StudioUiState.Error -> {
                    ErrorPanel(
                        state = uiState,
                        onRetryPick = onPickNewImage,
                        onBackHome = onNavigateBack,
                        onFallbackLocal = onFallbackLocal
                    )
                }

                is StudioUiState.Ready -> {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val isExpanded = maxWidth >= 720.dp
                        if (isExpanded) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                ArtboardCanvas(
                                    project = uiState.project,
                                    selectedLayerId = uiState.selectedLayerId,
                                    previewMode = uiState.previewMode,
                                    splitPosition = uiState.splitPosition,
                                    showBoundingBoxes = uiState.showBoundingBoxes,
                                    isRevectorizing = uiState.isRevectorizing,
                                    onPreviewModeChange = onPreviewModeChange,
                                    onSplitPositionChange = onSplitPositionChange,
                                    onToggleBoundingBoxes = onToggleBoundingBoxes,
                                    onTapNormalizedPoint = onTapNormalizedPoint,
                                    modifier = Modifier
                                        .weight(0.58f)
                                        .fillMaxHeight()
                                )
                                StudioInspectorPanel(
                                    project = uiState.project,
                                    activeTab = uiState.activeTab,
                                    selectedLayerId = uiState.selectedLayerId,
                                    isolatedLayerId = uiState.isolatedLayerId,
                                    isRevectorizing = uiState.isRevectorizing,
                                    onTabChange = onTabChange,
                                    onSelectLayer = onSelectLayer,
                                    onToggleVisibility = onToggleVisibility,
                                    onToggleIsolate = onToggleIsolate,
                                    onShowAllLayers = onShowAllLayers,
                                    onSwitchPrecision = onSwitchPrecision,
                                    onOpenMergedExport = onOpenMergedExport,
                                    onOpenSingleExport = onOpenSingleExport,
                                    onCopySvg = onCopySvg,
                                    modifier = Modifier
                                        .weight(0.42f)
                                        .fillMaxHeight()
                                )
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                ArtboardCanvas(
                                    project = uiState.project,
                                    selectedLayerId = uiState.selectedLayerId,
                                    previewMode = uiState.previewMode,
                                    splitPosition = uiState.splitPosition,
                                    showBoundingBoxes = uiState.showBoundingBoxes,
                                    isRevectorizing = uiState.isRevectorizing,
                                    onPreviewModeChange = onPreviewModeChange,
                                    onSplitPositionChange = onSplitPositionChange,
                                    onToggleBoundingBoxes = onToggleBoundingBoxes,
                                    onTapNormalizedPoint = onTapNormalizedPoint,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(0.52f)
                                )
                                StudioInspectorPanel(
                                    project = uiState.project,
                                    activeTab = uiState.activeTab,
                                    selectedLayerId = uiState.selectedLayerId,
                                    isolatedLayerId = uiState.isolatedLayerId,
                                    isRevectorizing = uiState.isRevectorizing,
                                    onTabChange = onTabChange,
                                    onSelectLayer = onSelectLayer,
                                    onToggleVisibility = onToggleVisibility,
                                    onToggleIsolate = onToggleIsolate,
                                    onShowAllLayers = onShowAllLayers,
                                    onSwitchPrecision = onSwitchPrecision,
                                    onOpenMergedExport = onOpenMergedExport,
                                    onOpenSingleExport = onOpenSingleExport,
                                    onCopySvg = onCopySvg,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(0.48f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyzingOverlay(state: StudioUiState.Analyzing) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            color = StudioPanel,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, StudioBorder)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CircularProgressIndicator(
                    color = StudioCyan,
                    strokeWidth = 3.5.dp,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = "步骤 ${state.stepIndex}/${state.totalSteps} · ${state.stageTitle}",
                    style = MaterialTheme.typography.titleMedium,
                    color = StudioTextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = state.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudioTextSecondary
                )
                LinearProgressIndicator(
                    progress = { state.progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = StudioLime,
                    trackColor = StudioGraphite
                )
            }
        }
    }
}

@Composable
private fun ErrorPanel(
    state: StudioUiState.Error,
    onRetryPick: () -> Unit,
    onBackHome: () -> Unit,
    onFallbackLocal: (android.graphics.Bitmap, String) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            color = StudioPanel,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, StudioCoral.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = StudioCoralContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = StudioCoral,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                    Text(
                        text = "解析未能完成",
                        style = MaterialTheme.typography.titleLarge,
                        color = StudioTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudioTextSecondary
                )

                if (state.canFallbackLocal && state.pendingBitmap != null) {
                    Button(
                        onClick = { onFallbackLocal(state.pendingBitmap, state.pendingTitle) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("fallback_local_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioLime,
                            contentColor = StudioGraphite
                        )
                    ) {
                        Icon(Icons.Filled.OfflineBolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("使用本地离线色彩分层继续转换", fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onBackHome,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StudioBorder)
                    ) {
                        Text("返回首页", color = StudioTextPrimary)
                    }
                    Button(
                        onClick = onRetryPick,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioCyan,
                            contentColor = StudioGraphite
                        )
                    ) {
                        Text("重新选图", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
