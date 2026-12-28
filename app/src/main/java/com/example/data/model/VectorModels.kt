package com.example.data.model

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color

enum class VectorPrecision(
    val label: String,
    val subtitle: String,
    val workingMaxWidth: Int,
    val maxColors: Int,
    val colorMergeDistance: Float,
    val simplifyTolerance: Float,
    val useRunLengthExact: Boolean
) {
    BALANCED(
        label = "平衡",
        subtitle = "轮廓平滑 · 体积轻巧",
        workingMaxWidth = 340,
        maxColors = 22,
        colorMergeDistance = 24f,
        simplifyTolerance = 0.85f,
        useRunLengthExact = false
    ),
    HIGH_FIDELITY(
        label = "高保真",
        subtitle = "精准描摹 · 推荐默认",
        workingMaxWidth = 440,
        maxColors = 44,
        colorMergeDistance = 13f,
        simplifyTolerance = 0.35f,
        useRunLengthExact = false
    ),
    ULTRA_FINE(
        label = "超精细",
        subtitle = "像素级 1:1 无损还原",
        workingMaxWidth = 500,
        maxColors = 72,
        colorMergeDistance = 7f,
        simplifyTolerance = 0f,
        useRunLengthExact = true
    )
}

enum class LayerCategory(val label: String, val badgeColor: Color) {
    BACKGROUND("背景", Color(0xFF38BDF8)),
    BORDER("边框", Color(0xFF94A3B8)),
    LOGO("标志", Color(0xFFFACC15)),
    TITLE("标题", Color(0xFF22D3EE)),
    SUBTITLE("副标题", Color(0xFFA3E635)),
    ILLUSTRATION("插画", Color(0xFF2DD4BF)),
    DECORATION("装饰", Color(0xFFC084FC)),
    TEXT("文字", Color(0xFFE2E8F0)),
    QR_CODE("二维码", Color(0xFFFB923C)),
    OTHER("图块", Color(0xFF64748B));

    companion object {
        fun fromRaw(raw: String): LayerCategory {
            val normalized = raw.trim().lowercase()
            return when {
                normalized.contains("bg") || normalized.contains("background") || normalized.contains("背景") -> BACKGROUND
                normalized.contains("border") || normalized.contains("frame") || normalized.contains("边框") -> BORDER
                normalized.contains("logo") || normalized.contains("标志") || normalized.contains("徽标") -> LOGO
                normalized.contains("subtitle") || normalized.contains("副标") -> SUBTITLE
                normalized.contains("title") || normalized.contains("headline") || normalized.contains("标题") || normalized.contains("口号") -> TITLE
                normalized.contains("qr") || normalized.contains("二维") || normalized.contains("code") -> QR_CODE
                normalized.contains("illust") || normalized.contains("object") || normalized.contains("插画") || normalized.contains("杯") || normalized.contains("水果") || normalized.contains("主体") -> ILLUSTRATION
                normalized.contains("decor") || normalized.contains("shape") || normalized.contains("装饰") || normalized.contains("几何") || normalized.contains("点缀") -> DECORATION
                normalized.contains("text") || normalized.contains("copy") || normalized.contains("文案") || normalized.contains("文字") -> TEXT
                else -> OTHER
            }
        }
    }
}

data class NormalizedRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    fun clamped(): NormalizedRect {
        val l = left.coerceIn(0f, 1f)
        val t = top.coerceIn(0f, 1f)
        val r = right.coerceIn(l, 1f)
        val b = bottom.coerceIn(t, 1f)
        return NormalizedRect(l, t, r, b)
    }

    fun contains(nx: Float, ny: Float): Boolean = nx in left..right && ny in top..bottom

    fun area(): Float = (right - left).coerceAtLeast(0f) * (bottom - top).coerceAtLeast(0f)
}

data class SemanticLayerSpec(
    val id: String,
    val name: String,
    val category: LayerCategory,
    val zOrder: Int,
    val bounds: NormalizedRect,
    val dominantHex: String,
    val description: String = "",
    val isBorderRing: Boolean = false,
    val keepAllColorsInBounds: Boolean = false,
    val excludeHexHints: List<String> = emptyList()
)

data class VectorPathData(
    val d: String,
    val fillHex: String,
    val fillColorInt: Int,
    val useEvenOdd: Boolean = true,
    val nodeCount: Int = 0
)

data class VectorLayerBlock(
    val id: String,
    val name: String,
    val category: LayerCategory,
    val zOrder: Int,
    val specBounds: NormalizedRect,
    val actualBounds: NormalizedRect,
    val dominantHex: String,
    val description: String,
    val paths: List<VectorPathData>,
    val pathCount: Int,
    val nodeCount: Int,
    val backgroundRectFillHex: String? = null,
    val standaloneSvgFullCanvas: String,
    val standaloneSvgTight: String,
    val thumbnail: Bitmap? = null,
    val isVisible: Boolean = true
)

data class VectorProject(
    val id: String,
    val title: String,
    val sourceLabel: String,
    val isDemo: Boolean,
    val originalWidth: Int,
    val originalHeight: Int,
    val svgCoordWidth: Int,
    val svgCoordHeight: Int,
    val sourceBitmap: Bitmap,
    val workingBitmap: Bitmap,
    val precision: VectorPrecision,
    val dominantPalette: List<String>,
    val specs: List<SemanticLayerSpec>,
    val layers: List<VectorLayerBlock>,
    val similarityPercent: Float,
    val totalPathCount: Int,
    val totalNodeCount: Int,
    val fullSvg: String,
    val renderedSvgBitmap: Bitmap,
    val usedAiSemantics: Boolean
)

enum class PreviewMode(val label: String) {
    VECTOR("矢量"),
    ORIGINAL("原图"),
    SPLIT("对比")
}

enum class StudioTab(val label: String) {
    LAYERS("图层"),
    COMPARE("对比"),
    EXPORT("导出")
}

sealed interface StudioUiState {
    data object Idle : StudioUiState

    data class Analyzing(
        val stepIndex: Int,
        val totalSteps: Int,
        val stageTitle: String,
        val detail: String,
        val progress: Float
    ) : StudioUiState

    data class Ready(
        val project: VectorProject,
        val selectedLayerId: String? = null,
        val previewMode: PreviewMode = PreviewMode.VECTOR,
        val splitPosition: Float = 0.5f,
        val showBoundingBoxes: Boolean = false,
        val activeTab: StudioTab = StudioTab.LAYERS,
        val isolatedLayerId: String? = null,
        val isRevectorizing: Boolean = false
    ) : StudioUiState

    data class Error(
        val message: String,
        val canFallbackLocal: Boolean,
        val pendingBitmap: Bitmap? = null,
        val pendingTitle: String = "导入图片"
    ) : StudioUiState
}
