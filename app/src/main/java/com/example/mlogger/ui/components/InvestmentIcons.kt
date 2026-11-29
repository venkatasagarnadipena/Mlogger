package com.example.mlogger.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CurrencyBitcoin
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.mlogger.data.InvestmentType

/**
 * Modular icon registry for investment types.
 *
 * Icons for all investment types (Bonds, Fixed Deposits, Stocks, Mutual Funds, Crypto, Gold, Savings Account, Other)
 * are centrally defined here. To change or assign different icons in the future,
 * update the entries in [defaultIcons] or pass a custom mapping to [getIcon].
 */
object InvestmentIcons {
    /**
     * Centralized map of InvestmentType to ImageVector icons.
     *
     * - FIXED_DEPOSIT -> Icons.Default.AccountBalance (Bank / Term Deposit)
     * - SAVINGS_ACCOUNT -> Icons.Default.AccountBalanceWallet (Savings Account / Liquid wallet)
     * - BONDS -> Icons.Default.Description (Government / Corporate Bonds certificate)
     * - STOCKS -> Icons.AutoMirrored.Filled.TrendingUp (Equities / Shares chart)
     * - FUNDS -> Icons.Default.PieChart (Mutual Funds / ETFs portfolio)
     * - CRYPTO -> Icons.Default.CurrencyBitcoin (Cryptocurrency)
     * - GOLD -> GoldBarIcon (Gold bullion / bars)
     * - OTHER -> Icons.Default.Category (Alternative / other asset classes)
     */
    val defaultIcons: Map<InvestmentType, ImageVector> = mapOf(
        InvestmentType.FIXED_DEPOSIT to Icons.Default.AccountBalance,
        InvestmentType.SAVINGS_ACCOUNT to Icons.Default.AccountBalanceWallet,
        InvestmentType.BONDS to Icons.Default.Description,
        InvestmentType.STOCKS to Icons.AutoMirrored.Filled.TrendingUp,
        InvestmentType.FUNDS to Icons.Default.PieChart,
        InvestmentType.CRYPTO to Icons.Default.CurrencyBitcoin,
        InvestmentType.GOLD to GoldBarIcon,
        InvestmentType.OTHER to Icons.Default.Category
    )

    /**
     * Resolves the icon for a given [InvestmentType].
     *
     * @param type The investment type to get an icon for.
     * @param customMapping Optional custom overrides map.
     * @return The corresponding [ImageVector].
     */
    fun getIcon(
        type: InvestmentType,
        customMapping: Map<InvestmentType, ImageVector>? = null
    ): ImageVector {
        return customMapping?.get(type)
            ?: defaultIcons[type]
            ?: Icons.Default.AccountBalance
    }
}

/**
 * Convenient extension property to obtain the modular icon for an [InvestmentType].
 * Usage: `type.icon` or `item.type.icon`
 */
val InvestmentType.icon: ImageVector
    get() = InvestmentIcons.getIcon(this)
