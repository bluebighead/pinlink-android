package com.example.pinlink.export

import com.example.pinlink.data.Connection
import com.example.pinlink.data.DeviceDef
import com.example.pinlink.data.ModuleInstance
import com.example.pinlink.data.resolveConnections

enum class ExportFormat(
    val label: String,
    val extension: String,
    val mimeType: String,
    val hint: String,
    val saveLabel: String,
    val canCopy: Boolean,
) {
    TXT(
        label = "TXT",
        extension = "txt",
        mimeType = "text/plain",
        hint = "纯文本接线表，每行一根连线，适合粘贴到代码或串口工具。",
        saveLabel = "保存为 TXT",
        canCopy = true,
    ),
    MARKDOWN(
        label = "MD",
        extension = "md",
        mimeType = "text/markdown",
        hint = "Markdown 文档，包含标题、模块清单与引脚连接表。",
        saveLabel = "保存为 MD",
        canCopy = true,
    ),
    IMAGE(
        label = "图片",
        extension = "png",
        mimeType = "image/png",
        hint = "PNG 接线图，包含核心板、模块与连接清单，适合分享或打印。",
        saveLabel = "保存为 PNG 图片",
        canCopy = false,
    ),
    PDF(
        label = "PDF",
        extension = "pdf",
        mimeType = "application/pdf",
        hint = "A4 版式 PDF 接线表，连线较多时自动分页，适合打印归档。",
        saveLabel = "保存为 PDF",
        canCopy = false,
    ),
    WORD(
        label = "Word",
        extension = "docx",
        mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        hint = "Word 文档（.docx），含标题与可编辑的引脚连接表格。",
        saveLabel = "保存为 Word",
        canCopy = false,
    ),
}

val WIRE_COLOR_HEX: List<String> = listOf(
    "0EA5E9", "F97316", "8B5CF6", "10B981", "E11D48", "D97706", "3B82F6", "DB2777",
)

val WIRE_COLOR_ARGB: IntArray = intArrayOf(
    0xFF0EA5E9.toInt(), 0xFFF97316.toInt(), 0xFF8B5CF6.toInt(), 0xFF10B981.toInt(),
    0xFFE11D48.toInt(), 0xFFD97706.toInt(), 0xFF3B82F6.toInt(), 0xFFDB2777.toInt(),
)

fun wireColorHex(index: Int): String = WIRE_COLOR_HEX[Math.floorMod(index, WIRE_COLOR_HEX.size)]

fun wireColorArgb(index: Int): Int = WIRE_COLOR_ARGB[Math.floorMod(index, WIRE_COLOR_ARGB.size)]

fun summarizeModuleEntries(instances: List<ModuleInstance>): List<String> =
    instances.groupBy { it.def.name }.entries.map { (name, list) ->
        if (list.size > 1) "$name ×${list.size}" else name
    }

fun summarizeModules(instances: List<ModuleInstance>): String {
    if (instances.isEmpty()) return "无"
    return summarizeModuleEntries(instances).joinToString("、")
}

private fun mdEscape(raw: String): String = raw
    .replace("\\", "\\\\")
    .replace("|", "\\|")
    .replace("\r\n", " ")
    .replace('\n', ' ')
    .replace('\r', ' ')

fun buildMarkdownExport(
    core: DeviceDef,
    instances: List<ModuleInstance>,
    connections: List<Connection>,
    generatedAt: String,
): String {
    val resolved = resolveConnections(connections, core, instances)
    return buildString {
        appendLine("# ${mdEscape(core.name)} 接线表")
        appendLine()
        appendLine("> 由 PinLink 生成 · $generatedAt")
        appendLine()
        appendLine("- **核心板**：${mdEscape(core.name)}")
        appendLine("- **模块**：${mdEscape(summarizeModules(instances))}")
        appendLine("- **连线数量**：${resolved.size} 根")
        appendLine()
        if (resolved.isEmpty()) {
            appendLine("暂无连线。")
            return@buildString
        }
        appendLine("## 引脚连接")
        appendLine()
        appendLine("| 序号 | 核心板引脚 | 模块 | 模块引脚 |")
        appendLine("| ---: | --- | --- | --- |")
        resolved.forEachIndexed { index, item ->
            appendLine(
                "| ${index + 1} | ${mdEscape(item.corePin.name)} | " +
                    "${mdEscape(item.instance.shortName)} | ${mdEscape(item.modulePin.name)} |",
            )
        }
    }
}

fun buildReportPreview(
    core: DeviceDef,
    instances: List<ModuleInstance>,
    connections: List<Connection>,
    generatedAt: String,
): String {
    val resolved = resolveConnections(connections, core, instances)
    return buildString {
        appendLine("${core.name} 接线表")
        appendLine("生成时间：$generatedAt")
        appendLine("模块：${summarizeModules(instances)}")
        appendLine("连线数量：${resolved.size} 根")
        appendLine()
        if (resolved.isEmpty()) {
            appendLine("暂无连线。")
        } else {
            resolved.forEachIndexed { index, item ->
                appendLine("${index + 1}. ${item.corePin.name} → ${item.instance.shortName} · ${item.modulePin.name}")
            }
        }
    }.trimEnd()
}
