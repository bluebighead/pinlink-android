package com.example.pinlink.export

import com.example.pinlink.data.Connection
import com.example.pinlink.data.DeviceDef
import com.example.pinlink.data.ModuleInstance
import com.example.pinlink.data.buildExportContent

object ExportFileBuilder {
    fun build(
        format: ExportFormat,
        core: DeviceDef,
        instances: List<ModuleInstance>,
        connections: List<Connection>,
        labeled: Boolean,
        generatedAt: String,
    ): ByteArray = when (format) {
        ExportFormat.TXT ->
            buildExportContent(connections, core, instances, labeled).toByteArray(Charsets.UTF_8)

        ExportFormat.MARKDOWN ->
            buildMarkdownExport(core, instances, connections, generatedAt).toByteArray(Charsets.UTF_8)

        ExportFormat.IMAGE ->
            WiringReportRenderer.renderPng(core, instances, connections, generatedAt)

        ExportFormat.PDF ->
            WiringReportRenderer.renderPdf(core, instances, connections, generatedAt)

        ExportFormat.WORD ->
            DocxExporter.build(core, instances, connections, generatedAt)
    }
}
