package com.example.ui.inventory

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.Medicine
import com.example.model.MedicineForm
import com.example.model.RefillCalculator
import com.example.ui.components.AccessibleStepperButton
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.medicineFormIcon
import com.example.ui.theme.AmberBorder
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberExpiring
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneMuted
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
    onSave: (
        name: String,
        usage: String,
        dosage: String,
        expiryDateMillis: Long,
        tabletsLeft: Long,
        form: MedicineForm,
        notes: String
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    var name by remember(existingMedicine?.id) { mutableStateOf(existingMedicine?.name ?: "") }
    var usage by remember(existingMedicine?.id) { mutableStateOf(existingMedicine?.usage ?: "") }
    var dosage by remember(existingMedicine?.id) { mutableStateOf(existingMedicine?.dosage ?: "") }
    var expiryDateMillis by remember(existingMedicine?.id) {
        mutableLongStateOf(
            existingMedicine?.expiryDateMillis?.takeIf { it > 0L }
                ?: (Medicine.todayUtcMidnightMillis() + 180L * Medicine.MILLIS_PER_DAY)
        )
    }
    var tabletsText by remember(existingMedicine?.id) {
        mutableStateOf((existingMedicine?.tabletsLeft ?: 30L).toString())
    }
    var form by remember(existingMedicine?.id) {
        mutableStateOf(existingMedicine?.formEnum ?: MedicineForm.TABLET)
    }
    var notes by remember(existingMedicine?.id) { mutableStateOf(existingMedicine?.notes ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }

    var nameError by remember { mutableStateOf<String?>(null) }
    var usageError by remember { mutableStateOf<String?>(null) }
    var dosageError by remember { mutableStateOf<String?>(null) }
    var tabletsError by remember { mutableStateOf<String?>(null) }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ChampagneGold,
        unfocusedBorderColor = ObsidianBorder,
        focusedLabelColor = LuminousGold,
        unfocusedLabelColor = ChampagneMuted,
        focusedContainerColor = ObsidianElevated,
        unfocusedContainerColor = ObsidianSurface,
        focusedTextColor = IvoryText,
        unfocusedTextColor = IvoryText,
        cursorColor = ChampagneGold,
        errorBorderColor = CrimsonExpired,
        errorLabelColor = CrimsonExpired
    )

    Scaffold(
        containerColor = ObsidianVoid,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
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
                        text = if (existingMedicine == null) "Add Medicine" else "Edit Medicine",
                        style = MaterialTheme.typography.headlineMedium,
                        color = IvoryText
                    )
                    Text(
                        text = "Enter prescription details in order below",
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
                // 1. Medicine Name
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(Medicine.MAX_NAME_LENGTH)
                        nameError = null
                    },
                    label = { Text("1. Medicine Name *") },
                    placeholder = { Text("e.g., Atorvastatin 20mg", color = SlateMuted) },
                    leadingIcon = {
                        Icon(Icons.Outlined.Medication, null, tint = ChampagneGold)
                    },
                    isError = nameError != null,
                    supportingText = nameError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    colors = textFieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_medicine_name")
                )

                // 2. Medicine Usage (Purpose)
                OutlinedTextField(
                    value = usage,
                    onValueChange = {
                        usage = it.take(Medicine.MAX_USAGE_LENGTH)
                        usageError = null
                    },
                    label = { Text("2. Medicine Usage (Purpose) *") },
                    placeholder = { Text("e.g., Cholesterol & heart health", color = SlateMuted) },
                    leadingIcon = {
                        Icon(Icons.Outlined.Description, null, tint = ChampagneGold)
                    },
                    isError = usageError != null,
                    supportingText = usageError?.let { msg -> { Text(msg) } },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next
                    ),
                    colors = textFieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_medicine_usage")
                )

                // 3. Dosage Instructions
                OutlinedTextField(
                    value = dosage,
                    onValueChange = {
                        dosage = it.take(Medicine.MAX_DOSAGE_LENGTH)
                        dosageError = null
                    },
                    label = { Text("3. Dosage Instructions *") },
                    placeholder = { Text("e.g., 1 tablet nightly after dinner", color = SlateMuted) },
                    leadingIcon = {
                        Icon(Icons.Outlined.Schedule, null, tint = ChampagneGold)
                    },
                    isError = dosageError != null,
                    supportingText = dosageError?.let { msg -> { Text(msg) } },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done
                    ),
                    colors = textFieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_medicine_dosage")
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
                    border = BorderStroke(1.dp, GoldHairline)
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
                            tint = ChampagneGold
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "4. Expiry Date *",
                                style = MaterialTheme.typography.labelMedium,
                                color = LuminousGold
                            )
                            Text(
                                text = Medicine.formatEpochUtc(expiryDateMillis),
                                style = MaterialTheme.typography.titleMedium,
                                color = IvoryText,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "Change",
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
                    border = BorderStroke(1.dp, ObsidianBorder)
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
                        OutlinedTextField(
                            value = tabletsText,
                            onValueChange = { raw ->
                                tabletsText = raw.filter { it.isDigit() }.take(6)
                                tabletsError = null
                            },
                            label = { Text("Tablets Left") },
                            isError = tabletsError != null,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = textFieldColors,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_tablets_left")
                        )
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
                                onClick = { form = option },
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

                // Optional Notes
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(Medicine.MAX_NOTES_LENGTH) },
                    label = { Text("Notes (Optional)") },
                    placeholder = { Text("Batch number, storage tip, doctor…", color = SlateMuted) },
                    leadingIcon = {
                        Icon(Icons.Outlined.StickyNote2, null, tint = ChampagneGold)
                    },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    colors = textFieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_medicine_notes")
                )

                Spacer(Modifier.height(6.dp))

                GoldPrimaryButton(
                    text = if (existingMedicine == null) "Save to Vault" else "Save Changes",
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
                        dosageError = if (trimmedDosage.isEmpty()) "Enter dosage instructions" else null
                        tabletsError = if (parsedTablets == null || parsedTablets !in 0L..Medicine.MAX_TABLETS_LEFT) {
                            "Invalid count"
                        } else null

                        if (nameError == null && usageError == null && dosageError == null && tabletsError == null) {
                            onSave(
                                trimmedName,
                                trimmedUsage,
                                trimmedDosage,
                                expiryDateMillis,
                                parsedTablets!!,
                                form,
                                notes.trim()
                            )
                        }
                    }
                )
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = expiryDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            colors = DatePickerDefaults.colors(containerColor = ObsidianCardHigh),
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selected ->
                            expiryDateMillis = selected.coerceIn(0L, Medicine.MAX_EXPIRY_MILLIS)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Confirm", color = ChampagneGold, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", color = ChampagneMuted)
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                colors = DatePickerDefaults.colors(
                    containerColor = ObsidianCardHigh,
                    titleContentColor = LuminousGold,
                    headlineContentColor = IvoryText,
                    weekdayContentColor = ChampagneMuted,
                    dayContentColor = IvoryText,
                    selectedDayContainerColor = ChampagneGold,
                    selectedDayContentColor = ObsidianOnGold,
                    todayDateBorderColor = ChampagneGold,
                    todayContentColor = LuminousGold
                )
            )
        }
    }
}
