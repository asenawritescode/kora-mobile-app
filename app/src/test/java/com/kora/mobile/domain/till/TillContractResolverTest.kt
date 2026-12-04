package com.kora.mobile.domain.till

import androidx.test.core.app.ApplicationProvider
import com.kora.mobile.core.contracts.EngineApplicationCatalog
import com.kora.mobile.core.contracts.EngineContractDecoder
import com.kora.mobile.core.contracts.decodeApplicationCatalog
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** Fixtures in src/test/resources/till are the Engine's register view and application catalogue, copied as JSON. */
@RunWith(RobolectricTestRunner::class)
class TillContractResolverTest {
    private fun text(path: String) =
        javaClass.classLoader!!.getResourceAsStream(path)!!.use { it.readBytes().toString(Charsets.UTF_8) }

    private fun manifest() = JSONObject(text("till/register-manifest.json"))

    private fun catalogJson() = JSONObject(text("till/application-catalog.json"))

    private fun decode(json: JSONObject): EngineApplicationCatalog =
        EngineContractDecoder
            .fromAssets(
                ApplicationProvider.getApplicationContext(),
            ).decodeApplicationCatalog(json.toString())

    private fun resolve(
        catalog: JSONObject = catalogJson(),
        manifest: JSONObject = manifest(),
    ): TillContractResult = TillContractResolver.resolve(manifest, decode(catalog))

    private fun resolved(result: TillContractResult): TillContract =
        (result as? TillContractResult.Resolved ?: error("unresolved: $result")).contract

    private fun JSONObject.operations(): MutableList<JSONObject> =
        getJSONArray("published_operations").let { a ->
            (0 until a.length()).map { a.getJSONObject(it) }.toMutableList()
        }

    private fun JSONObject.withOperations(list: List<JSONObject>): JSONObject =
        apply { put("published_operations", JSONArray(list)) }

    private fun without(vararg names: String): JSONObject {
        val json = catalogJson()
        return json.withOperations(
            json.operations().filter { op ->
                names.none { op.getString("operation_ref").endsWith("~$it") }
            },
        )
    }

    private fun duplicating(name: String): JSONObject {
        val json = catalogJson()
        val list = json.operations()
        val original = list.first { it.getString("operation_ref").endsWith("~$name") }
        val copy = JSONObject(original.toString()).put("operation_ref", original.getString("operation_ref") + "_copy")
        return json.withOperations(list + copy)
    }

    @Test
    fun fullContractIsFoundFromTheViewAndCatalogue() {
        val contract = resolved(resolve())
        assertEquals("item_search", contract.items.name)
        assertEquals("item_categories", contract.categories?.name)
        assertEquals("item_stock", contract.stock?.name)
        assertEquals("item_name", contract.finderBindings["title"])
        assertEquals("price", contract.finderBindings["price"])
        assertEquals("my_session", contract.session.name)
        assertEquals("my_registers", contract.registers?.name)
        assertEquals(
            mapOf("register" to "register", "location" to "location", "till_session" to "name"),
            contract.saleContext,
        )
        assertTrue("term" in contract.items.inputs)
        assertEquals("held_sales", contract.heldSales?.name)
        assertEquals("sale_items", contract.saleItems?.name)
        assertEquals("x_report", contract.shiftSummary?.name)
        assertEquals("expected_cash", contract.expectedCash?.name)
        assertEquals("last_close", contract.lastClose?.name)
        assertEquals(listOf("closed_session", "my_closed_session"), contract.closedRows.map { it.name })
        val ops = contract.operations
        assertEquals("pos.core~pos.checkout~record_sale", ops.recordSale?.ref)
        assertEquals("pos.core~pos.checkout~reserve_numbers", ops.reserveNumbers?.ref)
        assertEquals("pos.core~pos.checkout~hold_sale", ops.holdSale?.ref)
        assertEquals("pos.core~pos.checkout~delete_held_sale", ops.deleteHeldSale?.ref)
        assertEquals("pos.core~pos.checkout~void_sale", ops.voidSale?.ref)
        assertEquals("pos.core~pos.checkout~return_sale", ops.returnSale?.ref)
        assertEquals(
            listOf("Damaged", "Wrong item", "Changed their mind", "Other"),
            ops.returnSale
                ?.inputs
                ?.get("reason")
                ?.options,
        )
    }

    @Test
    fun openAndCloseFollowTheSessionRowFields() {
        val ops = resolved(resolve()).operations
        val open = ops.open!!
        assertEquals("pos.core~pos.drawer~open_session", open.operation.ref)
        assertEquals("opening_float", open.amountField)
        assertEquals("number", open.amountType)
        assertEquals(setOf("register", "location"), open.chosen.toSet())
        assertEquals(setOf("opening_note", "opening_counts"), open.optionalInputs.toSet())
        val close = ops.close!!
        assertEquals("pos.core~pos.drawer~close_session", close.operation.ref)
        assertEquals("closing_count", close.countField)
        assertEquals(listOf("shift"), close.sessionFields)
        assertEquals(
            setOf("difference_reason", "difference_note", "left_in_drawer", "closing_counts"),
            close.difference.keys,
        )
        assertTrue(close.differenceReasons.isNotEmpty())
    }

    @Test
    fun cashInAndOutAreSeparateOperationsWithTheirOwnReasons() {
        val ops = resolved(resolve()).operations
        assertEquals("pos.core~pos.drawer~record_pay_in", ops.payIn?.operation?.ref)
        assertEquals("pos.core~pos.drawer~record_pay_out", ops.payOut?.operation?.ref)
        assertEquals("till_session", ops.payIn?.sessionField)
        assertNotEquals(ops.payIn?.reasons, ops.payOut?.reasons)
        assertEquals(false, ops.payIn?.takesDirection)
    }

    @Test
    fun theSupersededDirectionOperationServesBothWhenThePairIsGone() {
        val ops = resolved(resolve(without("record_pay_in", "record_pay_out"))).operations
        assertEquals("pos.core~pos.drawer~record_cash_movement", ops.payIn?.operation?.ref)
        assertEquals(ops.payIn, ops.payOut)
        assertEquals(true, ops.payIn?.takesDirection)
    }

    @Test
    fun missingOptionalOperationsAreNullAndTheRestStillResolve() {
        val cases =
            listOf<Pair<String, (TillOperations) -> Any?>>(
                "reserve_numbers" to { it.reserveNumbers },
                "hold_sale" to { it.holdSale },
                "delete_held_sale" to { it.deleteHeldSale },
                "void_sale" to { it.voidSale },
                "return_sale" to { it.returnSale },
                "record_pay_in" to { it.payIn },
                "record_pay_out" to { it.payOut },
                "open_session" to { it.open },
                "close_session" to { it.close },
            )
        for ((name, read) in cases) {
            val ops = resolved(resolve(without(name, "record_cash_movement"))).operations
            assertNull("$name should be hidden", read(ops))
            assertNotNull(
                "others must stay",
                ops.holdSale.takeIf { name != "hold_sale" } ?: ops.reserveNumbers.takeIf { name != "reserve_numbers" },
            )
        }
    }

    @Test
    fun noOperationsAtAllStillGivesTheSellingQueries() {
        val contract =
            resolved(
                resolve(
                    without(
                        "reserve_numbers",
                        "hold_sale",
                        "delete_held_sale",
                        "void_sale",
                        "return_sale",
                        "record_pay_in",
                        "record_pay_out",
                        "record_cash_movement",
                        "open_session",
                        "close_session",
                    ),
                ),
            )
        assertEquals(
            TillOperations(null, null, contract.operations.recordSale, null, null, null, null, null, null, null),
            contract.operations,
        )
        assertNotNull(contract.operations.recordSale)
        assertEquals("item_search", contract.items.name)
    }

    private fun skipped(result: TillContractResult): List<ContractProblem> =
        (result as? TillContractResult.Resolved ?: error("unresolved: $result")).skipped

    private fun withQueries(
        json: JSONObject,
        change: (List<JSONObject>) -> List<JSONObject>,
    ): JSONObject {
        val array = json.getJSONArray("published_queries")
        val rows = (0 until array.length()).map { array.getJSONObject(it) }
        return json.put("published_queries", JSONArray(change(rows)))
    }

    private fun copyOfQuery(
        json: JSONObject,
        name: String,
        edit: JSONObject.() -> Unit = {},
    ): JSONObject =
        withQueries(json) { list ->
            val original = list.first { it.getString("name") == name }
            list + JSONObject(original.toString()).put("name", "${name}_copy").apply(edit)
        }

    @Test
    fun twoCandidatesForAnOptionalOperationHideTheFeatureAndTheTillStillOpens() {
        val cases =
            listOf<Triple<String, ContractRole, (TillOperations) -> Any?>>(
                Triple("reserve_numbers", ContractRole.ReserveNumbers) { it.reserveNumbers },
                Triple("hold_sale", ContractRole.HoldSale) { it.holdSale },
                Triple("delete_held_sale", ContractRole.DeleteHeldSale) { it.deleteHeldSale },
                Triple("void_sale", ContractRole.VoidSale) { it.voidSale },
                Triple("return_sale", ContractRole.ReturnSale) { it.returnSale },
                Triple("open_session", ContractRole.Open) { it.open },
                Triple("close_session", ContractRole.Close) { it.close },
            )
        for ((name, role, read) in cases) {
            val result = resolve(duplicating(name))
            assertNull("$name is ambiguous, so hidden", read(resolved(result).operations))
            val problem = skipped(result).single() as ContractProblem.Ambiguous
            assertEquals(role, problem.role)
            assertTrue(problem.candidates.any { it.endsWith("~${name}_copy") })
            assertEquals("item_search", resolved(result).items.name)
        }
    }

    @Test
    fun twoCandidatesForAnOptionalQueryHideTheFeatureAndTheTillStillOpens() {
        val cases =
            listOf<Triple<String, ContractRole, (TillContract) -> Any?>>(
                Triple("held_sales", ContractRole.HeldSales) { it.heldSales },
                Triple("sale_items", ContractRole.SaleItems) { it.saleItems },
                Triple("x_report", ContractRole.ShiftSummary) { it.shiftSummary },
                Triple("expected_cash", ContractRole.ExpectedCash) { it.expectedCash },
                Triple("last_close", ContractRole.LastClose) { it.lastClose },
            )
        for ((name, role, read) in cases) {
            val result = resolve(copyOfQuery(catalogJson(), name))
            assertNull("$name is ambiguous, so hidden", read(resolved(result)))
            assertEquals(
                ContractProblem.Ambiguous(role, listOf(name, "${name}_copy")),
                skipped(result).single(),
            )
            assertEquals("my_session", resolved(result).session.name)
        }
    }

    @Test
    fun aQueryTheSessionCannotFillLosesToOneItCan() {
        // today_totals gets the shift summary's fields but asks for `since`, which the session cannot fill.
        val result =
            resolve(
                withQueries(catalogJson()) { list ->
                    list.map {
                        if (it.getString("name") == "today_totals") {
                            it.put("allowed_fields", JSONArray(listOf("register", "status", "sale_count", "total")))
                        } else {
                            it
                        }
                    }
                },
            )
        assertEquals("x_report", resolved(result).shiftSummary?.name)
        assertTrue(skipped(result).isEmpty())
    }

    @Test
    fun aClosedRowsListKeepsEveryClosedSessionQuery() {
        val result = resolve()
        assertEquals(listOf("closed_session", "my_closed_session"), resolved(result).closedRows.map { it.name })
        assertTrue(skipped(result).isEmpty())
    }

    @Test
    fun twoCashInQueriesWithNoDirectionHideCashInAndTheTillStillOpens() {
        val result = resolve(duplicating("record_pay_in"))
        assertEquals(setOf(ContractRole.PayIn), skipped(result).mapNotNull { it.role }.toSet())
        assertNull(resolved(result).operations.payIn)
        val payOut = resolved(result).operations.payOut
        assertEquals("pos.core~pos.drawer~record_pay_out", payOut?.operation?.ref)
    }

    @Test
    fun anAmbiguousOrMissingSaleOperationIsFatal() {
        val bare = manifest()
        bare
            .getJSONObject("spec")
            .getJSONObject("layout")
            .getJSONArray("children")
            .getJSONObject(2)
            .getJSONObject("props")
            .getJSONObject("bindings")
            .remove("submit_operation_ref")
        assertEquals(
            listOf(
                ContractProblem.Ambiguous(
                    ContractRole.RecordSale,
                    listOf("pos.core~pos.checkout~record_sale", "pos.core~pos.checkout~record_sale_copy"),
                ),
            ),
            (resolve(duplicating("record_sale"), bare) as TillContractResult.Unresolved).problems,
        )
        assertEquals(
            listOf(ContractProblem.Missing(ContractRole.RecordSale)),
            (resolve(without("record_sale"), bare) as TillContractResult.Unresolved).problems,
        )
        assertEquals(
            listOf(ContractProblem.Missing(ContractRole.RecordSale)),
            (resolve(without("record_sale")) as TillContractResult.Unresolved).problems,
        )
    }

    @Test
    fun problemsCarryAShortCodeForSupport() {
        val cases =
            listOf(
                ContractProblem.Missing(ContractRole.Items) to "items",
                ContractProblem.Missing(ContractRole.RecordSale) to "record_sale",
                ContractProblem.Ambiguous(ContractRole.Session, emptyList()) to "session",
                ContractProblem.NotRegisterLayout to "layout",
            )
        for ((problem, code) in cases) assertEquals(code, problem.code)
    }

    @Test
    fun theSaleOperationComesFromTheTenderBindingWhenTheViewNamesOne() {
        val unpublished = manifest()
        val tender =
            unpublished
                .getJSONObject("spec")
                .getJSONObject("layout")
                .getJSONArray("children")
                .getJSONObject(2)
        tender
            .getJSONObject(
                "props",
            ).getJSONObject("bindings")
            .put("submit_operation_ref", "pos.core~pos.checkout~gone")
        assertEquals(
            listOf(ContractProblem.Missing(ContractRole.RecordSale)),
            (resolve(manifest = unpublished) as TillContractResult.Unresolved).problems,
        )
    }

    @Test
    fun theSaleOperationIsFoundByShapeWhenTheViewNamesNone() {
        val bare = manifest()
        val tender =
            bare
                .getJSONObject("spec")
                .getJSONObject("layout")
                .getJSONArray("children")
                .getJSONObject(2)
        tender.getJSONObject("props").getJSONObject("bindings").remove("submit_operation_ref")
        assertEquals("pos.core~pos.checkout~record_sale", resolved(resolve(manifest = bare)).operations.recordSale?.ref)
    }

    @Test
    fun theTillCannotRunWithoutItsItemsOrSessionQuery() {
        val noItems = catalogJson()
        noItems.put(
            "published_queries",
            JSONArray(
                (0 until noItems.getJSONArray("published_queries").length())
                    .map {
                        noItems.getJSONArray("published_queries").getJSONObject(it)
                    }.filter {
                        it.getString("name") !=
                            "item_search"
                    },
            ),
        )
        assertEquals(
            listOf(ContractProblem.Missing(ContractRole.Items)),
            (resolve(noItems) as TillContractResult.Unresolved).problems,
        )
        val noSession = catalogJson()
        noSession.put(
            "published_queries",
            JSONArray(
                (0 until noSession.getJSONArray("published_queries").length())
                    .map {
                        noSession.getJSONArray("published_queries").getJSONObject(it)
                    }.filter {
                        it.getString("name") !=
                            "my_session"
                    },
            ),
        )
        assertEquals(
            listOf(ContractProblem.Missing(ContractRole.Session)),
            (resolve(noSession) as TillContractResult.Unresolved).problems,
        )
    }

    @Test
    fun aPageThatIsNotARegisterLayoutIsRefused() {
        val page = manifest()
        page.getJSONObject("spec").getJSONObject("layout").put("type", "single")
        assertEquals(
            listOf(ContractProblem.NotRegisterLayout),
            (resolve(manifest = page) as TillContractResult.Unresolved).problems,
        )
    }

    @Test
    fun mainCodeNamesNoBusinessVertical() {
        val dir = File("src/main/java/com/kora/mobile/domain/till")
        val banned =
            Regex(
                "\\b(pos|shop|retail|grocery|fuel|pharmacy|restaurant|petrol|mpesa|jogoo)\\b",
                RegexOption.IGNORE_CASE,
            )
        val files = dir.listFiles { f -> f.extension == "kt" }.orEmpty()
        assertTrue("sources not found at ${dir.absolutePath}", files.isNotEmpty())
        for (file in files) assertNull(file.name, banned.find(file.readText())?.value)
    }
}
