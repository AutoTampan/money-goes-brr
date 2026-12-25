package app.moneygoesbrr.text

import org.junit.Assert.assertEquals
import org.junit.Test

class AmountsTest {
    @Test fun readsAmounts() {
        val cases = mapOf(
            "coffee 15k rupiah" to 15_000L, "kopi 15rb" to 15_000L,
            "parkir 5 ribu" to 5_000L, "coffee 15.000" to 15_000L,
            "coffee 15,000" to 15_000L, "coffee 15000" to 15_000L,
            "Rp 500 candy" to 500L, "gaji 6jt" to 6_000_000L,
            "laptop 1,5jt" to 1_500_000L, "laptop 1.5 juta" to 1_500_000L,
            "2 coffees 30k" to 30_000L, "Rp15.000, please" to 15_000L,
            "coffee 15K." to 15_000L, "Rp. 20.000 lunch" to 20_000L,
            "bakso Rp 15k" to 15_000L, "tax 2025 50k" to 50_000L, "candy 2000" to 2_000L,
            "tax Rp2025" to 2_025L, "coffee 0,5jt" to 500_000L,
        )
        cases.forEach { (text, want) ->
            assertEquals(text, listOf(want), findAmounts(text).map { it.value })
        }
    }

    @Test fun leavesUnclearNumbersOut() =
        listOf(
            "coffee", "coffee 15", "laptop 5m", "x 1.500k", "x 0k", "x 9999999jt",
            "x 99999999999999999999999", "x -15000", "iphone15000x", "25.12.2026", "x 15kg",
            "lunch Rp 25", "laptop Rp 5 million", "lunch Rp 250 ribuan", "tax 2025", "pulsa 081234567890",
        ).forEach { assertEquals(it, emptyList<AmountMatch>(), findAmounts(it)) }

    @Test fun findsSeveral() = assertEquals(
        listOf(5_000L, 50_000L), findAmounts("tax 5000 50k").map { it.value },
    )

    @Test fun rangeCoversPrefixAndUnit() {
        val text = "candy Rp 5 ribu ok"
        assertEquals("Rp 5 ribu", text.substring(findAmounts(text).single().range))
    }

    @Test fun formats() {
        assertEquals("Rp6.000.000", formatRupiah(6_000_000))
        assertEquals("Rp0", formatRupiah(0))
    }
}

class ReadAmountTest {
    @Test fun readsAWholeField() {
        val cases = mapOf(
            "5k" to 5_000L, " Rp15.000 " to 15_000L, "1,5jt" to 1_500_000L, "15000" to 15_000L,
            "500" to null, "abc" to null, "abc 5k" to null, "5k 6k" to null, "" to null,
        )
        cases.forEach { (text, want) -> assertEquals(text, want, readAmount(text)) }
    }

    @Test fun formFieldAlsoTakesPlainRupiah() {
        val cases = mapOf(
            "500" to 500L, "15k" to 15_000L, "0" to null, "" to null,
            "999999999999" to 999_999_999_999L, "1000000000000" to null,
        )
        cases.forEach { (text, want) -> assertEquals(text, want, readRupiahField(text)) }
    }

    @Test fun negativeRupiah() = assertEquals(
        listOf("-Rp5.000", "-Rp500.000", "Rp0"), listOf(-5_000L, -500_000L, 0L).map(::formatRupiah))

    @Test fun aTotalMayBeNothing() = assertEquals(
        listOf(0L, 2_000_000L, 2_000_000L, null, null), listOf("0", "2jt", "2000000", "", "abc").map(::readTotal))
}
