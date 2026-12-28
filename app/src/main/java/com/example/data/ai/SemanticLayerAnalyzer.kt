package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.LayerCategory
import com.example.data.model.NormalizedRect
import com.example.data.model.SemanticLayerSpec
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.min
import kotlin.math.roundToInt

private const val TAG = "SemanticLayerAnalyzer"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class SemanticAnalysisResult(
    val suggestedTitle: String,
    val cropBounds: NormalizedRect?,
    val layers: List<SemanticLayerSpec>
)

class SemanticLayerAnalyzer {

    private val responseSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "简短中文项目标题，例如：夏日冷饮海报"),
            "layers" to Schema.array(
                description = "按从底到顶（zOrder 递增）排列的独立语义图块清单，至少包含1个背景层与所有主要前景元素",
                items = Schema.obj(
                    properties = mapOf(
                        "id" to Schema.string(description = "唯一英文 snake_case 图层 ID"),
                        "name" to Schema.string(description = "简短准确的中文语义图块名称"),
                        "category" to Schema.enumeration(
                            values = listOf(
                                "background",
                                "border",
                                "logo",
                                "title",
                                "subtitle",
                                "illustration",
                                "decoration",
                                "text",
                                "qr_code",
                                "other"
                            ),
                            description = "图块类别"
                        ),
                        "zOrder" to Schema.integer(description = "渲染层级顺序，0为最底层背景，数值越大越靠前"),
                        "left" to Schema.double(description = "边界框左边缘归一化坐标 0.0~1.0"),
                        "top" to Schema.double(description = "边界框上边缘归一化坐标 0.0~1.0"),
                        "right" to Schema.double(description = "边界框右边缘归一化坐标 0.0~1.0"),
                        "bottom" to Schema.double(description = "边界框下边缘归一化坐标 0.0~1.0"),
                        "dominantHex" to Schema.string(description = "该图块最具代表性的 HEX 颜色，如 #22D3EE"),
                        "description" to Schema.string(description = "一句简短的中文图块说明"),
                        "isBorderRing" to Schema.boolean(description = "仅当该图块是空心外边框/虚线框时为 true")
                    )
                )
            )
        )
    )

    private fun modelConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = this@SemanticLayerAnalyzer.responseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = modelConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = modelConfig(ThinkingLevel.MINIMAL)
        )
    }

    suspend fun analyzeImage(bitmap: Bitmap): SemanticAnalysisResult {
        val payloadBitmap = scaleForUpload(bitmap, maxSide = 1024)
        val promptText = """
            你是一位资深平面设计分层工程师。请仔细分析这张图片，把它拆解成尽可能清晰、完整、互不冗余的语义图块清单（用于后续本地像素级矢量描摹转 SVG）。
            要求：
            1. 必须包含 zOrder=0 的全画面背景图层（left=0, top=0, right=1, bottom=1）。
            2. 依次识别所有主要前景图块：外框/虚线框（设置 isBorderRing=true）、LOGO标志、主标题、副标题、主体插画/物品、装饰几何元素、说明文案、二维码等。
            3. 图块数量建议 8 到 20 个，名称简洁准确且使用简体中文。
            4. 边界框坐标使用相对整张图片宽高的归一化浮点值（0.0 到 1.0），务必尽量贴合元素实际位置，不要裁掉主体边缘。
            5. zOrder 从 0 开始递增，确保被遮挡的元素 zOrder 小于上层元素。
        """.trimIndent()

        val prompt = content {
            image(payloadBitmap)
            text(promptText)
        }

        val jsonText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("AI 返回了空的图块识别结果，请重试。")
        }

        return parseResult(jsonText)
    }

    private fun parseResult(rawJson: String): SemanticAnalysisResult {
        val json = JSONObject(rawJson)
        val title = json.optString("title", "智能解析矢量作品").ifBlank { "智能解析矢量作品" }
        val layersArray = json.getJSONArray("layers")

        val specs = ArrayList<SemanticLayerSpec>(layersArray.length())
        val usedIds = HashSet<String>()
        for (i in 0 until layersArray.length()) {
            val obj = layersArray.getJSONObject(i)
            val baseId = obj.optString("id", "layer_$i")
                .replace(Regex("[^a-zA-Z0-9_]"), "_")
                .ifBlank { "layer_$i" }
            val uniqueId = if (usedIds.add(baseId)) baseId else "${baseId}_$i"

            val bounds = NormalizedRect(
                left = obj.optDouble("left", 0.0).toFloat(),
                top = obj.optDouble("top", 0.0).toFloat(),
                right = obj.optDouble("right", 1.0).toFloat(),
                bottom = obj.optDouble("bottom", 1.0).toFloat()
            ).clamped()

            if (bounds.area() <= 0.0005f) continue

            val category = LayerCategory.fromRaw(obj.optString("category", "other"))
            val zOrder = obj.optInt("zOrder", i)
            val dominantHex = obj.optString("dominantHex", "#22D3EE")
                .let { if (it.startsWith("#") && (it.length == 7 || it.length == 4)) it else "#22D3EE" }

            specs.add(
                SemanticLayerSpec(
                    id = uniqueId,
                    name = obj.optString("name", "图块 ${i + 1}").ifBlank { "图块 ${i + 1}" },
                    category = category,
                    zOrder = zOrder,
                    bounds = bounds,
                    dominantHex = dominantHex,
                    description = obj.optString("description", ""),
                    isBorderRing = obj.optBoolean("isBorderRing", category == LayerCategory.BORDER)
                )
            )
        }

        if (specs.isEmpty()) {
            throw IllegalStateException("未能从图片中解析出有效图块。")
        }

        return SemanticAnalysisResult(
            suggestedTitle = title,
            cropBounds = null,
            layers = specs.sortedBy { it.zOrder }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun scaleForUpload(bitmap: Bitmap, maxSide: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = maxOf(w, h)
        if (longest <= maxSide) return bitmap
        val ratio = maxSide.toFloat() / longest.toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).roundToInt().coerceAtLeast(1),
            (h * ratio).roundToInt().coerceAtLeast(1),
            true
        )
    }
}
