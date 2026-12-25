package app.moneygoesbrr.ui.parts

import app.moneygoesbrr.testCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CategoryLookTest {
    private fun look(key: String) = testCategories.first { it.builtInKey == key }.let { it.icon to it.color }

    @Test fun moneyInLooksLikeSalary() {
        assertEquals(look("salary"), look("other_in"))
        assertNotEquals(look("other_out"), look("other_in"))
    }
}
