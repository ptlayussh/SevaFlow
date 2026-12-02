package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.DonationCause
import com.example.data.model.DonationRecord
import com.example.data.model.DonorProfile
import com.example.data.model.PendingRegistrationDraft
import com.example.data.payment.PaymentGatewayAuthorization
import com.example.security.EncryptedPaymentEnvelope
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class DonorRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeDonorProfile(userId: String): Flow<DonorProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user profile read." }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        null
                    } else {
                        snapshot.toObject(
                            DonorProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                },
        )
    }

    fun observeUserDonations(userId: String): Flow<List<DonationRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user ledger read." }
        val path = "donations"
        emitAll(
            db.collection("donations")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DonationRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    fun observeAllDonorsForAdmin(): Flow<List<DonorProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DonorProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.totalDonatedCents }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    fun observeAllDonationsForAdmin(): Flow<List<DonationRecord>> = flow {
        val uid = requireUserId()
        val path = "donations"
        emitAll(
            db.collection("donations")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DonationRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    suspend fun ensureOrCreateProfile(
        fallbackName: String,
        fallbackEmail: String,
        draft: PendingRegistrationDraft?,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                return Result.success(Unit)
            }

            val resolvedName = (draft?.fullName?.trim()?.takeIf { it.length >= 2 }
                ?: fallbackName.trim().takeIf { it.length >= 2 }
                ?: "SevaFlow Donor").take(80)
            val resolvedEmail = (fallbackEmail.trim().takeIf { it.length >= 3 }
                ?: "donor@sevaflow.org").take(120)
            val resolvedCause = (draft?.preferredCause?.trim()?.takeIf { it.length >= 2 }
                ?: "Clean Water").take(60)

            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "fullName" to resolvedName,
                "email" to resolvedEmail,
                "preferredCause" to resolvedCause,
                "totalDonatedCents" to 0L,
                "donationCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            draft?.phone?.trim()?.take(30)?.takeIf { it.isNotEmpty() }?.let { payload["phone"] = it }
            draft?.city?.trim()?.take(60)?.takeIf { it.isNotEmpty() }?.let { payload["city"] = it }
            draft?.country?.trim()?.take(60)?.takeIf { it.isNotEmpty() }?.let { payload["country"] = it }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDonorProfile(
        fullName: String,
        email: String,
        phone: String,
        address: String,
        city: String,
        country: String,
        preferredCause: String,
        taxId: String,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim()
            val cleanEmail = email.trim()
            val cleanCause = preferredCause.trim().ifEmpty { "Clean Water" }
            require(cleanName.length in 2..80) { "Full name must be between 2 and 80 characters." }
            require(cleanEmail.length in 3..120) { "Valid email is required." }
            require(cleanCause.length in 2..60) { "Preferred cause must be between 2 and 60 characters." }

            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val updates = mapOf<String, Any>(
                "fullName" to cleanName,
                "email" to cleanEmail,
                "phone" to phone.trim().take(30),
                "address" to address.trim().take(200),
                "city" to city.trim().take(60),
                "country" to country.trim().take(60),
                "preferredCause" to cleanCause,
                "taxId" to taxId.trim().take(40),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitEncryptedDonation(
        profile: DonorProfile?,
        fallbackName: String,
        fallbackEmail: String,
        cause: DonationCause,
        receiverName: String,
        amountCents: Long,
        dedicationNote: String,
        envelope: EncryptedPaymentEnvelope,
        gatewayAuth: PaymentGatewayAuthorization,
    ): Result<DonationRecord> {
        var docPath = "donations"
        return try {
            val uid = requireUserId()
            require(amountCents in 100L..100_000_000L) {
                "Donation amount must be between ₹1.00 and ₹10,00,000.00."
            }

            // Guarantee donor profile document exists before atomic batch write
            if (profile == null) {
                ensureOrCreateProfile(fallbackName, fallbackEmail, null).getOrThrow()
            }

            val resolvedName = (profile?.fullName?.trim()?.takeIf { it.length >= 2 }
                ?: fallbackName.trim().takeIf { it.length >= 2 }
                ?: "SevaFlow Donor").take(80)
            val resolvedEmail = (profile?.email?.trim()?.takeIf { it.length >= 3 }
                ?: fallbackEmail.trim().takeIf { it.length >= 3 }
                ?: "donor@sevaflow.org").take(120)

            val donationId = "don_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val donationRef = db.collection("donations").document(donationId)
            val userRef = db.collection("users").document(uid)
            docPath = donationRef.path

            val cleanNote = dedicationNote.trim().take(200)
            val resolvedReceiver = receiverName.trim().ifBlank { cause.organization }.take(100)
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "donorName" to resolvedName,
                "donorEmail" to resolvedEmail,
                "causeId" to cause.id.take(60),
                "causeTitle" to cause.title.take(100),
                "receiverName" to resolvedReceiver,
                "amountCents" to amountCents,
                "currency" to "INR",
                "paymentMethodBrand" to envelope.paymentMethodBrand.take(40),
                "cardLast4" to envelope.cardLast4.take(4).padStart(4, '0'),
                "gatewayProvider" to gatewayAuth.gatewayProvider.take(80),
                "gatewayTransactionId" to gatewayAuth.gatewayTransactionId.take(120),
                "encryptionAlgorithm" to envelope.algorithm,
                "encryptedPayloadCiphertext" to envelope.ciphertextBase64,
                "encryptionIv" to envelope.ivBase64,
                "payloadSha256" to envelope.payloadSha256,
                "paymentStatus" to gatewayAuth.paymentStatus,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (cleanNote.isNotEmpty()) {
                payload["dedicationNote"] = cleanNote
            }

            val batch = db.batch()
            batch.set(donationRef, payload)
            batch.update(
                userRef,
                mapOf(
                    "totalDonatedCents" to FieldValue.increment(amountCents),
                    "donationCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()

            val receiptRecord = DonationRecord(
                id = donationId,
                userId = uid,
                donorName = resolvedName,
                donorEmail = resolvedEmail,
                causeId = cause.id,
                causeTitle = cause.title,
                receiverName = resolvedReceiver,
                amountCents = amountCents,
                currency = "INR",
                paymentMethodBrand = envelope.paymentMethodBrand,
                cardLast4 = envelope.cardLast4,
                gatewayProvider = gatewayAuth.gatewayProvider,
                gatewayTransactionId = gatewayAuth.gatewayTransactionId,
                encryptionAlgorithm = envelope.algorithm,
                encryptedPayloadCiphertext = envelope.ciphertextBase64,
                encryptionIv = envelope.ivBase64,
                payloadSha256 = envelope.payloadSha256,
                paymentStatus = gatewayAuth.paymentStatus,
                dedicationNote = cleanNote,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now(),
            )
            Result.success(receiptRecord)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
