package app.moneygoesbrr.export

import app.moneygoesbrr.model.Direction
import app.moneygoesbrr.model.Entry
import app.moneygoesbrr.model.Snapshot
import app.moneygoesbrr.testCategories
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportTest {
    private val today = LocalDate.of(2026, 12, 25)
    private val food = testCategories.first { it.builtInKey == "food" }.id
    private val salary = testCategories.first { it.direction == Direction.IN }.id
    private val all = Snapshot(
        testCategories,
        listOf(
            Entry(4, 15_000, Direction.OUT, "kopi \"susu\", <es> & ☕\u0001", food, today, 4),
            Entry(1, 5_000_000, Direction.IN, "gaji", salary, LocalDate.of(2026, 11, 1), 1),
            Entry(2, 7_000, Direction.OUT, "=1+1", food, LocalDate.of(2025, 12, 25), 2, 2_000),
            Entry(3, 999_999_999_999, Direction.OUT, "+62 rumah", food, today, 3),
        ),
    )

    @Test fun choosesThePeriodOldestFirst() {
        fun ids(period: ExportPeriod) = entriesIn(period, all, today).map { it.id }
        assertEquals(listOf(3L, 4L), ids(ExportPeriod.MONTH))
        assertEquals(listOf(1L, 3L, 4L), ids(ExportPeriod.YEAR))
        assertEquals(listOf(2L, 1L, 3L, 4L), ids(ExportPeriod.ALL))
    }

    private fun made(format: ExportFormat) = export(format, entriesIn(ExportPeriod.ALL, all, today), all)
        .also { bytes -> System.getenv("EXPORTS")?.let { File(it, "test.${format.ending}").writeBytes(bytes) } }

    @Test fun csv() {
        val lines = made(ExportFormat.CSV).decodeToString().split("\r\n")
        assertEquals("\uFEFFDate,Description,Category,Money in,Money out,Paid from savings", lines[0])
        // Never a formula.
        assertEquals("2025-12-25,'=1+1,Food & drink,,7000,2000", lines[1])
        assertEquals("2026-11-01,gaji,Salary,5000000,,", lines[2])
        assertTrue(lines[4].startsWith("2026-12-25,\"kopi \"\"susu\"\", <es> & ☕"))
    }

    @Test fun excelIsWellFormed() {
        val files = ZipInputStream(made(ExportFormat.EXCEL).inputStream()).use { zip ->
            generateSequence { zip.nextEntry }.associate { it.name to zip.readBytes() }
        }
        files.values.forEach { DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(it.inputStream()) }
        val sheet = files.getValue("xl/worksheets/sheet1.xml").decodeToString()
        assertTrue(sheet.contains("<f>SUM(E2:E5)</f><v>1000000021999</v>"))
        assertTrue(sheet.contains("""<c r="B2" s="0" t="inlineStr"><is><t xml:space="preserve">=1+1</t>"""))
        assertTrue(files.getValue("xl/worksheets/sheet2.xml").decodeToString().contains("""<c r="A2" s="4"><v>45992</v></c>"""))
    }
}
