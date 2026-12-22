package com.example.ui.inventory

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ExpiryStatus
import com.example.model.Medicine
import com.example.model.RefillCalculator
import com.example.model.RefillInfo
import com.example.notifications.ExpiryNotificationHelper
import com.example.ui.components.AccessibleStepperButton
import com.example.ui.components.FormMedallion
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.OrnamentalGoldDivider
import com.example.ui.components.StatusPill
import com.example.ui.components.statusColors
import com.example.ui.theme.AmberBorder
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberExpiring
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneMuted
import com.example.ui.theme.CrimsonBorder
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonExpired
import com.example.ui.theme.GoldHairline
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LuminousGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCardHigh
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateMuted

@Composable
fun MedicineDetailScreen(
    medicine: Medicine,
    alertDaysPrior: Int,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAdjustTablets: (Long) -> Unit,
    onNotifyMessage: (String) -> Unit,
    onRequestNotificationPermission: (() -> Unit)? = null
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val status = medicine.expiryStatus(alertDaysPrior)
    val days = medicine.daysUntilExpiry()
    val (accent, _, _) = statusColors(status)
    val refillInfo = remember(medicine.dosage, medicine.tabletsLeft, medicine.form) {
        RefillCalculator.calculate(medicine)
    }

    Scaffold(
        containerColor = ObsidianVoid,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to ObsidianSurface,
                        0.32f to ObsidianVoid,
                        1.0f to ObsidianVoid
                    )
                )
                .padding(innerPadding)
                .widthIn(max = 640.dp)
                .padding(horizontal = 20.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("detail_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = IvoryText
                    )
                }
                Text(
                    text = "Medicine Dossier",
                    style = MaterialTheme.typography.titleMedium,
                    color = ChampagneMuted
                )
                IconButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.testTag("detail_delete_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete medicine",
                        tint = CrimsonExpired
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero header card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, GoldHairline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FormMedallion(form = medicine.formEnum, status = status, size = 68.dp)
                        Text(
                            text = medicine.name,
                            style = MaterialTheme.typography.headlineLarge,
                            color = IvoryText
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                label = when (status) {
                                    ExpiryStatus.EXPIRED -> "Expired ${-days}d ago"
                                    ExpiryStatus.EXPIRING_SOON -> if (days == 0L) "Expires Today" else "Expires in ${days}d"
                                    ExpiryStatus.SAFE -> "Valid • ${days}d left"
                                },
                                status = status
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ObsidianElevated,
                                border = BorderStroke(1.dp, ObsidianBorder)
                            ) {
                                Text(
                                    text = medicine.formEnum.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChampagneMuted,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Prominent Expiry Alert Banner when Expired or About to Expire
                if (status != ExpiryStatus.SAFE) {
                    val isExpired = status == ExpiryStatus.EXPIRED
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = if (isExpired) CrimsonContainer else AmberContainer,
                        border = BorderStroke(1.dp, if (isExpired) CrimsonBorder else AmberBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = "Expiry Warning",
                                    tint = if (isExpired) CrimsonExpired else AmberExpiring,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = if (isExpired) {
                                        "Attention: This medicine has expired"
                                    } else {
                                        "Reminder: Expiring within $alertDaysPrior days"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isExpired) CrimsonExpired else AmberExpiring,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = if (isExpired) {
                                    "Expired on ${medicine.formattedExpiryDate()}. Please dispose of it safely and consult a pharmacist before taking."
                                } else {
                                    "Expires on ${medicine.formattedExpiryDate()} (${if (days == 0L) "today" else "$days days remaining"}). Plan a refill if needed."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = ChampagneMuted
                            )
                            TextButton(
                                onClick = {
                                    if (!ExpiryNotificationHelper.hasNotificationPermission(context) &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        onRequestNotificationPermission != null
                                    ) {
                                        onRequestNotificationPermission()
                                    } else {
                                        val sent = ExpiryNotificationHelper.postMedicineReminder(
                                            context, medicine, alertDaysPrior
                                        )
                                        onNotifyMessage(
                                            if (sent) "Alert notification sent for ${medicine.name}."
                                            else "Enable notification permission to push reminders."
                                        )
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsActive,
                                    contentDescription = null,
                                    tint = LuminousGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.size(6.dp))
                                Text(
                                    text = "Send Push Reminder",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = LuminousGold
                                )
                            }
                        }
                    }
                }

                // Live Tablets Remaining Counter
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, GoldHairline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "SUPPLY REMAINING",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateMuted
                            )
                            Text(
                                text = "${medicine.tabletsLeft} ${medicine.formEnum.unitLabel}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = LuminousGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AccessibleStepperButton(
                                icon = Icons.Outlined.Remove,
                                contentDescription = "Take 1 dose",
                                enabled = medicine.tabletsLeft > 0L,
                                onClick = { onAdjustTablets(-1L) }
                            )
                            AccessibleStepperButton(
                                icon = Icons.Outlined.Add,
                                contentDescription = "Add 1 dose",
                                onClick = { onAdjustTablets(1L) }
                            )
                        }
                    }
                }

                // Refill Tracking Card (Daily Consumption Rate & 5-Day Supply Monitor)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = when {
                        refillInfo?.needsRefill == true && refillInfo.isOutOfStock -> CrimsonContainer
                        refillInfo?.needsRefill == true -> AmberContainer
                        else -> ObsidianSurface
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            refillInfo?.needsRefill == true && refillInfo.isOutOfStock -> CrimsonBorder
                            refillInfo?.needsRefill == true -> AmberBorder
                            else -> ObsidianBorder
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "REFILL TRACKING",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (refillInfo?.needsRefill == true) AmberExpiring else SlateMuted
                            )
                            if (refillInfo?.needsRefill == true) {
                                Text(
                                    text = if (refillInfo.isOutOfStock) "OUT OF STOCK" else "BELOW 5-DAY SUPPLY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (refillInfo.isOutOfStock) CrimsonExpired else AmberExpiring,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (refillInfo == null) {
                            Text(
                                text = "Add a schedule to your dosage instructions (for example, \"1 tablet twice daily\") to automatically calculate daily consumption and 5-day refill alerts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ChampagneMuted
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "Daily Rate",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SlateMuted
                                    )
                                    Text(
                                        text = refillInfo.formattedDailyRate(),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = IvoryText,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "Est. Run-Out",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SlateMuted
                                    )
                                    Text(
                                        text = refillInfo.formattedRunOutDate(),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (refillInfo.needsRefill) AmberExpiring else LuminousGold,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            val supplyRatio = (refillInfo.daysOfSupply / RefillInfo.LOW_SUPPLY_THRESHOLD_DAYS)
                                .toFloat()
                                .coerceIn(0f, 1f)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(ObsidianCardHigh)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(supplyRatio)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                when {
                                                    refillInfo.isOutOfStock -> CrimsonExpired
                                                    refillInfo.needsRefill -> AmberExpiring
                                                    else -> ChampagneGold
                                                }
                                            )
                                    )
                                }
                                Text(
                                    text = "${refillInfo.formattedDaysSupply()} • Refill alert triggers below 5 days",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ChampagneMuted
                                )
                            }

                            if (refillInfo.needsRefill) {
                                TextButton(
                                    onClick = {
                                        if (!ExpiryNotificationHelper.hasNotificationPermission(context) &&
                                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            onRequestNotificationPermission != null
                                        ) {
                                            onRequestNotificationPermission()
                                        } else {
                                            val sent = ExpiryNotificationHelper.postRefillReminder(
                                                context, medicine, refillInfo
                                            )
                                            onNotifyMessage(
                                                if (sent) "Refill notification sent for ${medicine.name}."
                                                else "Enable notification permission to push refill alerts."
                                            )
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.NotificationsActive,
                                        contentDescription = null,
                                        tint = LuminousGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.size(6.dp))
                                    Text(
                                        text = "Send Refill Alert Now",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = LuminousGold
                                    )
                                }
                            }
                        }
                    }
                }

                // Detail Rows
                DossierInfoCard(
                    icon = Icons.Outlined.CalendarToday,
                    label = "Expiry Date",
                    value = medicine.formattedExpiryDate(),
                    valueColor = accent
                )
                DossierInfoCard(
                    icon = Icons.Outlined.Description,
                    label = "Medicine Usage (Purpose)",
                    value = medicine.usage
                )
                DossierInfoCard(
                    icon = Icons.Outlined.Schedule,
                    label = "Dosage Instructions",
                    value = medicine.dosage
                )
                if (medicine.batchNumber.isNotBlank()) {
                    DossierInfoCard(
                        icon = Icons.Outlined.QrCode2,
                        label = "Batch Number",
                        value = medicine.batchNumber
                    )
                }
                if (medicine.manufacturer.isNotBlank()) {
                    DossierInfoCard(
                        icon = Icons.Outlined.Business,
                        label = "Manufacturer",
                        value = medicine.manufacturer
                    )
                }
                if (medicine.notes.isNotBlank()) {
                    DossierInfoCard(
                        icon = Icons.AutoMirrored.Outlined.StickyNote2,
                        label = "Notes",
                        value = medicine.notes
                    )
                }

                OrnamentalGoldDivider()

                GoldPrimaryButton(
                    text = "Edit Medicine Details",
                    leadingIcon = Icons.Outlined.Edit,
                    onClick = onEdit,
                    testTag = "detail_edit_button"
                )

                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CrimsonBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonExpired)
                ) {
                    Icon(Icons.Outlined.DeleteOutline, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Remove from Vault", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = ObsidianCardHigh,
            titleContentColor = IvoryText,
            textContentColor = ChampagneMuted,
            title = { Text("Remove ${medicine.name}?") },
            text = { Text("This medicine and its expiry alert will be removed permanently from your vault.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    }
                ) {
                    Text("Remove", color = CrimsonExpired, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = ChampagneGold)
                }
            }
        )
    }
}

@Composable
private fun DossierInfoCard(
    icon: ImageVector,
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = IvoryText
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = ChampagneGold,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = SlateMuted
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge,
                    color = valueColor
                )
            }
        }
    }
}
