package com.budgettracker.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetAlertGateTest {
    private fun food(percent: Int) = BudgetAlert("Food Delivery", percent * 10.0, 1000.0, percent)

    private fun decide(percent: Int, sent: Map<String, String>, period: String = "2026-12") =
        BudgetAlertGate.decide(listOf(food(percent)), sent) { period }

    @Test fun `alerts once near the limit and once over it`() {
        val near = decide(82, emptyMap())
        assertEquals(1, near.toShow.size)
        val stillNear = decide(95, near.sent)
        assertEquals(0, stillNear.toShow.size)
        val over = decide(101, stillNear.sent)
        assertEquals(1, over.toShow.size)
        assertEquals(0, decide(140, over.sent).toShow.size)
    }

    @Test fun `a new month starts again`() {
        val december = decide(120, emptyMap())
        assertEquals(1, decide(85, december.sent, "2027-01").toShow.size)
    }

    @Test fun `dropping under the limit resets the alert`() {
        val over = decide(105, emptyMap())
        val under = BudgetAlertGate.decide(emptyList(), over.sent) { "2026-12" }
        assertEquals(1, decide(85, under.sent).toShow.size)
    }
}
