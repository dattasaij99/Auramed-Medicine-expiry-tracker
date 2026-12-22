package com.example.ui.auth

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import kotlinx.coroutines.delay
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.OrnamentalGoldDivider
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneMuted
import com.example.ui.theme.CrimsonBorder
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonExpired
import com.example.ui.theme.GoldHairline
import com.example.ui.theme.GoldTintContainer
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LuminousGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid

private enum class AuthMode { LOGIN, REGISTER }

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    isLaunchOverlayActive: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var authMode by remember { mutableStateOf(AuthMode.LOGIN) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var autoSignInAttempted by remember { mutableStateOf(false) }

    LaunchedEffect(isLaunchOverlayActive) {
        if (!isLaunchOverlayActive && !autoSignInAttempted) {
            autoSignInAttempted = true
            delay(250L)
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = onAuthSuccess,
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        // Charcoal Black & Royal Lavender apothecary vault backdrop
        Image(
            painter = painterResource(id = R.drawable.img_login_apothecary_v2),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            alpha = 0.95f
        )

        // Charcoal Black gradient scrim keeping top wordmark & bottom auth card razor-sharp
        // while letting the glowing lavender arch & apothecary bottles shine through
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to ObsidianVoid.copy(alpha = 0.86f),
                        0.26f to ObsidianVoid.copy(alpha = 0.42f),
                        0.45f to ObsidianVoid.copy(alpha = 0.14f),
                        0.66f to ObsidianVoid.copy(alpha = 0.62f),
                        0.82f to ObsidianVoid.copy(alpha = 0.92f),
                        1.0f to ObsidianVoid.copy(alpha = 0.98f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(10.dp))

            // AuraMed icon emblem matching the lifted launch logo
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(ObsidianVoid)
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                LuminousGold.copy(alpha = 0.65f),
                                ChampagneGold.copy(alpha = 0.25f)
                            )
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.auramed_logo_lavender),
                    contentDescription = "AuraMed logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(Modifier.height(12.dp))

            val balancedBrand = remember {
                buildAnnotatedString {
                    withStyle(SpanStyle(color = IvoryText, fontWeight = FontWeight.Light)) {
                        append("Aura")
                    }
                    withStyle(SpanStyle(color = ChampagneGold, fontWeight = FontWeight.SemiBold)) {
                        append("Med")
                    }
                }
            }

            Text(
                text = balancedBrand,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 36.sp,
                    letterSpacing = 1.2.sp
                ),
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(8.dp))

            // Subtle luxury crest badge
            Surface(
                shape = RoundedCornerShape(50),
                color = GoldTintContainer.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, GoldHairline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = LuminousGold,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = stringResource(R.string.brand_tagline).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = LuminousGold,
                        letterSpacing = 1.4.sp
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Precision expiry tracking for every prescription in your sanctuary.",
                style = MaterialTheme.typography.bodyMedium,
                color = ChampagneMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            )

            Spacer(Modifier.weight(1f, fill = true))
            Spacer(Modifier.height(120.dp))

            // Luxury Obsidian Glass Auth Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = ObsidianSurface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, GoldHairline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Login / Register segmented selector
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianElevated)
                            .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AuthModeTab(
                            label = stringResource(R.string.auth_mode_login),
                            selected = authMode == AuthMode.LOGIN,
                            onClick = {
                                authMode = AuthMode.LOGIN
                                errorMessage = null
                            },
                            testTag = "auth_mode_login_tab",
                            modifier = Modifier.weight(1f)
                        )
                        AuthModeTab(
                            label = stringResource(R.string.auth_mode_register),
                            selected = authMode == AuthMode.REGISTER,
                            onClick = {
                                authMode = AuthMode.REGISTER
                                errorMessage = null
                            },
                            testTag = "auth_mode_register_tab",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(20.dp))

                    Text(
                        text = if (authMode == AuthMode.LOGIN) "Welcome back" else "Create your vault",
                        style = MaterialTheme.typography.headlineMedium,
                        color = IvoryText,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = if (authMode == AuthMode.LOGIN) {
                            "Sign in once — AuraMed remembers your session securely across visits."
                        } else {
                            "Register your private inventory under your Google account so every medicine stays safely synced."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChampagneMuted,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(18.dp))

                    AnimatedVisibility(
                        visible = errorMessage != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 14.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = CrimsonContainer,
                            border = BorderStroke(1.dp, CrimsonBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = "Error",
                                    tint = CrimsonExpired,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = errorMessage ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CrimsonExpired
                                )
                            }
                        }
                    }

                    GoldPrimaryButton(
                        text = if (authMode == AuthMode.LOGIN) {
                            stringResource(R.string.action_sign_in_google)
                        } else {
                            stringResource(R.string.action_register_google)
                        },
                        leadingIcon = if (authMode == AuthMode.LOGIN) Icons.Outlined.Lock else Icons.Outlined.PersonAdd,
                        isLoading = isLoading,
                        enabled = !isLoading,
                        testTag = "google_sign_in_button",
                        onClick = {
                            errorMessage = null
                            isLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                onAuthCancelled = {
                                    isLoading = false
                                },
                                scope = scope
                            )
                        }
                    )

                    Spacer(Modifier.height(18.dp))
                    OrnamentalGoldDivider()
                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        AuthFeatureItem(Icons.Outlined.CloudDone, "Auto-Saved")
                        AuthFeatureItem(Icons.Outlined.NotificationsActive, "30-Day Alerts")
                        AuthFeatureItem(Icons.Outlined.VerifiedUser, "Private Vault")
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = "Your account stays signed in on this device until you choose to sign out.",
                style = MaterialTheme.typography.bodySmall,
                color = ChampagneMuted.copy(alpha = 0.72f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun AuthModeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag(testTag)
            .clip(shape)
            .background(if (selected) GoldTintContainer else Color.Transparent)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) GoldHairline else Color.Transparent,
                shape = shape
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = ChampagneGold.copy(alpha = 0.25f)),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) LuminousGold else ChampagneMuted,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun AuthFeatureItem(icon: ImageVector, label: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ChampagneGold.copy(alpha = 0.85f),
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ChampagneMuted
        )
    }
}
