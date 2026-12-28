package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.Polyline
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.VectorProject
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioCyanContainer
import com.example.ui.theme.StudioGraphite
import com.example.ui.theme.StudioLime
import com.example.ui.theme.StudioLimeContainer
import com.example.ui.theme.StudioPanel
import com.example.ui.theme.StudioTeal
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary

@Composable
fun HomeScreen(
    recentProjects: List<VectorProject>,
    onOpenDemo: () -> Unit,
    onPickImage: () -> Unit,
    onOpenProject: (VectorProject) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = StudioGraphite
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    // Subtle precision blueprint glow behind studio landing
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(StudioCyan.copy(alpha = 0.08f), Color.Transparent),
                            center = Offset(size.width * 0.85f, size.height * 0.12f),
                            radius = size.width * 0.75f
                        )
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(StudioLime.copy(alpha = 0.06f), Color.Transparent),
                            center = Offset(size.width * 0.1f, size.height * 0.55f),
                            radius = size.width * 0.6f
                        )
                    )
                },
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item {
                    StudioBrandHeader()
                }

                item {
                    DemoShowcaseCard(onOpenDemo = onOpenDemo)
                }

                item {
                    PrimaryImportCta(onPickImage = onPickImage)
                }

                item {
                    WorkflowStepsSection()
                }

                if (recentProjects.isNotEmpty()) {
                    item {
                        Text(
                            text = "最近解析项目",
                            style = MaterialTheme.typography.titleMedium,
                            color = StudioTextPrimary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(recentProjects, key = { it.id }) { project ->
                        RecentProjectRow(
                            project = project,
                            onClick = { onOpenProject(project) }
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun StudioBrandHeader() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(StudioCyan.copy(alpha = 0.22f), StudioLime.copy(alpha = 0.16f))
                        )
                    )
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Polyline,
                    contentDescription = "矢析工坊标识",
                    tint = StudioCyan,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Column {
                Text(
                    text = "矢析工坊",
                    style = MaterialTheme.typography.headlineSmall,
                    color = StudioTextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "智能图层拆解 · 高保真 SVG 引擎",
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioTextSecondary
                )
            }
        }

        Surface(
            color = StudioLimeContainer,
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, StudioLime.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(StudioLime)
                )
                Text(
                    text = "AI + 描摹",
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioLime
                )
            }
        }
    }
}

@Composable
private fun DemoShowcaseCard(onOpenDemo: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("demo_showcase_card")
            .clickable(onClick = onOpenDemo),
        color = StudioPanel,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, StudioBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = StudioCyanContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "内置示例 Demo · 已裁除墙面与夹子",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Filled.Verified,
                    contentDescription = "高保真示例",
                    tint = StudioLime,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Poster thumbnail frame
                Surface(
                    modifier = Modifier
                        .width(124.dp)
                        .aspectRatio(753f / 1100f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.5.dp, StudioCyan.copy(alpha = 0.6f))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.demo_cold_drink_poster),
                        contentDescription = "冷饮来袭示例海报内部预览",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "冷饮来袭海报\n分层矢量化示例",
                        style = MaterialTheme.typography.titleLarge,
                        color = StudioTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "已精准拆解背景波浪、虚线边框、LOGO、主副标题、两杯冷饮插画、装饰元素与二维码，实时生成标准 SVG 路径。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudioTextSecondary
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniBadge(text = "20 图块", tint = StudioCyan)
                        MiniBadge(text = "1:1 SVG", tint = StudioLime)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onOpenDemo,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("open_demo_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioCyan,
                    contentColor = StudioGraphite
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.Layers,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "打开示例工作台",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun PrimaryImportCta(onPickImage: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = StudioCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, StudioCyan.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = StudioLime,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "解析您自己的图片",
                    style = MaterialTheme.typography.titleMedium,
                    color = StudioTextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = "使用系统零权限照片选择器导入海报、插画或图标，自动调用 AI 识别语义图块，并在本地转换为高保真分层 SVG 文件。",
                style = MaterialTheme.typography.bodyMedium,
                color = StudioTextSecondary
            )
            OutlinedButton(
                onClick = onPickImage,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("pick_image_button"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, StudioCyan),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = StudioCyan,
                    containerColor = StudioCyanContainer.copy(alpha = 0.45f)
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.AddPhotoAlternate,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "从相册导入图片智能解析",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun WorkflowStepsSection() {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "矢量化引擎流程",
            style = MaterialTheme.typography.titleMedium,
            color = StudioTextPrimary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StepMiniCard(
                step = "01",
                title = "语义拆解",
                desc = "自动识别文字、插画、装饰与层级",
                icon = Icons.Filled.AutoAwesome,
                accent = StudioCyan,
                modifier = Modifier.weight(1f)
            )
            StepMiniCard(
                step = "02",
                title = "矢量描摹",
                desc = "像素级闭环轮廓与洞孔还原",
                icon = Icons.Filled.PrecisionManufacturing,
                accent = StudioTeal,
                modifier = Modifier.weight(1f)
            )
            StepMiniCard(
                step = "03",
                title = "标准导出",
                desc = "单独图块或合并分层 .svg 文件",
                icon = Icons.Outlined.Download,
                accent = StudioLime,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StepMiniCard(
    step: String,
    title: String,
    desc: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = StudioPanel,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, StudioBorder)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = step,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = StudioTextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = desc,
                style = MaterialTheme.typography.labelSmall,
                color = StudioTextSecondary
            )
        }
    }
}

@Composable
private fun RecentProjectRow(
    project: VectorProject,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = StudioPanel,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, StudioBorder)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                bitmap = project.renderedSvgBitmap.asImageBitmap(),
                contentDescription = project.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(StudioCard)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = StudioTextPrimary
                )
                Text(
                    text = "${project.layers.size} 个图块 · 相似度 ${String.format("%.1f", project.similarityPercent)}% · ${project.precision.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioTextSecondary
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "打开项目",
                tint = StudioCyan,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun MiniBadge(text: String, tint: Color) {
    Surface(
        color = tint.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
