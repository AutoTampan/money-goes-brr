package app.moneygoesbrr.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.FakeCipher
import app.moneygoesbrr.ai.DEFAULT_MODEL
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KeyStorageTest {
    private val prefs = ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences("test", Context.MODE_PRIVATE)
    private val storage = KeyStorage(prefs, FakeCipher)

    @Test fun keepsTheKeyEncryptedAndTrimmed() = runBlocking {
        assertNull(storage.key())
        storage.setKey(" my-\nsecret-key \n")
        assertEquals("my-secret-key", storage.key())
        assertTrue(prefs.all.isNotEmpty())
        assertFalse(prefs.all.values.any { "secret" in it.toString() })
        storage.setKey("  ")
        assertNull(storage.key())
    }

    @Test fun brokenDataMeansNoKey() = runBlocking {
        storage.setKey("abc")
        val name = prefs.all.keys.single()
        listOf("%%%", "", "AAAA").forEach {
            prefs.edit().putString(name, it).commit()
            assertNull(it, storage.key())
        }
    }

    @Test fun clearingTheModelReturnsTheDefault() = runBlocking {
        assertEquals(DEFAULT_MODEL, storage.model())
        storage.setModel(" gemini-x ")
        assertEquals("gemini-x", storage.model())
        storage.setModel(" ")
        assertEquals(DEFAULT_MODEL, storage.model())
    }

    @Test fun themeIsRemembered() {
        assertEquals(ThemeChoice.AUTO, ThemeStorage(prefs).choice.value)
        ThemeStorage(prefs).set(ThemeChoice.DARK)
        assertEquals(ThemeChoice.DARK, ThemeStorage(prefs).choice.value)
    }
}
