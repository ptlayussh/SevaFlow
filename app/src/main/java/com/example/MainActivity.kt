package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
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
import com.example.data.firebase.DonorRepository
import com.example.data.model.PendingRegistrationDraft
import com.example.data.payment.PaymentGatewayClient
import com.example.security.TransactionCryptoEngine
import com.example.security.UpiPinStore
import com.example.ui.auth.AuthManager
import com.example.ui.auth.AuthScreen
import com.example.ui.screens.MainScaffoldScreen
import com.example.ui.theme.HeartShieldTheme
import com.example.ui.viewmodel.DonationViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HeartShieldTheme {
                HeartShieldApp()
            }
        }
    }
}

@Composable
fun HeartShieldApp() {
    val auth = Firebase.auth
    val currentUser by AuthManager.authStateFlow(auth)
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var pendingDraft by remember { mutableStateOf<PendingRegistrationDraft?>(null) }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { draft ->
                pendingDraft = draft
            },
        )
    } else {
        val uid = user.uid
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val credentialManager = remember(context) { CredentialManager.create(context) }

        key(uid) {
            val viewModel: DonationViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        val cryptoEngine = TransactionCryptoEngine()
                        DonationViewModel(
                            repository = DonorRepository(db, auth),
                            paymentGateway = PaymentGatewayClient(),
                            cryptoEngine = cryptoEngine,
                            upiPinStore = UpiPinStore(app, cryptoEngine),
                            currentUserId = uid,
                            userEmail = user.email.orEmpty(),
                            userDisplayName = user.displayName.orEmpty(),
                            isAuthorizedAdmin = AuthManager.isAuthorizedAdmin(user),
                            pendingDraft = pendingDraft,
                        )
                    }
                },
            )

            MainScaffoldScreen(
                viewModel = viewModel,
                onSignOut = {
                    pendingDraft = null
                    AuthManager.signOut(
                        credentialManager = credentialManager,
                        scope = scope,
                    )
                },
            )
        }
    }
}
