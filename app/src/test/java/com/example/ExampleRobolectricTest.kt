package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.DonationRecord
import com.example.security.PaymentInstrumentType
import com.example.security.TransactionCryptoEngine
import com.example.security.UpiPinStore
import com.example.ui.components.buildShareableReceiptText
import com.example.ui.components.formatInrFromCents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("SevaFlow", appName)
    }

    @Test
    fun `crypto engine validates luhn and encrypts payment packet without leaking pan`() {
        val engine = TransactionCryptoEngine()
        assertNull(engine.validateCardInputs("Ayush Patel", "4242424242424242", "12/28", "123"))
        assertNotNull(engine.validateCardInputs("Ayush Patel", "4242424242424243", "12/28", "123"))

        val envelope = engine.encryptPaymentPacket(
            instrumentType = PaymentInstrumentType.CARD,
            cardholderName = "Ayush Patel",
            rawCardNumber = "4242424242424242",
            expiryMmYy = "12/28",
            cvv = "123",
            amountCents = 50000L,
            causeId = "clean_water",
            donorUid = "donor_123",
        )

        assertEquals("Visa", envelope.paymentMethodBrand)
        assertEquals("4242", envelope.cardLast4)
        assertEquals("AES-256-GCM", envelope.algorithm)
        assertEquals(64, envelope.payloadSha256.length)
        assertTrue(envelope.ciphertextBase64.length >= 16)
        assertFalse(envelope.ciphertextBase64.contains("4242424242424242"))
    }

    @Test
    fun `upi payment validates vpa and pin and encrypts without leaking pin`() {
        val engine = TransactionCryptoEngine()
        assertNotNull(engine.validateUpiVpa("invalid_vpa"))
        assertNull(engine.validateUpiVpa("ayush@oksbi"))
        assertNotNull(engine.validateUpiInputs("invalid_vpa", "1234"))
        assertNotNull(engine.validateUpiInputs("ayush@oksbi", "123"))
        assertNotNull(engine.validateUpiInputs("ayush@oksbi", "12345"))
        assertNull(engine.validateUpiInputs("ayush@oksbi", "1234"))
        assertNull(engine.validateUpiInputs("ayush.patel@ybl", "654321"))

        val envelope = engine.encryptPaymentPacket(
            instrumentType = PaymentInstrumentType.UPI,
            cardholderName = "Ayush Patel",
            rawCardNumber = "",
            expiryMmYy = "",
            cvv = "",
            upiId = "ayush@oksbi",
            upiPin = "987654",
            amountCents = 50000L,
            causeId = "clean_water",
            donorUid = "donor_123",
        )

        assertEquals("UPI", envelope.paymentMethodBrand)
        assertEquals(4, envelope.cardLast4.length)
        assertEquals("AES-256-GCM", envelope.algorithm)
        assertEquals(64, envelope.payloadSha256.length)
        assertFalse(envelope.ciphertextBase64.contains("987654"))
    }

    @Test
    fun `upi pin store enforces per-user pin setup and rejects wrong pin`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = UpiPinStore(context)
        val uid = "user_pin_test_1"
        val otherUid = "user_pin_test_2"

        assertFalse(store.hasPin(uid))
        store.savePin(uid, "2580")

        assertTrue(store.hasPin(uid))
        assertFalse(store.hasPin(otherUid))
        assertTrue(store.verifyPin(uid, "2580"))
        assertFalse(store.verifyPin(uid, "9999"))
        assertFalse(store.verifyPin(otherUid, "2580"))
    }

    @Test
    fun `currency formatter and receipt text render rupees and receiver charity`() {
        val formatted = formatInrFromCents(50000L)
        assertTrue("Expected rupee symbol in '$formatted'", formatted.contains("₹"))
        assertFalse("Unexpected dollar sign in '$formatted'", formatted.contains("$"))

        val explicitReceiverRecord = DonationRecord(
            id = "don_receipt_001",
            donorName = "Ayush Patel",
            donorEmail = "patelayush0010@gmail.com",
            causeId = "clean_water",
            causeTitle = "Clean Water Initiative",
            receiverName = "AquaWell Relief Trust",
            amountCents = 50000L,
            currency = "INR",
            paymentMethodBrand = "UPI",
            cardLast4 = "yush",
            gatewayProvider = "SevaFlow AES-256 Vault",
            gatewayTransactionId = "sf_vault_abc123",
            payloadSha256 = "a".repeat(64),
            paymentStatus = "COMPLETED",
        )
        assertEquals("AquaWell Relief Trust", explicitReceiverRecord.displayReceiverName())

        val fallbackReceiverRecord = explicitReceiverRecord.copy(causeId = "global_education", receiverName = "")
        assertEquals("BrightPath Scholars", fallbackReceiverRecord.displayReceiverName())

        val receipt = buildShareableReceiptText(explicitReceiverRecord)
        assertTrue(receipt.contains("SEVAFLOW OFFICIAL DONATION RECEIPT"))
        assertTrue(receipt.contains("don_receipt_001"))
        assertTrue(receipt.contains("Receiver     : AquaWell Relief Trust"))
        assertTrue(receipt.contains("₹"))
        assertFalse(receipt.contains("$"))
    }
}
