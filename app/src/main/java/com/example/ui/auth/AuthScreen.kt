package com.example.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.model.PendingRegistrationDraft
import com.example.data.model.VerifiedCausesCatalog
import com.example.ui.theme.SevaCardSurface
import com.example.ui.theme.SevaEmeraldPrimary
import com.example.ui.theme.SevaHairlineBorder
import com.example.ui.theme.SevaInputBorder
import com.example.ui.theme.SevaInputSurface
import com.example.ui.theme.SevaLogoTileBg
import com.example.ui.theme.SevaMintAccent
import com.example.ui.theme.SevaObsidianBg
import com.example.ui.theme.SevaPillActive
import com.example.ui.theme.SevaSaffronOrange
import com.example.ui.theme.SevaTextPrimary
import com.example.ui.theme.SevaTextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
    onAuthSuccess: (PendingRegistrationDraft?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var selectedModeIndex by rememberSaveable { mutableIntStateOf(0) } // 0 = Log In, 1 = Create New Account
    var fullName by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var city by rememberSaveable { mutableStateOf("") }
    var country by rememberSaveable { mutableStateOf("") }
    var preferredCause by rememberSaveable { mutableStateOf("Clean Water") }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        AuthManager.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = { onAuthSuccess(null) },
            onUnauthenticated = { /* Stay on AuthScreen */ },
        )
    }

    val darkFieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = SevaInputSurface,
        unfocusedContainerColor = SevaInputSurface,
        focusedBorderColor = SevaMintAccent,
        unfocusedBorderColor = SevaInputBorder,
        focusedLabelColor = SevaMintAccent,
        unfocusedLabelColor = SevaTextSecondary,
        focusedTextColor = SevaTextPrimary,
        unfocusedTextColor = SevaTextPrimary,
        cursorColor = SevaMintAccent,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SevaObsidianBg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            // Top Mint Header matching reference screenshot
            Text(
                text = "Welcome to SevaFlow App",
                style = MaterialTheme.typography.headlineMedium,
                color = SevaMintAccent,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )

            // Centered SevaFlow Logo Squircle
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = SevaLogoTileBg,
                shadowElevation = 6.dp,
                modifier = Modifier.size(124.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_sevaflow_logo),
                    contentDescription = "SevaFlow app logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                )
            }

            // Sleek Dark Ledger Auth Card
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = SevaCardSurface),
                border = BorderStroke(1.dp, SevaHairlineBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Pill Segmented Toggle: Log In | Create New Account
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF1C2224),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            AuthSegmentPill(
                                label = "Log In",
                                selected = selectedModeIndex == 0,
                                onClick = {
                                    selectedModeIndex = 0
                                    errorMessage = null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sign_in_tab"),
                            )
                            AuthSegmentPill(
                                label = "Create New Account",
                                selected = selectedModeIndex == 1,
                                onClick = {
                                    selectedModeIndex = 1
                                    errorMessage = null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("create_account_tab"),
                            )
                        }
                    }

                    // Heading & Subtitle
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (selectedModeIndex == 0) {
                                "Sign in to your ledger"
                            } else {
                                "Create your donor account"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            color = SevaTextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (selectedModeIndex == 0) {
                                "Continue securely with Google to view your encrypted giving history and donor profile."
                            } else {
                                "Enter your donor details below, then link Google to create your encrypted ledger."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = SevaTextSecondary,
                        )
                    }

                    AnimatedVisibility(visible = selectedModeIndex == 1) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = { fullName = it },
                                label = { Text("Full Name *") },
                                placeholder = { Text("Ayush Patel") },
                                singleLine = true,
                                colors = darkFieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("register_full_name_input"),
                            )
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = { Text("Phone Number (optional)") },
                                placeholder = { Text("+1 555 0100") },
                                singleLine = true,
                                colors = darkFieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("register_phone_input"),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedTextField(
                                    value = city,
                                    onValueChange = { city = it },
                                    label = { Text("City") },
                                    singleLine = true,
                                    colors = darkFieldColors,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("register_city_input"),
                                )
                                OutlinedTextField(
                                    value = country,
                                    onValueChange = { country = it },
                                    label = { Text("Country") },
                                    singleLine = true,
                                    colors = darkFieldColors,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("register_country_input"),
                                )
                            }
                            Text(
                                text = "Preferred Cause",
                                style = MaterialTheme.typography.labelLarge,
                                color = SevaTextPrimary,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                VerifiedCausesCatalog.causeCategories.forEach { category ->
                                    FilterChip(
                                        selected = preferredCause == category,
                                        onClick = { preferredCause = category },
                                        label = { Text(category) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SevaSaffronOrange.copy(alpha = 0.22f),
                                            selectedLabelColor = SevaSaffronOrange,
                                            containerColor = SevaInputSurface,
                                            labelColor = SevaTextSecondary,
                                        ),
                                        modifier = Modifier.testTag("cause_chip_${category.lowercase().replace(" ", "_")}"),
                                    )
                                }
                            }
                        }
                    }

                    if (errorMessage != null) {
                        Surface(
                            color = Color(0xFF4A1919),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFFD4D4),
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    // Primary Emerald Action Button matching reference screenshot
                    Button(
                        onClick = {
                            if (selectedModeIndex == 1 && fullName.trim().length < 2) {
                                errorMessage = "Please enter your full name (at least 2 characters)."
                                return@Button
                            }
                            errorMessage = null
                            isLoading = true
                            val draft = if (selectedModeIndex == 1) {
                                PendingRegistrationDraft(
                                    fullName = fullName.trim(),
                                    phone = phone.trim(),
                                    city = city.trim(),
                                    country = country.trim(),
                                    preferredCause = preferredCause,
                                )
                            } else {
                                null
                            }
                            AuthManager.onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                scope = scope,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess(draft)
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                onAuthCancelled = {
                                    isLoading = false
                                    errorMessage = "Sign-in was cancelled. Tap below to try again."
                                },
                            )
                        },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SevaEmeraldPrimary,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("google_sign_in_button"),
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = Color.White,
                                strokeWidth = 2.5.dp,
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "G",
                                    color = SevaEmeraldPrimary,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (selectedModeIndex == 0) {
                                    "Sign in with Google"
                                } else {
                                    "Create Account with Google"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = SevaHairlineBorder,
                        )
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = SevaMintAccent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Google Verified Identity",
                            style = MaterialTheme.typography.bodySmall,
                            color = SevaTextSecondary,
                        )
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = SevaHairlineBorder,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthSegmentPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) SevaPillActive else Color.Transparent,
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Color.White else SevaTextSecondary,
                maxLines = 1,
            )
        }
    }
}
