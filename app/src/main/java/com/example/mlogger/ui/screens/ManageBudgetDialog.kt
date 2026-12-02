package com.example.mlogger.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import com.example.mlogger.data.Plan
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mlogger.data.AppDataRepository
import com.example.mlogger.data.CurrencyFormatter
import com.example.mlogger.data.SupportedCurrencies
import com.example.mlogger.ui.components.CardContainer
import com.example.mlogger.ui.components.PrimaryActionButton
import com.example.mlogger.ui.components.SecondaryActionButton
import com.example.mlogger.ui.components.StatusBadge
import com.example.mlogger.ui.components.StyledInputField
import androidx.compose.ui.draw.shadow
import com.example.mlogger.ui.theme.AccentCyan
import com.example.mlogger.ui.theme.AccentOrange
import com.example.mlogger.ui.theme.CardBackground
import com.example.mlogger.ui.theme.CardBackgroundHighlight
import com.example.mlogger.ui.theme.CardBorder
import com.example.mlogger.ui.theme.DeepBlack
import com.example.mlogger.ui.theme.DeleteRed
import com.example.mlogger.ui.theme.MLoggerTheme
import com.example.mlogger.ui.theme.PopupCardSelectedBackground
import com.example.mlogger.ui.theme.PopupCardSelectedBorder
import com.example.mlogger.ui.theme.TextMuted
import com.example.mlogger.ui.theme.TextSecondary
import com.example.mlogger.ui.theme.TextWhite
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileDialog(
    onDismissRequest: () -> Unit
) {
    var nameInput by remember { mutableStateOf(AppDataRepository.userName) }

    BasicAlertDialog(onDismissRequest = onDismissRequest) {
        CardContainer(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            cornerRadius = 20.dp,
            backgroundColor = CardBackground
        ) {
            Text(
                text = "Edit Profile",
                color = TextWhite,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Personalize your display name.",
                color = TextSecondary,
                fontSize = 12.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            StyledInputField(
                value = nameInput,
                onValueChange = { nameInput = it },
                label = "Display Name",
                placeholder = "Enter your name"
            )

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SecondaryActionButton(
                    text = "Cancel",
                    onClick = onDismissRequest,
                    modifier = Modifier.weight(1f)
                )

                PrimaryActionButton(
                    text = "Save",
                    onClick = {
                        AppDataRepository.updateUserName(nameInput)
                        onDismissRequest()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManagePlansDialog(
    onDismissRequest: () -> Unit,
    onCreatePlanClick: () -> Unit = {},
    onEditPlanClick: (Plan) -> Unit = {}
) {
    BasicAlertDialog(onDismissRequest = onDismissRequest) {
        CardContainer(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            cornerRadius = 20.dp,
            backgroundColor = CardBackground
        ) {
            Text(
                text = "Manage Plans",
                color = TextWhite,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Choose your active budget plan (max ${AppDataRepository.MAX_PLANS} plans).",
                color = TextSecondary,
                fontSize = 12.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Plans Content: Empty state or List of plans
            if (AppDataRepository.plans.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(CardBackgroundHighlight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = AccentCyan,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No budget plans yet",
                        color = TextWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Create your first plan to set your target budget, daily limits, and category allocation.",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 16.sp
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    PrimaryActionButton(
                        text = "Create Plan",
                        onClick = {
                            onDismissRequest()
                            onCreatePlanClick()
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SecondaryActionButton(
                        text = "Cancel",
                        onClick = onDismissRequest
                    )
                }
            } else {
                // Plans List
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppDataRepository.plans.forEach { plan ->
                        val isSelected = plan.id == AppDataRepository.activePlan?.id
                        val planCurrency = SupportedCurrencies.all.firstOrNull { it.code == plan.currencyCode }
                            ?: AppDataRepository.selectedCurrency
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (isSelected) Modifier.shadow(3.dp, RoundedCornerShape(12.dp)) else Modifier)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) PopupCardSelectedBackground else CardBackground)
                                .clickable {
                                    AppDataRepository.selectPlan(plan.id)
                                }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = plan.name,
                                        color = TextWhite,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    StatusBadge(
                                        text = plan.planType.displayName.uppercase(),
                                        color = if (plan.planType == com.example.mlogger.data.PlanType.YEARLY) AccentOrange else AccentCyan
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (plan.initialPurse > 0)
                                        "Purse: ${CurrencyFormatter.formatAmount(plan.initialPurse, planCurrency.symbol, currencyCode = plan.currencyCode)} (${plan.currencyCode})"
                                    else "Purse: Not set",
                                    color = TextSecondary,
                                    fontSize = 12.sp
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        onDismissRequest()
                                        onEditPlanClick(plan)
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit Plan",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))

                                if (AppDataRepository.plans.size > 1) {
                                    IconButton(
                                        onClick = { AppDataRepository.deletePlan(plan.id) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Delete Plan",
                                            tint = DeleteRed,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                }

                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(PopupCardSelectedBorder),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = TextWhite,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Button to open Create Plan dedicated screen
                val canAdd = AppDataRepository.plans.size < AppDataRepository.MAX_PLANS
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (canAdd) CardBackgroundHighlight else CardBackground)
                        .clickable(enabled = canAdd) {
                            onDismissRequest()
                            onCreatePlanClick()
                        }
                        .padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (canAdd) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = AccentCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Create new plan",
                            color = AccentCyan,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Text(
                            text = "Max 3 plans reached",
                            color = TextMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                PrimaryActionButton(
                    text = "Done",
                    onClick = onDismissRequest
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF15151B)
@Composable
fun ManagePlansDialogPreview() {
    MLoggerTheme {
        ManagePlansDialog(onDismissRequest = {})
    }
}
