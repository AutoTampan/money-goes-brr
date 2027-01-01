package app.moneygoesbrr.export

import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Entry
import app.moneygoesbrr.model.Snapshot
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class ExportPeriod { MONTH, YEAR, ALL }

enum class ExportFormat(val ending: String, val type: String) {
    EXCEL("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"), CSV("csv", "text/csv"),
}

/** The entries of [period], oldest first, the way people read a list on paper. */
fun entriesIn(period: ExportPeriod, all: Snapshot, today: LocalDate): List<Entry> = all.entries.filter {
    when (period) {
        ExportPeriod.MONTH -> YearMonth.from(it.date) == YearMonth.from(today)
        ExportPeriod.YEAR -> it.date.year == today.year
        ExportPeriod.ALL -> true
    }
}.sortedWith(compareBy({ it.date }, { it.createdAt }, { it.id }))

fun export(format: ExportFormat, entries: List<Entry>, all: Snapshot): ByteArray = when (format) {
    ExportFormat.EXCEL -> excel(entries, all)
    ExportFormat.CSV -> csv(entries, all)
}

private val TITLES = listOf("Date", "Description", "Category", "Money in", "Money out", "Paid from savings")

private fun Entry.cells(names: Map<Long, String>): List<Any?> = listOf(
    date, description, names[categoryId].orEmpty(), amount.takeIf { direction == Direction.IN },
    amount.takeIf { direction == Direction.OUT }, fromGoal.takeIf { it > 0 },
)

private fun Snapshot.names() = categories.associate { it.id to it.name }

private fun csv(entries: List<Entry>, all: Snapshot): ByteArray {
    val names = all.names()
    val rows = listOf<List<Any?>>(TITLES) + entries.map { it.cells(names) }
    // The mark in front tells Excel that the text is UTF-8.
    return ("\uFEFF" + rows.joinToString("") { row -> row.joinToString(",", postfix = "\r\n", transform = ::csvCell) }).encodeToByteArray()
}

private fun csvCell(value: Any?): String {
    var text = value?.toString().orEmpty()
    // A spreadsheet would run a description that looks like a formula.
    if (value is String && text.firstOrNull() in setOf('=', '+', '-', '@', '\t', '\r')) text = "'$text"
    return if (text.any { it in ",;\"\r\n" }) "\"${text.replace("\"", "\"\"")}\"" else text
}

// An Excel file is a zip with a few small XML files in it. This writes only what these two sheets need.

private const val MAIN = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
private const val LINKS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
private const val PACKAGE = "http://schemas.openxmlformats.org/package/2006"
private const val HEAD = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>"""

/** The places of the styles in [STYLES]. */
private const val BOLD = 1
private const val MONEY = 2
private const val DAY = 3
private const val MONTH = 4
private const val BOLD_MONEY = 5

private const val STYLES = HEAD + """<styleSheet xmlns="$MAIN"><numFmts count="2"><numFmt numFmtId="164" formatCode="yyyy\-mm\-dd"/>""" +
    """<numFmt numFmtId="165" formatCode="mmmm\ yyyy"/></numFmts><fonts count="2"><font><sz val="11"/><name val="Calibri"/></font>""" +
    """<font><b/><sz val="11"/><name val="Calibri"/></font></fonts><fills count="2"><fill><patternFill patternType="none"/></fill>""" +
    """<fill><patternFill patternType="gray125"/></fill></fills><borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>""" +
    """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="6">""" +
    """<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>""" +
    """<xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>""" +
    """<xf numFmtId="3" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>""" +
    """<xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>""" +
    """<xf numFmtId="165" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>""" +
    """<xf numFmtId="3" fontId="1" fillId="0" borderId="0" xfId="0" applyNumberFormat="1" applyFont="1"/>""" +
    """</cellXfs><cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles></styleSheet>"""

private fun excel(entries: List<Entry>, all: Snapshot): ByteArray {
    val names = all.names()
    val months = entries.groupBy { YearMonth.from(it.date) }.toSortedMap().map { (month, own) ->
        fun total(direction: Direction) = own.filter { it.direction == direction }.sumOf { it.amount }
        listOf(month, total(Direction.IN), total(Direction.OUT))
    }
    val sheets = listOf(
        "Entries" to sheet(listOf(12, 34, 18, 16, 16, 18), TITLES, entries.map { it.cells(names) }, totals = 3..4),
        "Months" to sheet(listOf(18, 16, 16), listOf("Month", "Money in", "Money out"), months, totals = 1..2),
    )
    val files = mapOf(
        "[Content_Types].xml" to """$HEAD<Types xmlns="$PACKAGE/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""" +
            """<Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""" +
            """<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""" +
            sheets.indices.joinToString("") { """<Override PartName="/xl/worksheets/sheet${it + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""" } + "</Types>",
        "_rels/.rels" to """$HEAD<Relationships xmlns="$PACKAGE/relationships"><Relationship Id="rId1" Type="$LINKS/officeDocument" Target="xl/workbook.xml"/></Relationships>""",
        "xl/workbook.xml" to """$HEAD<workbook xmlns="$MAIN" xmlns:r="$LINKS"><sheets>""" +
            sheets.withIndex().joinToString("") { (i, it) -> """<sheet name="${it.first}" sheetId="${i + 1}" r:id="rId${i + 1}"/>""" } + "</sheets></workbook>",
        "xl/_rels/workbook.xml.rels" to """$HEAD<Relationships xmlns="$PACKAGE/relationships">""" +
            sheets.indices.joinToString("") { """<Relationship Id="rId${it + 1}" Type="$LINKS/worksheet" Target="worksheets/sheet${it + 1}.xml"/>""" } +
            """<Relationship Id="rId${sheets.size + 1}" Type="$LINKS/styles" Target="styles.xml"/></Relationships>""",
        "xl/styles.xml" to STYLES,
    ) + sheets.withIndex().associate { (i, it) -> "xl/worksheets/sheet${i + 1}.xml" to it.second }
    val out = ByteArrayOutputStream()
    ZipOutputStream(out).use { zip ->
        files.forEach { (name, text) ->
            zip.putNextEntry(ZipEntry(name))
            zip.write(text.encodeToByteArray())
            zip.closeEntry()
        }
    }
    return out.toByteArray()
}

/** One sheet. The first row stays on screen, and the last one adds up the columns in [totals]. */
private fun sheet(widths: List<Int>, titles: List<String>, rows: List<List<Any?>>, totals: IntRange) = buildString {
    append("""$HEAD<worksheet xmlns="$MAIN"><sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews><cols>""")
    widths.forEachIndexed { i, width -> append("""<col min="${i + 1}" max="${i + 1}" width="$width" customWidth="1"/>""") }
    append("</cols><sheetData>")
    row(1, titles) { text -> textCell(text as String, BOLD) }
    rows.forEachIndexed { i, cells ->
        row(i + 2, cells) { value ->
            when (value) {
                is LocalDate -> """ s="$DAY"><v>${serial(value)}</v>"""
                is YearMonth -> """ s="$MONTH"><v>${serial(value.atDay(1))}</v>"""
                is Long -> """ s="$MONEY"><v>$value</v>"""
                else -> textCell("$value", 0)
            }
        }
    }
    if (rows.isNotEmpty()) row(rows.size + 2, List(totals.last + 1) { if (it == 0) "Total" else if (it in totals) it else null }) { value ->
        if (value !is Int) textCell("$value", BOLD)
        else {
            // The result is written too, for apps that show a file without calculating.
            val sum = rows.sumOf { it[value] as Long? ?: 0 }
            """ s="$BOLD_MONEY"><f>SUM(${column(value)}2:${column(value)}${rows.size + 1})</f><v>$sum</v>"""
        }
    }
    append("</sheetData></worksheet>")
}

/** [inside] gives the rest of a cell after its place. Empty cells are left out. */
private fun StringBuilder.row(number: Int, cells: List<Any?>, inside: (Any) -> String) {
    append("""<row r="$number">""")
    cells.forEachIndexed { i, value -> if (value != null) append("""<c r="${column(i)}$number"${inside(value)}</c>""") }
    append("</row>")
}

private fun column(index: Int) = 'A' + index

private fun textCell(text: String, style: Int) =
    """ s="$style" t="inlineStr"><is><t xml:space="preserve">${escape(text)}</t></is>"""

/** Excel counts days, and this is its day 0. */
private fun serial(day: LocalDate) = ChronoUnit.DAYS.between(LocalDate.of(1899, 12, 30), day)

/** XML can't hold some characters at all, and Excel refuses the whole file then. */
private fun escape(text: String) = buildString {
    var i = 0
    while (i < text.length) {
        val code = text.codePointAt(i)
        i += Character.charCount(code)
        when {
            code == '<'.code -> append("&lt;")
            code == '>'.code -> append("&gt;")
            code == '&'.code -> append("&amp;")
            code < 0x20 && code !in intArrayOf(9, 10, 13) || code in 0xD800..0xDFFF || code == 0xFFFE || code == 0xFFFF -> Unit
            else -> appendCodePoint(code)
        }
    }
}
