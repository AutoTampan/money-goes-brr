package app.moneygoesbrr.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.moneygoesbrr.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun showsAppName() {
        compose.onNodeWithText("money goes brr").assertIsDisplayed()
    }

    @Test fun iconIsNamedMgb() {
        val packages = compose.activity.packageManager
        val launcher = packages.getActivityInfo(compose.activity.componentName, 0)
        assertEquals("MGB", launcher.loadLabel(packages))
    }
}
