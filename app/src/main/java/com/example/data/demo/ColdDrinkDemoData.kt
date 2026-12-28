package com.example.data.demo

import com.example.data.model.LayerCategory
import com.example.data.model.NormalizedRect
import com.example.data.model.SemanticLayerSpec

object ColdDrinkDemoData {
    const val DEMO_PROJECT_ID = "demo_cold_drink_poster"
    const val DEMO_TITLE = "冷饮来袭 · 海报内部"
    const val DEMO_SOURCE_LABEL = "内置海报示例（已自动裁除墙面与夹子）"

    /**
     * Precisely mapped semantic blocks for the cropped demo_cold_drink_poster.png (753x1100).
     * Overlapping backdrop teal is excluded from foreground drink glasses so hiding a drink
     * cleanly reveals the teal circle backdrop underneath.
     */
    fun getLayerSpecs(): List<SemanticLayerSpec> = listOf(
        SemanticLayerSpec(
            id = "bg_waves",
            name = "背景波浪底色",
            category = LayerCategory.BACKGROUND,
            zOrder = 0,
            bounds = NormalizedRect(0f, 0f, 1f, 1f),
            dominantHex = "#036AB5",
            description = "深蓝色海报主背景与暗波浪曲线底纹"
        ),
        SemanticLayerSpec(
            id = "border_frame",
            name = "双层虚线装饰边框",
            category = LayerCategory.BORDER,
            zOrder = 1,
            bounds = NormalizedRect(0.015f, 0.012f, 0.985f, 0.986f),
            dominantHex = "#FFFFFF",
            description = "外圈白色实线细框与内圈等距圆点虚线框",
            isBorderRing = true
        ),
        SemanticLayerSpec(
            id = "top_left_triangle",
            name = "左上青色三角装饰",
            category = LayerCategory.DECORATION,
            zOrder = 2,
            bounds = NormalizedRect(0.194f, 0.070f, 0.285f, 0.132f),
            dominantHex = "#14B8A6",
            description = "左上角几何三角形点缀"
        ),
        SemanticLayerSpec(
            id = "top_right_bars",
            name = "右上胶囊波纹装饰",
            category = LayerCategory.DECORATION,
            zOrder = 3,
            bounds = NormalizedRect(0.696f, 0.070f, 0.818f, 0.140f),
            dominantHex = "#14B8A6",
            description = "右上角三段圆角胶囊装饰条"
        ),
        SemanticLayerSpec(
            id = "brand_logo",
            name = "顶部黄色 LOGO 标识",
            category = LayerCategory.LOGO,
            zOrder = 4,
            bounds = NormalizedRect(0.348f, 0.062f, 0.635f, 0.124f),
            dominantHex = "#EAB308",
            description = "顶部金色弧线 LOGO 与说明小字"
        ),
        SemanticLayerSpec(
            id = "hero_title",
            name = "主标题「冷饮来袭」",
            category = LayerCategory.TITLE,
            zOrder = 5,
            bounds = NormalizedRect(0.090f, 0.148f, 0.895f, 0.288f),
            dominantHex = "#F8FAFC",
            description = "斜体白色立体阴影艺术字主标题"
        ),
        SemanticLayerSpec(
            id = "hero_subtitle",
            name = "副标题「炎炎夏日 一丝清凉」",
            category = LayerCategory.SUBTITLE,
            zOrder = 6,
            bounds = NormalizedRect(0.486f, 0.286f, 0.885f, 0.328f),
            dominantHex = "#D9F99D",
            description = "金黄与青色搭配的夏日副标题"
        ),
        SemanticLayerSpec(
            id = "teal_circle_backdrop",
            name = "青绿色圆形主衬底",
            category = LayerCategory.BACKGROUND,
            zOrder = 7,
            bounds = NormalizedRect(0.138f, 0.334f, 0.878f, 0.775f),
            dominantHex = "#08ACA8",
            description = "中央主体插画后的青绿色圆形与溅射色带"
        ),
        SemanticLayerSpec(
            id = "left_lime_droplets",
            name = "左侧青柠液滴装饰",
            category = LayerCategory.DECORATION,
            zOrder = 8,
            bounds = NormalizedRect(0.072f, 0.312f, 0.218f, 0.386f),
            dominantHex = "#A3C639",
            description = "左上方散落的青柠绿圆点液滴"
        ),
        SemanticLayerSpec(
            id = "left_teal_dot",
            name = "左侧青色圆点",
            category = LayerCategory.DECORATION,
            zOrder = 9,
            bounds = NormalizedRect(0.085f, 0.518f, 0.160f, 0.572f),
            dominantHex = "#08ACA8",
            description = "绿杯左侧浮动青色圆点"
        ),
        SemanticLayerSpec(
            id = "right_teal_triangle",
            name = "右侧青色三角装饰",
            category = LayerCategory.DECORATION,
            zOrder = 10,
            bounds = NormalizedRect(0.770f, 0.320f, 0.862f, 0.384f),
            dominantHex = "#14B8A6",
            description = "副标题下方三角形几何装饰"
        ),
        SemanticLayerSpec(
            id = "right_red_droplets",
            name = "右侧红色溅滴装饰",
            category = LayerCategory.DECORATION,
            zOrder = 11,
            bounds = NormalizedRect(0.876f, 0.450f, 0.946f, 0.526f),
            dominantHex = "#E95A42",
            description = "红杯右上方溅出的两颗红色水滴"
        ),
        SemanticLayerSpec(
            id = "green_lime_slice_top",
            name = "顶部青柠切片插画",
            category = LayerCategory.ILLUSTRATION,
            zOrder = 12,
            bounds = NormalizedRect(0.288f, 0.318f, 0.506f, 0.464f),
            dominantHex = "#9EC436",
            description = "绿杯杯口处的完整青柠切片"
        ),
        SemanticLayerSpec(
            id = "green_mojito_glass",
            name = "绿色青柠冰饮高脚杯",
            category = LayerCategory.ILLUSTRATION,
            zOrder = 13,
            bounds = NormalizedRect(0.122f, 0.362f, 0.498f, 0.818f),
            dominantHex = "#98C136",
            description = "含冰块、柠檬片、樱桃与薄荷叶的青柠冷饮杯",
            excludeHexHints = listOf("#08ACA8", "#07A4A3", "#0CA6A6")
        ),
        SemanticLayerSpec(
            id = "red_martini_glass",
            name = "红色马天尼鸡尾酒杯",
            category = LayerCategory.ILLUSTRATION,
            zOrder = 14,
            bounds = NormalizedRect(0.432f, 0.405f, 0.892f, 0.835f),
            dominantHex = "#E95A42",
            description = "含樱桃、冰块与红色浪花的三角高脚酒杯",
            excludeHexHints = listOf("#08ACA8", "#07A4A3", "#0CA6A6")
        ),
        SemanticLayerSpec(
            id = "bottom_left_decor",
            name = "左下胶囊与三角装饰",
            category = LayerCategory.DECORATION,
            zOrder = 15,
            bounds = NormalizedRect(0.126f, 0.756f, 0.295f, 0.955f),
            dominantHex = "#14B8A6",
            description = "左下方三条胶囊装饰与青色小三角"
        ),
        SemanticLayerSpec(
            id = "bottom_right_decor",
            name = "右下圆点与三角装饰",
            category = LayerCategory.DECORATION,
            zOrder = 16,
            bounds = NormalizedRect(0.668f, 0.746f, 0.816f, 0.862f),
            dominantHex = "#14B8A6",
            description = "右下方装饰圆点与三角形元素"
        ),
        SemanticLayerSpec(
            id = "bottom_headline",
            name = "底部口号「新鲜美味 冰爽健康」",
            category = LayerCategory.TITLE,
            zOrder = 17,
            bounds = NormalizedRect(0.318f, 0.842f, 0.676f, 0.880f),
            dominantHex = "#FFFFFF",
            description = "海报底部白色加粗宣传口号"
        ),
        SemanticLayerSpec(
            id = "bottom_promo_copy",
            name = "底部活动规则与文案",
            category = LayerCategory.TEXT,
            zOrder = 18,
            bounds = NormalizedRect(0.282f, 0.880f, 0.718f, 0.946f),
            dominantHex = "#CBD5E1",
            description = "横线分隔的赠礼提示及细小活动说明文字"
        ),
        SemanticLayerSpec(
            id = "qr_code_badge",
            name = "右下角二维码与手机图标",
            category = LayerCategory.QR_CODE,
            zOrder = 19,
            bounds = NormalizedRect(0.798f, 0.903f, 0.948f, 0.970f),
            dominantHex = "#0F172A",
            description = "扫码关注白色底框手机图标与黑白二维码",
            keepAllColorsInBounds = true
        )
    )
}
