package com.example.ui.inventory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.OrnamentalGoldDivider
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneMuted
import com.example.ui.theme.CrimsonBorder
import com.example.ui.theme.CrimsonExpired
import com.example.ui.theme.GoldHairline
import com.example.ui.theme.GoldTintContainer
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LuminousGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCardHigh
import com.example.ui.theme.ObsidianOnGold
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SlateMuted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileAlertsSheet(
    displayName: String,
    email: String?,
    notificationsEnabled: Boolean,
    alertDaysPrior: Int,
    onSavePreferences: (Boolean, Int) -> Unit,
    onSendTestAlert: () -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dayOptions = listOf(7, 14, 30, 60)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianCardHigh,
        contentColor = IvoryText
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = displayName.ifBlank { "AuraMed Member" },
                    style = MaterialTheme.typography.headlineMedium,
                    color = IvoryText
                )
                if (!email.isNullOrBlank()) {
                    Text(
                        text = email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChampagneMuted
                    )
                }
            }

            OrnamentalGoldDivider()

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, GoldHairline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Expiry Push Alerts",
                            style = MaterialTheme.typography.titleMedium,
                            color = IvoryText
                        )
                        Text(
                            text = "Daily check for expiring & <5-day supply alerts",
                            style = MaterialTheme.typography.bodySmall,
                            color = ChampagneMuted
                        )
                    }
                    Switch(
                        checked = notificationsEnabled,
                        onCheckedChange = { enabled -> onSavePreferences(enabled, alertDaysPrior) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianOnGold,
                            checkedTrackColor = ChampagneGold,
                            uncheckedThumbColor = ChampagneMuted,
                            uncheckedTrackColor = ObsidianBorder
                        )
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Alert Window (Prior to Expiry)",
                    style = MaterialTheme.typography.labelLarge,
                    color = SlateMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    dayOptions.forEach { days ->
                        val selected = alertDaysPrior == days
                        FilterChip(
                            selected = selected,
                            onClick = { onSavePreferences(notificationsEnabled, days) },
                            label = {
                                Text(
                                    text = if (days == 30) "1 Mo" else "${days}d",
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = ObsidianSurface,
                                labelColor = ChampagneMuted,
                                selectedContainerColor = GoldTintContainer,
                                selectedLabelColor = LuminousGold
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = ObsidianBorder,
                                selectedBorderColor = ChampagneGold
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            GoldPrimaryButton(
                text = "Check & Push Alert Now",
                leadingIcon = Icons.Outlined.NotificationsActive,
                onClick = onSendTestAlert,
                testTag = "send_test_alert_button"
            )

            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button"),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CrimsonBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonExpired)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.size(8.dp))
                Text("Sign Out", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
