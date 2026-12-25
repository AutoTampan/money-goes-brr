package app.moneygoesbrr.text

import org.junit.Assert.assertEquals
import org.junit.Test

class LineSplitterTest {
    @Test fun splits() {
        val cases = mapOf(
            "coffee 15k, parking 5 ribu, got paid 6jt" to
                listOf("coffee 15k", "parking 5 ribu", "got paid 6jt"),
            "laptop 1,5jt" to listOf("laptop 1,5jt"),
            "kopi 15rb dan parkir 5rb" to listOf("kopi 15rb", "parkir 5rb"),
            "bread and butter 20k" to listOf("bread and butter 20k"),
            "bread and butter 20k and milk 10k" to listOf("bread and butter 20k", "milk 10k"),
            "coffee 15k\nparking 5k" to listOf("coffee 15k", "parking 5k"),
            "coffee 15k,," to listOf("coffee 15k"),
            "lunch 25.000,-" to listOf("lunch 25.000"),
            "  " to emptyList(),
        )
        cases.forEach { (line, want) -> assertEquals(line, want, splitLine(line)) }
    }
}
