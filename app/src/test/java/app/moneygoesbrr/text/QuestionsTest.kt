package app.moneygoesbrr.text

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionsTest {
    @Test fun questions() = listOf(
        "can i buy headphones 300k", "boleh ga beli sepatu 500rb", "how's my month going", "How’s my month going?",
        "coffee 15k?", "beli tas 200rb ga ya", "bisa beli hp 3jt gak", "should i get the shoes 400k", "my spending",
        "uangku cukup sampai akhir bulan", "is 300k for a shirt worth it", "what can i cut", "pengeluaran bulan ini",
        "gimana bulan ini", "mending beli atau nabung",
    ).forEach { assertTrue(it, looksLikeQuestion(it)) }

    @Test fun entries() = listOf(
        "coffee 15k", "headphones 300k", "makan siang sama temen abis 45rb", "can of coke 10k", "gaji 6jt",
        "show tickets 200k", "parking", "checkup 200k", "nasi goreng 20rb, es teh 5rb", "got paid 6jt",
        "somewhat nice hat 50k", "",
    ).forEach { assertFalse(it, looksLikeQuestion(it)) }
}
