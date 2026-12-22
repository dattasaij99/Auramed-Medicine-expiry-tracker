package com.example.ui.inventory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.MedicineTriageDecision
import com.example.ai.VaultTriageResult
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.medicineFormIcon
import com.example.ui.theme.AmberBorder
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberExpiring
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneMuted
import com.example.ui.theme.CrimsonBorder
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonExpired
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.GoldHairline
import com.example.ui.theme.GoldTintContainer
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LuminousGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCardHigh
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateMuted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiTriageSheet(
    state: UiState<VaultTriageResult>,
    isApplyingCategories: Boolean,
    sortByAiScore: Boolean,
    onRetry: () -> Unit,
    onToggleSortByAiScore: () -> Unit,
    onApplyCategories: (List<MedicineTriageDecision>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianVoid,
        contentColor = IvoryText,
        scrimColor = Color.Black.copy(alpha = 0.65f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(GoldTintContainer)
                            .border(1.dp, GoldHairline, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = LuminousGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Sort, Score & Decide",
                            style = MaterialTheme.typography.titleLarge,
                            color = IvoryText,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Live AI triage & category checks",
                            style = MaterialTheme.typography.bodySmall,
                            color = ChampagneMuted
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("ai_sheet_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close AI triage sheet",
                        tint = ChampagneMuted
                    )
                }
            }

            when (state) {
                is UiState.Loading -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = ObsidianSurface,
                        border = BorderStroke(1.dp, GoldHairline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp, horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                color = ChampagneGold,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "Scoring & sorting your vault…",
                                style = MaterialTheme.typography.titleMedium,
                                color = IvoryText,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Checking medicine categories, urgency scores, and refill risks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ChampagneMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                is UiState.Error -> {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_error_card"),
                        shape = RoundedCornerShape(20.dp),
                        color = CrimsonContainer,
                        border = BorderStroke(1.dp, CrimsonBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = CrimsonExpired,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = "AI triage unavailable",
                                style = MaterialTheme.typography.titleMedium,
                                color = IvoryText
                            )
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = ChampagneMuted,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            OutlinedButton(
                                onClick = onRetry,
                                modifier = Modifier.testTag("ai_retry_button"),
                                border = BorderStroke(1.dp, CrimsonBorder),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = IvoryText
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Try Again")
                            }
                        }
                    }
                }

                is UiState.Success -> {
                    val result = state.data
                    val updates = result.pendingCategoryUpdates

                    // Summary Card
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = GoldTintContainer,
                        border = BorderStroke(1.dp, GoldHairline)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = result.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = IvoryText
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${result.decisions.size} checked • ${updates.size} category update${if (updates.size == 1) "" else "s"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LuminousGold
                                )
                                Surface(
                                    onClick = onToggleSortByAiScore,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("ai_sort_toggle_button"),
                                    shape = RoundedCornerShape(50),
                                    color = if (sortByAiScore) ChampagneGold else ObsidianElevated,
                                    border = BorderStroke(
                                        1.dp,
                                        if (sortByAiScore) LuminousGold else ObsidianBorder
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.SwapVert,
                                            contentDescription = null,
                                            tint = if (sortByAiScore) ObsidianVoid else LuminousGold,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = if (sortByAiScore) "Sorted by AI" else "Sort Home",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (sortByAiScore) ObsidianVoid else IvoryText,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Ranked Decisions List
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(result.decisions, key = { it.id }) { decision ->
                            DecisionRowCard(decision = decision)
                        }
                    }

                    // One-tap Apply Categories button
                    if (updates.isNotEmpty()) {
                        GoldPrimaryButton(
                            text = "Apply ${updates.size} Category Update${if (updates.size == 1) "" else "s"}",
                            leadingIcon = Icons.Outlined.CheckCircle,
                            isLoading = isApplyingCategories,
                            onClick = { onApplyCategories(updates) },
                            testTag = "ai_apply_categories_button"
                        )
                    } else {
                        OutlinedButton(
                            onClick = onRetry,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("ai_rerun_button"),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, GoldHairline),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = LuminousGold)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Re-run AI Check")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DecisionRowCard(decision: MedicineTriageDecision) {
    val (scoreColor, scoreBg, scoreBorder) = when {
        decision.urgencyScore >= 80 -> Triple(CrimsonExpired, CrimsonContainer, CrimsonBorder)
        decision.urgencyScore >= 55 -> Triple(AmberExpiring, AmberContainer, AmberBorder)
        else -> Triple(EmeraldSafe, EmeraldContainer, EmeraldBorder)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_decision_row_${decision.id}"),
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, if (decision.hasCategoryUpdate) GoldHairline else ObsidianBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Urgency score badge
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(scoreBg)
                    .border(1.dp, scoreBorder, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${decision.urgencyScore}",
                        style = MaterialTheme.typography.titleMedium,
                        color = scoreColor,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "SCORE",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChampagneMuted
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = decision.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = IvoryText,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = decision.reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = ChampagneMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Category badge
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (decision.hasCategoryUpdate) GoldTintContainer else ObsidianCardHigh,
                        border = BorderStroke(
                            1.dp,
                            if (decision.hasCategoryUpdate) ChampagneGold else ObsidianBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = medicineFormIcon(decision.suggestedForm),
                                contentDescription = null,
                                tint = if (decision.hasCategoryUpdate) LuminousGold else SlateMuted,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (decision.hasCategoryUpdate) {
                                    "${decision.currentForm.label} → ${decision.suggestedForm.label}"
                                } else {
                                    decision.suggestedForm.label
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (decision.hasCategoryUpdate) LuminousGold else ChampagneMuted,
                                maxLines = 1
                            )
                        }
                    }

                    // Strict yes/no badges
                    DecisionBadge(
                        label = if (decision.needsImmediateAction) "Action: Yes" else "Action: No",
                        active = decision.needsImmediateAction,
                        activeColor = CrimsonExpired,
                        activeBg = CrimsonContainer
                    )
                    if (decision.isRefillRisk) {
                        DecisionBadge(
                            label = "Refill: Yes",
                            active = true,
                            activeColor = AmberExpiring,
                            activeBg = AmberContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DecisionBadge(
    label: String,
    active: Boolean,
    activeColor: Color,
    activeBg: Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (active) activeBg else ObsidianElevated,
        border = BorderStroke(
            1.dp,
            if (active) activeColor.copy(alpha = 0.5f) else ObsidianBorder
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) activeColor else SlateMuted,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            maxLines = 1
        )
    }
}
