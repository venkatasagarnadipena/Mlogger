package com.example.mlogger.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.CurrencyBitcoin
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.mlogger.data.ExpenseCategory

/**
 * Modular icon registry for expense subcategories and categories.
 *
 * Ensures distinct, accurate, and non-duplicate icons across all categories:
 * - Essentials:
 *     - Healthcare -> Icons.Default.MedicalServices
 *     - Transportation -> Icons.Default.DirectionsCar
 *     - Groceries -> Icons.Default.ShoppingCart
 *     - Rent -> Icons.Default.Home
 *     - Utilities -> Icons.Default.ElectricBolt
 * - Desires:
 *     - Shopping -> Icons.Default.ShoppingBag
 *     - Travel -> Icons.Default.Flight
 *     - Dining Out -> Icons.Default.Restaurant
 *     - Entertainment -> Icons.Default.Movie
 *     - Hobbies -> Icons.Default.SportsEsports
 * - Miscellaneous:
 *     - Gifts & Donations -> Icons.Default.CardGiftcard
 *     - Personal Care -> Icons.Default.Spa
 *     - Maintenance -> Icons.Default.Build
 *     - Fees & Charges -> Icons.Default.Receipt
 *     - General / Other -> Icons.Default.Category
 */
object ExpenseIcons {

    val defaultSubcategoryIcons: Map<String, ImageVector> = mapOf(
        // Essentials
        "Healthcare" to Icons.Default.MedicalServices,
        "Transportation" to Icons.Default.DirectionsCar,
        "Groceries" to Icons.Default.ShoppingCart,
        "Rent" to Icons.Default.Home,
        "Utilities" to Icons.Default.ElectricBolt,

        // Desires
        "Dining Out" to Icons.Default.Restaurant,
        "Entertainment" to Icons.Default.Movie,
        "Hobbies" to Icons.Default.SportsEsports,
        "Shopping" to Icons.Default.ShoppingBag,
        "Travel" to Icons.Default.Flight,

        // Miscellaneous
        "Gifts & Donations" to Icons.Default.CardGiftcard,
        "Personal Care" to Icons.Default.Spa,
        "Maintenance" to Icons.Default.Build,
        "Fees & Charges" to Icons.Default.Receipt,
        "General" to Icons.Default.Category,
        "Other" to Icons.Default.Category,
        "Others" to Icons.Default.Widgets
    )

    val defaultCategoryIcons: Map<ExpenseCategory, ImageVector> = mapOf(
        ExpenseCategory.ESSENTIALS to Icons.Default.ShoppingCart,
        ExpenseCategory.DESIRES to Icons.Default.Celebration,
        ExpenseCategory.MISCELLANEOUS to Icons.Default.Category,
        ExpenseCategory.INVESTMENTS to Icons.AutoMirrored.Filled.TrendingUp
    )

    fun getIconForCategory(category: ExpenseCategory): ImageVector {
        return defaultCategoryIcons[category] ?: Icons.Default.Category
    }

    fun getIconForSubcategory(name: String): ImageVector {
        val trimmed = name.trim()
        defaultSubcategoryIcons[trimmed]?.let { return it }

        val lower = trimmed.lowercase()
        return when {
            // Essentials: Healthcare vs Transportation
            lower.contains("health") || lower.contains("medic") || lower.contains("doctor") ||
                    lower.contains("pharma") || lower.contains("hospital") || lower.contains("clinic") ||
                    lower.contains("dentist") || lower.contains("therapy") -> Icons.Default.MedicalServices

            lower.contains("transport") || lower.contains("transit") || lower.contains("car") ||
                    lower.contains("fuel") || lower.contains("gas") || lower.contains("petrol") ||
                    lower.contains("auto") || lower.contains("cab") || lower.contains("uber") ||
                    lower.contains("taxi") || lower.contains("commute") || lower.contains("bus") ||
                    lower.contains("train") || lower.contains("metro") || lower.contains("parking") ||
                    lower.contains("toll") -> Icons.Default.DirectionsCar

            lower.contains("grocer") || lower.contains("food") || lower.contains("market") ||
                    lower.contains("supermarket") || lower.contains("vegetable") || lower.contains("fruit") ||
                    lower.contains("milk") || lower.contains("dairy") -> Icons.Default.ShoppingCart

            lower.contains("rent") || lower.contains("home") || lower.contains("house") ||
                    lower.contains("housing") || lower.contains("mortgage") || lower.contains("lease") ||
                    lower.contains("apartment") || lower.contains("flat") -> Icons.Default.Home

            lower.contains("util") || lower.contains("power") || lower.contains("electric") ||
                    lower.contains("water") || lower.contains("internet") || lower.contains("wifi") ||
                    lower.contains("bill") || lower.contains("recharge") || lower.contains("phone") ||
                    lower.contains("mobile") -> Icons.Default.ElectricBolt

            // Desires: Shopping vs Travel
            lower.contains("shop") || lower.contains("mall") || lower.contains("cloth") ||
                    lower.contains("apparel") || lower.contains("store") || lower.contains("amazon") ||
                    lower.contains("fashion") || lower.contains("shoe") -> Icons.Default.ShoppingBag

            lower.contains("travel") || lower.contains("flight") || lower.contains("vacation") ||
                    lower.contains("trip") || lower.contains("hotel") || lower.contains("resort") ||
                    lower.contains("airline") || lower.contains("ticket") || lower.contains("air") -> Icons.Default.Flight

            lower.contains("din") || lower.contains("rest") || lower.contains("cafe") ||
                    lower.contains("coffee") || lower.contains("burger") || lower.contains("pizza") ||
                    lower.contains("bar") || lower.contains("lunch") || lower.contains("dinner") ||
                    lower.contains("breakfast") || lower.contains("snack") || lower.contains("zomato") ||
                    lower.contains("swiggy") || lower.contains("starbucks") -> Icons.Default.Restaurant

            lower.contains("movie") || lower.contains("cinema") || lower.contains("entertain") ||
                    lower.contains("theatre") || lower.contains("show") || lower.contains("music") ||
                    lower.contains("stream") || lower.contains("netflix") || lower.contains("spotify") ||
                    lower.contains("prime") || lower.contains("concert") -> Icons.Default.Movie

            lower.contains("hobb") || lower.contains("game") || lower.contains("gaming") ||
                    lower.contains("art") || lower.contains("sport") || lower.contains("craft") ||
                    lower.contains("paint") || lower.contains("gym") || lower.contains("fitness") -> Icons.Default.SportsEsports

            // Miscellaneous
            lower.contains("gift") || lower.contains("donat") || lower.contains("charity") ||
                    lower.contains("present") || lower.contains("birthday") || lower.contains("wedding") -> Icons.Default.CardGiftcard

            lower.contains("care") || lower.contains("salon") || lower.contains("spa") ||
                    lower.contains("beauty") || lower.contains("hair") || lower.contains("cosmetic") ||
                    lower.contains("skincare") -> Icons.Default.Spa

            lower.contains("maint") || lower.contains("repair") || lower.contains("fix") ||
                    lower.contains("plumb") || lower.contains("mechanic") || lower.contains("service") ||
                    lower.contains("tool") -> Icons.Default.Build

            lower.contains("fee") || lower.contains("charge") || lower.contains("penalty") ||
                    lower.contains("tax") || lower.contains("interest") || lower.contains("fine") ||
                    lower.contains("atm") -> Icons.Default.Receipt

            lower.contains("others") -> Icons.Default.Widgets

            // Investment fallback
            lower.contains("gold") -> GoldBarIcon
            lower.contains("saving") -> Icons.Default.AccountBalanceWallet
            lower.contains("stock") -> Icons.AutoMirrored.Filled.TrendingUp
            lower.contains("bond") -> Icons.Default.Description
            lower.contains("crypto") -> Icons.Default.CurrencyBitcoin
            lower.contains("fund") -> Icons.Default.PieChart
            lower.contains("deposit") -> Icons.Default.AccountBalance

            else -> Icons.AutoMirrored.Filled.ReceiptLong
        }
    }
}
