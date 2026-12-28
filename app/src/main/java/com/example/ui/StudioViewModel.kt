package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.ai.SemanticLayerAnalyzer
import com.example.data.demo.ColdDrinkDemoData
import com.example.data.export.SvgExportManager
import com.example.data.model.PreviewMode
import com.example.data.model.SemanticLayerSpec
import com.example.data.model.StudioTab
import com.example.data.model.StudioUiState
import com.example.data.model.VectorLayerBlock
import com.example.data.model.VectorPrecision
import com.example.data.model.VectorProject
import com.example.data.vector.SvgRenderer
import com.example.data.vector.VectorizationEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.min
import kotlin.math.roundToInt

private const val TAG = "StudioViewModel"

enum class AppScreen {
    HOME,
    STUDIO
}

data class ExportRequest(
    val title: String,
    val suggestedFileName: String,
    val svgContent: String,
    val layerId: String? = null
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val semanticAnalyzer = SemanticLayerAnalyzer()

    private val _currentScreen = MutableStateFlow(AppScreen.HOME)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _uiState = MutableStateFlow<StudioUiState>(StudioUiState.Idle)
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private val _recentProjects = MutableStateFlow<List<VectorProject>>(emptyList())
    val recentProjects: StateFlow<List<VectorProject>> = _recentProjects.asStateFlow()

    private val _exportSheetRequest = MutableStateFlow<ExportRequest?>(null)
    val exportSheetRequest: StateFlow<ExportRequest?> = _exportSheetRequest.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    // Cached demo project for instant re-entry without recomputation
    private var cachedDemoProject: VectorProject? = null

    fun navigateHome() {
        _currentScreen.value = AppScreen.HOME
    }

    fun openRecentProject(project: VectorProject) {
        _uiState.value = StudioUiState.Ready(
            project = project,
            selectedLayerId = project.layers.firstOrNull { it.id == "hero_title" }?.id
                ?: project.layers.lastOrNull()?.id
        )
        _currentScreen.value = AppScreen.STUDIO
    }

    fun openColdDrinkDemo(precision: VectorPrecision = VectorPrecision.HIGH_FIDELITY) {
        val existing = cachedDemoProject
        if (existing != null && existing.precision == precision) {
            _uiState.value = StudioUiState.Ready(
                project = existing,
                selectedLayerId = existing.layers.firstOrNull { it.id == "green_mojito_glass" }?.id
                    ?: existing.layers.lastOrNull()?.id
            )
            _currentScreen.value = AppScreen.STUDIO
            return
        }

        _currentScreen.value = AppScreen.STUDIO
        _uiState.value = StudioUiState.Analyzing(
            stepIndex = 1,
            totalSteps = 4,
            stageTitle = "加载示例海报",
            detail = "正在读取已裁除墙面与夹子的冷饮海报内部画面…",
            progress = 0.2f
        )

        viewModelScope.launch {
            try {
                val context = getApplication<Application>()
                val sourceBitmap = withContext(Dispatchers.IO) {
                    val opts = BitmapFactory.Options().apply { inScaled = false }
                    BitmapFactory.decodeResource(
                        context.resources,
                        R.drawable.demo_cold_drink_poster,
                        opts
                    ) ?: throw IllegalStateException("无法加载内置冷饮海报示例资源")
                }

                _uiState.value = StudioUiState.Analyzing(
                    stepIndex = 2,
                    totalSteps = 4,
                    stageTitle = "载入语义图块结构",
                    detail = "已匹配 20 个分层图块（背景、边框、LOGO、主标题、冷饮杯、二维码等）…",
                    progress = 0.45f
                )

                val specs = ColdDrinkDemoData.getLayerSpecs()

                _uiState.value = StudioUiState.Analyzing(
                    stepIndex = 3,
                    totalSteps = 4,
                    stageTitle = "执行高保真本地矢量描摹",
                    detail = "正在提取精确颜色聚类与闭环 SVG <path> 轮廓…",
                    progress = 0.72f
                )

                val project = withContext(Dispatchers.Default) {
                    VectorizationEngine.vectorize(
                        projectId = ColdDrinkDemoData.DEMO_PROJECT_ID,
                        title = ColdDrinkDemoData.DEMO_TITLE,
                        sourceLabel = ColdDrinkDemoData.DEMO_SOURCE_LABEL,
                        isDemo = true,
                        sourceBitmap = sourceBitmap,
                        specs = specs,
                        precision = precision,
                        usedAiSemantics = true
                    )
                }

                cachedDemoProject = project
                recordRecentProject(project)
                _uiState.value = StudioUiState.Ready(
                    project = project,
                    selectedLayerId = project.layers.firstOrNull { it.id == "green_mojito_glass" }?.id
                        ?: project.layers.lastOrNull()?.id
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load demo project", e)
                _uiState.value = StudioUiState.Error(
                    message = e.localizedMessage ?: "加载冷饮海报示例失败",
                    canFallbackLocal = false
                )
            }
        }
    }

    fun importAndAnalyzeImage(uri: Uri) {
        _currentScreen.value = AppScreen.STUDIO
        _uiState.value = StudioUiState.Analyzing(
            stepIndex = 1,
            totalSteps = 4,
            stageTitle = "图像预处理与尺寸优化",
            detail = "正在通过系统选择器安全读取图片…",
            progress = 0.14f
        )

        viewModelScope.launch {
            var decodedBitmap: Bitmap? = null
            var displayName = "导入图片"
            try {
                val context = getApplication<Application>()
                val loaded = withContext(Dispatchers.IO) {
                    displayName = queryDisplayName(uri) ?: "导入图片"
                    decodeBitmapSafely(uri, maxSide = 1280)
                }
                decodedBitmap = loaded

                _uiState.value = StudioUiState.Analyzing(
                    stepIndex = 2,
                    totalSteps = 4,
                    stageTitle = "AI 智能语义图块识别",
                    detail = "正在调用云端多模态模型解析背景、文字、插画与装饰层级…",
                    progress = 0.36f
                )

                val analysis = semanticAnalyzer.analyzeImage(loaded)

                _uiState.value = StudioUiState.Analyzing(
                    stepIndex = 3,
                    totalSteps = 4,
                    stageTitle = "本地高保真矢量轮廓描摹",
                    detail = "已识别 ${analysis.layers.size} 个语义图块，正在转换为标准 SVG 路径…",
                    progress = 0.72f
                )

                val project = withContext(Dispatchers.Default) {
                    VectorizationEngine.vectorize(
                        projectId = "proj_${UUID.randomUUID().toString().take(8)}",
                        title = analysis.suggestedTitle,
                        sourceLabel = "AI 智能分层 · $displayName",
                        isDemo = false,
                        sourceBitmap = loaded,
                        specs = analysis.layers,
                        precision = VectorPrecision.HIGH_FIDELITY,
                        usedAiSemantics = true
                    )
                }

                recordRecentProject(project)
                _uiState.value = StudioUiState.Ready(
                    project = project,
                    selectedLayerId = project.layers.lastOrNull()?.id
                )
                _snackbarMessage.tryEmit("解析完成：已拆解 ${project.layers.size} 个矢量图块")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI semantic analysis failed", e)
                val friendlyMsg = buildAiErrorMessage(e)
                _uiState.value = StudioUiState.Error(
                    message = friendlyMsg,
                    canFallbackLocal = decodedBitmap != null,
                    pendingBitmap = decodedBitmap,
                    pendingTitle = displayName
                )
            }
        }
    }

    fun reanalyzeCurrentProjectWithAi() {
        val current = (_uiState.value as? StudioUiState.Ready)?.project ?: return
        val sourceBitmap = current.sourceBitmap
        val title = current.title
        _uiState.value = StudioUiState.Analyzing(
            stepIndex = 2,
            totalSteps = 4,
            stageTitle = "重新执行 AI 语义识别",
            detail = "正在调用云端多模态模型重新划分画面图块…",
            progress = 0.38f
        )

        viewModelScope.launch {
            try {
                val analysis = semanticAnalyzer.analyzeImage(sourceBitmap)
                _uiState.value = StudioUiState.Analyzing(
                    stepIndex = 3,
                    totalSteps = 4,
                    stageTitle = "更新高精度 SVG 路径",
                    detail = "已识别 ${analysis.layers.size} 个语义图块，正在重新描摹…",
                    progress = 0.76f
                )
                val updated = withContext(Dispatchers.Default) {
                    VectorizationEngine.vectorize(
                        projectId = current.id,
                        title = if (current.isDemo) current.title else analysis.suggestedTitle,
                        sourceLabel = if (current.isDemo) "内置海报示例 · AI 重新解析" else current.sourceLabel,
                        isDemo = current.isDemo,
                        sourceBitmap = sourceBitmap,
                        specs = analysis.layers,
                        precision = current.precision,
                        usedAiSemantics = true
                    )
                }
                if (updated.isDemo) cachedDemoProject = updated
                recordRecentProject(updated)
                _uiState.value = StudioUiState.Ready(
                    project = updated,
                    selectedLayerId = updated.layers.lastOrNull()?.id
                )
                _snackbarMessage.tryEmit("AI 重新识别完成：共 ${updated.layers.size} 个图块")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Re-analysis with AI failed", e)
                _uiState.value = StudioUiState.Error(
                    message = buildAiErrorMessage(e),
                    canFallbackLocal = true,
                    pendingBitmap = sourceBitmap,
                    pendingTitle = title
                )
            }
        }
    }

    fun runLocalOnlyFallback(bitmap: Bitmap, title: String) {
        _currentScreen.value = AppScreen.STUDIO
        _uiState.value = StudioUiState.Analyzing(
            stepIndex = 3,
            totalSteps = 4,
            stageTitle = "本地离线色彩分层描摹",
            detail = "正在通过端侧色彩聚类引擎自动提取图块并生成 SVG…",
            progress = 0.65f
        )

        viewModelScope.launch {
            try {
                val project = withContext(Dispatchers.Default) {
                    VectorizationEngine.vectorize(
                        projectId = "local_${UUID.randomUUID().toString().take(8)}",
                        title = title,
                        sourceLabel = "本地离线色彩分层模式",
                        isDemo = false,
                        sourceBitmap = bitmap,
                        specs = emptyList(),
                        precision = VectorPrecision.HIGH_FIDELITY,
                        usedAiSemantics = false
                    )
                }
                recordRecentProject(project)
                _uiState.value = StudioUiState.Ready(
                    project = project,
                    selectedLayerId = project.layers.lastOrNull()?.id
                )
                _snackbarMessage.tryEmit("已使用本地引擎生成 ${project.layers.size} 个色块图层")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Local vectorization failed", e)
                _uiState.value = StudioUiState.Error(
                    message = "本地矢量化失败：${e.localizedMessage ?: "未知错误"}",
                    canFallbackLocal = false
                )
            }
        }
    }

    fun switchPrecision(precision: VectorPrecision) {
        val ready = _uiState.value as? StudioUiState.Ready ?: return
        if (ready.project.precision == precision || ready.isRevectorizing) return

        _uiState.value = ready.copy(isRevectorizing = true)
        viewModelScope.launch {
            try {
                val prev = ready.project
                val prevVisibility = prev.layers.associate { it.id to it.isVisible }
                val updated = withContext(Dispatchers.Default) {
                    val recomputed = VectorizationEngine.vectorize(
                        projectId = prev.id,
                        title = prev.title,
                        sourceLabel = prev.sourceLabel,
                        isDemo = prev.isDemo,
                        sourceBitmap = prev.sourceBitmap,
                        specs = prev.specs,
                        precision = precision,
                        usedAiSemantics = prev.usedAiSemantics
                    )
                    recomputed.copy(
                        layers = recomputed.layers.map { layer ->
                            layer.copy(isVisible = prevVisibility[layer.id] ?: true)
                        }
                    )
                }
                if (updated.isDemo) cachedDemoProject = updated
                recordRecentProject(updated)

                val rebuilt = rebuildCompositeBitmapAndSvg(updated, ready.isolatedLayerId)
                _uiState.value = ready.copy(
                    project = rebuilt,
                    isRevectorizing = false
                )
                _snackbarMessage.tryEmit("已切换为「${precision.label}」模式 · 相似度 ${String.format("%.1f", rebuilt.similarityPercent)}%")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Precision switch failed", e)
                _uiState.value = ready.copy(isRevectorizing = false)
                _snackbarMessage.tryEmit("切换精度失败：${e.localizedMessage ?: "请重试"}")
            }
        }
    }

    fun selectLayer(layerId: String?) {
        val ready = _uiState.value as? StudioUiState.Ready ?: return
        _uiState.value = ready.copy(selectedLayerId = layerId)
    }

    fun selectLayerAtNormalizedPoint(nx: Float, ny: Float) {
        val ready = _uiState.value as? StudioUiState.Ready ?: return
        val hit = ready.project.layers
            .filter { it.isVisible && (ready.isolatedLayerId == null || it.id == ready.isolatedLayerId) }
            .sortedByDescending { it.zOrder }
            .firstOrNull { it.actualBounds.contains(nx, ny) }
        if (hit != null) {
            _uiState.value = ready.copy(selectedLayerId = hit.id)
        }
    }

    fun toggleLayerVisibility(layerId: String) {
        val ready = _uiState.value as? StudioUiState.Ready ?: return
        val newLayers = ready.project.layers.map { layer ->
            if (layer.id == layerId) layer.copy(isVisible = !layer.isVisible) else layer
        }
        val nextProjectBase = ready.project.copy(layers = newLayers)
        viewModelScope.launch {
            val updated = withContext(Dispatchers.Default) {
                rebuildCompositeBitmapAndSvg(nextProjectBase, ready.isolatedLayerId)
            }
            val current = _uiState.value as? StudioUiState.Ready ?: return@launch
            _uiState.value = current.copy(project = updated)
        }
    }

    fun toggleIsolateLayer(layerId: String) {
        val ready = _uiState.value as? StudioUiState.Ready ?: return
        val nextIsolated = if (ready.isolatedLayerId == layerId) null else layerId
        viewModelScope.launch {
            val updated = withContext(Dispatchers.Default) {
                rebuildCompositeBitmapAndSvg(ready.project, nextIsolated)
            }
            val current = _uiState.value as? StudioUiState.Ready ?: return@launch
            _uiState.value = current.copy(
                project = updated,
                selectedLayerId = layerId,
                isolatedLayerId = nextIsolated
            )
            if (nextIsolated != null) {
                val name = updated.layers.firstOrNull { it.id == layerId }?.name.orEmpty()
                _snackbarMessage.tryEmit("独显模式：$name")
            } else {
                _snackbarMessage.tryEmit("已恢复全部可见图层")
            }
        }
    }

    fun showAllLayers() {
        val ready = _uiState.value as? StudioUiState.Ready ?: return
        val newLayers = ready.project.layers.map { it.copy(isVisible = true) }
        val nextProjectBase = ready.project.copy(layers = newLayers)
        viewModelScope.launch {
            val updated = withContext(Dispatchers.Default) {
                rebuildCompositeBitmapAndSvg(nextProjectBase, null)
            }
            val current = _uiState.value as? StudioUiState.Ready ?: return@launch
            _uiState.value = current.copy(project = updated, isolatedLayerId = null)
        }
    }

    fun setPreviewMode(mode: PreviewMode) {
        val ready = _uiState.value as? StudioUiState.Ready ?: return
        _uiState.value = ready.copy(previewMode = mode)
    }

    fun setSplitPosition(pos: Float) {
        val ready = _uiState.value as? StudioUiState.Ready ?: return
        _uiState.value = ready.copy(splitPosition = pos.coerceIn(0.05f, 0.95f))
    }

    fun toggleBoundingBoxes() {
        val ready = _uiState.value as? StudioUiState.Ready ?: return
        _uiState.value = ready.copy(showBoundingBoxes = !ready.showBoundingBoxes)
    }

    fun setActiveTab(tab: StudioTab) {
        val ready = _uiState.value as? StudioUiState.Ready ?: return
        _uiState.value = ready.copy(activeTab = tab)
    }

    fun requestMergedExportSheet() {
        val ready = _uiState.value as? StudioUiState.Ready ?: return
        val project = ready.project
        _exportSheetRequest.value = ExportRequest(
            title = "导出合并完整 SVG",
            suggestedFileName = SvgExportManager.sanitizeFileName("${project.title}_分层矢量"),
            svgContent = project.fullSvg,
            layerId = null
        )
    }

    fun requestSingleLayerExportSheet(layer: VectorLayerBlock, tightCrop: Boolean = true) {
        val ready = _uiState.value as? StudioUiState.Ready ?: return
        val svg = if (tightCrop) layer.standaloneSvgTight else layer.standaloneSvgFullCanvas
        val suffix = if (tightCrop) "裁切" else "原位"
        _exportSheetRequest.value = ExportRequest(
            title = "导出图块 · ${layer.name}",
            suggestedFileName = SvgExportManager.sanitizeFileName("${ready.project.title}_${layer.name}_$suffix"),
            svgContent = svg,
            layerId = layer.id
        )
    }

    fun switchExportSheetCropMode(layerId: String, tightCrop: Boolean) {
        val ready = _uiState.value as? StudioUiState.Ready ?: return
        val layer = ready.project.layers.firstOrNull { it.id == layerId } ?: return
        requestSingleLayerExportSheet(layer, tightCrop)
    }

    fun dismissExportSheet() {
        _exportSheetRequest.value = null
    }

    fun saveSvgToUri(uri: Uri, svgContent: String) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    SvgExportManager.writeSvgToUri(getApplication(), uri, svgContent)
                }
                _snackbarMessage.tryEmit("SVG 文件已成功保存 (${SvgExportManager.formatByteSize(svgContent)})")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save SVG", e)
                _snackbarMessage.tryEmit("保存失败：${e.localizedMessage ?: "请重试"}")
            }
        }
    }

    fun notifyMessage(msg: String) {
        _snackbarMessage.tryEmit(msg)
    }

    private fun rebuildCompositeBitmapAndSvg(
        project: VectorProject,
        isolatedLayerId: String?
    ): VectorProject {
        val displayW = min(project.originalWidth, 1200)
        val displayH = ((project.originalHeight.toFloat() / project.originalWidth.toFloat()) * displayW).roundToInt()
        val useSmoothAA = !project.precision.useRunLengthExact && project.precision.simplifyTolerance > 0.05f
        val rendered = SvgRenderer.renderLayersToBitmap(
            layers = project.layers,
            coordWidth = project.svgCoordWidth,
            coordHeight = project.svgCoordHeight,
            outputWidth = displayW,
            outputHeight = displayH,
            onlyLayerId = isolatedLayerId,
            useAntiAlias = useSmoothAA
        )
        val mergedSvg = if (isolatedLayerId != null) {
            project.layers.firstOrNull { it.id == isolatedLayerId }?.standaloneSvgFullCanvas
                ?: VectorizationEngine.buildMergedSvg(project.layers, project.svgCoordWidth, project.svgCoordHeight)
        } else {
            VectorizationEngine.buildMergedSvg(project.layers, project.svgCoordWidth, project.svgCoordHeight)
        }
        return project.copy(
            fullSvg = mergedSvg,
            renderedSvgBitmap = rendered
        )
    }

    private fun recordRecentProject(project: VectorProject) {
        val list = _recentProjects.value.toMutableList()
        list.removeAll { it.id == project.id }
        list.add(0, project)
        _recentProjects.value = list.take(5)
    }

    private fun decodeBitmapSafely(uri: Uri, maxSide: Int): Bitmap {
        val resolver = getApplication<Application>().contentResolver
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(resolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                val longest = maxOf(w, h)
                if (longest > maxSide) {
                    val ratio = maxSide.toFloat() / longest.toFloat()
                    decoder.setTargetSize(
                        (w * ratio).roundToInt().coerceAtLeast(1),
                        (h * ratio).roundToInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: throw IllegalStateException("无法打开所选图片")
        }
        return if (raw.config != Bitmap.Config.ARGB_8888) {
            raw.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            raw
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            getApplication<Application>().contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)?.substringBeforeLast('.')
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun buildAiErrorMessage(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        return when {
            raw.contains("403") || raw.contains("app check", ignoreCase = true) ->
                "AI 服务鉴权未通过（App Check 校验失败）：$raw\n您仍可点击下方按钮使用本地离线色彩分层引擎继续转换。"
            raw.contains("timeout", ignoreCase = true) || raw.contains("timed out", ignoreCase = true) ->
                "云端 AI 图块识别超时，请检查网络后重试，或切换本地离线分层引擎。"
            else ->
                "云端 AI 识别遇到问题：${raw.ifBlank { "网络或服务暂时不可用" }}\n您可直接点击下方按钮使用本地离线色彩分层引擎继续转换。"
        }
    }
}
