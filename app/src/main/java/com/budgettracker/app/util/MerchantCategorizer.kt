package com.budgettracker.app.util

/**
 * Simple rule-based merchant -> category mapping. Extend this map as you notice new merchants
 * in your own transactions. Matching is case-insensitive substring matching against the
 * merchant/payee name extracted by TransactionParser.
 */
object MerchantCategorizer {

    val allCategories = listOf(
        "Food Delivery", "Quick Commerce", "Entertainment", "Cab & Rides", "Travel",
        "Shopping", "Subscriptions", "Bills & Utilities", "Health", "Cash Withdrawal", "Other"
    )

    private val rules: List<Pair<List<String>, String>> = listOf(
        // Restaurant food delivery
        listOf("zomato", "swiggy", "eatsure", "faasos", "box8", "dominos", "mcdonald") to "Food Delivery",
        // Grocery / instant delivery apps - kept separate from restaurant food delivery
        // since they behave very differently budget-wise (groceries vs eating out)
        listOf("bigbasket", "blinkit", "zepto", "instamart", "milkbasket", "dunzo", "grofers", "jiomart") to "Quick Commerce",
        // Movies, events, entertainment bookings
        listOf("bookmyshow", "bms", "district", "pvr", "inox") to "Entertainment",
        // Cabs and ride-hailing, kept separate from long-distance travel
        listOf("ola", "uber", "rapido", "toing") to "Cab & Rides",
        listOf("irctc", "makemytrip", "goibibo", "indigo", "spicejet", "airbnb", "oyo") to "Travel",
        listOf("amazon", "flipkart", "myntra", "ajio", "meesho", "nykaa") to "Shopping",
        listOf("netflix", "prime video", "hotstar", "spotify", "sonyliv", "youtube premium") to "Subscriptions",
        listOf("jio", "airtel", "vi ", "vodafone", "bsnl", "electricity", "gas bill", "water bill") to "Bills & Utilities",
        listOf("apollo", "pharmeasy", "1mg", "practo", "medplus") to "Health",
        listOf("atm", "cash withdrawal") to "Cash Withdrawal"
    )

    private const val SHORT_KEYWORD = 3

    /** Short keywords must start a word: "ola" should match "Olacabs" but not "Coca Cola". */
    private fun matches(merchant: String, keyword: String): Boolean =
        if (keyword.trim().length > SHORT_KEYWORD) merchant.contains(keyword)
        else Regex("\\b" + Regex.escape(keyword.trim()) + "(?:\\b|cabs|money|rooms)").containsMatchIn(merchant)

    fun categorize(merchant: String): String {
        // User-taught rules (Settings > Categorization Rules) take priority over the built-ins,
        // so a person can correct or extend categorization without editing code.
        com.budgettracker.app.data.CategoryRules.findCategory(merchant)?.let { return it }

        val lower = merchant.lowercase()
        for ((keywords, category) in rules) {
            if (keywords.any { matches(lower, it) }) return category
        }
        return "Other"
    }
}
