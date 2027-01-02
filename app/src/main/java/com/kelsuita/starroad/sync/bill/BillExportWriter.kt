package com.kelsuita.starroad.sync.bill

import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.domain.TagCodec
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Pure-Kotlin bill export to UTF-8 CSV or OOXML `.xlsx` (zip + inline strings). */
object BillExportWriter {
    val HEADERS = listOf(
        "日期", "类型", "大类", "小类", "金额", "币种", "账户", "账户2",
        "商家", "标签", "优惠", "退款", "报销", "不计收支", "备注", "账本",
    )

    fun buildRows(
        details: List<DetailEntity>,
        bookNames: Map<Long, String>,
        accountNames: Map<Long, String>,
        currencies: Map<Int, CurrencyEntity>,
        tagNames: Map<Long, String> = emptyMap(),
    ): List<List<String>> {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT)
        val out = ArrayList<List<String>>()
        out += HEADERS
        val sorted = details.filter { it.isDeleted == 0 }.sortedWith(
            compareByDescending<DetailEntity> { it.timeMs }.thenByDescending { it.id },
        )
        for (d in sorted) {
            val curId = when {
                d.currencyId != 0 || d.currencyAmountCents != 0L -> d.currencyId
                else -> d.baseCurrencyId
            }
            val cur = currencies[curId] ?: currencies[d.baseCurrencyId]
            val code = cur?.code ?: "CNY"
            val rawCents = when {
                d.currencyAmountCents != 0L -> d.currencyAmountCents
                else -> d.amountCents
            }
            val exportCents = if (d.detailType == 4) rawCents else kotlin.math.abs(rawCents)
            val amountText = BigDecimal.valueOf(exportCents).movePointLeft(2).toPlainString()
            val typeLabel = when {
                d.isPre != 0 && d.detailType == 0 -> "应付款"
                d.isPre != 0 -> "应收款"
                d.detailType == 0 -> "支出"
                d.detailType == 1 -> "收入"
                d.detailType == 2 -> "转账"
                d.detailType == 3 -> "借贷"
                else -> "余额变更"
            }
            val tagIds = TagCodec.parseTagIds(d.tagIds, d.tagId)
            val tags = tagIds.mapNotNull { tagNames[it] ?: d.tagName?.takeIf { name -> tagIds.size == 1 && name.isNotBlank() } }
                .distinct()
                .joinToString(";")
            val bxLabel = when (d.bx) {
                1 -> "待报销"
                2 -> "已报销"
                else -> ""
            }
            out += listOf(
                dateFmt.format(Date(d.timeMs)),
                typeLabel,
                d.bigTypeName.orEmpty(),
                d.smallTypeName.orEmpty(),
                amountText,
                code,
                accountNames[d.accountId].orEmpty(),
                if (d.detailType == 2 || d.detailType == 3) accountNames[d.account2Id].orEmpty() else "",
                d.shopName.orEmpty(),
                tags,
                formatCents(d.preferentialAmountCents),
                formatCents(d.refundCurrencyAmountCents.takeIf { it != 0L } ?: d.refundAmountCents),
                bxLabel,
                if (d.isNotInclude != 0) "是" else "否",
                d.remark.orEmpty(),
                bookNames[d.bookId].orEmpty(),
            ).map(::sanitizeCell)
        }
        return out
    }

    fun writeCsv(rows: List<List<String>>): ByteArray {
        val sb = StringBuilder()
        rows.forEach { row ->
            row.joinTo(sb, separator = ",") { cell ->
                val needsQuote = cell.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
                if (needsQuote) "\"" + cell.replace("\"", "\"\"") + "\"" else cell
            }
            sb.append("\r\n")
        }
        val body = sb.toString().toByteArray(Charsets.UTF_8)
        val out = ByteArray(3 + body.size)
        out[0] = 0xEF.toByte()
        out[1] = 0xBB.toByte()
        out[2] = 0xBF.toByte()
        System.arraycopy(body, 0, out, 3, body.size)
        return out
    }

    fun writeXlsx(rows: List<List<String>>, sheetName: String = "账单明细"): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun put(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            put("[Content_Types].xml", CONTENT_TYPES_XML)
            put("_rels/.rels", ROOT_RELS_XML)
            put("xl/workbook.xml", workbookXml(sheetName))
            put("xl/_rels/workbook.xml.rels", WORKBOOK_RELS_XML)
            put("xl/styles.xml", STYLES_XML)
            put("xl/worksheets/sheet1.xml", worksheetXml(rows))
        }
        return baos.toByteArray()
    }

    private fun formatCents(cents: Long): String =
        if (cents == 0L) "" else BigDecimal.valueOf(kotlin.math.abs(cents)).movePointLeft(2).toPlainString()

    private fun sanitizeCell(raw: String): String = buildString(raw.length) {
        for (ch in raw) {
            when {
                ch == '\r' || ch == '\n' || ch == '\t' -> append(' ')
                ch.code < 0x20 && ch != '\t' -> Unit
                else -> append(ch)
            }
        }
    }

    private fun workbookXml(sheetName: String): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" """ +
            """xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""" +
            """<sheets><sheet name="${xmlEscape(sheetName)}" sheetId="1" r:id="rId1"/></sheets></workbook>"""

    private fun worksheetXml(rows: List<List<String>>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rowIdx, row ->
            val r = rowIdx + 1
            append("""<row r="$r">""")
            row.forEachIndexed { colIdx, cell ->
                val ref = columnName(colIdx) + r
                append("""<c r="$ref" t="inlineStr"><is><t xml:space="preserve">""")
                append(xmlEscape(cell))
                append("</t></is></c>")
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    private fun columnName(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun xmlEscape(raw: String): String = buildString(raw.length) {
        for (ch in raw) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    private const val CONTENT_TYPES_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""" +
            """<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""" +
            """<Default Extension="xml" ContentType="application/xml"/>""" +
            """<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""" +
            """<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""" +
            """<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""" +
            """</Types>"""

    private const val ROOT_RELS_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            """</Relationships>"""

    private const val WORKBOOK_RELS_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>""" +
            """<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""" +
            """</Relationships>"""

    private const val STYLES_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""" +
            """<fonts count="1"><font><sz val="11"/><name val="Calibri"/></font></fonts>""" +
            """<fills count="1"><fill><patternFill patternType="none"/></fill></fills>""" +
            """<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>""" +
            """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
            """<cellXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/></cellXfs>""" +
            """</styleSheet>"""
}
