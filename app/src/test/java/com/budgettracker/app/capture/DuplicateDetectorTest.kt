package com.budgettracker.app.capture

import com.budgettracker.app.data.Transaction
import com.budgettracker.app.data.TxnType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DuplicateDetectorTest {
    private val minute = 60_000L

    private fun sms(text: String, at: Long, amount: Double = 20.0, merchant: String = "Ramu") =
        Transaction(1, amount, TxnType.DEBIT, merchant, "Other", "HDFC Bank", text, at, "SMS")

    private fun notification(text: String, at: Long, amount: Double = 20.0, merchant: String = "Ramu") =
        Transaction(2, amount, TxnType.DEBIT, merchant, "Other", "Google Pay", text, at, "NOTIFICATION")

    private fun isDuplicate(incoming: Transaction, vararg stored: Transaction) =
        DuplicateDetector.findDuplicate(incoming, stored.toList()) != null

    @Test fun `bank SMS and app notification are one payment`() {
        assertEquals(true, isDuplicate(notification("You paid ₹20 to Ramu", minute), sms("Rs 20 debited", 0)))
    }

    @Test fun `reposted notification is one payment`() {
        assertEquals(true, isDuplicate(notification("You paid ₹20 to Ramu", 5_000), notification("You paid ₹20 to Ramu", 0)))
    }

    @Test fun `two equal payments with different references are both kept`() {
        val first = sms("Rs 20 debited. UPI Ref 512345678901", 0)
        assertEquals(false, isDuplicate(sms("Rs 20 debited. UPI Ref 512345678902", minute), first))
    }

    @Test fun `same reference matches even when the SMS is hours late`() {
        val first = notification("Paid ₹20. UPI transaction ID: 512345678901", 0)
        assertEquals(true, isDuplicate(sms("Rs 20 debited. Ref No 512345678901", 180 * minute), first))
    }

    @Test fun `different amounts or old payments are separate`() {
        assertEquals(false, isDuplicate(notification("a", minute, amount = 21.0), sms("b", 0)))
        assertEquals(false, isDuplicate(notification("a", 30 * minute), sms("b", 0)))
    }

    @Test fun `a duplicate can supply the missing name`() {
        val merged = DuplicateDetector.merge(sms("a", 0, merchant = "Unknown"), notification("b", 0, merchant = "Swiggy"))
        assertEquals("Swiggy", merged.merchant)
        assertEquals("SMS", merged.origin)
        assertEquals("Ramu", DuplicateDetector.merge(sms("a", 0), notification("b", 0, merchant = "Swiggy")).merchant)
    }

    @Test fun `the next payment of the same amount is not lost after a merge`() {
        val app = notification("You paid ₹20 to Ramu", 0)
        val merged = DuplicateDetector.merge(app, sms("Rs 20 debited. UPI Ref 512345678901", 1_000))
        assertEquals("512345678901", DuplicateDetector.referenceOf(merged.rawText))
        // A second ₹20 payment, made in an app this one does not read, so only the SMS arrives.
        assertEquals(false, isDuplicate(sms("Rs 20 debited. UPI Ref 512345678902", 3 * minute), merged))
        // The first notification posted again is still a repeat.
        assertEquals(true, isDuplicate(app.copy(timestamp = 30_000), merged))
    }

    @Test fun `an app's own order id is not compared with a UPI reference`() {
        val bank = sms("Rs 20 debited. UPI Ref 512345678901", 0)
        assertEquals(true, isDuplicate(notification("Paid ₹20 to Ramu. Txn ID 20261212111212800110168", 2_000), bank))
    }

    @Test fun `finds the common reference formats`() {
        listOf("UPI Ref No 512345678901", "Refno 512345678901", "UPI:512345678901", "UTR: 512345678901", "txn id 512345678901")
            .forEach { assertNotNull(it, DuplicateDetector.referenceOf(it)) }
        assertNull(DuplicateDetector.referenceOf("Call 18002586161 to report"))
    }
}
