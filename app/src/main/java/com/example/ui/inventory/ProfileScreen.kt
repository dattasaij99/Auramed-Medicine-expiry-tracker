package com.example.ui.inventory

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateMuted

@Composable
fun ProfileScreen(
    displayName: String,
    email: String?,
    totalMedicines: Int,
    expiringCount: Int,
    expiredCount: Int,
    notificationsEnabled: Boolean,
    alertDaysPrior: Int,
    onSavePreferences: (Boolean, Int) -> Unit,
    onSendTestAlert: () -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val dayOptions = listOf(7, 14, 30, 60)

    Scaffold(
        containerColor = ObsidianVoid,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianVoid)
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 14.dp,
                    bottom = 128.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "profile_header") {
                    Text(
                        text = "Profile & Settings",
                        style = MaterialTheme.typography.headlineLarge,
                        color = IvoryText
                    )
                }

                item(key = "account_card") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = ObsidianSurface,
                        border = BorderStroke(1.dp, GoldHairline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(GoldTintContainer)
                                    .border(1.5.dp, ChampagneGold, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = displayName.firstOrNull()?.uppercase() ?: "A",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = LuminousGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = displayName.ifBlank { "AuraMed Member" },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = IvoryText,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (!email.isNullOrBlank()) {
                                    Text(
                                        text = email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ChampagneMuted
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "vault_stats") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProfileStatTile("Total", totalMedicines, LuminousGold, Modifier.weight(1f))
                        ProfileStatTile("Expiring", expiringCount, ChampagneGold, Modifier.weight(1f))
                        ProfileStatTile("Expired", expiredCount, CrimsonExpired, Modifier.weight(1f))
                    }
                }

                item(key = "divider") { OrnamentalGoldDivider() }

                item(key = "push_alerts_card") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = ObsidianSurface,
                        border = BorderStroke(1.dp, ObsidianBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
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
                }

                item(key = "alert_window") {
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
                }

                item(key = "test_alert_button") {
                    GoldPrimaryButton(
                        text = "Check & Push Alert Now",
                        leadingIcon = Icons.Outlined.NotificationsActive,
                        onClick = onSendTestAlert,
                        testTag = "profile_send_test_alert_button"
                    )
                }

                item(key = "sign_out") {
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("profile_sign_out_button"),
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
    }
}

@Composable
private fun ProfileStatTile(
    label: String,
    count: Int,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = ObsidianCardHigh,
        border = BorderStroke(1.dp, ObsidianBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ChampagneMuted
            )
        }
    }
}
