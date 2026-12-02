package com.example.data.model

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class DonorProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val address: String = "",
    val city: String = "",
    val country: String = "",
    val preferredCause: String = "Clean Water",
    val taxId: String = "",
    val totalDonatedCents: Long = 0L,
    val donationCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DonationRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val donorName: String = "",
    val donorEmail: String = "",
    val causeId: String = "",
    val causeTitle: String = "",
    val receiverName: String = "",
    val amountCents: Long = 0L,
    val currency: String = "INR",
    val paymentMethodBrand: String = "",
    val cardLast4: String = "",
    val gatewayProvider: String = "",
    val gatewayTransactionId: String = "",
    val encryptionAlgorithm: String = "AES-256-GCM",
    val encryptedPayloadCiphertext: String = "",
    val encryptionIv: String = "",
    val payloadSha256: String = "",
    val paymentStatus: String = "COMPLETED",
    val dedicationNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun displayReceiverName(): String {
        return receiverName.trim().ifBlank {
            VerifiedCausesCatalog.resolveReceiverName(causeId)
        }
    }
}

data class PendingRegistrationDraft(
    val fullName: String = "",
    val phone: String = "",
    val city: String = "",
    val country: String = "",
    val preferredCause: String = "Clean Water",
)

data class DonationCause(
    val id: String,
    val title: String,
    val category: String,
    val organization: String,
    val summary: String,
    val impactSummary: String,
    val goalCents: Long,
    val raisedBaseCents: Long,
    @DrawableRes val imageRes: Int,
)

object VerifiedCausesCatalog {
    val causes: List<DonationCause> = listOf(
        DonationCause(
            id = "clean_water",
            title = "Clean Water Initiative",
            category = "Clean Water",
            organization = "AquaWell Relief Trust",
            summary = "Solar-powered filtration wells providing safe drinking water to rural communities.",
            impactSummary = "₹500 supplies clean water for 1 family for a year",
            goalCents = 25000000L,
            raisedBaseCents = 17850000L,
            imageRes = R.drawable.img_cause_clean_water,
        ),
        DonationCause(
            id = "global_education",
            title = "Global Classroom Fund",
            category = "Education",
            organization = "BrightPath Scholars",
            summary = "Books, digital learning kits, and scholarships for underserved primary schools.",
            impactSummary = "₹500 funds school supplies for 2 students",
            goalCents = 18000000L,
            raisedBaseCents = 12400000L,
            imageRes = R.drawable.img_cause_education,
        ),
        DonationCause(
            id = "mobile_medical",
            title = "Mobile Medical Aid",
            category = "Healthcare",
            organization = "HeartLine Medics",
            summary = "Emergency medicine, maternal care kits, and mobile clinics in remote areas.",
            impactSummary = "₹500 equips an emergency care kit",
            goalCents = 30000000L,
            raisedBaseCents = 21900000L,
            imageRes = R.drawable.img_cause_medical_aid,
        ),
    )

    fun resolveReceiverName(causeId: String): String {
        return causes.firstOrNull { it.id == causeId }?.organization ?: "Verified Charity"
    }

    val causeCategories: List<String> = listOf(
        "Clean Water",
        "Education",
        "Healthcare",
        "Emergency Relief",
    )
}
