package com.example.ui.inventory

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ExpiryStatus
import com.example.model.Medicine
import com.example.model.MedicineForm
import com.example.ui.components.FormMedallion
import com.example.ui.components.StatusPill
import com.example.ui.components.medicineFormIcon
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneMuted
import com.example.ui.theme.GoldHairline
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LuminousGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOnGold
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateMuted

@Composable
fun SearchMedicinesScreen(
    viewModel: InventoryViewModel,
    alertDaysPrior: Int,
    onMedicineClick: (Medicine) -> Unit,
    onBack: () -> Unit = {}
) {
    BackHandler(onBack = onBack)

    val medicinesState by viewModel.medicinesState.collectAsStateWithLifecycle()
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()

    val allMedicines = (medicinesState as? UiState.Success)?.data.orEmpty()
    val results = remember(allMedicines, query, selectedCategory) {
        val byCat = viewModel.filteredByCategory(allMedicines, selectedCategory)
        viewModel.filteredBySearch(byCat, query)
    }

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
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(
                    start = 18.dp,
                    end = 18.dp,
                    top = 14.dp,
                    bottom = 128.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "search_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Search Vault",
                            style = MaterialTheme.typography.headlineLarge,
                            color = IvoryText
                        )
                        Text(
                            text = "Search by name, batch, manufacturer, usage or dosage",
                            style = MaterialTheme.typography.bodySmall,
                            color = ChampagneMuted
                        )
                    }
                }

                item(key = "search_input") {
                    AuraMedSearchInput(
                        value = query,
                        onValueChange = viewModel::updateSearchQuery,
                        placeholder = "Search medicines…",
                        testTag = "search_screen_input"
                    )
                }

                item(key = "search_categories") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        item(key = "s_cat_all") {
                            Surface(
                                onClick = { viewModel.selectCategory(null) },
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(50),
                                color = if (selectedCategory == null) ChampagneGold else ObsidianElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (selectedCategory == null) LuminousGold else ObsidianBorder
                                )
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "All",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selectedCategory == null) ObsidianOnGold else IvoryText,
                                        fontWeight = if (selectedCategory == null) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                        items(MedicineForm.entries, key = { "s_cat_${it.name}" }) { form ->
                            val selected = selectedCategory == form
                            Surface(
                                onClick = { viewModel.selectCategory(if (selected) null else form) },
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(50),
                                color = if (selected) ChampagneGold else ObsidianElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) LuminousGold else ObsidianBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = medicineFormIcon(form),
                                        contentDescription = null,
                                        tint = if (selected) ObsidianOnGold else LuminousGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = form.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) ObsidianOnGold else IvoryText,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "results_count") {
                    Text(
                        text = "${results.size} medicine${if (results.size == 1) "" else "s"} found",
                        style = MaterialTheme.typography.labelMedium,
                        color = ChampagneMuted
                    )
                }

                if (results.isEmpty()) {
                    item(key = "search_empty_state") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = ObsidianSurface,
                            border = BorderStroke(1.dp, ObsidianBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = null,
                                    tint = SlateMuted,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "No matching medicines",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = IvoryText
                                )
                                Text(
                                    text = "Try a different keyword or clear the category filter.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ChampagneMuted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(results, key = { "search_${it.id}" }) { med ->
                        SearchResultRow(
                            medicine = med,
                            alertDaysPrior = alertDaysPrior,
                            onClick = { onMedicineClick(med) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuraMedSearchInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    testTag: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = ObsidianElevated,
        border = BorderStroke(1.dp, if (value.isNotEmpty()) ChampagneGold else ObsidianBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = "Search",
                tint = LuminousGold,
                modifier = Modifier.size(20.dp)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 12.dp)
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = SlateMuted
                    )
                }
                androidx.compose.foundation.text.BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = IvoryText),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(ChampagneGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(testTag)
                )
            }
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Clear search",
                        tint = ChampagneMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchResultRow(
    medicine: Medicine,
    alertDaysPrior: Int,
    onClick: () -> Unit
) {
    val status = medicine.expiryStatus(alertDaysPrior)
    val days = medicine.daysUntilExpiry()
    val pillText = when (status) {
        ExpiryStatus.EXPIRED -> "Expired"
        ExpiryStatus.EXPIRING_SOON -> if (days == 0L) "Today" else "${days}d left"
        ExpiryStatus.SAFE -> "${days}d valid"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("search_result_${medicine.id}"),
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FormMedallion(form = medicine.formEnum, status = status, size = 44.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = medicine.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = IvoryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = buildString {
                    append(medicine.formattedExpiryDate())
                    if (medicine.batchNumber.isNotBlank()) append(" • B: ${medicine.batchNumber}")
                    else if (medicine.manufacturer.isNotBlank()) append(" • ${medicine.manufacturer}")
                    else if (medicine.usage.isNotBlank()) append(" • ${medicine.usage}")
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ChampagneMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                StatusPill(label = pillText, status = status)
                Text(
                    text = "${medicine.tabletsLeft} left",
                    style = MaterialTheme.typography.labelSmall,
                    color = LuminousGold
                )
            }
        }
    }
}
