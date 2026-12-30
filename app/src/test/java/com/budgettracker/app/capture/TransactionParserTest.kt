package com.budgettracker.app.capture

import com.budgettracker.app.data.TxnType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionParserTest {

    private fun assertTxn(text: String, amount: Double, type: TxnType, merchant: String? = null) {
        val result = TransactionParser.parse(text)
        assertTrue("Expected a transaction but got $result for: $text", result is ParsedResult.TxnResult)
        result as ParsedResult.TxnResult
        assertEquals("amount in: $text", amount, result.amount, 0.001)
        assertEquals("type in: $text", type, result.type)
        if (merchant != null) assertEquals("merchant in: $text", merchant, result.merchant)
    }

    private fun assertCashback(text: String, amount: Double) =
        assertEquals(text, ParsedResult.CashbackResult(amount), TransactionParser.parse(text))

    private fun assertIgnored(text: String) =
        assertEquals(text, ParsedResult.NoMatch, TransactionParser.parse(text))

    // --- Payments out ---

    @Test fun `common bank debits`() {
        assertTxn("Rs.500 debited from A/c XX1234 to VPA zomato@icici", 500.0, TxnType.DEBIT, "Zomato")
        assertTxn("You paid Rs 150 to Swiggy using UPI", 150.0, TxnType.DEBIT, "Swiggy")
        assertTxn("₹1,250.50 paid to Blinkit.", 1250.5, TxnType.DEBIT, "Blinkit")
        assertTxn("INR 2,000.00 withdrawn at ATM on 12-Dec-26. Avl Bal INR 8,000.00", 2000.0, TxnType.DEBIT, "ATM")
        assertTxn(
            "Sent Rs.500.00\nFrom HDFC Bank A/C *1234\nTo ZOMATO LTD\nOn 12/12/26\nRef 512345678901\nNot You? Call 18002586161",
            500.0, TxnType.DEBIT, "ZOMATO"
        )
        assertTxn(
            "ICICI Bank Acct XX123 debited for Rs 240.00 on 12-Dec-26; UBER INDIA credited. UPI:512345678901. Call 18002662 for dispute.",
            240.0, TxnType.DEBIT, "UBER"
        )
    }

    @Test fun `SBI leaves out the currency`() {
        assertTxn(
            "Dear UPI user A/C X1234 debited by 250.0 on date 12Dec26 trf to RAHUL KUMAR Refno 512345678901. If not u? call 1800111109. -SBI",
            250.0, TxnType.DEBIT, "RAHUL KUMAR"
        )
    }

    @Test fun `a payment that mentions rewards is still a payment`() {
        assertTxn("You paid ₹499 to Netflix. Earn reward points on your next payment!", 499.0, TxnType.DEBIT, "Netflix")
        assertTxn("Rs 300 paid to Zepto. Get up to Rs 100 cashback on your next order", 300.0, TxnType.DEBIT, "Zepto")
    }

    @Test fun `cashback in the same message is kept alongside the payment`() {
        val result = TransactionParser.parse("You paid ₹499 to Netflix. You earned ₹5 cashback!") as ParsedResult.TxnResult
        assertEquals(499.0, result.amount, 0.001)
        assertEquals(5.0, result.cashback!!, 0.001)
    }

    @Test fun `balances and limits are not the amount`() {
        assertTxn("Avl Bal Rs 10,500. Rs 300 spent at AMAZON", 300.0, TxnType.DEBIT, "AMAZON")
        assertTxn("Avl Bal Rs. 10,500.00; Rs. 300 debited to Uber", 300.0, TxnType.DEBIT, "Uber")
        assertTxn("Rs 300 spent on HDFC Bank Card x1234 at AMAZON on 12-12. Avl Lmt: Rs 40,000", 300.0, TxnType.DEBIT, "AMAZON")
        assertTxn("Balance in A/c XX12 is Rs 900. Rs 100 paid to Ola", 100.0, TxnType.DEBIT, "Ola")
    }

    @Test fun `own account is never the merchant`() {
        assertTxn("Rs 80 debited from your account to Zomato on 12 Dec", 80.0, TxnType.DEBIT, "Zomato")
        assertTxn("Rs 80 debited from your a/c XX12. Not you? SMS BLOCK to 9215676766", 80.0, TxnType.DEBIT, "Unknown")
    }

    // --- Money in ---

    @Test fun `common credits`() {
        assertTxn("Rs 1000 credited to HDFC Bank A/c XX1234 from VPA rahul@okaxis (UPI Ref 512345678901)", 1000.0, TxnType.CREDIT, "Rahul")
        assertTxn("You received ₹200 from Priya Sharma on Google Pay", 200.0, TxnType.CREDIT, "Priya Sharma")
        assertTxn("Refund of Rs 350 from Myntra has been credited to your account", 350.0, TxnType.CREDIT, "Myntra")
    }

    @Test fun `someone paying me is money in`() {
        assertTxn("Rahul paid you ₹500.00", 500.0, TxnType.CREDIT, "Rahul")
        assertTxn("Priya has sent you Rs 200", 200.0, TxnType.CREDIT, "Priya")
        assertTxn("Rs 500 transferred to your account by Rahul", 500.0, TxnType.CREDIT, "Rahul")
    }

    @Test fun `paying your landlord is not someone paying you`() {
        assertTxn("Rs 9000 paid to Your Space Hostel", 9000.0, TxnType.DEBIT)
    }

    @Test fun `the transfer method is not the sender`() {
        assertTxn("Rs 5,000 credited to your a/c XX1234 by NEFT from RAHUL SHARMA. Avl Bal Rs 25,000", 5000.0, TxnType.CREDIT, "RAHUL SHARMA")
        assertTxn("INR 40,000.00 credited to A/c XX1234 by ACME CORP on 01-Dec", 40000.0, TxnType.CREDIT, "ACME CORP")
        assertTxn("Received Rs 750 from Rahul in your Paytm wallet", 750.0, TxnType.CREDIT, "Rahul")
    }

    @Test fun `a biller confirming my payment is not money in`() {
        assertIgnored("Thank you! We have received your payment of Rs.649.00 for your Airtel postpaid number 9876543210.")
        assertIgnored("Payment of Rs 299 received for your Jio number 9876543210. Txn ID BR000123")
        assertIgnored("Dear Customer, payment of Rs 5,000.00 has been received on your HDFC Bank Credit Card ending 1234 on 12-DEC-26.")
        assertIgnored("Payment of INR 1,820 towards your electricity bill is received. Thank you, BESCOM")
        assertIgnored("We have received payment of Rs. 15,000 against your loan account XX99. Thank you.")
    }

    @Test fun `a payment received from a person or into my account is money in`() {
        assertTxn("Payment of Rs 750 received from Rahul on PhonePe", 750.0, TxnType.CREDIT, "Rahul")
        assertTxn("Payment of Rs 9,000 received in your A/c XX1234", 9000.0, TxnType.CREDIT)
    }

    @Test fun `money returned for a failed payment is money in`() {
        assertTxn("Rs 200 reversed/credited to A/c XX1234 for failed UPI txn", 200.0, TxnType.CREDIT)
    }

    // --- Cashback ---

    @Test fun `cashback that was received`() {
        assertCashback("Cashback of Rs 20 credited to your Google Pay account", 20.0)
        assertCashback("You won ₹15 cashback!", 15.0)
        assertCashback("Congrats! ₹12 cashback received from Paytm", 12.0)
    }

    @Test fun `cashback offers are ignored`() {
        assertIgnored("Get up to Rs 100 cashback with PhonePe!")
        assertIgnored("Flat Rs 50 cashback on your first recharge")
        assertIgnored("Pay with Paytm and get ₹75 cashback")
    }

    // --- Not payments ---

    @Test fun `rs inside a word is not a currency`() {
        assertIgnored("In the last 2 hours 5 users paid")
    }

    @Test fun `keywords inside other words do not count`() {
        assertIgnored("Your prepaid plan of Rs 299 is available. Recharge now")
        assertIgnored("Rs 500 gift presented at the event")
    }

    @Test fun `things that have not happened are ignored`() {
        assertIgnored("Rs 649 will be debited from your account on 15 Dec for Netflix")
        assertIgnored("Your bill of Rs 820 is due on 15 Dec. Ignore if already paid")
        assertIgnored("123456 is your OTP for payment of Rs 500 sent to Amazon")
        assertIgnored("Your payment of Rs 500 to Swiggy failed. Any amount debited is refunded in 3 days")
        assertIgnored("Rahul has requested Rs 500 from you. To be paid by tonight")
        assertIgnored("Avl Bal in A/c XX12 is Rs 10,500")
    }

    @Test fun `a real debit survives a warning about the future`() {
        assertTxn("Rs 99 debited for Spotify. Rs 99 will be debited every month", 99.0, TxnType.DEBIT, "Spotify")
    }

    @Test fun `an OTP warning in the footer does not hide a real debit`() {
        assertTxn("Rs 70 paid to Rapido. Never share your OTP or PIN with anyone", 70.0, TxnType.DEBIT, "Rapido")
    }

    @Test fun `footers about OTPs and failures do not hide a real debit`() {
        assertTxn("Rs 500 spent at AMAZON on 12-12-26. Never share your OTP for any reason. -HDFC", 500.0, TxnType.DEBIT, "AMAZON")
        assertTxn("Rs 500 spent at AMAZON on 12-12-26. If transaction failed amount will be refunded.", 500.0, TxnType.DEBIT, "AMAZON")
        assertTxn("Rs 500 debited from A/c XX12 to Zomato. Beware: bank never asks OTP: call 1930", 500.0, TxnType.DEBIT, "Zomato")
        assertIgnored("Never share OTP. 123456 is OTP for txn of INR 500 paid to AMAZON")
    }

    @Test fun `loan ads are ignored`() {
        assertIgnored("Rs 10,000 loan pre-approved! Get it credited to your account in 2 minutes. Apply now")
        assertIgnored("Get Rs 50,000 credited instantly to your bank account!")
        assertIgnored("You have received a loan offer of Rs 5,00,000. Apply now")
    }

    // --- Names ---

    @Test fun `a notification title and text do not run together`() {
        val gap = TransactionParser.PART_SEPARATOR
        assertTxn("₹45 paid to Metro${gap}Tap to view details", 45.0, TxnType.DEBIT, "Metro")
        assertTxn("Rahul Sharma${gap}Paid you ₹500", 500.0, TxnType.CREDIT, "Rahul Sharma")
        assertTxn("Received ₹500${gap}from Rahul", 500.0, TxnType.CREDIT, "Rahul")
    }

    @Test fun `falls back to an id, then to Unknown`() {
        assertEquals("9876543210", TransactionParser.extractMerchant("Rs 50 paid to 9876543210"))
        assertEquals("Kirana.store", TransactionParser.extractMerchant("Rs 50 debited kirana.store@ybl"))
        assertEquals("Unknown", TransactionParser.extractMerchant("Rs 50 debited"))
    }
}
