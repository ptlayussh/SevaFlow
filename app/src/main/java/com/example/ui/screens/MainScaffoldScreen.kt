package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.DonationCause
import com.example.data.model.DonationRecord
import com.example.ui.components.DonationCheckoutSheet
import com.example.ui.components.EncryptedReceiptDialog
import com.example.ui.viewmodel.DonationViewModel
import com.example.ui.viewmodel.UiState

enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    GIVE("Give", Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder),
    HISTORY("History", Icons.Filled.History, Icons.Outlined.History),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person),
    SETTINGS("Settings", Icons.Filled.Settings, Icons.Outlined.Settings),
    ADMIN("Admin", Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings),
}

@Composable
fun MainScaffoldScreen(
    viewModel: DonationViewModel,
    onSignOut: () -> Unit,
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val donationsState by viewModel.donationsState.collectAsStateWithLifecycle()
    val adminDonorsState by viewModel.adminDonorsState.collectAsStateWithLifecycle()
    val adminDonationsState by viewModel.adminDonationsState.collectAsStateWithLifecycle()
    val checkoutFeedback by viewModel.checkoutFeedback.collectAsStateWithLifecycle()
    val profileFeedback by viewModel.profileFeedback.collectAsStateWithLifecycle()
    val hasConfiguredUpiPin by viewModel.hasConfiguredUpiPin.collectAsStateWithLifecycle()
    val pinSettingsFeedback by viewModel.pinSettingsFeedback.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(MainTab.GIVE) }
    var activeCheckoutCause by remember { mutableStateOf<DonationCause?>(null) }
    var inspectedReceipt by remember { mutableStateOf<DonationRecord?>(null) }

    val tabs = remember(viewModel.isAuthorizedAdmin) {
        if (viewModel.isAuthorizedAdmin) {
            listOf(MainTab.GIVE, MainTab.HISTORY, MainTab.PROFILE, MainTab.SETTINGS, MainTab.ADMIN)
        } else {
            listOf(MainTab.GIVE, MainTab.HISTORY, MainTab.PROFILE, MainTab.SETTINGS)
        }
    }

    BackHandler(enabled = selectedTab != MainTab.GIVE) {
        selectedTab = MainTab.GIVE
    }

    val currentProfileName = (profileState as? UiState.Success)?.data?.fullName
        ?.takeIf { it.isNotBlank() }
        ?: viewModel.userDisplayName

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        tabs.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        tabs.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(modifier = Modifier.widthIn(max = 700.dp)) {
                        when (selectedTab) {
                            MainTab.GIVE -> DashboardGiveTab(
                                profileState = profileState,
                                donationsState = donationsState,
                                fallbackName = viewModel.userDisplayName,
                                isAdmin = viewModel.isAuthorizedAdmin,
                                onDonateToCause = { cause ->
                                    viewModel.clearCheckoutFeedback()
                                    activeCheckoutCause = cause
                                },
                                onViewAllHistory = { selectedTab = MainTab.HISTORY },
                                onInspectReceipt = { record -> inspectedReceipt = record },
                            )

                            MainTab.HISTORY -> HistoryTab(
                                donationsState = donationsState,
                                onInspectReceipt = { record -> inspectedReceipt = record },
                            )

                            MainTab.PROFILE -> ProfileTab(
                                profileState = profileState,
                                fallbackName = viewModel.userDisplayName,
                                fallbackEmail = viewModel.userEmail,
                                isAdmin = viewModel.isAuthorizedAdmin,
                                feedback = profileFeedback,
                                onSaveProfile = { fullName, email, phone, address, city, country, preferredCause, taxId ->
                                    viewModel.updateProfile(
                                        fullName = fullName,
                                        email = email,
                                        phone = phone,
                                        address = address,
                                        city = city,
                                        country = country,
                                        preferredCause = preferredCause,
                                        taxId = taxId,
                                    )
                                },
                                onSignOut = onSignOut,
                            )

                            MainTab.SETTINGS -> SettingsTab(
                                userEmail = viewModel.userEmail,
                                hasConfiguredUpiPin = hasConfiguredUpiPin,
                                isLiveGatewayConfigured = viewModel.isLiveGatewayConfigured,
                                pinFeedback = pinSettingsFeedback,
                                onSaveUpiPin = { currentPin, newPin, confirmPin ->
                                    viewModel.saveOrUpdateUpiPin(
                                        currentPin = currentPin,
                                        newPin = newPin,
                                        confirmPin = confirmPin,
                                    )
                                },
                                onClearPinFeedback = { viewModel.clearPinSettingsFeedback() },
                                onOpenProfile = { selectedTab = MainTab.PROFILE },
                                onSignOut = onSignOut,
                            )

                            MainTab.ADMIN -> {
                                if (viewModel.isAuthorizedAdmin) {
                                    AdminLedgerTab(
                                        allDonorsState = adminDonorsState,
                                        allDonationsState = adminDonationsState,
                                        onInspectReceipt = { record -> inspectedReceipt = record },
                                    )
                                } else {
                                    selectedTab = MainTab.GIVE
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    activeCheckoutCause?.let { cause ->
        DonationCheckoutSheet(
            cause = cause,
            defaultHolderName = currentProfileName,
            hasConfiguredUpiPin = hasConfiguredUpiPin,
            isLiveGatewayConfigured = viewModel.isLiveGatewayConfigured,
            feedback = checkoutFeedback,
            onOpenSettings = {
                viewModel.clearCheckoutFeedback()
                activeCheckoutCause = null
                selectedTab = MainTab.SETTINGS
            },
            onClearCheckoutError = { viewModel.clearCheckoutError() },
            onDismiss = {
                viewModel.clearCheckoutFeedback()
                activeCheckoutCause = null
            },
            onSubmitDonation = { receiverName, amountRupees, instrumentType, cardholderName, rawCardNumber, expiry, cvv, upiId, upiPin, dedication ->
                viewModel.submitEncryptedDonation(
                    cause = cause,
                    receiverName = receiverName,
                    amountRupeesText = amountRupees,
                    instrumentType = instrumentType,
                    cardholderName = cardholderName,
                    rawCardNumber = rawCardNumber,
                    expiryMmYy = expiry,
                    cvv = cvv,
                    upiId = upiId,
                    upiPin = upiPin,
                    dedicationNote = dedication,
                )
            },
        )
    }

    inspectedReceipt?.let { record ->
        EncryptedReceiptDialog(
            record = record,
            onDismiss = { inspectedReceipt = null },
        )
    }
}
