package com.example.mlogger.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CurrencyBitcoin
import androidx.compose.material.icons.filled.Domain
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Security
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.mlogger.data.InvestmentType

/**
 * Modular icon registry for investment types.
 *
 * Icons for all investment types (Bonds, Fixed Deposits, Stocks, Funds, Crypto, Other)
 * are centrally defined here. To change or assign different icons in the future,
 * update the entries in [defaultIcons] or pass a custom mapping to [getIcon].
 */
object InvestmentIcons {
    /**
     * Centralized map of InvestmentType to ImageVector icons.
     *
     * - FIXED_DEPOSIT -> Icons.Default.AccountBalance (Bank / Term Deposit)
     * - BONDS -> Icons.Default.Security (Government / Corporate Bonds shield)
     * - STOCKS -> Icons.AutoMirrored.Filled.TrendingUp (Equities / Shares)
     * - FUNDS -> Icons.Default.PieChart (Mutual Funds / ETFs)
     * - CRYPTO -> Icons.Default.CurrencyBitcoin (Cryptocurrency)
     * - OTHER -> Icons.Default.Domain (Real estate / Commodities / Alternative)
     */
    val defaultIcons: Map<InvestmentType, ImageVector> = mapOf(
        InvestmentType.FIXED_DEPOSIT to Icons.Default.AccountBalance,
        InvestmentType.BONDS to Icons.Default.Security,
        InvestmentType.STOCKS to Icons.AutoMirrored.Filled.TrendingUp,
        InvestmentType.FUNDS to Icons.Default.PieChart,
        InvestmentType.CRYPTO to Icons.Default.CurrencyBitcoin,
        InvestmentType.OTHER to Icons.Default.Domain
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
