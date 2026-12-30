package com.budgettracker.app.capture

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsSenderTest {
    @Test fun `bank headers and short codes are accepted`() {
        listOf("VM-HDFCBK", "AD-ICICIT-S", "JD-SBIUPI-T", "HDFCBK", "56161").forEach {
            assertTrue(it, SmsSender.canSendTransactions(it))
        }
    }

    @Test fun `people and promotions are rejected`() {
        listOf("+919876543210", "9876543210", "09876543210", "VM-HDFCBK-P", "").forEach {
            assertFalse(it, SmsSender.canSendTransactions(it))
        }
    }
}
