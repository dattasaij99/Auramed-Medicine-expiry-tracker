package com.example.ui.inventory

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.R
import com.example.data.OfflineSupport
import com.example.model.ExpiryStatus
import com.example.model.Medicine
import com.example.model.MedicineForm
import com.example.model.RefillCalculator
import com.example.model.RefillInfo
import com.example.notifications.ExpiryNotificationHelper
import com.example.ui.components.AccessibleStepperButton
import com.example.ui.components.FormMedallion
import com.example.ui.components.GoldMetallicBrush
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.ObsidianCardBrush
import com.example.ui.components.StatusPill
import com.example.ui.components.medicineFormIcon
import com.example.ui.components.statusColors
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
import com.example.ui.theme.ObsidianOnGold
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateMuted

@Composable
fun HomeScreen(
    viewModel: InventoryViewModel,
    userDisplayName: String,
    userEmail: String?,
    onAddClick: () -> Unit,
    onMedicineClick: (Medicine) -> Unit,
    onSignOutClick: () -> Unit,
    isLaunchOverlayActive: Boolean = false
) {
    val context = LocalContext.current
    val medicinesState by viewModel.medicinesState.collectAsStateWithLifecycle()
    val profile by viewModel.profileState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val aiSheetVisible by viewModel.aiSheetVisible.collectAsStateWithLifecycle()
    val aiTriageState by viewModel.aiTriageState.collectAsStateWithLifecycle()
    val isApplyingAiCategories by viewModel.isApplyingAiCategories.collectAsStateWithLifecycle()
    val sortByAiScore by viewModel.sortByAiScore.collectAsStateWithLifecycle()
    val aiScoresById by viewModel.aiScoresById.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    var hasNotificationPermission by remember {
        mutableStateOf(ExpiryNotificationHelper.hasNotificationPermission(context))
    }
    val isOnline by remember(context) { OfflineSupport.observeIsOnline(context) }
        .collectAsStateWithLifecycle(initialValue = OfflineSupport.isOnline(context))
    val lifecycleOwner = LocalLifecycleOwner.current

    val alertDaysPrior = profile?.alertDaysPrior?.toInt() ?: Medicine.DEFAULT_ALERT_DAYS_PRIOR
    val notificationsEnabled = profile?.notificationsEnabled ?: true

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        if (granted) {
            val meds = (medicinesState as? UiState.Success)?.data.orEmpty()
            val appContext = context.applicationContext
            scope.launch(Dispatchers.IO) {
                ExpiryNotificationHelper.cacheSummaryAndNotifyIfChanged(
                    context = appContext,
                    medicines = meds,
                    alertDaysPrior = alertDaysPrior,
                    enabled = notificationsEnabled,
                    forceNotifyIfDue = true
                )
            }
            viewModel.showMessage("Automatic expiry & refill alerts enabled.")
        } else {
            viewModel.showMessage("Enable notifications anytime to receive automatic alerts.")
        }
    }

    // Automatically request notification permission once after launch animation & first frame settle
    LaunchedEffect(notificationsEnabled, isLaunchOverlayActive) {
        if (!isLaunchOverlayActive && notificationsEnabled && ExpiryNotificationHelper.shouldAutoPromptPermission(context)) {
            delay(500L)
            ExpiryNotificationHelper.markPermissionPrompted(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Re-check permission status & trigger due daily alerts off main thread on foreground resume
    DisposableEffect(lifecycleOwner, medicinesState, alertDaysPrior, notificationsEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPermission = ExpiryNotificationHelper.hasNotificationPermission(context)
                val meds = (medicinesState as? UiState.Success)?.data
                if (meds != null) {
                    val appContext = context.applicationContext
                    scope.launch(Dispatchers.IO) {
                        ExpiryNotificationHelper.cacheSummaryAndNotifyIfChanged(
                            context = appContext,
                            medicines = meds,
                            alertDaysPrior = alertDaysPrior,
                            enabled = notificationsEnabled
                        )
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val allMedicines = (medicinesState as? UiState.Success)?.data.orEmpty()
    val expiredCount = remember(allMedicines, alertDaysPrior) {
        allMedicines.count { it.expiryStatus(alertDaysPrior) == ExpiryStatus.EXPIRED }
    }
    val expiringCount = remember(allMedicines, alertDaysPrior) {
        allMedicines.count { it.expiryStatus(alertDaysPrior) == ExpiryStatus.EXPIRING_SOON }
    }
    val medicinesLeftCount = remember(allMedicines, alertDaysPrior) {
        allMedicines.count {
            it.tabletsLeft > 0L && it.expiryStatus(alertDaysPrior) != ExpiryStatus.EXPIRED
        }
    }
    val lowRefillMedicines = remember(allMedicines, alertDaysPrior) {
        allMedicines.filter { med ->
            med.expiryStatus(alertDaysPrior) != ExpiryStatus.EXPIRED &&
                RefillCalculator.calculate(med)?.needsRefill == true
        }
    }
    val categoryCounts = remember(allMedicines) {
        allMedicines.groupingBy { it.formEnum }.eachCount()
    }
    val currentSelection = remember(
        allMedicines,
        selectedTab,
        selectedCategory,
        searchQuery,
        alertDaysPrior,
        sortByAiScore,
        aiScoresById
    ) {
        val byTab = viewModel.filteredByTab(allMedicines, selectedTab, alertDaysPrior)
        val byCategory = viewModel.filteredByCategory(byTab, selectedCategory)
        val filtered = viewModel.filteredBySearch(byCategory, searchQuery)
        if (sortByAiScore && aiScoresById.isNotEmpty()) {
            filtered.sortedByDescending { aiScoresById[it.id] ?: -1 }
        } else {
            filtered
        }
    }
    val searchedAll = remember(
        allMedicines,
        selectedCategory,
        searchQuery,
        sortByAiScore,
        aiScoresById
    ) {
        val byCategory = viewModel.filteredByCategory(allMedicines, selectedCategory)
        val filtered = viewModel.filteredBySearch(byCategory, searchQuery)
        if (sortByAiScore && aiScoresById.isNotEmpty()) {
            filtered.sortedByDescending { aiScoresById[it.id] ?: -1 }
        } else {
            filtered
        }
    }

    Scaffold(
        containerColor = ObsidianVoid,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to ObsidianSurface,
                        0.28f to ObsidianVoid,
                        1.0f to ObsidianVoid
                    )
                )
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .widthIn(max = 720.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(
                    start = 18.dp,
                    end = 18.dp,
                    top = 12.dp,
                    bottom = 128.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Luxury Header
                item(key = "header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "AURAMED",
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    brush = GoldMetallicBrush,
                                    letterSpacing = 3.5.sp
                                )
                            )
                            Text(
                                text = "Welcome, ${userDisplayName.substringBefore(" ").ifBlank { "Member" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ChampagneMuted
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    if (!ExpiryNotificationHelper.hasNotificationPermission(context) &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                    ) {
                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        val sent = ExpiryNotificationHelper.postImmediateCheckNotification(
                                            context, allMedicines, alertDaysPrior
                                        )
                                        viewModel.showMessage(
                                            if (sent) "Expiry alert notification sent."
                                            else "Enable notifications in settings to receive alerts."
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("notifications_bell_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(ObsidianElevated)
                                        .border(1.dp, GoldHairline, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (notificationsEnabled) {
                                            Icons.Outlined.NotificationsActive
                                        } else {
                                            Icons.Outlined.NotificationsOff
                                        },
                                        contentDescription = "Send expiry check notification",
                                        tint = if (expiredCount > 0 || expiringCount > 0) {
                                            AmberExpiring
                                        } else {
                                            ChampagneGold
                                        },
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Top Category Filter Chips: All | Tablets | Capsules | Liquid | Drops | Injection | Cream | Other
                item(key = "category_chips") {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_category_chips_row"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        item(key = "category_all") {
                            CategoryFilterChip(
                                label = "All",
                                count = allMedicines.size,
                                icon = null,
                                selected = selectedCategory == null,
                                onClick = { viewModel.selectCategory(null) },
                                testTag = "category_chip_all"
                            )
                        }
                        items(MedicineForm.entries, key = { "category_${it.name}" }) { form ->
                            CategoryFilterChip(
                                label = categoryChipLabel(form),
                                count = categoryCounts[form] ?: 0,
                                icon = medicineFormIcon(form),
                                selected = selectedCategory == form,
                                onClick = {
                                    viewModel.selectCategory(if (selectedCategory == form) null else form)
                                },
                                testTag = "category_chip_${form.name.lowercase()}"
                            )
                        }
                    }
                }

                // 2x2 Inventory Summary Grid: Total | Low Stock | Expiring Soon | Expired
                item(key = "top_tabs") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StatusTabCard(
                                title = "Total",
                                subtitle = "In vault",
                                count = allMedicines.size,
                                accent = LuminousGold,
                                containerColor = GoldTintContainer,
                                borderColor = GoldHairline,
                                selected = selectedTab == null,
                                onClick = { viewModel.clearTabFilter() },
                                testTag = "tab_total",
                                modifier = Modifier.weight(1f)
                            )
                            StatusTabCard(
                                title = "Low Stock",
                                subtitle = "< 5d left",
                                count = lowRefillMedicines.size,
                                accent = ChampagneGold,
                                containerColor = GoldTintContainer,
                                borderColor = GoldHairline,
                                selected = selectedTab == InventoryTab.MEDICINES_LEFT,
                                onClick = { viewModel.selectTab(InventoryTab.MEDICINES_LEFT) },
                                testTag = "tab_medicines_left",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StatusTabCard(
                                title = "Expiring Soon",
                                subtitle = "≤ ${alertDaysPrior}d",
                                count = expiringCount,
                                accent = AmberExpiring,
                                containerColor = AmberContainer,
                                borderColor = AmberBorder,
                                selected = selectedTab == InventoryTab.EXPIRING_SOON,
                                onClick = { viewModel.selectTab(InventoryTab.EXPIRING_SOON) },
                                testTag = "tab_expiring",
                                modifier = Modifier.weight(1f)
                            )
                            StatusTabCard(
                                title = stringResource(R.string.tab_expired),
                                subtitle = "Past due",
                                count = expiredCount,
                                accent = CrimsonExpired,
                                containerColor = CrimsonContainer,
                                borderColor = CrimsonBorder,
                                selected = selectedTab == InventoryTab.EXPIRED,
                                onClick = { viewModel.selectTab(InventoryTab.EXPIRED) },
                                testTag = "tab_expired",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Subtle Offline Mode Indicator (visible only when disconnected)
                item(key = "offline_banner") {
                    AnimatedVisibility(
                        visible = !isOnline,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("offline_mode_banner"),
                            shape = RoundedCornerShape(14.dp),
                            color = ObsidianElevated,
                            border = BorderStroke(1.dp, AmberBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CloudOff,
                                    contentDescription = "Offline mode",
                                    tint = AmberExpiring,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Offline mode • Changes save on device and sync when online.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AmberExpiring
                                )
                            }
                        }
                    }
                }

                // One-tap prompt if user hasn't allowed automatic system notifications yet
                item(key = "notification_permission_banner") {
                    AnimatedVisibility(
                        visible = notificationsEnabled && !hasNotificationPermission,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("enable_auto_alerts_banner")
                                .clickable {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                            shape = RoundedCornerShape(16.dp),
                            color = ObsidianElevated,
                            border = BorderStroke(1.dp, GoldHairline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsActive,
                                    contentDescription = "Enable automatic notifications",
                                    tint = ChampagneGold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Enable automatic push alerts",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = IvoryText,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Tap to allow background expiry & 5-day refill reminders.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ChampagneMuted
                                    )
                                }
                            }
                        }
                    }
                }

                // Push Alert Banner when urgent items exist
                item(key = "alert_banner") {
                    AnimatedVisibility(
                        visible = expiredCount > 0 || expiringCount > 0,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        val isCritical = expiredCount > 0
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.selectTab(
                                        if (isCritical) InventoryTab.EXPIRED else InventoryTab.EXPIRING_SOON
                                    )
                                },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isCritical) CrimsonContainer else AmberContainer,
                            border = BorderStroke(
                                1.dp,
                                if (isCritical) CrimsonBorder else AmberBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = "Expiry alert",
                                    tint = if (isCritical) CrimsonExpired else AmberExpiring,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when {
                                            expiredCount > 0 && expiringCount > 0 ->
                                                "$expiredCount expired • $expiringCount expiring soon"
                                            expiredCount > 0 ->
                                                "$expiredCount medicine${if (expiredCount == 1) "" else "s"} expired"
                                            else ->
                                                "$expiringCount medicine${if (expiringCount == 1) "" else "s"} expiring within $alertDaysPrior days"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isCritical) CrimsonExpired else AmberExpiring,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Automatic alerts active • Tap to inspect urgent items.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ChampagneMuted
                                    )
                                }
                            }
                        }
                    }
                }

                // Low Refill Alert Banner (< 5-day supply based on dosage)
                item(key = "refill_alert_banner") {
                    AnimatedVisibility(
                        visible = lowRefillMedicines.isNotEmpty(),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        val previewNames = lowRefillMedicines.take(2).joinToString(", ") { it.name }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("low_refill_banner")
                                .clickable {
                                    lowRefillMedicines.firstOrNull()?.let(onMedicineClick)
                                },
                            shape = RoundedCornerShape(16.dp),
                            color = GoldTintContainer,
                            border = BorderStroke(1.dp, GoldHairline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Inventory2,
                                    contentDescription = "Low refill supply alert",
                                    tint = LuminousGold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (lowRefillMedicines.size == 1) {
                                            "Refill alert: 1 medicine below 5-day supply"
                                        } else {
                                            "Refill alert: ${lowRefillMedicines.size} medicines below 5-day supply"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = LuminousGold,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "$previewNames • Tap to review supply",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ChampagneMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Luxury Search Bar below the three tabs
                item(key = "search_bar") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = viewModel::updateSearchQuery,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_medicines_input"),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.search_placeholder),
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateMuted
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = "Search",
                                tint = ChampagneGold,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Clear search",
                                        tint = ChampagneMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ChampagneGold,
                            unfocusedBorderColor = ObsidianBorder,
                            focusedContainerColor = ObsidianElevated,
                            unfocusedContainerColor = ObsidianSurface,
                            cursorColor = ChampagneGold,
                            focusedTextColor = IvoryText,
                            unfocusedTextColor = IvoryText
                        )
                    )
                }

                // Loading / Error / Empty / Data states
                when (val state = medicinesState) {
                    is UiState.Loading -> {
                        item(key = "loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 56.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = ChampagneGold)
                            }
                        }
                    }

                    is UiState.Error -> {
                        item(key = "error") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                color = CrimsonContainer,
                                border = BorderStroke(1.dp, CrimsonBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ErrorOutline,
                                        contentDescription = null,
                                        tint = CrimsonExpired,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Text(
                                        text = "Could not load vault",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = IvoryText
                                    )
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ChampagneMuted,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    is UiState.Success -> {
                        if (allMedicines.isEmpty()) {
                            item(key = "empty_vault") {
                                EmptyVaultCard(onAddClick = onAddClick)
                            }
                        } else {
                            // Section 1: Current Selection Carousel (Filtered by Tab + Search)
                            item(key = "current_header") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = when (selectedTab) {
                                            InventoryTab.EXPIRED -> "Expired Medicines"
                                            InventoryTab.EXPIRING_SOON -> "About to Expire (≤ ${alertDaysPrior}d)"
                                            InventoryTab.MEDICINES_LEFT -> "Low Stock (< 5d supply)"
                                            null -> stringResource(R.string.section_current_selection)
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = IvoryText
                                    )
                                    if (selectedTab != null) {
                                        TextButton(onClick = viewModel::clearTabFilter) {
                                            Text(
                                                text = "Show All",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ChampagneGold
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "${currentSelection.size} items",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ChampagneMuted
                                        )
                                    }
                                }
                            }

                            if (currentSelection.isEmpty()) {
                                item(key = "current_empty") {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(18.dp),
                                        color = ObsidianSurface,
                                        border = BorderStroke(1.dp, ObsidianBorder)
                                    ) {
                                        Text(
                                            text = "No medicines match this filter right now.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = ChampagneMuted,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(22.dp)
                                        )
                                    }
                                }
                            } else {
                                item(key = "current_carousel") {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        contentPadding = PaddingValues(end = 4.dp)
                                    ) {
                                        items(currentSelection, key = { "featured_${it.id}" }) { med ->
                                            FeaturedMedicineCard(
                                                medicine = med,
                                                alertDaysPrior = alertDaysPrior,
                                                onClick = { onMedicineClick(med) }
                                            )
                                        }
                                    }
                                }
                            }

                            // Section 2: All Medicines Inventory List (Expiry Date + Tablets Left)
                            item(key = "all_header") {
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = selectedCategory?.let { categoryChipLabel(it) }
                                                ?: stringResource(R.string.section_all_medicines),
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = IvoryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (sortByAiScore && aiScoresById.isNotEmpty()) {
                                                "${searchedAll.size} total • Sorted by AI score"
                                            } else {
                                                "${searchedAll.size} total"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ChampagneMuted
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (aiScoresById.isNotEmpty()) {
                                            Surface(
                                                onClick = viewModel::toggleSortByAiScore,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("toggle_ai_sort_chip"),
                                                shape = RoundedCornerShape(50),
                                                color = if (sortByAiScore) ChampagneGold else ObsidianElevated,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (sortByAiScore) LuminousGold else ObsidianBorder
                                                )
                                            ) {
                                                Box(
                                                    modifier = Modifier.size(48.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.SwapVert,
                                                        contentDescription = "Toggle AI score sort order",
                                                        tint = if (sortByAiScore) ObsidianOnGold else LuminousGold,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Surface(
                                            onClick = { viewModel.runAiSortAndScore(alertDaysPrior) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("ai_sort_score_button"),
                                            shape = RoundedCornerShape(50),
                                            color = GoldTintContainer,
                                            border = BorderStroke(1.dp, GoldHairline)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.AutoAwesome,
                                                    contentDescription = "AI Sort and Score",
                                                    tint = LuminousGold,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "AI Sort",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = LuminousGold,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (searchedAll.isEmpty()) {
                                val currentCategory = selectedCategory
                                item(key = "search_empty") {
                                    Text(
                                        text = when {
                                            searchQuery.isNotBlank() -> "No medicines match \"$searchQuery\"."
                                            currentCategory != null -> "No ${categoryChipLabel(currentCategory).lowercase()} in your vault yet."
                                            else -> "No medicines found."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ChampagneMuted,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 24.dp)
                                    )
                                }
                            } else {
                                items(searchedAll, key = { "list_${it.id}" }) { med ->
                                    MedicineInventoryRow(
                                        medicine = med,
                                        alertDaysPrior = alertDaysPrior,
                                        aiUrgencyScore = aiScoresById[med.id],
                                        onClick = { onMedicineClick(med) },
                                        onIncrement = { viewModel.adjustTablets(med, 1L) },
                                        onDecrement = { viewModel.adjustTablets(med, -1L) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (aiSheetVisible) {
        AiTriageSheet(
            state = aiTriageState,
            isApplyingCategories = isApplyingAiCategories,
            sortByAiScore = sortByAiScore,
            onRetry = { viewModel.runAiSortAndScore(alertDaysPrior) },
            onToggleSortByAiScore = viewModel::toggleSortByAiScore,
            onApplyCategories = viewModel::applyAiCategories,
            onDismiss = viewModel::dismissAiSheet
        )
    }
}

private fun categoryChipLabel(form: MedicineForm): String = when (form) {
    MedicineForm.TABLET -> "Tablets"
    MedicineForm.CAPSULE -> "Capsules"
    MedicineForm.LIQUID -> "Liquid"
    MedicineForm.DROPS -> "Drops"
    MedicineForm.INJECTION -> "Injection"
    MedicineForm.CREAM -> "Cream"
    MedicineForm.OTHER -> "Other"
}

@Composable
private fun CategoryFilterChip(
    label: String,
    count: Int,
    icon: ImageVector?,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val shape = RoundedCornerShape(50)
    Surface(
        onClick = onClick,
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag),
        shape = shape,
        color = if (selected) ChampagneGold else ObsidianElevated,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) LuminousGold else ObsidianBorder
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) ObsidianOnGold else LuminousGold,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) ObsidianOnGold else IvoryText,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
            if (count > 0) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (selected) ObsidianOnGold.copy(alpha = 0.16f)
                            else ObsidianCardHigh
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) ObsidianOnGold else ChampagneMuted,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusTabCard(
    title: String,
    subtitle: String,
    count: Int,
    accent: Color,
    containerColor: Color,
    borderColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier
            .testTag(testTag)
            .clip(shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = accent.copy(alpha = 0.25f)),
                onClick = onClick
            ),
        shape = shape,
        color = if (selected) containerColor else ObsidianElevated,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else ObsidianBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) accent else IvoryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineMedium,
                color = if (selected) IvoryText else accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) ChampagneMuted else SlateMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FeaturedMedicineCard(
    medicine: Medicine,
    alertDaysPrior: Int,
    onClick: () -> Unit
) {
    val status = medicine.expiryStatus(alertDaysPrior)
    val days = medicine.daysUntilExpiry()
    val (accent, _, border) = statusColors(status)
    val pillLabel = when (status) {
        ExpiryStatus.EXPIRED -> "${-days}d ago"
        ExpiryStatus.EXPIRING_SOON -> if (days == 0L) "Today" else "${days}d left"
        ExpiryStatus.SAFE -> "Safe"
    }

    Box(
        modifier = Modifier
            .width(214.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(ObsidianCardBrush)
            .border(1.dp, if (status == ExpiryStatus.SAFE) GoldHairline else border, RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = accent.copy(alpha = 0.25f)),
                onClick = onClick
            )
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FormMedallion(form = medicine.formEnum, status = status, size = 38.dp)
                StatusPill(label = pillLabel, status = status)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = medicine.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = IvoryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = medicine.usage,
                    style = MaterialTheme.typography.bodySmall,
                    color = ChampagneMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = medicine.formattedExpiryDate(),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
                Text(
                    text = "${medicine.tabletsLeft} left",
                    style = MaterialTheme.typography.labelSmall,
                    color = LuminousGold,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun MedicineInventoryRow(
    medicine: Medicine,
    alertDaysPrior: Int,
    aiUrgencyScore: Int?,
    onClick: () -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit
) {
    val status = medicine.expiryStatus(alertDaysPrior)
    val days = medicine.daysUntilExpiry()
    val refillInfo = remember(medicine.dosage, medicine.tabletsLeft, medicine.form) {
        RefillCalculator.calculate(medicine)
    }
    val pillText = when (status) {
        ExpiryStatus.EXPIRED -> "Expired"
        ExpiryStatus.EXPIRING_SOON -> if (days == 0L) "Expires today" else "${days}d left"
        ExpiryStatus.SAFE -> "${days}d valid"
    }
    val borderColor = when {
        status == ExpiryStatus.EXPIRED -> CrimsonBorder
        refillInfo?.needsRefill == true -> LuminousGold.copy(alpha = 0.65f)
        status == ExpiryStatus.EXPIRING_SOON -> AmberBorder
        else -> ObsidianBorder
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("medicine_card_${medicine.id}")
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = ChampagneGold.copy(alpha = 0.2f)),
                onClick = onClick
            ),
        shape = RoundedCornerShape(20.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FormMedallion(form = medicine.formEnum, status = status, size = 46.dp)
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
                    Text(
                        text = medicine.usage,
                        style = MaterialTheme.typography.bodySmall,
                        color = ChampagneMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatusPill(label = pillText, status = status)
                    if (aiUrgencyScore != null) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = GoldTintContainer,
                            border = BorderStroke(1.dp, GoldHairline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = LuminousGold,
                                    modifier = Modifier.size(10.dp)
                                )
                                Text(
                                    text = "AI $aiUrgencyScore",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LuminousGold,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // Bottom strip: Expiry Date alongside No. of Tablets Left + quick steppers
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianElevated)
                    .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = "Expiry date",
                        tint = ChampagneGold,
                        modifier = Modifier.size(14.dp)
                    )
                    Column {
                        Text(
                            text = "EXPIRY",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateMuted,
                            fontSize = 9.sp
                        )
                        Text(
                            text = medicine.formattedExpiryDate(),
                            style = MaterialTheme.typography.labelLarge,
                            color = IvoryText
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Inventory2,
                        contentDescription = "Tablets left",
                        tint = LuminousGold,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    AccessibleStepperButton(
                        icon = Icons.Outlined.Remove,
                        contentDescription = "Decrease tablets left",
                        enabled = medicine.tabletsLeft > 0L,
                        onClick = onDecrement
                    )
                    Text(
                        text = "${medicine.tabletsLeft}",
                        style = MaterialTheme.typography.titleMedium,
                        color = LuminousGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    AccessibleStepperButton(
                        icon = Icons.Outlined.Add,
                        contentDescription = "Increase tablets left",
                        onClick = onIncrement
                    )
                }
            }

            // Refill consumption rate & 5-day supply indicator
            if (refillInfo != null) {
                val isLow = refillInfo.needsRefill && status != ExpiryStatus.EXPIRED
                val meterProgress = (refillInfo.daysOfSupply / RefillInfo.LOW_SUPPLY_THRESHOLD_DAYS)
                    .toFloat()
                    .coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Rate: ${refillInfo.formattedDailyRate()} • ${refillInfo.shortDaysLabel()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLow) AmberExpiring else ChampagneMuted
                        )
                        if (isLow) {
                            Text(
                                text = if (refillInfo.isOutOfStock) "OUT OF STOCK" else "REFILL SOON",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (refillInfo.isOutOfStock) CrimsonExpired else LuminousGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (isLow) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(ObsidianCardHigh)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(meterProgress)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (refillInfo.isOutOfStock) CrimsonExpired else AmberExpiring)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyVaultCard(onAddClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, GoldHairline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_vault_1797870639217),
                contentDescription = "Empty medicine vault",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(148.dp)
                    .clip(CircleShape)
                    .border(1.dp, GoldHairline, CircleShape)
            )
            Text(
                text = stringResource(R.string.empty_vault_title),
                style = MaterialTheme.typography.headlineMedium,
                color = IvoryText,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.empty_vault_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = ChampagneMuted,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            GoldPrimaryButton(
                text = "Add First Medicine",
                leadingIcon = Icons.Outlined.Add,
                onClick = onAddClick,
                testTag = "empty_add_medicine_button"
            )
        }
    }
}
