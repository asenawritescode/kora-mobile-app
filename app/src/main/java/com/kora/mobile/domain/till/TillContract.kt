package com.kora.mobile.domain.till

/** A published query the till reads: where it lives, the fields its rows carry and the names of its inputs. */
data class QueryRef(
    val ownerModuleId: String,
    val name: String,
    val fields: List<String>,
    val inputs: List<String>,
    val pageLimit: Int,
    /** The meaning token the Engine published for this query, or null. */
    val meaning: String? = null,
)

/** One input of a published operation, from its schema: the JSON type and the allowed values, if listed. */
data class InputSpec(
    val type: String?,
    val options: List<String>,
    /** For a list input: the fields of one entry. */
    val entry: Map<String, InputSpec> = emptyMap(),
)

/** A published operation the till can run: its reference and the inputs its schema takes. */
data class OperationRef(
    val ref: String,
    val ownerModuleId: String,
    val inputs: Map<String, InputSpec>,
    /** The meaning token the Engine published for this operation, or null. */
    val meaning: String? = null,
    /** Published meanings of input values: input path (`name` or `list.field`) to input value to token. */
    val valueMeanings: Map<String, Map<String, String>> = emptyMap(),
)

/**
 * Opens a till session. [chosen] are inputs filled from the picked option row, [amountField] is the one input typed
 * on the keypad and [optionalInputs] are the optional opening inputs the schema accepts.
 */
data class OpenSession(
    val operation: OperationRef,
    val amountField: String,
    val amountType: String?,
    val chosen: List<String>,
    val optionalInputs: List<String>,
)

/**
 * What to do with each held sale at close: the list [field] takes entries of a held sale ([saleField]) and a
 * choice ([actionField]) between [keep] and [void].
 */
data class HeldClose(
    val field: String,
    val saleField: String,
    val actionField: String,
    val keep: String,
    val void: String,
)

/**
 * Closes the till and its shift. [sessionFields] are inputs read from the session row,
 * [difference] maps each difference input to its type, [held] is how held sales are kept or voided (null when
 * the operation does not take them).
 */
data class CloseSession(
    val operation: OperationRef,
    val countField: String,
    val countType: String?,
    val sessionFields: List<String>,
    val difference: Map<String, String>,
    val differenceReasons: List<String>,
    val held: HeldClose? = null,
)

/** The shift report queries. A null one hides its part of the report. */
data class ShiftQueries(
    /** The open or closed session's register, cashier and start. */
    val header: QueryRef? = null,
    /** The closed session's number and cash check: the Z report itself. */
    val closed: QueryRef? = null,
    val sales: QueryRef? = null,
    val payouts: QueryRef? = null,
    /** Payments taken, by method. */
    val methods: QueryRef? = null,
    /** Payments given back, by method. */
    val refunds: QueryRef? = null,
)

enum class Direction { In, Out }

/**
 * Moves cash in or out. [directionField] is the input that carries the direction, set only for an operation that
 * serves both directions; its values are the ones the Engine published a meaning for.
 */
data class CashMovement(
    val operation: OperationRef,
    val sessionField: String,
    val amountType: String?,
    val reasons: List<String>,
    val directionField: String? = null,
) {
    val takesDirection: Boolean get() = directionField != null
}

/** Every till action. A null means the Engine does not publish it for this user, so the UI hides it. */
data class TillOperations(
    val open: OpenSession?,
    val reserveNumbers: OperationRef?,
    val recordSale: OperationRef?,
    val holdSale: OperationRef?,
    val deleteHeldSale: OperationRef?,
    val voidSale: OperationRef?,
    val returnSale: OperationRef?,
    val payIn: CashMovement?,
    val payOut: CashMovement?,
    val close: CloseSession?,
)

/** Everything the till screens need from the Engine, found from the page manifest and the application catalogue. */
data class TillContract(
    val items: QueryRef,
    val categories: QueryRef?,
    val stock: QueryRef?,
    /** The finder's field bindings: role (title, price, barcode...) to row field. */
    val finderBindings: Map<String, String>,
    val session: QueryRef,
    /** The registers the cashier may open a till on. */
    val registers: QueryRef?,
    /** Operation input name to the session row field that fills it. */
    val saleContext: Map<String, String>,
    val heldSales: QueryRef?,
    val saleItems: QueryRef?,
    val shiftSummary: QueryRef?,
    val expectedCash: QueryRef?,
    val lastClose: QueryRef?,
    val closedRows: List<QueryRef>,
    val operations: TillOperations,
    val shift: ShiftQueries = ShiftQueries(),
)

/** What a contract part is for, used in problems. */
enum class ContractRole {
    Items,
    Session,
    Registers,
    HeldSales,
    SaleItems,
    ShiftSummary,
    ExpectedCash,
    LastClose,
    Open,
    ReserveNumbers,
    RecordSale,
    HoldSale,
    DeleteHeldSale,
    VoidSale,
    ReturnSale,
    PayIn,
    PayOut,
    Close,
    ShiftHeader,
    ClosedReport,
    ReportSales,
    ReportPayouts,
    PaymentTotals,
    RefundTotals,
    ;

    companion object {
        /** The only roles without which nothing can be sold; every other role hides its feature when it is missing. */
        val needed: Set<ContractRole> = setOf(Items, Session, RecordSale)
    }
}

sealed interface ContractProblem {
    /** The role this problem is about, or null when it concerns the whole page. */
    val role: ContractRole?

    /** The page is not a register layout. */
    data object NotRegisterLayout : ContractProblem {
        override val role: ContractRole? = null
    }

    /** A part the till cannot work without is not published to this user. */
    data class Missing(
        override val role: ContractRole,
    ) : ContractProblem

    /**
     * More than one published item fits the role; the till does not guess.
     * [candidates] are query names or operation references.
     */
    data class Ambiguous(
        override val role: ContractRole,
        val candidates: List<String>,
    ) : ContractProblem
}

/** A short code for support: the role in snake case (`items`, `record_sale`), or `layout` for a non-register page. */
val ContractProblem.code: String
    get() = role?.name?.replace(Regex("([a-z])([A-Z])"), "$1_$2")?.lowercase() ?: "layout"

sealed interface TillContractResult {
    /** [skipped] are the problems of optional roles: those features are hidden, the till still runs. */
    data class Resolved(
        val contract: TillContract,
        val skipped: List<ContractProblem> = emptyList(),
    ) : TillContractResult

    data class Unresolved(
        val problems: List<ContractProblem>,
    ) : TillContractResult
}
