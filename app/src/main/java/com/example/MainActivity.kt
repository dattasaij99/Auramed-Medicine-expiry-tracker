package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.MedicineRepository
import com.example.notifications.ExpiryNotificationHelper
import com.example.ui.auth.AuthScreen
import com.example.ui.inventory.HomeScreen
import com.example.ui.inventory.InventoryViewModel
import com.example.ui.inventory.MedicineDetailScreen
import com.example.ui.inventory.MedicineFormScreen
import com.example.ui.inventory.UiState
import com.example.ui.theme.AuramedTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

sealed interface AppRoute {
    data object Home : AppRoute
    data class Form(val medicineId: String? = null) : AppRoute
    data class Detail(val medicineId: String) : AppRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ExpiryNotificationHelper.createNotificationChannel(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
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

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedAuramedContent(
                userId = user.uid,
                userDisplayName = user.displayName ?: "Member",
                userEmail = user.email
            )
        }
    }
}

@Composable
private fun AuthenticatedAuramedContent(
    userId: String,
    userDisplayName: String,
    userEmail: String?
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
                val db = FirebaseFirestore.getInstance(databaseId)
                InventoryViewModel(
                    repository = MedicineRepository(db),
                    currentUserId = userId,
                    userDisplayName = userDisplayName,
                    userEmail = userEmail
                )
            }
        }
    )

    val medicinesState by viewModel.medicinesState.collectAsStateWithLifecycle()
    val profile by viewModel.profileState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val alertDaysPrior = profile?.alertDaysPrior?.toInt() ?: com.example.model.Medicine.DEFAULT_ALERT_DAYS_PRIOR
    val notificationsEnabled = profile?.notificationsEnabled ?: true

    var route by remember { mutableStateOf<AppRoute>(AppRoute.Home) }
    val medicines = (medicinesState as? UiState.Success)?.data.orEmpty()

    // Evaluate and automatically dispatch expiry & 5-day refill notifications on every live inventory update
    LaunchedEffect(medicinesState, alertDaysPrior, notificationsEnabled) {
        val loaded = (medicinesState as? UiState.Success)?.data ?: return@LaunchedEffect
        ExpiryNotificationHelper.cacheSummaryAndNotifyIfChanged(
            context = context,
            medicines = loaded,
            alertDaysPrior = alertDaysPrior,
            enabled = notificationsEnabled
        )
    }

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
                onAddClick = { route = AppRoute.Form(medicineId = null) },
                onMedicineClick = { med -> route = AppRoute.Detail(medicineId = med.id) },
                onSignOutClick = {
                    signOut(
                        credentialManager = credentialManager,
                        scope = scope,
                        beforeSignOut = {
                            ExpiryNotificationHelper.clearCacheOnSignOut(context)
                        }
                    )
                }
            )

            is AppRoute.Form -> {
                val existing = currentRoute.medicineId?.let { id ->
                    medicines.firstOrNull { it.id == id }
                }
                MedicineFormScreen(
                    existingMedicine = existing,
                    isSaving = isSaving,
                    onBack = {
                        route = if (existing != null) {
                            AppRoute.Detail(existing.id)
                        } else {
                            AppRoute.Home
                        }
                    },
                    onSave = { name, usage, dosage, expiryDateMillis, tabletsLeft, form, notes ->
                        if (existing == null) {
                            viewModel.addMedicine(
                                name = name,
                                usage = usage,
                                dosage = dosage,
                                expiryDateMillis = expiryDateMillis,
                                tabletsLeft = tabletsLeft,
                                form = form,
                                notes = notes,
                                onSaved = { route = AppRoute.Home }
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
                                onSaved = { route = AppRoute.Detail(existing.id) }
                            )
                        }
                    }
                )
            }

            is AppRoute.Detail -> {
                val medicine = medicines.firstOrNull { it.id == currentRoute.medicineId }
                if (medicine == null) {
                    HomeScreen(
                        viewModel = viewModel,
                        userDisplayName = userDisplayName,
                        userEmail = userEmail,
                        onAddClick = { route = AppRoute.Form(medicineId = null) },
                        onMedicineClick = { med -> route = AppRoute.Detail(medicineId = med.id) },
                        onSignOutClick = {
                            signOut(
                                credentialManager = credentialManager,
                                scope = scope,
                                beforeSignOut = {
                                    ExpiryNotificationHelper.clearCacheOnSignOut(context)
                                }
                            )
                        }
                    )
                } else {
                    MedicineDetailScreen(
                        medicine = medicine,
                        alertDaysPrior = alertDaysPrior,
                        onBack = { route = AppRoute.Home },
                        onEdit = { route = AppRoute.Form(medicineId = medicine.id) },
                        onDelete = {
                            viewModel.deleteMedicine(medicine) {
                                route = AppRoute.Home
                            }
                        },
                        onAdjustTablets = { delta -> viewModel.adjustTablets(medicine, delta) },
                        onNotifyMessage = viewModel::showMessage
                    )
                }
            }
        }
    }
}
