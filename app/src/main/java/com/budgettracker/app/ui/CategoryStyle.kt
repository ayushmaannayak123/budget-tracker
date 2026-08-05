package com.budgettracker.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.LocalAtm
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.runtime.Composable
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

object CategoryStyle {

    fun iconFor(category: String): ImageVector = when (category) {
        "Food Delivery" -> Icons.Filled.Restaurant
        "Quick Commerce" -> Icons.Filled.ShoppingBasket
        "Entertainment" -> Icons.Filled.Theaters
        "Cab & Rides" -> Icons.Filled.DirectionsCar
        "Travel" -> Icons.Filled.Flight
        "Shopping" -> Icons.Filled.Checkroom
        "Subscriptions" -> Icons.Filled.Subscriptions
        "Bills & Utilities" -> Icons.Filled.Receipt
        "Health" -> Icons.Filled.LocalHospital
        "Cash Withdrawal" -> Icons.Filled.LocalAtm
        else -> Icons.Filled.Category
    }

    /** A stable accent color per category, cycling through the theme's tonal palette. */
    @Composable
    fun colorFor(category: String): Color {
        val palette = listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.tertiary,
            MaterialTheme.colorScheme.error
        )
        val index = kotlin.math.abs(category.hashCode()) % palette.size
        return palette[index]
    }
}
