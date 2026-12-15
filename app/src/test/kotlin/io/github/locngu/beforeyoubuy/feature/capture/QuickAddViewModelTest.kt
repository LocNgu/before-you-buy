package io.github.locngu.beforeyoubuy.feature.capture

import app.cash.turbine.test
import io.github.locngu.beforeyoubuy.core.domain.capture.CaptureForm
import io.github.locngu.beforeyoubuy.core.domain.item.Decision
import io.github.locngu.beforeyoubuy.core.domain.item.DecisionType
import io.github.locngu.beforeyoubuy.core.domain.item.Item
import io.github.locngu.beforeyoubuy.core.domain.item.ItemId
import io.github.locngu.beforeyoubuy.core.domain.item.ItemKind
import io.github.locngu.beforeyoubuy.core.domain.item.ItemStatus
import io.github.locngu.beforeyoubuy.core.domain.money.Money
import io.github.locngu.beforeyoubuy.core.domain.money.MoneyParseResult
import io.github.locngu.beforeyoubuy.feature.priorities.PriorityEvent
import io.github.locngu.beforeyoubuy.testing.FakeItemRepository
import io.github.locngu.beforeyoubuy.testing.FakePolicyRepository
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QuickAddViewModelTest {
    private val berlin: ZoneId = ZoneId.of("Europe/Berlin")
    private val now = Instant.parse("2026-10-16T10:00:00Z")
    private val clock = Clock.fixed(now, berlin)

    private val items = FakeItemRepository()
    private val policies = FakePolicyRepository().also { it.items = items }
    private lateinit var viewModel: QuickAddViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = QuickAddViewModel(items, policies, clock)
        viewModel.setLocale(Locale.GERMANY)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val state get() = viewModel.uiState.value

    private fun fill(name: String, price: String) {
        viewModel.onNameChange(name)
        viewModel.onPriceChange(price)
    }

    @Test
    fun `opens with an empty form that shows no errors and can't be saved`() {
        assertFalse(state.visible)

        viewModel.open()

        assertTrue(state.visible)
        assertEquals(CaptureForm(), state.form)
        assertFalse(state.showNameMissing)
        assertNull(state.priceError)
        assertFalse(state.canSave)
        assertEquals("EUR", state.currency)
        assertEquals(LocalDate.of(2026, 10, 16), state.today)
    }

    @Test
    fun `name and price are enough to save`() = runTest {
        viewModel.open()
        fill("Camera", "120")
        assertTrue(state.canSave)

        viewModel.saved.test {
            viewModel.save()
            assertEquals(QuickAddSaved(ItemId(1), ItemKind.WANT), awaitItem())
        }

        val item = items.stored.single()
        assertEquals("Camera", item.name)
        assertEquals(Money(12_000, "EUR"), item.price)
        assertEquals(now, item.addedAt)
        // Parked on the wishlist: 30 days to wait once it's a priority, no end yet (ADR-0049).
        assertEquals(30, item.coolingOffDays)
        assertNull(item.coolingEndsAt)
        assertNull(item.prioritySlot)
        assertEquals(ItemKind.WANT, item.kind)
        assertFalse(state.visible)
    }

    @Test
    fun `prices read the German and the English way`() {
        viewModel.open()
        fill("TV", "1.234,56")
        viewModel.save()

        viewModel.setLocale(Locale.US)
        viewModel.open()
        fill("TV", "1,234.56")
        viewModel.save()

        assertEquals(listOf(Money(123_456, "EUR"), Money(123_456, "EUR")), items.stored.map { it.price })
    }

    @Test
    fun `the price shows each default tier's waiting period for a want, updating as it's typed`() {
        viewModel.open()
        viewModel.onNameChange("Thing")
        assertNull(state.waitDays)
        for ((price, days) in listOf("50" to 7, "100" to 30, "500" to 60, "1000" to 90)) {
            viewModel.onPriceChange(price)
            assertEquals("price $price", days, state.waitDays)
        }
        viewModel.onPriceChange("abc")
        assertNull(state.waitDays)
        viewModel.onPriceChange("1000")
        viewModel.onNeedChange(true)
        assertNull(state.waitDays)
    }

    @Test
    fun `make it a priority from the snackbar takes a free slot`() = runTest {
        viewModel.open()
        fill("Camera", "120")
        viewModel.save()
        val id = items.stored.single().id

        viewModel.priorityEvents.test {
            viewModel.makePriority(id)
            assertEquals(PriorityEvent.Promoted("Camera", 1), awaitItem())
        }
        assertEquals(1, items.stored.single().prioritySlot)
        assertEquals(now, items.stored.single().waitingSince)
    }

    @Test
    fun `make it a priority from the snackbar with full slots opens the head-to-head`() = runTest {
        policies.changePrioritySlots(1, emptyList(), now, ZoneOffset.UTC)
        viewModel.open()
        fill("Camera", "120")
        viewModel.save()
        viewModel.open()
        fill("Bike", "300")
        viewModel.save()
        val (camera, bike) = items.stored
        items.setPriorities(emptyList(), listOf(camera.id), now, ZoneOffset.UTC)

        viewModel.priorityEvents.test {
            viewModel.makePriority(bike.id)
            assertEquals(PriorityEvent.Compare(bike.id), awaitItem())
        }
        assertNull(items.stored.single { it.id == bike.id }.prioritySlot)
    }

    @Test
    fun `a need is added without waiting`() = runTest {
        viewModel.open()
        fill("Fridge", "600")
        viewModel.onNeedChange(true)

        viewModel.saved.test {
            viewModel.save()
            assertEquals(QuickAddSaved(ItemId(1), ItemKind.NEED), awaitItem())
        }
        assertEquals(ItemKind.NEED, items.stored.single().kind)
        assertNull(items.stored.single().coolingEndsAt)
    }

    @Test
    fun `errors show once a field was typed in`() {
        viewModel.open()

        viewModel.onNameChange("C")
        viewModel.onNameChange("")
        assertTrue(state.showNameMissing)
        assertNull(state.priceError) // untouched

        viewModel.onPriceChange("abc")
        assertEquals(MoneyParseResult.Invalid, state.priceError)
        viewModel.onPriceChange("12,345")
        assertEquals(MoneyParseResult.TooManyDecimals(2), state.priceError)
        viewModel.onPriceChange("")
        assertEquals(MoneyParseResult.Empty, state.priceError)
        assertFalse(state.canSave)

        fill("Camera", "12,34")
        assertFalse(state.showNameMissing)
        assertNull(state.priceError)
        assertTrue(state.canSave)
    }

    @Test
    fun `an invalid form isn't saved`() {
        viewModel.open()
        fill("Camera", "abc")

        viewModel.save()

        assertTrue(items.stored.isEmpty())
        assertTrue(state.visible)
    }

    @Test
    fun `optional details are stored`() {
        viewModel.open()
        fill("Camera", "120")
        viewModel.onLinkChange("https://example.com/camera")
        viewModel.onDetailsExpandedChange(true)
        viewModel.onCategoryChange("Photo")
        viewModel.onNotesChange("The small one")
        viewModel.onTargetDateChange(LocalDate.of(2026, 12, 24))
        assertTrue(state.detailsExpanded)

        viewModel.save()

        val item = items.stored.single()
        assertEquals("https://example.com/camera", item.link)
        assertEquals("Photo", item.category)
        assertEquals("The small one", item.notes)
        assertEquals(LocalDate.of(2026, 12, 24), item.targetDate)
    }

    @Test
    fun `opens prefilled, showing what's wrong with a prefilled price`() {
        viewModel.open(QuickAddPrefill(name = "Camera", price = "about 120", link = "https://example.com/camera"))

        assertEquals(CaptureForm(name = "Camera", price = "about 120", link = "https://example.com/camera"), state.form)
        assertEquals(MoneyParseResult.Invalid, state.priceError)
        assertFalse(state.showNameMissing)
    }

    @Test
    fun `closing discards the form and reopening starts empty`() {
        viewModel.open()
        fill("Camera", "120")
        viewModel.onDetailsExpandedChange(true)

        viewModel.dismiss()
        assertFalse(state.visible)
        assertTrue(items.stored.isEmpty())

        viewModel.open()
        assertEquals(CaptureForm(), state.form)
        assertFalse(state.detailsExpanded)
        assertFalse(state.canSave)
    }

    @Test
    fun `saving twice stores one item`() {
        viewModel.open()
        fill("Camera", "120")

        viewModel.save()
        viewModel.save()

        assertEquals(1, items.stored.size)
    }

    @Test
    fun `a failed save leaves the form open and usable`() {
        // The failure itself still surfaces, as the coroutine's uncaught exception. runTest collects it and rethrows
        // it at the end; outside one it would be handed to whichever test runs next.
        val thrown = assertThrows(IllegalStateException::class.java) {
            runTest {
                viewModel.open()
                fill("Camera", "120")
                items.failNextAdd = true

                viewModel.save()

                assertTrue(state.visible)
                assertTrue(state.canSave)
                viewModel.onNameChange("Camera 2")
                assertEquals("Camera 2", state.form.name)
                assertTrue(items.stored.isEmpty())
            }
        }
        assertEquals("Storing failed", thrown.message)
    }

    @Test
    fun `nothing can be saved before the UI's locale is known`() {
        val fresh = QuickAddViewModel(items, policies, clock)
        fresh.open()
        fresh.onNameChange("Camera")
        fresh.onPriceChange("120")

        assertFalse(fresh.uiState.value.canSave)
        fresh.save()
        assertTrue(items.stored.isEmpty())
    }

    @Test
    fun `the cursor starts in the price when a share filled in only the name`() {
        viewModel.open()
        assertEquals(QuickAddField.NAME, state.startField)

        viewModel.open(QuickAddPrefill(name = "Headphones", link = "https://example.com/p"))
        assertEquals(QuickAddField.PRICE, state.startField)

        viewModel.open(QuickAddPrefill(link = "https://example.com/p"))
        assertEquals(QuickAddField.NAME, state.startField)

        viewModel.open(QuickAddPrefill(name = "Headphones", price = "120"))
        assertEquals(QuickAddField.NAME, state.startField)
    }

    @Test
    fun `openOnce opens only the first time and then says whether the sheet is still open`() {
        assertTrue(viewModel.openOnce(QuickAddPrefill(name = "Headphones")))
        viewModel.onPriceChange("120")

        // Recreated, e.g. rotated: what was typed stays.
        assertTrue(viewModel.openOnce(QuickAddPrefill(name = "Headphones")))
        assertEquals("120", state.form.price)

        // Closed: recreating doesn't open it again.
        viewModel.dismiss()
        assertFalse(viewModel.openOnce(QuickAddPrefill(name = "Headphones")))
        assertFalse(state.visible)
    }

    @Test
    fun `closing while saving waits for the save`() {
        viewModel.open()
        fill("Camera", "120")
        val gate = CompletableDeferred<Unit>()
        items.addGate = gate

        viewModel.save()
        viewModel.dismiss()
        assertTrue(state.visible)

        gate.complete(Unit)
        assertFalse(state.visible)
        assertEquals(1, items.stored.size)
    }

    /** Stores an item with [category] and ends it as [status], so it's in history. */
    private suspend fun ended(name: String, category: String, status: ItemStatus) {
        val id = items.add(Item(ItemId.NEW, name, Money(5_000, "EUR"), now, coolingOffDays = 30, category = category))
        val stored = items.stored.single { it.id == id }
        val type = if (status == ItemStatus.PURCHASED) DecisionType.BUY else DecisionType.REJECT
        val price = if (status == ItemStatus.PURCHASED) stored.price else null
        items.recordDecision(stored, Decision(type, now, actualPrice = price), stored.copy(status = status))
    }

    @Test
    fun `suggests the categories of active and history items, de-duplicated`() = runTest {
        items.add(Item(ItemId.NEW, "Camera", Money(90_000, "EUR"), now, coolingOffDays = 30, category = "Photo"))
        ended("Bike", "garden", ItemStatus.PURCHASED)
        ended("Lamp", "Books", ItemStatus.REJECTED)
        ended("Vase", " PHOTO", ItemStatus.REJECTED)

        viewModel.open()

        assertEquals(listOf("Books", "garden", "Photo"), state.categories)
    }
}
