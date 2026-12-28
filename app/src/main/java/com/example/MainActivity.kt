package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.data.export.SvgExportManager
import com.example.ui.AppScreen
import com.example.ui.StudioViewModel
import com.example.ui.components.ExportSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.VectorStudioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure Firebase App Check with launch intent before UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb())
        )

        setContent {
            VectorStudioTheme {
                VectorStudioApp()
            }
        }
    }
}

@Composable
fun VectorStudioApp(viewModel: StudioViewModel = viewModel()) {
    val context = LocalContext.current
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val recentProjects by viewModel.recentProjects.collectAsStateWithLifecycle()
    val exportSheetRequest by viewModel.exportSheetRequest.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var pendingSaveSvg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessage.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importAndAnalyzeImage(uri)
        }
    }

    // SAF CreateDocument for saving standard .svg files without storage permissions
    val saveSvgLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/svg+xml")
    ) { uri ->
        val content = pendingSaveSvg
        pendingSaveSvg = null
        if (uri != null && content != null) {
            viewModel.saveSvgToUri(uri, content)
        }
    }

    fun launchPhotoPicker() {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    fun copyToClipboard(svgContent: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("SVG Vector Code", svgContent))
        viewModel.notifyMessage("已复制 SVG 源码 (${SvgExportManager.formatByteSize(svgContent)})")
    }

    fun shareSvg(fileName: String, svgContent: String) {
        try {
            val intent = SvgExportManager.createShareIntent(context, fileName, svgContent)
            context.startActivity(intent)
        } catch (e: Exception) {
            viewModel.notifyMessage("分享失败：${e.localizedMessage ?: "请稍后重试"}")
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (currentScreen) {
            AppScreen.HOME -> {
                HomeScreen(
                    recentProjects = recentProjects,
                    onOpenDemo = { viewModel.openColdDrinkDemo() },
                    onPickImage = { launchPhotoPicker() },
                    onOpenProject = { viewModel.openRecentProject(it) }
                )
            }

            AppScreen.STUDIO -> {
                StudioScreen(
                    uiState = uiState,
                    onNavigateBack = { viewModel.navigateHome() },
                    onPickNewImage = { launchPhotoPicker() },
                    onReanalyzeWithAi = { viewModel.reanalyzeCurrentProjectWithAi() },
                    onFallbackLocal = { bmp, title -> viewModel.runLocalOnlyFallback(bmp, title) },
                    onPreviewModeChange = { viewModel.setPreviewMode(it) },
                    onSplitPositionChange = { viewModel.setSplitPosition(it) },
                    onToggleBoundingBoxes = { viewModel.toggleBoundingBoxes() },
                    onTapNormalizedPoint = { nx, ny -> viewModel.selectLayerAtNormalizedPoint(nx, ny) },
                    onTabChange = { viewModel.setActiveTab(it) },
                    onSelectLayer = { viewModel.selectLayer(it) },
                    onToggleVisibility = { viewModel.toggleLayerVisibility(it) },
                    onToggleIsolate = { viewModel.toggleIsolateLayer(it) },
                    onShowAllLayers = { viewModel.showAllLayers() },
                    onSwitchPrecision = { viewModel.switchPrecision(it) },
                    onOpenMergedExport = { viewModel.requestMergedExportSheet() },
                    onOpenSingleExport = { layer, tight -> viewModel.requestSingleLayerExportSheet(layer, tight) },
                    onCopySvg = { copyToClipboard(it) }
                )
            }
        }

        exportSheetRequest?.let { req ->
            ExportSheet(
                request = req,
                onDismiss = { viewModel.dismissExportSheet() },
                onSwitchCropMode = { layerId, tight -> viewModel.switchExportSheetCropMode(layerId, tight) },
                onSaveToDevice = { fileName, svgContent ->
                    pendingSaveSvg = svgContent
                    saveSvgLauncher.launch(fileName)
                },
                onShareSvg = { fileName, svgContent ->
                    shareSvg(fileName, svgContent)
                },
                onCopyCode = { svgContent ->
                    copyToClipboard(svgContent)
                }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        )
    }
}
