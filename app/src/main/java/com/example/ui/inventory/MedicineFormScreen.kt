package com.example.ui.inventory

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ai.ExtractionConfidence
import com.example.ai.ScannedMedicineData
import com.example.model.Medicine
import com.example.model.MedicineForm
import com.example.model.RefillCalculator
import com.example.ui.components.AccessibleStepperButton
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.medicineFormIcon
import com.example.ui.scanner.ScanSide
import com.example.ui.theme.AmberBorder
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberExpiring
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
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOnGold
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateMuted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicineFormScreen(
    existingMedicine: Medicine?,
    isSaving: Boolean,
    onBack: () -> Unit,
    scannedPrefill: ScannedMedicineData? = null,
    frontPreviewBitmap: Bitmap? = null,
    backPreviewBitmap: Bitmap? = null,
    onRetakeSide: ((ScanSide) -> Unit)? = null,
    onSave: (
        name: String,
        usage: String,
        dosage: String,
        expiryDateMillis: Long,
        tabletsLeft: Long,
        form: MedicineForm,
        notes: String,
        batchNumber: String,
        manufacturer: String
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    val isScanReview = existingMedicine == null && scannedPrefill != null
    val stateKey = existingMedicine?.id ?: scannedPrefill?.hashCode()?.toString() ?: "manual"

    var name by rememberSaveable(stateKey) {
        mutableStateOf(existingMedicine?.name ?: scannedPrefill?.medicineName.orEmpty())
    }
    var usage by rememberSaveable(stateKey) {
        mutableStateOf(existingMedicine?.usage ?: scannedPrefill?.usageHint.orEmpty())
    }
    // CRITICAL SAFETY RULE: Dosage is ALWAYS blank on AI scan review and must be entered manually.
    var dosage by rememberSaveable(stateKey) {
        mutableStateOf(existingMedicine?.dosage ?: "")
    }
    var expiryDateMillis by rememberSaveable(stateKey) {
        mutableLongStateOf(
            when {
                existingMedicine != null -> existingMedicine.expiryDateMillis.takeIf { it > 0L } ?: 0L
                scannedPrefill != null -> scannedPrefill.expiryDateMillis ?: 0L
                else -> Medicine.todayUtcMidnightMillis() + 180L * Medicine.MILLIS_PER_DAY
            }
        )
    }
    var tabletsText by rememberSaveable(stateKey) {
        mutableStateOf(
            when {
                existingMedicine != null -> existingMedicine.tabletsLeft.toString()
                scannedPrefill != null -> scannedPrefill.totalQuantity?.toString().orEmpty()
                else -> "30"
            }
        )
    }
    var formName by rememberSaveable(stateKey) {
        mutableStateOf((existingMedicine?.formEnum ?: scannedPrefill?.suggestedForm ?: MedicineForm.TABLET).name)
    }
    val form = MedicineForm.fromRaw(formName)
    var batchNumber by rememberSaveable(stateKey) {
        mutableStateOf(existingMedicine?.batchNumber ?: scannedPrefill?.batchNumber.orEmpty())
    }
    var manufacturer by rememberSaveable(stateKey) {
        mutableStateOf(existingMedicine?.manufacturer ?: scannedPrefill?.manufacturer.orEmpty())
    }
    var notes by rememberSaveable(stateKey) {
        mutableStateOf(existingMedicine?.notes ?: scannedPrefill?.extractionNotes.orEmpty())
    }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    var nameError by remember { mutableStateOf<String?>(null) }
    var usageError by remember { mutableStateOf<String?>(null) }
    var dosageError by remember { mutableStateOf<String?>(null) }
    var expiryError by remember { mutableStateOf<String?>(null) }
    var tabletsError by remember { mutableStateOf<String?>(null) }

    val selectionColors = remember {
        TextSelectionColors(
            handleColor = ChampagneGold,
            backgroundColor = ChampagneGold.copy(alpha = 0.28f)
        )
    }

    CompositionLocalProvider(LocalTextSelectionColors provides selectionColors) {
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
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp)
                        .padding(horizontal = 20.dp)
                ) {
                    // Top bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("form_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back",
                                tint = IvoryText
                            )
                        }
                        Column {
                            Text(
                                text = when {
                                    existingMedicine != null -> "Edit Medicine"
                                    isScanReview -> "Review & Confirm"
                                    else -> "Add Medicine"
                                },
                                style = MaterialTheme.typography.headlineMedium,
                                color = IvoryText
                            )
                            Text(
                                text = if (isScanReview) {
                                    "Verify extracted fields & enter dosage manually"
                                } else {
                                    "Enter prescription details in order below"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = ChampagneMuted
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
                        if (isScanReview) {
                            ScannedReviewBanner(
                                scanned = scannedPrefill,
                                frontBitmap = frontPreviewBitmap,
                                backBitmap = backPreviewBitmap,
                                onRetakeSide = onRetakeSide
                            )
                        }

                        // 1. Medicine Name
                        AuraMedInputField(
                            label = "1. Medicine Name *",
                            badgeText = when {
                                !isScanReview -> null
                                scannedPrefill.nameConfidence == ExtractionConfidence.HIGH -> "Extracted"
                                scannedPrefill.medicineName.isNullOrBlank() -> "Enter manually"
                                else -> "Check name"
                            },
                            value = name,
                            onValueChange = {
                                name = it.take(Medicine.MAX_NAME_LENGTH)
                                nameError = null
                            },
                            placeholder = "e.g., Atorvastatin 20mg",
                            leadingIcon = Icons.Outlined.Medication,
                            errorText = nameError,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Next
                            ),
                            testTag = "input_medicine_name"
                        )

                        // 2. Medicine Usage (Purpose)
                        AuraMedInputField(
                            label = "2. Medicine Usage (Purpose) *",
                            badgeText = if (isScanReview && !scannedPrefill.usageHint.isNullOrBlank()) "Extracted" else if (isScanReview) "Manual" else null,
                            value = usage,
                            onValueChange = {
                                usage = it.take(Medicine.MAX_USAGE_LENGTH)
                                usageError = null
                            },
                            placeholder = "e.g., Cholesterol & heart health",
                            leadingIcon = Icons.Outlined.Description,
                            errorText = usageError,
                            minLines = 2,
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Next
                            ),
                            testTag = "input_medicine_usage"
                        )

                        // 3. Dosage Instructions (ALWAYS compulsory & manual)
                        AuraMedInputField(
                            label = "Dosage – Required *",
                            badgeText = "Manual only",
                            badgeUrgent = true,
                            value = dosage,
                            onValueChange = {
                                dosage = it.take(Medicine.MAX_DOSAGE_LENGTH)
                                dosageError = null
                            },
                            placeholder = "Enter dosage manually (e.g. 500 mg)",
                            leadingIcon = Icons.Outlined.Schedule,
                            errorText = dosageError,
                            minLines = 2,
                            maxLines = 3,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Done
                            ),
                            testTag = "input_medicine_dosage"
                        )

                        val previewRefill = remember(dosage, tabletsText, form) {
                            val count = tabletsText.toLongOrNull() ?: 0L
                            RefillCalculator.calculateFromRaw(dosage, count, form.unitLabel)
                        }
                        if (previewRefill != null) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = if (previewRefill.needsRefill) AmberContainer else GoldTintContainer,
                                border = BorderStroke(
                                    1.dp,
                                    if (previewRefill.needsRefill) AmberBorder else GoldHairline
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Inventory2,
                                        contentDescription = null,
                                        tint = if (previewRefill.needsRefill) AmberExpiring else LuminousGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (previewRefill.needsRefill) {
                                            "Rate: ${previewRefill.formattedDailyRate()} • ${previewRefill.formattedDaysSupply()} (below 5-day refill alert)"
                                        } else {
                                            "Detected rate: ${previewRefill.formattedDailyRate()} • ${previewRefill.formattedDaysSupply()}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (previewRefill.needsRefill) AmberExpiring else LuminousGold
                                    )
                                }
                            }
                        }

                        // 4. Expiry Date Picker Card
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { showDatePicker = true }
                                .testTag("input_expiry_date_button"),
                            shape = RoundedCornerShape(16.dp),
                            color = ObsidianSurface,
                            border = BorderStroke(
                                1.dp,
                                if (expiryError != null) CrimsonBorder else GoldHairline
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarToday,
                                    contentDescription = "Expiry Date",
                                    tint = if (expiryError != null) CrimsonExpired else ChampagneGold
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "4. Expiry Date *",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = LuminousGold
                                        )
                                        if (isScanReview) {
                                            FieldOriginPill(
                                                text = if (scannedPrefill.expiryDateMillis != null) "Extracted" else "Select date",
                                                urgent = scannedPrefill.expiryDateMillis == null
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (expiryDateMillis > 0L) {
                                            Medicine.formatEpochUtc(expiryDateMillis)
                                        } else {
                                            "Not detected — tap to select"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (expiryDateMillis > 0L) IvoryText else SlateMuted,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (expiryError != null) {
                                        Text(
                                            text = expiryError ?: "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CrimsonExpired
                                        )
                                    }
                                }
                                Text(
                                    text = if (expiryDateMillis > 0L) "Change" else "Select",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ChampagneGold
                                )
                            }
                        }

                        // 5. Tablets / Units Left
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = ObsidianSurface,
                            border = BorderStroke(
                                1.dp,
                                if (tabletsError != null) CrimsonBorder else ObsidianBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Inventory2,
                                    contentDescription = "Tablets left",
                                    tint = ChampagneGold
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Tablets Left",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LuminousGold
                                    )
                                    BasicTextField(
                                        value = tabletsText,
                                        onValueChange = { raw ->
                                            tabletsText = raw.filter { it.isDigit() }.take(6)
                                            tabletsError = null
                                        },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.titleMedium.copy(
                                            color = IvoryText,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        cursorBrush = SolidColor(ChampagneGold),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 2.dp)
                                            .testTag("input_tablets_left")
                                    )
                                    if (tabletsError != null) {
                                        Text(
                                            text = tabletsError ?: "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CrimsonExpired
                                        )
                                    }
                                }
                                AccessibleStepperButton(
                                    icon = Icons.Outlined.Remove,
                                    contentDescription = "Decrease count",
                                    onClick = {
                                        val current = tabletsText.toLongOrNull() ?: 0L
                                        tabletsText = (current - 1L).coerceAtLeast(0L).toString()
                                    }
                                )
                                AccessibleStepperButton(
                                    icon = Icons.Outlined.Add,
                                    contentDescription = "Increase count",
                                    onClick = {
                                        val current = tabletsText.toLongOrNull() ?: 0L
                                        tabletsText = (current + 1L).coerceAtMost(Medicine.MAX_TABLETS_LEFT).toString()
                                    }
                                )
                            }
                        }

                        // Medication Form Selector
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Medication Form",
                                style = MaterialTheme.typography.labelLarge,
                                color = ChampagneMuted
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(MedicineForm.entries) { option ->
                                    val selected = form == option
                                    FilterChip(
                                        selected = selected,
                                        onClick = { formName = option.name },
                                        label = { Text(option.label) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = medicineFormIcon(option),
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = ObsidianSurface,
                                            labelColor = ChampagneMuted,
                                            iconColor = ChampagneMuted,
                                            selectedContainerColor = GoldTintContainer,
                                            selectedLabelColor = LuminousGold,
                                            selectedLeadingIconColor = LuminousGold
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = selected,
                                            borderColor = ObsidianBorder,
                                            selectedBorderColor = ChampagneGold
                                        )
                                    )
                                }
                            }
                        }

                        // Batch Number
                        AuraMedInputField(
                            label = "Batch Number (Optional)",
                            badgeText = if (isScanReview && !scannedPrefill.batchNumber.isNullOrBlank()) "Extracted" else null,
                            value = batchNumber,
                            onValueChange = { batchNumber = it.take(Medicine.MAX_BATCH_LENGTH) },
                            placeholder = "e.g., B.No. AB12345",
                            leadingIcon = Icons.Outlined.QrCode2,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                imeAction = ImeAction.Next
                            ),
                            testTag = "input_medicine_batch"
                        )

                        // Manufacturer
                        AuraMedInputField(
                            label = "Manufacturer (Optional)",
                            badgeText = if (isScanReview && !scannedPrefill.manufacturer.isNullOrBlank()) "Extracted" else null,
                            value = manufacturer,
                            onValueChange = { manufacturer = it.take(Medicine.MAX_MANUFACTURER_LENGTH) },
                            placeholder = "e.g., Sun Pharma, Cipla…",
                            leadingIcon = Icons.Outlined.Business,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Next
                            ),
                            testTag = "input_medicine_manufacturer"
                        )

                        // Optional Notes
                        AuraMedInputField(
                            label = "Notes (Optional)",
                            value = notes,
                            onValueChange = { notes = it.take(Medicine.MAX_NOTES_LENGTH) },
                            placeholder = "Storage tip, doctor note…",
                            leadingIcon = Icons.AutoMirrored.Outlined.StickyNote2,
                            minLines = 2,
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Done
                            ),
                            testTag = "input_medicine_notes"
                        )

                        Spacer(Modifier.height(6.dp))

                        GoldPrimaryButton(
                            text = when {
                                existingMedicine != null -> "Save Changes"
                                isScanReview -> "Confirm & Save Medicine"
                                else -> "Save to Vault"
                            },
                            leadingIcon = Icons.Outlined.Check,
                            isLoading = isSaving,
                            enabled = !isSaving,
                            testTag = "save_medicine_button",
                            onClick = {
                                val trimmedName = name.trim()
                                val trimmedUsage = usage.trim()
                                val trimmedDosage = dosage.trim()
                                val parsedTablets = tabletsText.toLongOrNull()

                                nameError = if (trimmedName.isEmpty()) "Enter the medicine name" else null
                                usageError = if (trimmedUsage.isEmpty()) "Enter its usage or purpose" else null
                                dosageError = if (trimmedDosage.isEmpty()) {
                                    "Please enter the dosage before saving this medicine."
                                } else null
                                expiryError = if (expiryDateMillis <= 0L) "Please select the expiry date" else null
                                tabletsError = if (parsedTablets == null || parsedTablets !in 0L..Medicine.MAX_TABLETS_LEFT) {
                                    "Enter total quantity"
                                } else null

                                if (nameError == null && usageError == null && dosageError == null &&
                                    expiryError == null && tabletsError == null && parsedTablets != null
                                ) {
                                    onSave(
                                        trimmedName,
                                        trimmedUsage,
                                        trimmedDosage,
                                        expiryDateMillis,
                                        parsedTablets,
                                        form,
                                        notes.trim(),
                                        batchNumber.trim(),
                                        manufacturer.trim()
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = expiryDateMillis.takeIf { it > 0L }
                ?: Medicine.todayUtcMidnightMillis()
        )
        Dialog(
            onDismissRequest = { showDatePicker = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                val targetCalendarWidth = 360.dp
                val scale = ((maxWidth / targetCalendarWidth) * 0.96f).coerceIn(0.78f, 0.95f)
                val scaledCardWidth = (maxWidth).coerceAtMost(356.dp)

                Surface(
                    modifier = Modifier.widthIn(max = scaledCardWidth),
                    shape = RoundedCornerShape(24.dp),
                    color = ObsidianCardHigh,
                    border = BorderStroke(1.dp, GoldHairline)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)
                    ) {
                        Text(
                            text = "Select Expiry Date",
                            style = MaterialTheme.typography.titleMedium,
                            color = LuminousGold,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clipToBounds()
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            DatePicker(
                                state = datePickerState,
                                title = null,
                                showModeToggle = false,
                                colors = DatePickerDefaults.colors(
                                    containerColor = ObsidianCardHigh,
                                    titleContentColor = LuminousGold,
                                    headlineContentColor = IvoryText,
                                    weekdayContentColor = ChampagneMuted,
                                    subheadContentColor = LuminousGold,
                                    navigationContentColor = IvoryText,
                                    yearContentColor = IvoryText,
                                    currentYearContentColor = LuminousGold,
                                    selectedYearContentColor = ObsidianOnGold,
                                    selectedYearContainerColor = ChampagneGold,
                                    dayContentColor = IvoryText,
                                    selectedDayContainerColor = ChampagneGold,
                                    selectedDayContentColor = ObsidianOnGold,
                                    todayDateBorderColor = ChampagneGold,
                                    todayContentColor = LuminousGold
                                ),
                                modifier = Modifier
                                    .requiredWidth(targetCalendarWidth)
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                    }
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { showDatePicker = false }) {
                                Text("Cancel", color = ChampagneMuted)
                            }
                            TextButton(
                                onClick = {
                                    datePickerState.selectedDateMillis?.let { selected ->
                                        expiryDateMillis = selected.coerceIn(0L, Medicine.MAX_EXPIRY_MILLIS)
                                        expiryError = null
                                    }
                                    showDatePicker = false
                                }
                            ) {
                                Text("Confirm", color = ChampagneGold, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean luxury input built directly on BasicTextField inside a bordered Surface.
 * Avoids Material 3 OutlinedTextField's label-notch ClipOp.Difference cutout that can
 * render a stark dark box behind fields while the software keyboard is open.
 */
@Composable
private fun ScannedReviewBanner(
    scanned: ScannedMedicineData?,
    frontBitmap: Bitmap?,
    backBitmap: Bitmap?,
    onRetakeSide: ((ScanSide) -> Unit)?
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scanned_review_banner"),
        shape = RoundedCornerShape(18.dp),
        color = GoldTintContainer,
        border = BorderStroke(1.dp, GoldHairline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = LuminousGold,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "AI Packaging Scan Complete",
                    style = MaterialTheme.typography.titleSmall,
                    color = IvoryText,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("form_ai_caution_banner"),
                shape = RoundedCornerShape(12.dp),
                color = AmberContainer,
                border = BorderStroke(1.dp, AmberBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = AmberExpiring,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Caution: This result is AI-based and may make mistakes. Please re-verify medicine name, tablet count, usage, and expiry date against the physical packaging. Enter Dosage manually before saving.",
                        style = MaterialTheme.typography.bodySmall,
                        color = IvoryText.copy(alpha = 0.92f)
                    )
                }
            }
            if (scanned?.extractionNotes?.isNotBlank() == true) {
                Text(
                    text = "Scan note: ${scanned.extractionNotes}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChampagneMuted
                )
            }
            if (scanned?.uncertainFields?.isNotEmpty() == true) {
                Text(
                    text = "Needs manual check: ${scanned.uncertainFields.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberExpiring
                )
            }
            if (frontBitmap != null || backBitmap != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (frontBitmap != null) {
                        ReviewThumbTile(
                            label = "Front",
                            bitmap = frontBitmap,
                            onRetake = { onRetakeSide?.invoke(ScanSide.FRONT) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (backBitmap != null) {
                        ReviewThumbTile(
                            label = "Back",
                            bitmap = backBitmap,
                            onRetake = { onRetakeSide?.invoke(ScanSide.BACK) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewThumbTile(
    label: String,
    bitmap: Bitmap,
    onRetake: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianElevated)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onRetake)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "$label side scanned image",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = IvoryText,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Retake",
                style = MaterialTheme.typography.labelSmall,
                color = LuminousGold
            )
        }
    }
}

@Composable
private fun FieldOriginPill(
    text: String,
    urgent: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (urgent) AmberContainer else ObsidianCardHigh,
        border = BorderStroke(1.dp, if (urgent) AmberBorder else GoldHairline)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (urgent) AmberExpiring else LuminousGold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            maxLines = 1
        )
    }
}

@Composable
private fun AuraMedInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    testTag: String,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    badgeUrgent: Boolean = false,
    errorText: String? = null,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 4,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    var isFocused by remember { mutableStateOf(false) }

    val borderColor = when {
        errorText != null -> CrimsonBorder
        isFocused -> ChampagneGold
        else -> ObsidianBorder
    }
    val containerColor = if (isFocused) ObsidianElevated else ObsidianSurface
    val labelColor = when {
        errorText != null -> CrimsonExpired
        isFocused -> LuminousGold
        else -> ChampagneMuted
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = labelColor,
                fontWeight = FontWeight.Medium
            )
            if (badgeText != null) {
                FieldOriginPill(text = badgeText, urgent = badgeUrgent)
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = containerColor,
            border = BorderStroke(if (isFocused || errorText != null) 1.5.dp else 1.dp, borderColor)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (errorText != null) CrimsonExpired else ChampagneGold,
                    modifier = Modifier
                        .size(20.dp)
                        .padding(top = if (singleLine) 0.dp else 2.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = SlateMuted
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = singleLine,
                        minLines = minLines,
                        maxLines = maxLines,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = IvoryText),
                        cursorBrush = SolidColor(ChampagneGold),
                        keyboardOptions = keyboardOptions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { isFocused = it.isFocused }
                            .testTag(testTag)
                    )
                }
            }
        }
        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = CrimsonExpired,
                modifier = Modifier.padding(start = 6.dp)
            )
        }
    }
}
