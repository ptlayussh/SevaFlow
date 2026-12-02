package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.DonorRepository
import com.example.data.model.DonationCause
import com.example.data.model.DonationRecord
import com.example.data.model.DonorProfile
import com.example.data.model.PendingRegistrationDraft
import com.example.data.payment.PaymentGatewayClient
import com.example.security.PaymentInstrumentType
import com.example.security.TransactionCryptoEngine
import com.example.security.UpiPinStore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class CheckoutFeedback(
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val completedReceipt: DonationRecord? = null,
)

data class ProfileFeedback(
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
)

data class PinSettingsFeedback(
    val errorMessage: String? = null,
    val successMessage: String? = null,
)

class DonationViewModel(
    private val repository: DonorRepository,
    private val paymentGateway: PaymentGatewayClient,
    private val cryptoEngine: TransactionCryptoEngine,
    private val upiPinStore: UpiPinStore,
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String,
    val isAuthorizedAdmin: Boolean,
    pendingDraft: PendingRegistrationDraft?,
) : ViewModel() {

    val isLiveGatewayConfigured: Boolean = paymentGateway.isLiveStripeConfigured()

    val profileState: StateFlow<UiState<DonorProfile?>> = repository.observeDonorProfile(currentUserId)
        .map<DonorProfile?, UiState<DonorProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing donor profile", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load donor profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val donationsState: StateFlow<UiState<List<DonationRecord>>> = repository.observeUserDonations(currentUserId)
        .map<List<DonationRecord>, UiState<List<DonationRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing user donations", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load donation history"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val adminDonorsState: StateFlow<UiState<List<DonorProfile>>> =
        if (isAuthorizedAdmin) {
            repository.observeAllDonorsForAdmin()
                .map<List<DonorProfile>, UiState<List<DonorProfile>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing all donor profiles", rootError)
                    emit(UiState.Error(rootError.message ?: "Failed to load all donor records"))
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = UiState.Loading,
                )
        } else {
            flowOf<UiState<List<DonorProfile>>>(UiState.Success(emptyList()))
                .stateIn(viewModelScope, SharingStarted.Lazily, UiState.Success(emptyList()))
        }

    val adminDonationsState: StateFlow<UiState<List<DonationRecord>>> =
        if (isAuthorizedAdmin) {
            repository.observeAllDonationsForAdmin()
                .map<List<DonationRecord>, UiState<List<DonationRecord>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing all donations", rootError)
                    emit(UiState.Error(rootError.message ?: "Failed to load all donation records"))
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = UiState.Loading,
                )
        } else {
            flowOf<UiState<List<DonationRecord>>>(UiState.Success(emptyList()))
                .stateIn(viewModelScope, SharingStarted.Lazily, UiState.Success(emptyList()))
        }

    private val _checkoutFeedback = MutableStateFlow(CheckoutFeedback())
    val checkoutFeedback: StateFlow<CheckoutFeedback> = _checkoutFeedback.asStateFlow()

    private val _profileFeedback = MutableStateFlow(ProfileFeedback())
    val profileFeedback: StateFlow<ProfileFeedback> = _profileFeedback.asStateFlow()

    private val _hasConfiguredUpiPin = MutableStateFlow(upiPinStore.hasPin(currentUserId))
    val hasConfiguredUpiPin: StateFlow<Boolean> = _hasConfiguredUpiPin.asStateFlow()

    private val _pinSettingsFeedback = MutableStateFlow(PinSettingsFeedback())
    val pinSettingsFeedback: StateFlow<PinSettingsFeedback> = _pinSettingsFeedback.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureOrCreateProfile(
                fallbackName = userDisplayName,
                fallbackEmail = userEmail,
                draft = pendingDraft,
            )
        }
    }

    fun submitEncryptedDonation(
        cause: DonationCause,
        receiverName: String,
        amountRupeesText: String,
        instrumentType: PaymentInstrumentType,
        cardholderName: String,
        rawCardNumber: String,
        expiryMmYy: String,
        cvv: String,
        upiId: String,
        upiPin: String,
        dedicationNote: String,
    ) {
        val parsedRupees = amountRupeesText.trim().toDoubleOrNull()
        if (parsedRupees == null || parsedRupees < 1.0 || parsedRupees > 1_000_000.0) {
            _checkoutFeedback.value = CheckoutFeedback(
                errorMessage = "Enter a donation amount between ₹1.00 and ₹10,00,000.00.",
            )
            return
        }
        val amountCents = Math.round(parsedRupees * 100.0)

        when (instrumentType) {
            PaymentInstrumentType.UPI -> {
                if (!upiPinStore.hasPin(currentUserId)) {
                    _checkoutFeedback.value = CheckoutFeedback(
                        errorMessage = "UPI PIN is not set. Please set your compulsory UPI PIN in Settings.",
                    )
                    return
                }
                val upiError = cryptoEngine.validateUpiInputs(
                    upiId = upiId,
                    upiPin = upiPin,
                )
                if (upiError != null) {
                    _checkoutFeedback.value = CheckoutFeedback(errorMessage = upiError)
                    return
                }
                if (!upiPinStore.verifyPin(currentUserId, upiPin)) {
                    _checkoutFeedback.value = CheckoutFeedback(
                        errorMessage = "Wrong UPI PIN. Try again.",
                    )
                    return
                }
            }
            PaymentInstrumentType.CARD -> {
                val validationError = cryptoEngine.validateCardInputs(
                    cardholderName = cardholderName,
                    rawCardNumber = rawCardNumber,
                    expiryMmYy = expiryMmYy,
                    cvv = cvv,
                )
                if (validationError != null) {
                    _checkoutFeedback.value = CheckoutFeedback(errorMessage = validationError)
                    return
                }
            }
        }

        _checkoutFeedback.value = CheckoutFeedback(isSubmitting = true)
        viewModelScope.launch {
            try {
                val holder = cardholderName.ifBlank {
                    (profileState.value as? UiState.Success)?.data?.fullName
                        ?: userDisplayName.ifBlank { "SevaFlow Donor" }
                }
                val envelope = cryptoEngine.encryptPaymentPacket(
                    instrumentType = instrumentType,
                    cardholderName = holder,
                    rawCardNumber = rawCardNumber,
                    expiryMmYy = expiryMmYy,
                    cvv = cvv,
                    upiId = upiId,
                    upiPin = upiPin,
                    amountCents = amountCents,
                    causeId = cause.id,
                    donorUid = currentUserId,
                )

                val gatewayResult = paymentGateway.authorizeEncryptedTransaction(
                    amountCents = amountCents,
                    causeId = cause.id,
                    causeTitle = cause.title,
                    envelope = envelope,
                )
                val gatewayAuth = gatewayResult.getOrElse { error ->
                    _checkoutFeedback.value = CheckoutFeedback(
                        errorMessage = error.localizedMessage ?: "Payment gateway authorization failed.",
                    )
                    return@launch
                }

                val currentProfile = (profileState.value as? UiState.Success)?.data
                val saveResult = repository.submitEncryptedDonation(
                    profile = currentProfile,
                    fallbackName = userDisplayName,
                    fallbackEmail = userEmail,
                    cause = cause,
                    receiverName = receiverName,
                    amountCents = amountCents,
                    dedicationNote = dedicationNote,
                    envelope = envelope,
                    gatewayAuth = gatewayAuth,
                )
                saveResult.fold(
                    onSuccess = { receipt ->
                        _checkoutFeedback.value = CheckoutFeedback(completedReceipt = receipt)
                    },
                    onFailure = { err ->
                        _checkoutFeedback.value = CheckoutFeedback(
                            errorMessage = err.localizedMessage ?: "Failed to record encrypted donation.",
                        )
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _checkoutFeedback.value = CheckoutFeedback(
                    errorMessage = e.localizedMessage ?: "Encryption failed. Please verify your details.",
                )
            }
        }
    }

    fun clearCheckoutFeedback() {
        _checkoutFeedback.value = CheckoutFeedback()
    }

    fun clearCheckoutError() {
        if (_checkoutFeedback.value.errorMessage != null) {
            _checkoutFeedback.value = _checkoutFeedback.value.copy(errorMessage = null)
        }
    }

    fun saveOrUpdateUpiPin(
        currentPin: String,
        newPin: String,
        confirmPin: String,
    ) {
        val hasExisting = upiPinStore.hasPin(currentUserId)
        if (hasExisting) {
            if (!upiPinStore.isValidPinFormat(currentPin)) {
                _pinSettingsFeedback.value = PinSettingsFeedback(
                    errorMessage = "Enter your current 4 or 6 digit UPI PIN.",
                )
                return
            }
            if (!upiPinStore.verifyPin(currentUserId, currentPin)) {
                _pinSettingsFeedback.value = PinSettingsFeedback(
                    errorMessage = "Wrong current UPI PIN. Try again.",
                )
                return
            }
        }
        val cleanNewPin = newPin.trim()
        if (!upiPinStore.isValidPinFormat(cleanNewPin)) {
            _pinSettingsFeedback.value = PinSettingsFeedback(
                errorMessage = "New UPI PIN must be 4 or 6 digits.",
            )
            return
        }
        if (cleanNewPin != confirmPin.trim()) {
            _pinSettingsFeedback.value = PinSettingsFeedback(
                errorMessage = "New UPI PIN and confirmation do not match.",
            )
            return
        }
        upiPinStore.savePin(currentUserId, cleanNewPin)
        _hasConfiguredUpiPin.value = true
        _pinSettingsFeedback.value = PinSettingsFeedback(
            successMessage = "UPI PIN saved securely. Required for all UPI donations.",
        )
    }

    fun clearPinSettingsFeedback() {
        _pinSettingsFeedback.value = PinSettingsFeedback()
    }

    fun updateProfile(
        fullName: String,
        email: String,
        phone: String,
        address: String,
        city: String,
        country: String,
        preferredCause: String,
        taxId: String,
    ) {
        if (fullName.trim().length < 2) {
            _profileFeedback.value = ProfileFeedback(errorMessage = "Full name must be at least 2 characters.")
            return
        }
        if (!email.contains("@") || email.trim().length < 3) {
            _profileFeedback.value = ProfileFeedback(errorMessage = "Please provide a valid email address.")
            return
        }

        _profileFeedback.value = ProfileFeedback(isSaving = true)
        viewModelScope.launch {
            val result = repository.updateDonorProfile(
                fullName = fullName,
                email = email,
                phone = phone,
                address = address,
                city = city,
                country = country,
                preferredCause = preferredCause,
                taxId = taxId,
            )
            result.fold(
                onSuccess = {
                    _profileFeedback.value = ProfileFeedback(
                        successMessage = "Donor profile saved securely.",
                    )
                },
                onFailure = { err ->
                    _profileFeedback.value = ProfileFeedback(
                        errorMessage = err.localizedMessage ?: "Failed to update donor profile.",
                    )
                },
            )
        }
    }

    fun clearProfileFeedback() {
        _profileFeedback.value = ProfileFeedback()
    }

    private companion object {
        const val TAG = "DonationVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
