package com.example

import android.Manifest
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.configureAppCheck
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.MedicineRepository
import com.example.data.OfflineSupport
import com.example.model.ExpiryStatus
import com.example.model.Medicine
import com.example.notifications.ExpiryNotificationHelper
import com.example.ui.auth.AuthScreen
import com.example.ui.components.AuraMedBottomDock
import com.example.ui.components.CapsuleLaunchSplash
import com.example.ui.components.DockTab
import com.example.ui.components.LaunchAnimationState
import com.example.ui.inventory.HomeScreen
import com.example.ui.inventory.InventoryViewModel
import com.example.ui.inventory.MedicineDetailScreen
import com.example.ui.inventory.MedicineFormScreen
import com.example.ui.inventory.ProfileScreen
import com.example.ui.inventory.SearchMedicinesScreen
import com.example.ui.inventory.UiState
import com.example.ui.scanner.AiMedicineScannerScreen
import com.example.ui.scanner.ScanSide
import com.example.ui.theme.AuramedTheme
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.IvoryText
import com.example.ui.theme.ObsidianCardHigh
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AppRoute {
    data object Home : AppRoute
    data object Search : AppRoute
    data class Scanner(val initialSide: ScanSide = ScanSide.FRONT) : AppRoute
    data class Form(val medicineId: String? = null, val fromScan: Boolean = false) : AppRoute
    data class Detail(val medicineId: String) : AppRoute
    data object Profile : AppRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure App Check with launch intent before any UI, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        lifecycleScope.launch(Dispatchers.IO) {
            ExpiryNotificationHelper.createNotificationChannel(applicationContext)
        }
        setContent {
            AuramedTheme {
                AuramedApp()
            }
        }
    }
}

@Composable
private fun AuramedApp() {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    var showSplash by remember { mutableStateOf(!LaunchAnimationState.hasPlayedThisLaunch) }

    Box(modifier = Modifier.fillMaxSize()) {
        if (user == null) {
            AuthScreen(
                onAuthSuccess = {},
                isLaunchOverlayActive = showSplash
            )
        } else {
            key(user.uid) {
                AuthenticatedAuramedContent(
                    userId = user.uid,
                    userDisplayName = user.displayName ?: "Member",
                    userEmail = user.email,
                    isLaunchOverlayActive = showSplash
                )
            }
        }

        if (showSplash) {
            CapsuleLaunchSplash(onFinished = { showSplash = false })
        }
    }
}

@Composable
private fun AuthenticatedAuramedContent(
    userId: String,
    userDisplayName: String,
    userEmail: String?,
    isLaunchOverlayActive: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: InventoryViewModel = viewModel(
        key = userId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = OfflineSupport.getDatabase(databaseId)
                InventoryViewModel(
                    repository = MedicineRepository(
                        db = db,
                        isOnlineProvider = { OfflineSupport.isOnline(app) }
                    ),
                    currentUserId = userId,
                    userDisplayName = userDisplayName,
                    userEmail = userEmail,
                    isOnlineProvider = { OfflineSupport.isOnline(app) }
                )
            }
        }
    )

    val medicinesState by viewModel.medicinesState.collectAsStateWithLifecycle()
    val profile by viewModel.profileState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val frontScanBitmap by viewModel.frontScanBitmap.collectAsStateWithLifecycle()
    val backScanBitmap by viewModel.backScanBitmap.collectAsStateWithLifecycle()
    val scanState by viewModel.scanState.collectAsStateWithLifecycle()

    val alertDaysPrior = profile?.alertDaysPrior?.toInt() ?: Medicine.DEFAULT_ALERT_DAYS_PRIOR
    val notificationsEnabled = profile?.notificationsEnabled ?: true

    var route by remember { mutableStateOf<AppRoute>(AppRoute.Home) }
    val medicines = (medicinesState as? UiState.Success)?.data.orEmpty()
    val expiredCount = remember(medicines, alertDaysPrior) {
        medicines.count { it.expiryStatus(alertDaysPrior) == ExpiryStatus.EXPIRED }
    }
    val expiringCount = remember(medicines, alertDaysPrior) {
        medicines.count { it.expiryStatus(alertDaysPrior) == ExpiryStatus.EXPIRING_SOON }
    }

    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            ExpiryNotificationHelper.postImmediateCheckNotification(context, medicines, alertDaysPrior)
            viewModel.showMessage("Expiry alert notification triggered.")
        } else {
            viewModel.showMessage("Enable notification permission to push reminders.")
        }
    }

    // Evaluate and automatically dispatch expiry & 5-day refill notifications off the main thread
    LaunchedEffect(medicinesState, alertDaysPrior, notificationsEnabled) {
        val loaded = (medicinesState as? UiState.Success)?.data ?: return@LaunchedEffect
        val appContext = context.applicationContext
        withContext(Dispatchers.IO) {
            ExpiryNotificationHelper.cacheSummaryAndNotifyIfChanged(
                context = appContext,
                medicines = loaded,
                alertDaysPrior = alertDaysPrior,
                enabled = notificationsEnabled
            )
        }
    }

    val showDock = route is AppRoute.Home || route is AppRoute.Search || route is AppRoute.Profile
    val activeDockTab = when (route) {
        AppRoute.Home -> DockTab.HOME
        AppRoute.Search -> DockTab.SEARCH
        AppRoute.Profile -> DockTab.PROFILE
        else -> null
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = route,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "auramed_navigation"
        ) { currentRoute ->
            when (currentRoute) {
                AppRoute.Home -> HomeScreen(
                    viewModel = viewModel,
                    userDisplayName = userDisplayName,
                    userEmail = userEmail,
                    isLaunchOverlayActive = isLaunchOverlayActive,
                    onAddClick = {
                        viewModel.clearScanDraft()
                        route = AppRoute.Form(medicineId = null, fromScan = false)
                    },
                    onMedicineClick = { med -> route = AppRoute.Detail(medicineId = med.id) },
                    onSignOutClick = {
                        signOut(
                            credentialManager = credentialManager,
                            scope = scope,
                            beforeSignOut = {
                                ExpiryNotificationHelper.clearCacheOnSignOut(context.applicationContext)
                            }
                        )
                    }
                )

                AppRoute.Search -> SearchMedicinesScreen(
                    viewModel = viewModel,
                    alertDaysPrior = alertDaysPrior,
                    onBack = { route = AppRoute.Home },
                    onMedicineClick = { med -> route = AppRoute.Detail(medicineId = med.id) }
                )

                is AppRoute.Scanner -> AiMedicineScannerScreen(
                    initialSide = currentRoute.initialSide,
                    frontBitmap = frontScanBitmap,
                    backBitmap = backScanBitmap,
                    scanState = scanState,
                    onSetFrontBitmap = viewModel::setFrontScanBitmap,
                    onSetBackBitmap = viewModel::setBackScanBitmap,
                    onAnalyseClick = {
                        viewModel.analyseScannedMedicine(
                            onSuccess = {
                                route = AppRoute.Form(medicineId = null, fromScan = true)
                            }
                        )
                    },
                    onBack = { route = AppRoute.Home },
                    onSwitchToManual = {
                        viewModel.clearScanDraft()
                        route = AppRoute.Form(medicineId = null, fromScan = false)
                    }
                )

                is AppRoute.Form -> {
                    val existing = currentRoute.medicineId?.let { id ->
                        medicines.firstOrNull { it.id == id }
                    }
                    val scannedPrefill = if (currentRoute.fromScan) {
                        (scanState as? UiState.Success)?.data
                    } else null

                    MedicineFormScreen(
                        existingMedicine = existing,
                        isSaving = isSaving,
                        scannedPrefill = scannedPrefill,
                        frontPreviewBitmap = if (currentRoute.fromScan) frontScanBitmap else null,
                        backPreviewBitmap = if (currentRoute.fromScan) backScanBitmap else null,
                        onRetakeSide = if (currentRoute.fromScan) {
                            { side -> route = AppRoute.Scanner(initialSide = side) }
                        } else null,
                        onBack = {
                            route = when {
                                existing != null -> AppRoute.Detail(existing.id)
                                currentRoute.fromScan -> AppRoute.Scanner(initialSide = ScanSide.FRONT)
                                else -> AppRoute.Home
                            }
                        },
                        onSave = { name, usage, dosage, expiryDateMillis, tabletsLeft, form, notes, batchNumber, manufacturer ->
                            if (existing == null) {
                                viewModel.addMedicine(
                                    name = name,
                                    usage = usage,
                                    dosage = dosage,
                                    expiryDateMillis = expiryDateMillis,
                                    tabletsLeft = tabletsLeft,
                                    form = form,
                                    notes = notes,
                                    batchNumber = batchNumber,
                                    manufacturer = manufacturer,
                                    onSaved = {
                                        viewModel.clearScanDraft()
                                        route = AppRoute.Home
                                    }
                                )
                            } else {
                                viewModel.updateMedicine(
                                    medicineId = existing.id,
                                    name = name,
                                    usage = usage,
                                    dosage = dosage,
                                    expiryDateMillis = expiryDateMillis,
                                    tabletsLeft = tabletsLeft,
                                    form = form,
                                    notes = notes,
                                    batchNumber = batchNumber,
                                    manufacturer = manufacturer,
                                    onSaved = { route = AppRoute.Detail(existing.id) }
                                )
                            }
                        }
                    )
                }

                is AppRoute.Detail -> {
                    val medicine = medicines.firstOrNull { it.id == currentRoute.medicineId }
                    if (medicine == null) {
                        LaunchedEffect(currentRoute.medicineId) {
                            route = AppRoute.Home
                        }
                        Box(modifier = Modifier.fillMaxSize())
                    } else {
                        MedicineDetailScreen(
                            medicine = medicine,
                            alertDaysPrior = alertDaysPrior,
                            onBack = { route = AppRoute.Home },
                            onEdit = { route = AppRoute.Form(medicineId = medicine.id, fromScan = false) },
                            onDelete = {
                                viewModel.deleteMedicine(medicine) {
                                    route = AppRoute.Home
                                }
                            },
                            onAdjustTablets = { delta -> viewModel.adjustTablets(medicine, delta) },
                            onNotifyMessage = viewModel::showMessage,
                            onRequestNotificationPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                            } else null
                        )
                    }
                }

                AppRoute.Profile -> ProfileScreen(
                    displayName = userDisplayName,
                    email = userEmail,
                    totalMedicines = medicines.size,
                    expiringCount = expiringCount,
                    expiredCount = expiredCount,
                    notificationsEnabled = notificationsEnabled,
                    alertDaysPrior = alertDaysPrior,
                    onBack = { route = AppRoute.Home },
                    onSavePreferences = { enabled, days ->
                        viewModel.updateAlertPreferences(enabled, days)
                    },
                    onSendTestAlert = {
                        if (!ExpiryNotificationHelper.hasNotificationPermission(context) &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                        ) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            ExpiryNotificationHelper.postImmediateCheckNotification(
                                context, medicines, alertDaysPrior
                            )
                            viewModel.showMessage("Expiry alert notification triggered.")
                        }
                    },
                    onSignOut = {
                        signOut(
                            credentialManager = credentialManager,
                            scope = scope,
                            beforeSignOut = {
                                ExpiryNotificationHelper.clearCacheOnSignOut(context.applicationContext)
                            }
                        )
                    }
                )
            }
        }

        // Centralized SnackbarHost so feedback & errors are visible on every route (including Profile & Search)
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp)
                .padding(bottom = if (showDock) 114.dp else 18.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = ObsidianCardHigh,
                contentColor = IvoryText,
                actionColor = ChampagneGold,
                shape = RoundedCornerShape(14.dp)
            )
        }

        // Premium Floating Bottom Navigation Dock: Home | Search | AI Camera | Add (+) | Profile
        AnimatedVisibility(
            visible = showDock,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            AuraMedBottomDock(
                selectedTab = activeDockTab,
                onHomeClick = { route = AppRoute.Home },
                onSearchClick = { route = AppRoute.Search },
                onCameraClick = { route = AppRoute.Scanner(initialSide = ScanSide.FRONT) },
                onAddClick = {
                    viewModel.clearScanDraft()
                    route = AppRoute.Form(medicineId = null, fromScan = false)
                },
                onProfileClick = { route = AppRoute.Profile }
            )
        }
    }
}
