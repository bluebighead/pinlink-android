package com.example.pinlink.export

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import com.example.pinlink.data.Connection
import com.example.pinlink.data.DeviceDef
import com.example.pinlink.data.ModuleInstance
import com.example.pinlink.data.ResolvedConnection
import com.example.pinlink.data.resolveConnections
import java.io.ByteArrayOutputStream
import kotlin.math.ceil

private const val PNG_WIDTH = 1240
private const val PNG_TOP_MARGIN = 48f
private const val PNG_CARD_LEFT = 48f
private const val PNG_CARD_WIDTH = 1144f
private const val PNG_CONTENT_LEFT = 96f
private const val PNG_CONTENT_WIDTH = 1048f
private const val PNG_ROW_HEIGHT = 78f
private const val PNG_ROW_GAP = 10f

private const val PDF_PAGE_WIDTH = 595
private const val PDF_PAGE_HEIGHT = 842
private const val PDF_LEFT = 40f
private const val PDF_CONTENT_W = 515f
private const val PDF_BANNER_TOP = 40f
private const val PDF_CONTENT_BOTTOM = 796f
private const val PDF_ROW_H = 27f
private const val PDF_TABLE_HEADER_H = 24f
private const val PDF_CONT_TITLE_TOP = 40f
private const val PDF_CONT_TABLE_TOP = 74f
private const val PDF_CONT_ROWS_TOP = 98f
private const val PDF_COL_CORE_X = 36f
private const val PDF_COL_CORE_W = 112f
private const val PDF_COL_MODULE_X = 148f
private const val PDF_COL_MODULE_W = 244f
private const val PDF_COL_PIN_X = 392f
private const val PDF_COL_PIN_W = 123f

private const val PAGE_BG = 0xFFF3F6F8.toInt()
private const val CARD_BG = 0xFFFFFFFF.toInt()
private const val CARD_BORDER = 0xFFD2DDE4.toInt()
private const val HEADER_START = 0xFF182C4C.toInt()
private const val HEADER_END = 0xFF0E1B31.toInt()
private const val HEADER_MUTED = 0xFF9FB3C8.toInt()
private const val BRAND_ACCENT = 0xFF0B6B74.toInt()
private const val TEXT_PRIMARY = 0xFF15222C.toInt()
private const val TEXT_SECONDARY = 0xFF50616D.toInt()
private const val TEXT_MUTED = 0xFF8796A3.toInt()
private const val ROW_ALT = 0xFFF7F9FB.toInt()
private const val ROW_BORDER = 0xFFE1E9EE.toInt()
private const val CHIP_BG = 0xFFE6F6F7.toInt()
private const val CHIP_BORDER = 0xFFB9E1E4.toInt()
private const val CHIP_TEXT = 0xFF0B4C53.toInt()
private const val TABLE_HEADER_BG = 0xFF0F1B2D.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()

object WiringReportRenderer {
    fun renderBitmap(
        core: DeviceDef,
        instances: List<ModuleInstance>,
        connections: List<Connection>,
        generatedAt: String,
    ): Bitmap = PngReportPainter(core, instances, resolveConnections(connections, core, instances), generatedAt).render()

    fun renderPng(
        core: DeviceDef,
        instances: List<ModuleInstance>,
        connections: List<Connection>,
        generatedAt: String,
    ): ByteArray {
        val bitmap = renderBitmap(core, instances, connections, generatedAt)
        return try {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.toByteArray()
        } finally {
            bitmap.recycle()
        }
    }

    fun renderPdf(
        core: DeviceDef,
        instances: List<ModuleInstance>,
        connections: List<Connection>,
        generatedAt: String,
    ): ByteArray = PdfReportPainter(
        core,
        instances,
        resolveConnections(connections, core, instances),
        generatedAt,
    ).render()
}

private class PngReportPainter(
    private val core: DeviceDef,
    private val instances: List<ModuleInstance>,
    private val resolved: List<ResolvedConnection>,
    private val generatedAt: String,
) {
    private val titlePaint = textPaint(44f, WHITE, bold = true)
    private val subtitlePaint = textPaint(24f, HEADER_MUTED)
    private val moduleLabelPaint = textPaint(26f, TEXT_PRIMARY, bold = true)
    private val chipPaint = textPaint(24f, CHIP_TEXT)
    private val sectionPaint = textPaint(32f, TEXT_PRIMARY, bold = true)
    private val tableHeaderPaint = textPaint(22f, TEXT_SECONDARY, bold = true)
    private val indexPaint = textPaint(24f, TEXT_MUTED, bold = true)
    private val corePaint = textPaint(28f, TEXT_PRIMARY, bold = true)
    private val modulePaint = textPaint(24f, TEXT_SECONDARY)
    private val arrowPaint = textPaint(24f, TEXT_SECONDARY, bold = true)
    private val pinPaint = textPaint(28f, TEXT_PRIMARY, bold = true)
    private val footerPaint = textPaint(20f, TEXT_MUTED)

    private val colCoreX = PNG_CONTENT_LEFT + 92f
    private val colModuleX = PNG_CONTENT_LEFT + 348f
    private val colPinX = PNG_CONTENT_LEFT + 812f

    fun render(): Bitmap {
        val titleLines = wrapText("${core.name} 接线表", titlePaint, PNG_CONTENT_WIDTH, 2)
        val brandTop = PNG_TOP_MARGIN + 40f
        val badgeSize = 54f
        val titleTop = brandTop + badgeSize + 26f
        val subtitleTop = titleTop + titleLines.size * 60f + 6f
        val bannerHeight = (subtitleTop + 34f + 36f) - PNG_TOP_MARGIN

        val chipRows = layoutChipRows(moduleChipLabels(instances), chipPaint, PNG_CONTENT_WIDTH, 18f)
        val modulesLabelTop = PNG_TOP_MARGIN + bannerHeight + 36f
        val chipsTop = modulesLabelTop + 50f
        val chipsHeight = if (chipRows.isEmpty()) {
            0f
        } else {
            chipRows.size * 50f + (chipRows.size - 1) * 12f
        }
        val sectionTop = chipsTop + chipsHeight + 38f
        val tableHeaderTop = sectionTop + 44f + 14f
        val rowsTop = tableHeaderTop + 40f + 8f
        val rowCount = maxOf(1, resolved.size)
        val rowsHeight = rowCount * PNG_ROW_HEIGHT + (rowCount - 1) * PNG_ROW_GAP
        val footerDividerY = rowsTop + rowsHeight + 34f
        val footerTop = footerDividerY + 1.5f + 16f
        val cardBottom = footerTop + 28f + 42f
        val bitmapHeight = ceil(cardBottom + PNG_TOP_MARGIN).toInt()

        val bitmap = Bitmap.createBitmap(PNG_WIDTH, bitmapHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(PAGE_BG)
        drawCard(canvas, cardBottom, bannerHeight)
        drawBanner(canvas, titleLines, brandTop, badgeSize, titleTop, subtitleTop)
        drawModules(canvas, chipRows, modulesLabelTop, chipsTop)
        drawTable(canvas, sectionTop, tableHeaderTop, rowsTop)
        drawFooter(canvas, footerDividerY, footerTop)
        return bitmap
    }

    private fun drawCard(canvas: Canvas, cardBottom: Float, bannerHeight: Float) {
        val cardRect = RectF(PNG_CARD_LEFT, PNG_TOP_MARGIN, PNG_CARD_LEFT + PNG_CARD_WIDTH, cardBottom)
        canvas.drawRoundRect(cardRect, 36f, 36f, fillPaint(CARD_BG))
        canvas.save()
        val clipPath = Path().apply { addRoundRect(cardRect, 36f, 36f, Path.Direction.CW) }
        canvas.clipPath(clipPath)
        val bannerRect = RectF(
            PNG_CARD_LEFT,
            PNG_TOP_MARGIN,
            PNG_CARD_LEFT + PNG_CARD_WIDTH,
            PNG_TOP_MARGIN + bannerHeight,
        )
        val bannerPaint = fillPaint(HEADER_START).apply {
            shader = LinearGradient(
                0f,
                PNG_TOP_MARGIN,
                0f,
                PNG_TOP_MARGIN + bannerHeight,
                HEADER_START,
                HEADER_END,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(bannerRect, bannerPaint)
        canvas.restore()
        canvas.drawRoundRect(cardRect, 36f, 36f, strokePaint(CARD_BORDER, 2f))
    }

    private fun drawBanner(
        canvas: Canvas,
        titleLines: List<String>,
        brandTop: Float,
        badgeSize: Float,
        titleTop: Float,
        subtitleTop: Float,
    ) {
        val left = PNG_CARD_LEFT + 48f
        canvas.drawRoundRect(
            RectF(left, brandTop, left + badgeSize, brandTop + badgeSize),
            16f,
            16f,
            fillPaint(BRAND_ACCENT),
        )
        val badgeTextPaint = textPaint(28f, WHITE, bold = true).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText("连", left + badgeSize / 2f, baselineCentered(brandTop + badgeSize / 2f, badgeTextPaint), badgeTextPaint)
        val brandLabelPaint = textPaint(24f, HEADER_MUTED)
        canvas.drawText(
            "PinLink · 核心板接线导出",
            left + badgeSize + 18f,
            baselineCentered(brandTop + badgeSize / 2f, brandLabelPaint),
            brandLabelPaint,
        )
        titleLines.forEachIndexed { index, line ->
            canvas.drawText(line, left, baselineInBox(titleTop + index * 60f, 60f, titlePaint), titlePaint)
        }
        val subtitle = ellipsize(
            "生成时间 $generatedAt · ${instances.size} 个模块 · ${resolved.size} 根连线",
            subtitlePaint,
            PNG_CONTENT_WIDTH,
        )
        canvas.drawText(subtitle, left, baselineInBox(subtitleTop, 34f, subtitlePaint), subtitlePaint)
    }

    private fun drawModules(canvas: Canvas, chipRows: List<List<ChipItem>>, labelTop: Float, chipsTop: Float) {
        canvas.drawText("使用模块", PNG_CONTENT_LEFT, baselineInBox(labelTop, 36f, moduleLabelPaint), moduleLabelPaint)
        chipRows.forEachIndexed { rowIndex, row ->
            val rowTop = chipsTop + rowIndex * 62f
            var x = PNG_CONTENT_LEFT
            row.forEach { chip ->
                val rect = RectF(x, rowTop, x + chip.width, rowTop + 50f)
                canvas.drawRoundRect(rect, 16f, 16f, fillPaint(CHIP_BG))
                canvas.drawRoundRect(rect, 16f, 16f, strokePaint(CHIP_BORDER, 1.5f))
                canvas.drawText(chip.text, x + 18f, baselineInBox(rowTop, 50f, chipPaint), chipPaint)
                x += chip.width + 12f
            }
        }
    }

    private fun drawTable(canvas: Canvas, sectionTop: Float, headerTop: Float, rowsTop: Float) {
        canvas.drawText(
            "引脚连接（${resolved.size} 根）",
            PNG_CONTENT_LEFT,
            baselineInBox(sectionTop, 44f, sectionPaint),
            sectionPaint,
        )
        canvas.drawText("#", PNG_CONTENT_LEFT + 36f, baselineInBox(headerTop, 40f, tableHeaderPaint), tableHeaderPaint)
        canvas.drawText("核心板引脚", colCoreX, baselineInBox(headerTop, 40f, tableHeaderPaint), tableHeaderPaint)
        canvas.drawText("模块", colModuleX, baselineInBox(headerTop, 40f, tableHeaderPaint), tableHeaderPaint)
        canvas.drawText("模块引脚", colPinX, baselineInBox(headerTop, 40f, tableHeaderPaint), tableHeaderPaint)
        canvas.drawRect(
            PNG_CONTENT_LEFT,
            headerTop + 40f,
            PNG_CONTENT_LEFT + PNG_CONTENT_WIDTH,
            headerTop + 41.5f,
            fillPaint(ROW_BORDER),
        )

        if (resolved.isEmpty()) {
            val rowTop = rowsTop
            val rect = RectF(PNG_CONTENT_LEFT, rowTop, PNG_CONTENT_LEFT + PNG_CONTENT_WIDTH, rowTop + PNG_ROW_HEIGHT)
            canvas.drawRoundRect(rect, 16f, 16f, fillPaint(CARD_BG))
            canvas.drawRoundRect(rect, 16f, 16f, strokePaint(ROW_BORDER, 1.5f))
            canvas.drawText(
                "暂无连线",
                PNG_CONTENT_LEFT + 28f,
                baselineInBox(rowTop, PNG_ROW_HEIGHT, modulePaint),
                modulePaint,
            )
            return
        }

        resolved.forEachIndexed { index, item ->
            val rowTop = rowsTop + index * (PNG_ROW_HEIGHT + PNG_ROW_GAP)
            val rect = RectF(PNG_CONTENT_LEFT, rowTop, PNG_CONTENT_LEFT + PNG_CONTENT_WIDTH, rowTop + PNG_ROW_HEIGHT)
            canvas.drawRoundRect(rect, 16f, 16f, fillPaint(if (index % 2 == 1) ROW_ALT else CARD_BG))
            canvas.drawRoundRect(rect, 16f, 16f, strokePaint(ROW_BORDER, 1.5f))
            val color = wireColorArgb(item.connection.colorIndex)
            canvas.drawRoundRect(
                RectF(PNG_CONTENT_LEFT + 12f, rowTop + 16f, PNG_CONTENT_LEFT + 20f, rowTop + PNG_ROW_HEIGHT - 16f),
                4f,
                4f,
                fillPaint(color),
            )
            val centerY = rowTop + PNG_ROW_HEIGHT / 2f
            canvas.drawText("${index + 1}", PNG_CONTENT_LEFT + 36f, baselineCentered(centerY, indexPaint), indexPaint)
            val coreText = ellipsize(item.corePin.name, corePaint, 236f)
            canvas.drawText(coreText, colCoreX, baselineCentered(centerY, corePaint), corePaint)
            arrowPaint.color = color
            canvas.drawText("→", colModuleX, baselineCentered(centerY, arrowPaint), arrowPaint)
            val arrowWidth = arrowPaint.measureText("→")
            val moduleText = ellipsize(item.instance.shortName, modulePaint, 448f - arrowWidth - 8f)
            canvas.drawText(
                moduleText,
                colModuleX + arrowWidth + 8f,
                baselineCentered(centerY, modulePaint),
                modulePaint,
            )
            val pinText = ellipsize(item.modulePin.name, pinPaint, 220f)
            canvas.drawText(pinText, colPinX, baselineCentered(centerY, pinPaint), pinPaint)
        }
    }

    private fun drawFooter(canvas: Canvas, dividerY: Float, footerTop: Float) {
        canvas.drawRect(
            PNG_CONTENT_LEFT,
            dividerY,
            PNG_CONTENT_LEFT + PNG_CONTENT_WIDTH,
            dividerY + 1.5f,
            fillPaint(ROW_BORDER),
        )
        val baseline = baselineInBox(footerTop, 28f, footerPaint)
        canvas.drawText("PinLink 本地生成 · $generatedAt", PNG_CONTENT_LEFT, baseline, footerPaint)
        val rightText = "共 ${resolved.size} 根连线"
        val rightWidth = footerPaint.measureText(rightText)
        canvas.drawText(rightText, PNG_CONTENT_LEFT + PNG_CONTENT_WIDTH - rightWidth, baseline, footerPaint)
    }
}

private class PdfReportPainter(
    private val core: DeviceDef,
    private val instances: List<ModuleInstance>,
    private val resolved: List<ResolvedConnection>,
    private val generatedAt: String,
) {
    private val brandLabelPaint = textPaint(9f, HEADER_MUTED)
    private val badgeTextPaint = textPaint(11f, WHITE, bold = true).apply { textAlign = Paint.Align.CENTER }
    private val titlePaint = textPaint(24f, WHITE, bold = true)
    private val subtitlePaint = textPaint(8.5f, HEADER_MUTED)
    private val moduleLabelPaint = textPaint(10f, TEXT_PRIMARY, bold = true)
    private val moduleValuePaint = textPaint(9.5f, TEXT_SECONDARY)
    private val sectionPaint = textPaint(12f, TEXT_PRIMARY, bold = true)
    private val tableHeaderPaint = textPaint(8.5f, WHITE, bold = true)
    private val headerCenterPaint = textPaint(8.5f, WHITE, bold = true).apply { textAlign = Paint.Align.CENTER }
    private val indexPaint = textPaint(8.5f, TEXT_MUTED, bold = true).apply { textAlign = Paint.Align.CENTER }
    private val coreCellPaint = textPaint(9.5f, TEXT_PRIMARY, bold = true)
    private val moduleCellPaint = textPaint(8.5f, TEXT_SECONDARY)
    private val arrowCellPaint = textPaint(9.5f, TEXT_SECONDARY, bold = true)
    private val pinCellPaint = textPaint(9.5f, TEXT_PRIMARY, bold = true)
    private val continuationTitlePaint = textPaint(12f, TEXT_PRIMARY, bold = true)
    private val rightMetaPaint = textPaint(8.5f, TEXT_MUTED)
    private val footerPaint = textPaint(7.5f, TEXT_MUTED)

    private val titleLines = wrapText("${core.name} 接线表", titlePaint, PDF_CONTENT_W - 40f, 2)
    private val brandTop = PDF_BANNER_TOP + 18f
    private val titleTop = brandTop + 26f + 12f
    private val subtitleTop = titleTop + titleLines.size * 30f + 2f
    private val bannerHeight = (subtitleTop + 15f + 18f) - PDF_BANNER_TOP
    private val modulesTop = PDF_BANNER_TOP + bannerHeight + 18f
    private val moduleLines = wrapText("模块：${summarizeModules(instances)}", moduleValuePaint, PDF_CONTENT_W, 3)
    private val moduleTextTop = modulesTop + 16f + 4f
    private val sectionTop = moduleTextTop + moduleLines.size * 15f + 14f
    private val tableHeaderTop = sectionTop + 20f + 8f
    private val firstRowsTop = tableHeaderTop + PDF_TABLE_HEADER_H

    fun render(): ByteArray {
        val firstCapacity = ((PDF_CONTENT_BOTTOM - firstRowsTop) / PDF_ROW_H).toInt().coerceAtLeast(1)
        val restCapacity = ((PDF_CONTENT_BOTTOM - PDF_CONT_ROWS_TOP) / PDF_ROW_H).toInt().coerceAtLeast(1)
        val indexed = resolved.mapIndexed { index, item -> IndexedValue(index, item) }
        val firstRows = indexed.take(firstCapacity)
        val restRows = indexed.drop(firstCapacity)
        val pages = mutableListOf<List<IndexedValue<ResolvedConnection>>>()
        pages += firstRows
        var offset = 0
        while (offset < restRows.size) {
            val end = minOf(offset + restCapacity, restRows.size)
            pages += restRows.subList(offset, end)
            offset = end
        }

        val document = PdfDocument()
        try {
            pages.forEachIndexed { pageIndex, rows ->
                val pageInfo = PdfDocument.PageInfo.Builder(
                    PDF_PAGE_WIDTH,
                    PDF_PAGE_HEIGHT,
                    pageIndex + 1,
                ).create()
                val page = document.startPage(pageInfo)
                page.canvas.drawColor(Color.WHITE)
                if (pageIndex == 0) {
                    drawFirstPage(page.canvas, rows)
                } else {
                    drawContinuationPage(page.canvas, rows)
                }
                drawFooter(page.canvas, pageIndex + 1, pages.size)
                document.finishPage(page)
            }
            val out = ByteArrayOutputStream()
            document.writeTo(out)
            return out.toByteArray()
        } finally {
            document.close()
        }
    }

    private fun drawFirstPage(canvas: Canvas, rows: List<IndexedValue<ResolvedConnection>>) {
        val bannerPaint = fillPaint(HEADER_START).apply {
            shader = LinearGradient(
                0f,
                PDF_BANNER_TOP,
                0f,
                PDF_BANNER_TOP + bannerHeight,
                HEADER_START,
                HEADER_END,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(
            RectF(PDF_LEFT, PDF_BANNER_TOP, PDF_LEFT + PDF_CONTENT_W, PDF_BANNER_TOP + bannerHeight),
            12f,
            12f,
            bannerPaint,
        )
        val contentX = PDF_LEFT + 20f
        canvas.drawRoundRect(RectF(contentX, brandTop, contentX + 26f, brandTop + 26f), 7f, 7f, fillPaint(BRAND_ACCENT))
        canvas.drawText("连", contentX + 13f, baselineCentered(brandTop + 13f, badgeTextPaint), badgeTextPaint)
        canvas.drawText(
            "PinLink · 核心板接线导出",
            contentX + 36f,
            baselineCentered(brandTop + 13f, brandLabelPaint),
            brandLabelPaint,
        )
        titleLines.forEachIndexed { index, line ->
            canvas.drawText(line, contentX, baselineInBox(titleTop + index * 30f, 30f, titlePaint), titlePaint)
        }
        val subtitle = ellipsize(
            "生成时间 $generatedAt · ${instances.size} 个模块 · ${resolved.size} 根连线",
            subtitlePaint,
            PDF_CONTENT_W - 40f,
        )
        canvas.drawText(subtitle, contentX, baselineInBox(subtitleTop, 15f, subtitlePaint), subtitlePaint)

        canvas.drawText("使用模块", PDF_LEFT, baselineInBox(modulesTop, 16f, moduleLabelPaint), moduleLabelPaint)
        moduleLines.forEachIndexed { index, line ->
            val text = ellipsize(line, moduleValuePaint, PDF_CONTENT_W)
            canvas.drawText(
                text,
                PDF_LEFT,
                baselineInBox(moduleTextTop + index * 15f, 15f, moduleValuePaint),
                moduleValuePaint,
            )
        }
        canvas.drawText(
            "引脚连接（${resolved.size} 根）",
            PDF_LEFT,
            baselineInBox(sectionTop, 20f, sectionPaint),
            sectionPaint,
        )
        drawTableHeader(canvas, tableHeaderTop)
        drawRows(canvas, rows, firstRowsTop)
    }

    private fun drawContinuationPage(canvas: Canvas, rows: List<IndexedValue<ResolvedConnection>>) {
        val title = ellipsize("${core.name} 接线表（续）", continuationTitlePaint, PDF_CONTENT_W - 90f)
        canvas.drawText(title, PDF_LEFT, baselineInBox(PDF_CONT_TITLE_TOP, 22f, continuationTitlePaint), continuationTitlePaint)
        val countText = "共 ${resolved.size} 根"
        val countWidth = rightMetaPaint.measureText(countText)
        canvas.drawText(
            countText,
            PDF_LEFT + PDF_CONTENT_W - countWidth,
            baselineInBox(PDF_CONT_TITLE_TOP, 22f, rightMetaPaint),
            rightMetaPaint,
        )
        canvas.drawRect(PDF_LEFT, 68f, PDF_LEFT + PDF_CONTENT_W, 69.2f, fillPaint(ROW_BORDER))
        drawTableHeader(canvas, PDF_CONT_TABLE_TOP)
        drawRows(canvas, rows, PDF_CONT_ROWS_TOP)
    }

    private fun drawTableHeader(canvas: Canvas, top: Float) {
        canvas.drawRoundRect(
            RectF(PDF_LEFT, top, PDF_LEFT + PDF_CONTENT_W, top + PDF_TABLE_HEADER_H),
            4f,
            4f,
            fillPaint(TABLE_HEADER_BG),
        )
        val centerY = top + PDF_TABLE_HEADER_H / 2f
        canvas.drawText("序号", PDF_LEFT + 21f, baselineCentered(centerY, headerCenterPaint), headerCenterPaint)
        canvas.drawText(
            "核心板引脚",
            PDF_LEFT + PDF_COL_CORE_X + 6f,
            baselineCentered(centerY, tableHeaderPaint),
            tableHeaderPaint,
        )
        canvas.drawText(
            "模块",
            PDF_LEFT + PDF_COL_MODULE_X + 6f,
            baselineCentered(centerY, tableHeaderPaint),
            tableHeaderPaint,
        )
        canvas.drawText(
            "模块引脚",
            PDF_LEFT + PDF_COL_PIN_X + 6f,
            baselineCentered(centerY, tableHeaderPaint),
            tableHeaderPaint,
        )
    }

    private fun drawRows(canvas: Canvas, rows: List<IndexedValue<ResolvedConnection>>, startY: Float) {
        if (rows.isEmpty()) {
            canvas.drawText(
                "暂无连线",
                PDF_LEFT,
                baselineInBox(startY, PDF_ROW_H, coreCellPaint),
                coreCellPaint,
            )
            return
        }
        var rowTop = startY
        rows.forEach { (globalIndex, item) ->
            if (globalIndex % 2 == 1) {
                canvas.drawRect(PDF_LEFT, rowTop, PDF_LEFT + PDF_CONTENT_W, rowTop + PDF_ROW_H, fillPaint(ROW_ALT))
            }
            val color = wireColorArgb(item.connection.colorIndex)
            canvas.drawRoundRect(
                RectF(PDF_LEFT + 4f, rowTop + 6f, PDF_LEFT + 7f, rowTop + PDF_ROW_H - 6f),
                1.5f,
                1.5f,
                fillPaint(color),
            )
            val centerY = rowTop + PDF_ROW_H / 2f
            canvas.drawText("${globalIndex + 1}", PDF_LEFT + 21f, baselineCentered(centerY, indexPaint), indexPaint)
            val coreText = ellipsize(item.corePin.name, coreCellPaint, PDF_COL_CORE_W - 10f)
            canvas.drawText(
                coreText,
                PDF_LEFT + PDF_COL_CORE_X + 6f,
                baselineCentered(centerY, coreCellPaint),
                coreCellPaint,
            )
            arrowCellPaint.color = color
            val arrowX = PDF_LEFT + PDF_COL_MODULE_X + 6f
            canvas.drawText("→", arrowX, baselineCentered(centerY, arrowCellPaint), arrowCellPaint)
            val arrowWidth = arrowCellPaint.measureText("→")
            val moduleText = ellipsize(item.instance.shortName, moduleCellPaint, PDF_COL_MODULE_W - arrowWidth - 16f)
            canvas.drawText(
                moduleText,
                arrowX + arrowWidth + 4f,
                baselineCentered(centerY, moduleCellPaint),
                moduleCellPaint,
            )
            val pinText = ellipsize(item.modulePin.name, pinCellPaint, PDF_COL_PIN_W - 10f)
            canvas.drawText(
                pinText,
                PDF_LEFT + PDF_COL_PIN_X + 6f,
                baselineCentered(centerY, pinCellPaint),
                pinCellPaint,
            )
            canvas.drawRect(
                PDF_LEFT,
                rowTop + PDF_ROW_H - 0.6f,
                PDF_LEFT + PDF_CONTENT_W,
                rowTop + PDF_ROW_H,
                fillPaint(ROW_BORDER),
            )
            rowTop += PDF_ROW_H
        }
    }

    private fun drawFooter(canvas: Canvas, pageNumber: Int, totalPages: Int) {
        val lineY = 808f
        canvas.drawRect(PDF_LEFT, lineY, PDF_LEFT + PDF_CONTENT_W, lineY + 0.8f, fillPaint(ROW_BORDER))
        val baseline = baselineCentered(822f, footerPaint)
        canvas.drawText("由 PinLink 本地生成 · $generatedAt", PDF_LEFT, baseline, footerPaint)
        val rightText = "第 $pageNumber / $totalPages 页"
        val rightWidth = footerPaint.measureText(rightText)
        canvas.drawText(rightText, PDF_LEFT + PDF_CONTENT_W - rightWidth, baseline, footerPaint)
    }
}

private data class ChipItem(val text: String, val width: Float)

private fun moduleChipLabels(instances: List<ModuleInstance>): List<String> =
    if (instances.isEmpty()) listOf("无") else summarizeModuleEntries(instances)

private fun layoutChipRows(
    labels: List<String>,
    paint: TextPaint,
    maxWidth: Float,
    padH: Float,
): List<List<ChipItem>> {
    if (labels.isEmpty()) return emptyList()
    val rows = mutableListOf<MutableList<ChipItem>>()
    var current = mutableListOf<ChipItem>()
    var currentWidth = 0f
    labels.forEach { raw ->
        val text = ellipsize(raw, paint, maxWidth - padH * 2f)
        val width = paint.measureText(text) + padH * 2f
        val gap = if (current.isEmpty()) 0f else 12f
        if (current.isNotEmpty() && currentWidth + gap + width > maxWidth) {
            rows += current
            current = mutableListOf()
            currentWidth = 0f
        }
        if (current.isNotEmpty()) currentWidth += 12f
        current += ChipItem(text, width)
        currentWidth += width
    }
    if (current.isNotEmpty()) rows += current
    return rows
}

private fun wrapText(text: String, paint: TextPaint, maxWidth: Float, maxLines: Int): List<String> {
    if (text.isBlank()) return listOf("")
    val lines = mutableListOf<String>()
    var remaining = text.trim()
    while (remaining.isNotEmpty() && lines.size < maxLines) {
        if (paint.measureText(remaining) <= maxWidth) {
            lines += remaining
            break
        }
        val measured = paint.breakText(remaining, true, maxWidth, null).coerceAtLeast(1)
        if (lines.size == maxLines - 1) {
            var cut = remaining.substring(0, measured.coerceAtMost(remaining.length))
            while (cut.isNotEmpty() && paint.measureText("$cut…") > maxWidth) {
                cut = cut.dropLast(1)
            }
            lines += "$cut…"
            break
        }
        var cut = remaining.substring(0, measured.coerceAtMost(remaining.length))
        val lastSpace = cut.lastIndexOf(' ')
        if (lastSpace > cut.length / 2 && measured < remaining.length && remaining[measured] != ' ') {
            cut = cut.substring(0, lastSpace)
        }
        lines += cut.trimEnd()
        remaining = remaining.substring(cut.length.coerceAtLeast(1)).trimStart()
    }
    return lines.ifEmpty { listOf("") }
}

private fun ellipsize(text: String, paint: TextPaint, maxWidth: Float): String {
    if (maxWidth <= 0f) return ""
    return TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END).toString()
}

private fun textPaint(size: Float, color: Int, bold: Boolean = false): TextPaint =
    TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

private fun fillPaint(color: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.color = color
    style = Paint.Style.FILL
}

private fun strokePaint(color: Int, width: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.color = color
    style = Paint.Style.STROKE
    strokeWidth = width
}

private fun baselineCentered(centerY: Float, paint: Paint): Float =
    centerY - (paint.descent() + paint.ascent()) / 2f

private fun baselineInBox(top: Float, height: Float, paint: Paint): Float =
    baselineCentered(top + height / 2f, paint)
