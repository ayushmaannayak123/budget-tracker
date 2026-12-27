package com.budgettracker.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class MerchantAndCsvTest {
    @Test fun `short names only match whole words`() {
        assertEquals("Cab & Rides", MerchantCategorizer.categorize("Olacabs"))
        assertEquals("Cab & Rides", MerchantCategorizer.categorize("OLA"))
        assertEquals("Other", MerchantCategorizer.categorize("Coca Cola"))
        assertEquals("Other", MerchantCategorizer.categorize("Atmaram Stores"))
        assertEquals("Cash Withdrawal", MerchantCategorizer.categorize("ATM"))
        assertEquals("Food Delivery", MerchantCategorizer.categorize("zomatoonline"))
        assertEquals("Quick Commerce", MerchantCategorizer.categorize("JioMart"))
    }

    @Test fun `csv values are quoted and cannot run as formulas`() {
        assertEquals("\"Tom \"\"T\"\" Cafe, Pune\"", CsvExporter.csvField("Tom \"T\" Cafe, Pune"))
        assertEquals("\"'=HYPERLINK(1)\"", CsvExporter.csvField("=HYPERLINK(1)"))
        assertEquals("\"-5.0\"", CsvExporter.csvField("-5.0"))
    }
}
