package com.example.pinlink

import com.example.pinlink.data.Connection
import com.example.pinlink.data.DeviceDef
import com.example.pinlink.data.DeviceKind
import com.example.pinlink.data.ModuleCategory
import com.example.pinlink.data.ModuleInstance
import com.example.pinlink.data.PinDef
import com.example.pinlink.data.PinType
import com.example.pinlink.export.DocxExporter
import com.example.pinlink.export.buildMarkdownExport
import com.example.pinlink.export.buildReportPreview
import com.example.pinlink.export.summarizeModules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Document
import org.xml.sax.InputSource
import java.io.ByteArrayInputStream
import java.io.StringReader
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

class ExportFormatsTest {
    private val coreDef = DeviceDef(
        id = "core-test",
        kind = DeviceKind.CORE,
        name = "Test Core",
        subtitle = "",
        badge = "CORE",
        pins = listOf(
            PinDef("3V3", "3V3", PinType.POWER),
            PinDef("GND", "GND", PinType.GROUND),
            PinDef("PA0", "PA0", PinType.SIGNAL),
            PinDef("PA1", "PA1", PinType.SIGNAL),
            PinDef("special", "A&B<C", PinType.SIGNAL),
        ),
    )

    private val sr04Def = DeviceDef(
        id = "mod-sr04",
        kind = DeviceKind.MODULE,
        name = "HC-SR04",
        subtitle = "",
        badge = "SR04",
        category = ModuleCategory.SENSOR,
        pins = listOf(
            PinDef("VCC", "VCC", PinType.POWER),
            PinDef("GND", "GND", PinType.GROUND),
            PinDef("TRIG", "TRIG", PinType.SIGNAL),
            PinDef("ECHO", "ECHO", PinType.SIGNAL),
        ),
    )

    private val singleInstance = listOf(ModuleInstance("mod-sr04#0", sr04Def, 0, 1))

    private val connections = listOf(
        Connection("3V3", "mod-sr04#0", "VCC", 0),
        Connection("PA0", "mod-sr04#0", "TRIG", 1),
        Connection("special", "mod-sr04#0", "ECHO", 2),
    )

    @Test
    fun markdown_containsSummaryAndConnectionTable() {
        val md = buildMarkdownExport(coreDef, singleInstance, connections, "2026-12-27 10:30")

        assertTrue(md.startsWith("# Test Core 接线表"))
        assertTrue(md.contains("> 由 PinLink 生成 · 2026-12-27 10:30"))
        assertTrue(md.contains("- **核心板**：Test Core"))
        assertTrue(md.contains("- **模块**：HC-SR04"))
        assertTrue(md.contains("- **连线数量**：3 根"))
        assertTrue(md.contains("| 序号 | 核心板引脚 | 模块 | 模块引脚 |"))
        assertTrue(md.contains("| 1 | 3V3 | HC-SR04 | VCC |"))
        assertTrue(md.contains("| 2 | PA0 | HC-SR04 | TRIG |"))
        assertTrue(md.contains("| 3 | A&B<C | HC-SR04 | ECHO |"))
    }

    @Test
    fun markdown_escapesTableSeparatorsAndHandlesDuplicateModules() {
        val coreWithPipe = coreDef.copy(pins = coreDef.pins + PinDef("pipe", "PA|2", PinType.SIGNAL))
        val sr04WithPipe = sr04Def.copy(name = "HC|SR04")
        val instances = listOf(
            ModuleInstance("mod-sr04#0", sr04WithPipe, 0, 2),
            ModuleInstance("mod-sr04#1", sr04WithPipe, 1, 2),
        )
        val wiring = listOf(
            Connection("pipe", "mod-sr04#0", "TRIG", 0),
            Connection("PA1", "mod-sr04#1", "ECHO", 1),
        )

        val md = buildMarkdownExport(coreWithPipe, instances, wiring, "2026-12-27 10:30")

        assertTrue(md.contains("- **模块**：HC\\|SR04 ×2"))
        assertTrue(md.contains("| 1 | PA\\|2 | HC\\|SR04 #1 | TRIG |"))
        assertTrue(md.contains("| 2 | PA1 | HC\\|SR04 #2 | ECHO |"))
        assertEquals("HC-SR04 ×2", summarizeModules(listOf(
            ModuleInstance("mod-sr04#0", sr04Def, 0, 2),
            ModuleInstance("mod-sr04#1", sr04Def, 1, 2),
        )))
    }

    @Test
    fun markdown_handlesNoConnections() {
        val md = buildMarkdownExport(coreDef, singleInstance, emptyList(), "2026-12-27 10:30")

        assertTrue(md.contains("- **连线数量**：0 根"))
        assertTrue(md.contains("暂无连线。"))
        assertTrue(!md.contains("| 序号 |"))
    }

    @Test
    fun reportPreview_listsConnectionsInOrder() {
        val preview = buildReportPreview(coreDef, singleInstance, connections, "2026-12-27 10:30")

        assertEquals(
            listOf(
                "Test Core 接线表",
                "生成时间：2026-12-27 10:30",
                "模块：HC-SR04",
                "连线数量：3 根",
                "",
                "1. 3V3 → HC-SR04 · VCC",
                "2. PA0 → HC-SR04 · TRIG",
                "3. A&B<C → HC-SR04 · ECHO",
            ),
            preview.lines(),
        )
    }

    @Test
    fun docx_isValidOpenXmlPackageWithEscapedTable() {
        val bytes = DocxExporter.build(coreDef, singleInstance, connections, "2026-12-27 10:30")
        val entries = unzip(bytes)

        assertEquals(
            setOf(
                "[Content_Types].xml",
                "_rels/.rels",
                "word/_rels/document.xml.rels",
                "word/styles.xml",
                "word/document.xml",
            ),
            entries.keys,
        )
        entries.forEach { (name, xml) -> parseXml(xml) }

        val documentXml = entries.getValue("word/document.xml")
        assertTrue(documentXml.contains("Test Core 接线表"))
        assertTrue(documentXml.contains("生成时间：2026-12-27 10:30"))
        assertTrue(documentXml.contains("核心板引脚"))
        assertTrue(documentXml.contains("模块引脚"))
        assertTrue(documentXml.contains("3V3"))
        assertTrue(documentXml.contains("A&amp;B&lt;C"))
        assertTrue(documentXml.contains("<w:tbl>"))
        assertTrue(documentXml.contains("<w:tblHeader/>"))
        assertTrue(documentXml.contains("w:type=\"dxa\""))
    }

    @Test
    fun docx_handlesNoConnections() {
        val bytes = DocxExporter.build(coreDef, singleInstance, emptyList(), "2026-12-27 10:30")
        val entries = unzip(bytes)
        val document = parseXml(entries.getValue("word/document.xml"))

        assertEquals("document", document.documentElement.localName)
        assertTrue(entries.getValue("word/document.xml").contains("暂无连线"))
        assertTrue(entries.getValue("word/document.xml").contains("0 根"))
    }

    private fun unzip(bytes: ByteArray): Map<String, String> {
        val entries = linkedMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                zip.closeEntry()
            }
        }
        return entries
    }

    private fun parseXml(xml: String): Document {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        return factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
    }
}
