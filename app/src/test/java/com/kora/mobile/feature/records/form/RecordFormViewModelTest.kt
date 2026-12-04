package com.kora.mobile.feature.records.form

import androidx.lifecycle.SavedStateHandle
import com.kora.mobile.data.records.LinkOption
import com.kora.mobile.data.records.RecordResult
import com.kora.mobile.domain.model.FieldSchema
import com.kora.mobile.domain.model.KoraError
import com.kora.mobile.domain.records.FieldProblemKind
import com.kora.mobile.domain.records.RecordAccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** Create and edit, with every way a save can end, against the real record types and Engine answers. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class RecordFormViewModelTest {
    @Before fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun resetMain() = Dispatchers.resetMain()

    private val online = MutableStateFlow(true)
    private val links = FakeLinkSource()
    private var keys = 0
    private val clock = Clock.fixed(Instant.parse("2026-12-04T10:00:00Z"), ZoneOffset.UTC)

    private fun services(repository: FakeFormRepository) =
        FormServices(repository, links, online, clock) { "key-${++keys}" }

    private fun open(
        repository: FakeFormRepository,
        type: String = "expense",
        name: String? = null,
        saved: SavedStateHandle = SavedStateHandle(),
    ) = RecordFormViewModel(FormTarget(FormFixtures.scope, type, name), services(repository), saved)

    private fun productRepository() =
        FakeFormRepository(mapOf("product" to FormFixtures.withRows, "Product Price" to FormFixtures.rowType))

    private fun RecordFormViewModel.fillExpense() {
        onChange("payee", "Fixture Supplier")
        onChange("amount", "1300")
        onChange("reason", "Electricity token")
    }

    @Test fun aNewFormStartsFromTheFieldDefaults() {
        val vm = open(FakeFormRepository())
        val ui = vm.state.value
        assertEquals(FormLoad.Ready, ui.load)
        assertTrue(ui.isNew)
        assertEquals("2026-12-04", ui.values["expense_date"])
        assertEquals("Cash", ui.values["payment_method"])
        assertEquals("Stock purchase", ui.values["category"])
        assertFalse(ui.dirty)
        assertTrue(ui.canSave)
    }

    @Test fun aTypeWithRowsLoadsItsChildTypeForTheSave() {
        val repository = productRepository()
        val ui = open(repository, "product").state.value
        assertEquals(setOf("Product Price"), ui.childTypes.keys)
        assertEquals("Active", ui.values["status"])
    }

    @Test fun typingClearsThatFieldsProblemOnly() =
        runTest {
            val vm = open(FakeFormRepository())
            vm.save()
            assertEquals(FieldProblemKind.Required, (vm.state.value.issues["payee"] as FieldIssue.Checked).problem.kind)
            vm.onChange("payee", "Fixture Supplier")
            assertNull(vm.state.value.issues["payee"])
            val remaining = vm.state.value.issues
            assertTrue(remaining.containsKey("amount"))
            assertTrue(vm.state.value.dirty)
        }

    @Test fun nothingIsSentWhileTheFormIsIncomplete() {
        val repository = FakeFormRepository()
        val vm = open(repository)
        vm.save()
        assertTrue(repository.creates.isEmpty())
        assertEquals(setOf("payee", "amount", "reason"), vm.state.value.issues.keys)
        assertEquals("payee", vm.state.value.firstProblem)
        assertEquals(3, vm.state.value.problemCount)
    }

    @Test fun theCountIsWorkedOutAgainOnEveryBlockedSave() {
        val vm = open(FakeFormRepository())
        vm.save()
        assertEquals(3, vm.state.value.problemCount)
        assertEquals(1, vm.state.value.refusedSaves)
        vm.onChange("payee", "Fixture Supplier")
        vm.onChange("amount", "1300")
        assertEquals(1, vm.state.value.problemCount)
        vm.save()
        assertEquals(1, vm.state.value.problemCount)
        assertEquals("reason", vm.state.value.firstProblem)
        assertEquals(2, vm.state.value.refusedSaves)
        vm.save()
        assertEquals("the same problems still count as a new refusal", 3, vm.state.value.refusedSaves)
    }

    @Test fun aSavedNewRecordSendsTheBodyOnceAndSaysItsName() =
        runTest {
            val repository = FakeFormRepository()
            val vm = open(repository)
            vm.fillExpense()
            vm.save()
            val (type, body, key) = repository.creates.single()
            assertEquals("expense", type)
            assertEquals("Fixture Supplier", body.getString("payee"))
            assertEquals("1300", body.get("amount").toString())
            assertEquals("2026-12-04", body.getString("expense_date"))
            assertEquals("key-1", key)
            assertEquals("EXPE-0009", vm.savedName.first())
            assertFalse(vm.state.value.saving)
            assertFalse(vm.state.value.dirty)
        }

    @Test fun theEnginesFieldMessagesLandUnderTheirFields() {
        val repository = FakeFormRepository()
        repository.createResult = FormFixtures.invalid("a/create-error-constraint.json")
        val vm = open(repository)
        vm.fillExpense()
        vm.save()
        val ui = vm.state.value
        assertTrue(ui.issues.values.all { it is FieldIssue.Said })
        assertTrue(ui.issues.isNotEmpty())
        assertEquals(ui.issues.size, ui.problemCount)
        assertFalse(ui.saving)
        vm.save()
        assertEquals("a refused save gets a fresh key", "key-2", repository.creates.last().third)
    }

    @Test fun aChildRowMessageLandsOnItsTable() {
        val repository = productRepository()
        repository.createResult = FormFixtures.invalid("b/create-error-child.json")
        val vm = open(repository, "product")
        vm.onChange("product_name", "Fixture item")
        vm.onChange("selling_price", "10")
        vm.save()
        assertEquals(setOf("prices"), vm.state.value.tableIssues.keys)
        assertEquals("prices", vm.state.value.firstProblem)
    }

    @Test fun editingKeepsTheLoadedVersionAndSendsItBack() {
        val repository = FakeFormRepository()
        repository.record = RecordResult.Ok(FormFixtures.record("a/record.json"))
        val vm = open(repository, name = "EXPE-0001")
        val ui = vm.state.value
        assertFalse(ui.isNew)
        assertEquals("Fixture Supplier", ui.values["payee"])
        vm.onChange("payee", "Another Supplier")
        vm.save()
        val request = repository.updates.single()
        assertEquals("EXPE-0001", request.name)
        assertEquals("2026-12-04T13:55:56.990939Z", request.version)
        assertEquals("Another Supplier", request.body.getString("payee"))
        assertEquals("key-1", request.idempotencyKey)
    }

    @Test fun aRecordThatIsGoneOrRefusedDoesNotOpen() {
        val gone = FakeFormRepository().apply { record = RecordResult.NotFound }
        assertEquals(FormLoad.NotFound, open(gone, name = "EXPE-0404").state.value.load)
        val refused = FakeFormRepository().apply { record = RecordResult.Refused(403) }
        assertEquals(FormLoad.Refused, open(refused, name = "EXPE-0001").state.value.load)
        val none = FakeFormRepository(emptyMap())
        assertEquals(FormLoad.NotFound, open(none).state.value.load)
        val unreachable = FakeFormRepository().apply { record = RecordResult.Offline }
        assertEquals(FormLoad.Offline, open(unreachable, name = "EXPE-0001").state.value.load)
    }

    @Test fun aConflictOffersReloadAndReloadDropsWhatWasTyped() {
        val repository = FakeFormRepository()
        repository.record = RecordResult.Ok(FormFixtures.record("a/record.json"))
        repository.updateResult = RecordResult.Conflict
        val vm = open(repository, name = "EXPE-0001")
        vm.onChange("payee", "Mine")
        vm.save()
        assertEquals(FormNotice.Conflict, vm.state.value.notice)
        vm.reload()
        assertNull(vm.state.value.notice)
        assertEquals("Fixture Supplier", vm.state.value.values["payee"])
        assertFalse(vm.state.value.dirty)
    }

    @Test fun offlineKeepsWhatWasTypedAndSendsNothing() {
        val repository = FakeFormRepository()
        val vm = open(repository)
        vm.fillExpense()
        online.value = false
        assertTrue(vm.state.value.offline)
        assertFalse(vm.state.value.canSave)
        vm.save()
        assertTrue(repository.creates.isEmpty())
        assertEquals("Fixture Supplier", vm.state.value.values["payee"])
        online.value = true
        assertTrue(vm.state.value.canSave)
    }

    @Test fun aLostAnswerWaitsAsOfflineAndRetriesWithTheSameKey() {
        val repository = FakeFormRepository()
        repository.createResult = RecordResult.Offline
        val vm = open(repository)
        vm.fillExpense()
        vm.save()
        assertTrue(vm.state.value.offline)
        assertEquals("Fixture Supplier", vm.state.value.values["payee"])
        online.value = false
        online.value = true
        repository.createResult = RecordResult.Ok(JSONObject().put("name", "EXPE-0010"))
        vm.save()
        assertEquals(listOf("key-1", "key-1"), repository.creates.map { it.third })
    }

    @Test fun aFailureKeepsTheKeyUntilTheFormChanges() {
        val repository = FakeFormRepository()
        repository.createResult = RecordResult.Failed(KoraError("http_500", "oops", 500, null, true))
        val vm = open(repository)
        vm.fillExpense()
        vm.save()
        assertEquals(FormNotice.Failed, vm.state.value.notice)
        vm.save()
        vm.onChange("reason", "Edited")
        vm.save()
        assertEquals(listOf("key-1", "key-1", "key-2"), repository.creates.map { it.third })
    }

    @Test fun aRefusedSaveSaysSo() {
        val repository = FakeFormRepository()
        repository.createResult = RecordResult.Refused(403)
        val vm = open(repository)
        vm.fillExpense()
        vm.save()
        assertEquals(FormNotice.Refused, vm.state.value.notice)
    }

    @Test fun pickingALinkFillsTheFieldsLinkedToIt() {
        val repository = FakeFormRepository()
        links.fetched = mapOf("CURR-0001" to LinkedRecord("KES", mapOf("rate_to_base" to 129.5)))
        val vm = open(repository)
        val type = checkNotNull(vm.state.value.type)
        val field = type.fields.first { it.fieldname == "currency" }
        vm.onLinkPicked(field, LinkOption("CURR-0001", "KES"))
        assertEquals("CURR-0001", vm.state.value.values["currency"])
        assertEquals("KES", vm.state.value.linkLabels["currency"])
        assertEquals(129.5, vm.state.value.values["exchange_rate"])
        vm.onLinkPicked(field, null)
        assertNull(vm.state.value.values["currency"])
        val labels = vm.state.value.linkLabels
        assertFalse(labels.containsKey("currency"))
    }

    @Test fun anEditedRecordShowsItsLinkLabelAfterOpening() {
        val repository = FakeFormRepository()
        repository.record = RecordResult.Ok(FormFixtures.record("a/record.json"))
        links.fetched = mapOf("CURR-0001" to LinkedRecord("KES"))
        val vm = open(repository, name = "EXPE-0001")
        assertEquals("KES", vm.state.value.linkLabels["currency"])
    }

    @Test fun typedValuesSurviveTheProcessBeingKilled() {
        val repository = FakeFormRepository()
        val handle = SavedStateHandle()
        open(repository, saved = handle).apply {
            onChange("payee", "Typed before the kill")
            onChange("amount", "55")
        }
        val reborn = open(repository, saved = handle)
        assertEquals("Typed before the kill", reborn.state.value.values["payee"])
        assertEquals("55", reborn.state.value.values["amount"])
        assertTrue(reborn.state.value.dirty)
    }

    @Test fun aFormWithAFieldThePhoneCannotFillCannotBeSaved() {
        val odd = FieldSchema("signature", "Signature", "Signature", reqd = true)
        val type = FormFixtures.flat.let { it.copy(fields = it.fields + odd) }
        val vm = open(FakeFormRepository(mapOf("expense" to type)))
        assertFalse(vm.state.value.supported)
        assertFalse(vm.state.value.canSave)
        vm.fillExpense()
        vm.save()
        assertEquals(FormLoad.Ready, vm.state.value.load)
    }

    @Test fun withoutCreateRightsOrOnAnOwnedTypeNothingIsSaved() {
        val readOnly = FormFixtures.flat.let { it.copy(permissions = it.permissions.copy(create = false)) }
        assertFalse(open(FakeFormRepository(mapOf("expense" to readOnly))).state.value.canSave)
        val owned =
            FormFixtures.flat.copy(access = RecordAccess.OwnerControlled("module"))
        assertFalse(open(FakeFormRepository(mapOf("expense" to owned))).state.value.canSave)
    }

    @Test fun aNewKeyIsNotAskedForUntilThereIsSomethingToSend() {
        val vm = open(FakeFormRepository())
        vm.save()
        assertEquals(0, keys)
        assertNotEquals(FormLoad.Loading, vm.state.value.load)
    }
}
