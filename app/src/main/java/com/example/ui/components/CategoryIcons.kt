package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.ui.graphics.vector.ImageVector

object CategoryIconRegistry {

    val selectableIcons: List<Pair<String, ImageVector>> = listOf(
        "restaurant" to Icons.Rounded.Restaurant,
        "shopping_bag" to Icons.Rounded.ShoppingBag,
        "directions_car" to Icons.Rounded.DirectionsCar,
        "school" to Icons.Rounded.School,
        "medical_services" to Icons.Rounded.MedicalServices,
        "movie" to Icons.Rounded.Movie,
        "receipt_long" to Icons.Rounded.ReceiptLong,
        "flight" to Icons.Rounded.Flight,
        "family_restroom" to Icons.Rounded.FamilyRestroom,
        "home" to Icons.Rounded.Home,
        "fitness" to Icons.Rounded.FitnessCenter,
        "pets" to Icons.Rounded.Pets,
        "payments" to Icons.Rounded.Payments,
        "storefront" to Icons.Rounded.Storefront,
        "laptop" to Icons.Rounded.Laptop,
        "trending_up" to Icons.AutoMirrored.Rounded.TrendingUp,
        "card_giftcard" to Icons.Rounded.CardGiftcard,
        "savings" to Icons.Rounded.Savings,
        "account_balance" to Icons.Rounded.AccountBalance,
        "account_balance_wallet" to Icons.Rounded.AccountBalanceWallet,
        "category" to Icons.Rounded.Category
    )

    val selectableColors: List<Long> = listOf(
        0xFFD4AF37L,
        0xFF10B981L,
        0xFFE67E22L,
        0xFFE84393L,
        0xFF3498DBL,
        0xFF9B59B6L,
        0xFF1ABC9CL,
        0xFFE74C3CL,
        0xFF0EA5E9L,
        0xFF64748BL
    )

    fun iconForKey(key: String): ImageVector =
        selectableIcons.firstOrNull { it.first == key }?.second ?: Icons.Rounded.Category
}
