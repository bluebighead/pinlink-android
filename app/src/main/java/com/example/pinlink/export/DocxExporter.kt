package com.example.pinlink.export

import com.example.pinlink.data.Connection
import com.example.pinlink.data.DeviceDef
import com.example.pinlink.data.ModuleInstance
import com.example.pinlink.data.resolveConnections
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object DocxExporter {
    private const val CONTENT_W = 800
    private const val CONTENT_CORE = 2400
    private const val CONTENT_MODULE = 4026
    private const val CONTENT_PIN = 1800

    fun build(
        core: DeviceDef,
        instances: List<ModuleInstance>,
        connections: List<Connection>,
        generatedAt: String,
    ): ByteArray {
        val resolved = resolveConnections(connections, core, instances)
        val documentXml = buildDocumentXml(core, instances, resolved, generatedAt)
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.writeEntry("[Content_Types].xml", CONTENT_TYPES_XML)
            zip.writeEntry("_rels/.rels", ROOT_RELS_XML)
            zip.writeEntry("word/_rels/document.xml.rels", DOCUMENT_RELS_XML)
            zip.writeEntry("word/styles.xml", STYLES_XML)
            zip.writeEntry("word/document.xml", documentXml)
        }
        return out.toByteArray()
    }

    private fun ZipOutputStream.writeEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun buildDocumentXml(
        core: DeviceDef,
        instances: List<ModuleInstance>,
        resolved: List<com.example.pinlink.data.ResolvedConnection>,
        generatedAt: String,
    ): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>""")
        append(
            paragraph(
                run("${core.name} 接线表", bold = true, sizeHalfPoints = 44, color = "0B6B74"),
                spaceAfter = 80,
            ),
        )
        append(
            paragraph(
                run("PinLink · 生成时间：$generatedAt", sizeHalfPoints = 18, color = "50616D"),
                spaceAfter = 200,
            ),
        )
        append(paragraph(run("核心板：", bold = true, sizeHalfPoints = 21) + run(core.name, sizeHalfPoints = 21), spaceAfter = 80))
        append(paragraph(run("模块：", bold = true, sizeHalfPoints = 21) + run(summarizeModules(instances), sizeHalfPoints = 21), spaceAfter = 80))
        append(paragraph(run("连线数量：", bold = true, sizeHalfPoints = 21) + run("${resolved.size} 根", sizeHalfPoints = 21), spaceAfter = 240))
        append(paragraph(run("引脚连接", bold = true, sizeHalfPoints = 28, color = "15222C"), spaceAfter = 120))

        append("<w:tbl><w:tblPr>")
        append("""<w:tblW w:w="${CONTENT_W + CONTENT_CORE + CONTENT_MODULE + CONTENT_PIN}" w:type="dxa"/>""")
        append("<w:tblBorders>")
        listOf("top", "left", "bottom", "right", "insideH", "insideV").forEach { edge ->
            append("""<w:$edge w:val="single" w:sz="4" w:space="0" w:color="D2DDE4"/>""")
        }
        append("</w:tblBorders>")
        append("<w:tblCellMar>")
        append("""<w:top w:w="70" w:type="dxa"/><w:left w:w="110" w:type="dxa"/>""")
        append("""<w:bottom w:w="70" w:type="dxa"/><w:right w:w="110" w:type="dxa"/>""")
        append("</w:tblCellMar>")
        append("</w:tblPr>")
        append("<w:tblGrid>")
        listOf(CONTENT_W, CONTENT_CORE, CONTENT_MODULE, CONTENT_PIN).forEach { width ->
            append("""<w:gridCol w:w="$width"/>""")
        }
        append("</w:tblGrid>")

        append("<w:tr><w:trPr><w:tblHeader/></w:trPr>")
        append(tableCell("序号", CONTENT_W, bold = true, fill = "E6F6F7", align = "center", color = "0B4C53"))
        append(tableCell("核心板引脚", CONTENT_CORE, bold = true, fill = "E6F6F7", color = "0B4C53"))
        append(tableCell("模块", CONTENT_MODULE, bold = true, fill = "E6F6F7", color = "0B4C53"))
        append(tableCell("模块引脚", CONTENT_PIN, bold = true, fill = "E6F6F7", color = "0B4C53"))
        append("</w:tr>")

        if (resolved.isEmpty()) {
            append("<w:tr>")
            append(tableCell("—", CONTENT_W, align = "center", color = "50616D"))
            append(tableCell("暂无连线", CONTENT_CORE + CONTENT_MODULE + CONTENT_PIN, color = "50616D"))
            append("</w:tr>")
        } else {
            resolved.forEachIndexed { index, item ->
                val fill = if (index % 2 == 1) "F7F9FB" else null
                append("<w:tr>")
                append(
                    tableCell(
                        text = "${index + 1}",
                        width = CONTENT_W,
                        bold = true,
                        fill = fill,
                        align = "center",
                        color = wireColorHex(item.connection.colorIndex),
                    ),
                )
                append(tableCell(item.corePin.name, CONTENT_CORE, bold = true, fill = fill))
                append(tableCell(item.instance.shortName, CONTENT_MODULE, fill = fill))
                append(tableCell(item.modulePin.name, CONTENT_PIN, bold = true, fill = fill))
                append("</w:tr>")
            }
        }
        append("</w:tbl>")
        append(paragraph(run("由 PinLink 本地生成，引脚名称与连线可在 Word 中继续编辑。", sizeHalfPoints = 17, color = "8796A3"), spaceBefore = 200))
        append("""<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440" w:header="720" w:footer="720" w:gutter="0"/></w:sectPr>""")
        append("</w:body></w:document>")
    }

    private fun paragraph(
        runs: String,
        spaceBefore: Int? = null,
        spaceAfter: Int? = null,
    ): String {
        val pPr = buildString {
            if (spaceBefore != null || spaceAfter != null) {
                append("<w:spacing")
                if (spaceBefore != null) append(""" w:before="$spaceBefore"""")
                if (spaceAfter != null) append(""" w:after="$spaceAfter"""")
                append("/>")
            }
        }
        val pPrXml = if (pPr.isEmpty()) "" else "<w:pPr>$pPr</w:pPr>"
        return "<w:p>$pPrXml$runs</w:p>"
    }

    private fun run(
        text: String,
        bold: Boolean = false,
        sizeHalfPoints: Int? = null,
        color: String? = null,
    ): String {
        val rPr = buildString {
            if (bold) append("<w:b/><w:bCs/>")
            if (color != null) append("""<w:color w:val="$color"/>""")
            if (sizeHalfPoints != null) {
                append("""<w:sz w:val="$sizeHalfPoints"/><w:szCs w:val="$sizeHalfPoints"/>""")
            }
        }
        val rPrXml = if (rPr.isEmpty()) "" else "<w:rPr>$rPr</w:rPr>"
        return """<w:r>$rPrXml<w:t xml:space="preserve">${xmlEscape(text)}</w:t></w:r>"""
    }

    private fun tableCell(
        text: String,
        width: Int,
        bold: Boolean = false,
        fill: String? = null,
        align: String? = null,
        color: String? = null,
    ): String {
        val tcPr = buildString {
            append("""<w:tcW w:w="$width" w:type="dxa"/>""")
            if (fill != null) append("""<w:shd w:val="clear" w:color="auto" w:fill="$fill"/>""")
            append("""<w:vAlign w:val="center"/>""")
        }
        val jc = if (align != null) """<w:jc w:val="$align"/>""" else ""
        return "<w:tc><w:tcPr>$tcPr</w:tcPr>" +
            "<w:p><w:pPr><w:spacing w:before=\"20\" w:after=\"20\"/>$jc</w:pPr>" +
            run(text, bold = bold, sizeHalfPoints = 20, color = color) +
            "</w:p></w:tc>"
    }

    private fun xmlEscape(raw: String): String = buildString(raw.length + 16) {
        raw.forEach { ch ->
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> if (ch == '\n' || ch == '\r' || ch == '\t' || ch >= ' ') append(ch)
            }
        }
    }

    private const val CONTENT_TYPES_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""" +
            """<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""" +
            """<Default Extension="xml" ContentType="application/xml"/>""" +
            """<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>""" +
            """<Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>""" +
            """</Types>"""

    private const val ROOT_RELS_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>""" +
            """</Relationships>"""

    private const val DOCUMENT_RELS_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""" +
            """</Relationships>"""

    private const val STYLES_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">""" +
            """<w:docDefaults><w:rPrDefault><w:rPr>""" +
            """<w:rFonts w:ascii="Calibri" w:hAnsi="Calibri" w:eastAsia="Microsoft YaHei" w:cs="Calibri"/>""" +
            """<w:sz w:val="20"/><w:szCs w:val="20"/>""" +
            """</w:rPr></w:rPrDefault>""" +
            """<w:pPrDefault><w:pPr><w:spacing w:after="120"/></w:pPr></w:pPrDefault>""" +
            """</w:docDefaults>""" +
            """<w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/></w:style>""" +
            """</w:styles>"""
}
