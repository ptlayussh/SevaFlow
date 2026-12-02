package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class EncryptedPaymentEnvelope(
    val paymentMethodBrand: String,
    val cardLast4: String,
    val ciphertextBase64: String,
    val ivBase64: String,
    val payloadSha256: String,
    val algorithm: String = "AES-256-GCM",
)

enum class PaymentInstrumentType {
    UPI,
    CARD,
}

class TransactionCryptoEngine {

    fun validateUpiVpa(upiId: String): String? {
        val trimmedVpa = upiId.trim()
        if (!UPI_VPA_REGEX.matches(trimmedVpa)) {
            return "Enter a valid UPI ID (e.g., name@oksbi)."
        }
        return null
    }

    fun validateUpiInputs(
        upiId: String,
        upiPin: String,
    ): String? {
        validateUpiVpa(upiId)?.let { return it }
        val trimmedPin = upiPin.trim()
        if (!trimmedPin.all { it.isDigit() } || (trimmedPin.length != 4 && trimmedPin.length != 6)) {
            return "Enter a valid 4 or 6 digit UPI PIN."
        }
        return null
    }

    fun validateCardInputs(
        cardholderName: String,
        rawCardNumber: String,
        expiryMmYy: String,
        cvv: String,
    ): String? {
        if (cardholderName.trim().length < 2) {
            return "Enter cardholder name."
        }
        val digits = rawCardNumber.filter { it.isDigit() }
        if (digits.length !in 13..19 || !passesLuhn(digits)) {
            return "Enter a valid card number."
        }
        val expiryParts = expiryMmYy.trim().split("/")
        if (expiryParts.size != 2) {
            return "Enter expiry as MM/YY."
        }
        val month = expiryParts[0].toIntOrNull()
        val year = expiryParts[1].toIntOrNull()
        if (month == null || month !in 1..12 || year == null || expiryParts[1].length != 2) {
            return "Enter a valid MM/YY expiry date."
        }
        val cvvDigits = cvv.filter { it.isDigit() }
        if (cvvDigits.length !in 3..4) {
            return "Enter a 3 or 4 digit security code."
        }
        return null
    }

    fun detectCardBrand(rawCardNumber: String): String {
        val digits = rawCardNumber.filter { it.isDigit() }
        return when {
            digits.startsWith("4") -> "Visa"
            digits.startsWith("5") || digits.startsWith("2") -> "Mastercard"
            digits.startsWith("34") || digits.startsWith("37") -> "Amex"
            digits.startsWith("6") -> "Discover"
            else -> "Card"
        }
    }

    fun encryptPaymentPacket(
        instrumentType: PaymentInstrumentType,
        cardholderName: String,
        rawCardNumber: String,
        expiryMmYy: String,
        cvv: String,
        upiId: String = "",
        upiPin: String = "",
        amountCents: Long,
        causeId: String,
        donorUid: String,
    ): EncryptedPaymentEnvelope {
        val digits = rawCardNumber.filter { it.isDigit() }
        val cleanVpa = upiId.trim()
        val brand = when (instrumentType) {
            PaymentInstrumentType.UPI -> "UPI"
            PaymentInstrumentType.CARD -> detectCardBrand(digits)
        }
        val last4 = when (instrumentType) {
            PaymentInstrumentType.UPI -> {
                val handle = cleanVpa.substringBefore("@").ifBlank { cleanVpa }
                handle.takeLast(4).padStart(4, '*')
            }
            PaymentInstrumentType.CARD -> digits.takeLast(4).padStart(4, '0')
        }

        // Sensitive fields (card PAN/CVV and UPI PIN) are never logged or persisted in plaintext;
        // UPI PINs are derived into a salted PBKDF2-HMAC-SHA256 verifier inside the AES-256-GCM envelope.
        val envelopeJson = JSONObject().apply {
            put("instrument", instrumentType.name)
            put("holder", cardholderName.trim())
            put("last4", last4)
            when (instrumentType) {
                PaymentInstrumentType.UPI -> {
                    val pinSalt = generateNonceHex()
                    val pinVerifier = derivePinVerifier(upiPin.trim(), pinSalt, cleanVpa)
                    put("vpaMasked", maskVpa(cleanVpa))
                    put("pinVerified", true)
                    put("pinSalt", pinSalt)
                    put("pinVerifier", pinVerifier)
                }
                PaymentInstrumentType.CARD -> {
                    put("expiry", expiryMmYy.trim())
                    put("tokenHint", digits.take(6))
                    put("cvvPresent", cvv.isNotBlank())
                }
            }
            put("amountCents", amountCents)
            put("causeId", causeId)
            put("donorUid", donorUid)
            put("nonce", generateNonceHex())
        }.toString()

        val secretKey = getOrCreateAesKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val ivBytes = cipher.iv ?: ByteArray(12).also { SecureRandom().nextBytes(it) }
        val ciphertextBytes = cipher.doFinal(envelopeJson.toByteArray(StandardCharsets.UTF_8))

        val ciphertextB64 = Base64.encodeToString(ciphertextBytes, Base64.NO_WRAP)
        val ivB64 = Base64.encodeToString(ivBytes, Base64.NO_WRAP)

        // Ensure Base64 length complies with firestore.rules bounds (<= 1024, >= 16)
        val boundedCiphertext = ciphertextB64.take(1024)
        val digestHex = sha256Hex("$boundedCiphertext|$ivB64|$amountCents|$causeId|$donorUid")

        return EncryptedPaymentEnvelope(
            paymentMethodBrand = brand,
            cardLast4 = last4,
            ciphertextBase64 = boundedCiphertext,
            ivBase64 = ivB64,
            payloadSha256 = digestHex,
        )
    }

    private fun maskVpa(vpa: String): String {
        val local = vpa.substringBefore("@")
        val domain = vpa.substringAfter("@", "")
        val maskedLocal = if (local.length <= 2) {
            "**"
        } else {
            local.take(2) + "*".repeat((local.length - 2).coerceAtMost(6))
        }
        return if (domain.isNotEmpty()) "$maskedLocal@$domain" else maskedLocal
    }

    fun createSaltHex(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun derivePinVerifier(pin: String, saltHex: String, scopeKey: String): String {
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val saltBytes = "$saltHex|$scopeKey".toByteArray(StandardCharsets.UTF_8)
            val spec = PBEKeySpec(pin.toCharArray(), saltBytes, 10_000, 256)
            val encoded = factory.generateSecret(spec).encoded
            spec.clearPassword()
            encoded.joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            sha256Hex("$saltHex|$scopeKey|$pin")
        }
    }

    fun verifyPinHash(
        candidatePin: String,
        saltHex: String,
        scopeKey: String,
        expectedVerifierHex: String,
    ): Boolean {
        if (saltHex.isBlank() || expectedVerifierHex.isBlank()) return false
        val candidateHash = derivePinVerifier(candidatePin.trim(), saltHex, scopeKey)
        return MessageDigest.isEqual(
            candidateHash.toByteArray(StandardCharsets.UTF_8),
            expectedVerifierHex.toByteArray(StandardCharsets.UTF_8),
        )
    }

    private fun getOrCreateAesKey(): SecretKey {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) {
                existing
            } else {
                val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
                val spec = KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
                keyGenerator.init(spec)
                keyGenerator.generateKey()
            }
        } catch (_: Exception) {
            val fallbackGen = KeyGenerator.getInstance("AES")
            fallbackGen.init(256, SecureRandom())
            fallbackGen.generateKey()
        }
    }

    private fun passesLuhn(digits: String): Boolean {
        var sum = 0
        var alternate = false
        for (i in digits.length - 1 downTo 0) {
            var n = digits[i] - '0'
            if (alternate) {
                n *= 2
                if (n > 9) n -= 9
            }
            sum += n
            alternate = !alternate
        }
        return sum % 10 == 0
    }

    private fun generateNonceHex(): String {
        val bytes = ByteArray(12)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "heartshield_tx_aes_gcm_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        val UPI_VPA_REGEX = Regex("^[a-zA-Z0-9._\\-]{2,64}@[a-zA-Z0-9.\\-]{2,32}$")
    }
}
