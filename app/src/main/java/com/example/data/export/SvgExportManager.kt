package com.example.data.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException

object SvgExportManager {

    fun writeSvgToUri(context: Context, uri: Uri, svgContent: String) {
        val resolver = context.contentResolver
        val out = resolver.openOutputStream(uri)
            ?: throw IOException("无法打开目标文件输出流")
        out.use { stream ->
            stream.write(svgContent.toByteArray(Charsets.UTF_8))
            stream.flush()
        }
    }

    fun createShareIntent(context: Context, fileName: String, svgContent: String): Intent {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = sanitizeFileName(fileName)
        val outFile = File(exportDir, safeName)
        outFile.writeText(svgContent, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/svg+xml"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, safeName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(intent, "分享 SVG 矢量文件")
    }

    fun sanitizeFileName(raw: String): String {
        val cleaned = raw
            .replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
            .trim('_')
            .ifBlank { "vector_export" }
        return if (cleaned.endsWith(".svg", ignoreCase = true)) cleaned else "$cleaned.svg"
    }

    fun formatByteSize(text: String): String {
        val bytes = text.toByteArray(Charsets.UTF_8).size
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> String.format("%.1f KB", bytes / 1024.0)
            else -> String.format("%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }
}
