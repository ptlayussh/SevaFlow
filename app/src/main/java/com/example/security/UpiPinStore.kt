package com.example.security

import android.content.Context
import android.content.SharedPreferences

/**
 * Stores a per-user salted PBKDF2-HMAC-SHA256 verifier for the user's UPI payment PIN.
 * Plaintext PINs are never persisted or logged.
 */
class UpiPinStore(
    context: Context,
    private val cryptoEngine: TransactionCryptoEngine = TransactionCryptoEngine(),
) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    fun hasPin(userId: String): Boolean {
        if (userId.isBlank()) return false
        val salt = prefs.getString(saltKey(userId), null)
        val hash = prefs.getString(hashKey(userId), null)
        return !salt.isNullOrBlank() && !hash.isNullOrBlank()
    }

    fun isValidPinFormat(pin: String): Boolean {
        val trimmed = pin.trim()
        return trimmed.all { it.isDigit() } && (trimmed.length == 4 || trimmed.length == 6)
    }

    fun savePin(userId: String, pin: String) {
        require(userId.isNotBlank()) { "User ID is required to save UPI PIN." }
        val trimmed = pin.trim()
        require(isValidPinFormat(trimmed)) { "UPI PIN must be 4 or 6 digits." }
        val salt = cryptoEngine.createSaltHex()
        val verifier = cryptoEngine.derivePinVerifier(trimmed, salt, userId)
        prefs.edit()
            .putString(saltKey(userId), salt)
            .putString(hashKey(userId), verifier)
            .apply()
    }

    fun verifyPin(userId: String, candidatePin: String): Boolean {
        if (userId.isBlank()) return false
        val salt = prefs.getString(saltKey(userId), null) ?: return false
        val expectedHash = prefs.getString(hashKey(userId), null) ?: return false
        return cryptoEngine.verifyPinHash(
            candidatePin = candidatePin,
            saltHex = salt,
            scopeKey = userId,
            expectedVerifierHex = expectedHash,
        )
    }

    private fun saltKey(userId: String): String = "upi_pin_salt_$userId"
    private fun hashKey(userId: String): String = "upi_pin_hash_$userId"

    private companion object {
        const val PREFS_NAME = "sevaflow_upi_pin_vault"
    }
}
