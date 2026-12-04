package com.kora.mobile.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationKindTest {
    private val cases =
        listOf(
            "mention" to NotificationKind.Mention,
            "user.Mentioned" to NotificationKind.Mention,
            "request.approved" to NotificationKind.Done,
            "task_complete" to NotificationKind.Done,
            "payment.success" to NotificationKind.Done,
            "approval.requested" to NotificationKind.Flag,
            "review waits" to NotificationKind.Flag,
            "low_stock" to NotificationKind.Stock,
            "Inventory update" to NotificationKind.Stock,
            "daily.digest" to NotificationKind.Summary,
            "sales_report" to NotificationKind.Summary,
            "notification" to NotificationKind.Other,
            "change" to NotificationKind.Other,
            "" to NotificationKind.Other,
        )

    @Test fun `each type gets the kind of the first matching rule`() {
        cases.forEach { (type, kind) -> assertEquals(type, kind, NotificationKind.of(type)) }
    }
}
