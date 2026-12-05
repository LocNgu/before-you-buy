package io.github.locngu.beforeyoubuy.testing

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** What [checkAccessibility] counts as a touch target (#30): the space the layout reserves, not padded, not clipped. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "en-w411dp-h891dp-xxhdpi")
class CheckAccessibilityTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun Modifier.target(name: String) = clickable {}.semantics { contentDescription = name }

    @Test
    fun `a custom clickable of 24dp fails`() {
        composeRule.setContent { Box(Modifier.size(24.dp).target("Small")) }

        val error = assertThrows(IllegalStateException::class.java) { composeRule.checkAccessibility() }
        assertTrue(error.message, error.message.orEmpty().contains("too small: 'Small'"))
    }

    @Test
    fun `the same clickable with minimumInteractiveComponentSize passes`() {
        composeRule.setContent { Box(Modifier.minimumInteractiveComponentSize().size(24.dp).target("Small")) }

        composeRule.checkAccessibility()
    }

    @Test
    fun `a button partly scrolled out of the window still counts its full size`() {
        composeRule.setContent {
            Column(Modifier.height(100.dp).verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(90.dp))
                // 10dp of it are visible.
                Box(Modifier.size(200.dp, 48.dp).target("Cut off"))
            }
        }

        composeRule.checkAccessibility()
    }
}
