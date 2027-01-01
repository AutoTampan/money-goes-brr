package app.moneygoesbrr.text

import org.junit.Assert.assertEquals
import org.junit.Test

class SpokenAmountsTest {
    private fun check(vararg pairs: Pair<String, String>) = pairs.forEach { (said, written) -> assertEquals(said, written, spokenAmounts(said)) }

    @Test fun indonesian() = check(
        "kopi lima belas ribu" to "kopi 15.000",
        "Kopi Lima Belas Ribu" to "Kopi 15.000",
        "parkir dua ribu" to "parkir 2.000",
        "makan dua puluh lima ribu lima ratus" to "makan 25.500",
        "sewa satu juta dua ratus ribu" to "sewa 1.200.000",
        "gaji lima juta" to "gaji 5.000.000",
        "jajan seribu" to "jajan 1.000",
        "sepatu seratus lima puluh ribu" to "sepatu 150.000",
        "listrik setengah juta" to "listrik 500.000",
        "tas satu setengah juta" to "tas 1.500.000",
        "permen sebelas ribu" to "permen 11.000",
        "kopi lima belas ribu dan parkir lima ribu" to "kopi 15.000 dan parkir 5.000",
        "kopi lima belas ribu parkir lima ribu" to "kopi 15.000 parkir 5.000",
    )

    @Test fun english() = check(
        "coffee fifteen thousand" to "coffee 15.000",
        "lunch twenty-five thousand" to "lunch 25.000",
        "shoes three hundred and fifty thousand" to "shoes 350.000",
        "rent one million two hundred thousand" to "rent 1.200.000",
        "coffee fifteen thousand and parking five thousand" to "coffee 15.000 and parking 5.000",
    )

    @Test fun digitsWithWords() = check(
        "kopi 15 ribu" to "kopi 15.000",
        "coffee 15 thousand" to "coffee 15.000",
        "sewa 1 juta 200 ribu" to "sewa 1.200.000",
        "gaji 1,5 juta" to "gaji 1.500.000",
        "rent 2.5 million" to "rent 2.500.000",
        "coffee 15k" to "coffee 15.000",
        "parkir 5 ribu 500" to "parkir 5.500",
    )

    @Test fun leavesEverythingElse() = check(
        "kopi 15.000" to "kopi 15.000",
        "dua kopi" to "dua kopi",
        "kopi dua puluh" to "kopi dua puluh",
        "dua kopi lima belas ribu" to "dua kopi 15.000",
        "aqua 5 ribu 600 ml" to "aqua 5.000 600 ml",
        "roti lima ribu dua buah" to "roti 5.000 dua buah",
        // Most likely 1.200.000, and the app asks.
        "sewa 1 juta 200" to "sewa 1 juta 200",
        "can I buy shoes" to "can I buy shoes",
        "nol ribu" to "nol ribu", "0 ribu" to "0 ribu", "" to "",
    )
}
