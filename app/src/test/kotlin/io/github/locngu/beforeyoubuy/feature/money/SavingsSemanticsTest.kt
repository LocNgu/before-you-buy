package io.github.locngu.beforeyoubuy.feature.money

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.locngu.beforeyoubuy.core.domain.home.homeOverviewOf
import io.github.locngu.beforeyoubuy.core.domain.item.Item
import io.github.locngu.beforeyoubuy.core.domain.item.ItemId
import io.github.locngu.beforeyoubuy.core.domain.money.Money
import io.github.locngu.beforeyoubuy.core.domain.pool.Savings
import io.github.locngu.beforeyoubuy.core.domain.wishlist.wishlistOf
import io.github.locngu.beforeyoubuy.feature.home.HomeContent
import io.github.locngu.beforeyoubuy.feature.home.HomeUiState
import io.github.locngu.beforeyoubuy.feature.wishlist.WishlistContent
import io.github.locngu.beforeyoubuy.feature.wishlist.WishlistUiState
import io.github.locngu.beforeyoubuy.testing.asPriority
import io.github.locngu.beforeyoubuy.ui.theme.BeforeYouBuyTheme
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Screen readers get what is set aside for a priority as part of its row, on Home and on the wishlist (#30): one stop
 * that opens the item and says the amounts, and no bar left that would announce a bare percentage on its own.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "en-w411dp-h891dp-xxhdpi")
class SavingsSemanticsTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val now = Instant.parse("2026-10-16T10:00:00Z")
    private val bike = Item(
        id = ItemId(1),
        name = "Road bike",
        price = Money(189_000, "EUR"),
        addedAt = now.minusSeconds(40L * 24 * 3600),
        coolingOffDays = 30
    ).asPriority(now.plusSeconds(12L * 24 * 3600))
    private val savings = Savings(setUp = true, required = true, byItem = mapOf(bike.id to Money(60_000, "EUR")))

    // "€600 of €1,890 set aside · €1,290 to go": only the savings line has the dot.
    private val amounts = hasText(" set aside · ", substring = true)

    private fun assertAmountsAreReadWithTheRow() {
        composeRule.onNode(amounts).assert(hasClickAction()).assert(hasText("Road bike", substring = true))
        composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
            .assertCountEquals(0)
    }

    @Test
    fun `on Home the amounts are part of the priority's row`() {
        composeRule.setContent {
            BeforeYouBuyTheme {
                HomeContent(
                    state = HomeUiState(homeOverviewOf(listOf(bike), emptyMap(), savings, now, ZoneOffset.UTC), null),
                    onAdd = {},
                    onOpenDecision = {},
                    onOpenWishlist = {},
                    onOpenHistory = {},
                    onOpenSettings = {},
                    onOpenFunMoney = {},
                    onOpenItem = {},
                    snackbarHostState = SnackbarHostState()
                )
            }
        }

        assertAmountsAreReadWithTheRow()
    }

    @Test
    fun `on the wishlist the amounts are part of the item's row`() {
        composeRule.setContent {
            BeforeYouBuyTheme {
                WishlistContent(
                    WishlistUiState(
                        wishlistOf(listOf(bike), emptyMap(), savings, now, ZoneOffset.UTC),
                        active = listOf(bike)
                    ),
                    onAdd = {},
                    onOpenItem = {},
                    snackbarHostState = SnackbarHostState()
                )
            }
        }

        assertAmountsAreReadWithTheRow()
    }
}
