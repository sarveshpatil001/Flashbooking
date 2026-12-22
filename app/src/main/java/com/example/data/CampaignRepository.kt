package com.example.data

import com.example.domain.logic.Validators
import com.example.domain.model.CampaignStatus
import com.example.domain.model.GroupBookingCampaign
import com.example.domain.model.GroupBookingParticipant
import com.example.domain.model.UserRole
import com.google.firebase.Firebase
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

class CampaignRepository(
    private val db: FirebaseFirestore,
    private val catalogRepository: CatalogRepository,
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun <T> Flow<T>.handleListenError(path: String, uid: String): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
        throw error
    }

    fun observeCampaigns(uid: String): Flow<List<GroupBookingCampaign>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("group_booking_campaigns").snapshots()
                .map { it.toObjects(GroupBookingCampaign::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenError("group_booking_campaigns", uid)
        )
    }

    fun observeMyParticipations(uid: String): Flow<List<GroupBookingParticipant>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("group_booking_participants")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { it.toObjects(GroupBookingParticipant::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenError("group_booking_participants", uid)
        )
    }

    suspend fun joinCampaign(campaign: GroupBookingCampaign, flatNumber: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val participantId = "${campaign.id}_$uid"
        val path = "group_booking_participants/$participantId"
        return try {
            require(flatNumber.trim().isNotEmpty()) { "Enter your flat number to join." }
            val campRef = db.collection("group_booking_campaigns").document(campaign.id)
            val partRef = db.collection("group_booking_participants").document(participantId)
            db.runTransaction { tx ->
                val campSnap = tx.get(campRef)
                if (!campSnap.exists()) throw IllegalStateException("This campaign no longer exists.")
                val status = campSnap.getString("status") ?: CampaignStatus.OPEN.name
                if (status != CampaignStatus.OPEN.name) throw IllegalStateException("This campaign is no longer open.")
                val societyId = campSnap.getString("societyId") ?: campaign.societyId
                val partSnap = tx.get(partRef)
                if (partSnap.exists()) throw IllegalStateException("You already joined this group campaign.")
                tx.set(
                    partRef,
                    mapOf(
                        "campaignId" to campaign.id,
                        "userId" to uid,
                        "societyId" to societyId,
                        "flatNumber" to flatNumber.trim().take(30),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                tx.update(
                    campRef,
                    mapOf(
                        "participantCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                null
            }.await()
            catalogRepository.writeAuditLog(uid, UserRole.CUSTOMER.name, "CAMPAIGN_JOINED", "GroupBookingCampaign", campaign.id, "", "JOINED", "Joined ${campaign.title}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveCampaign(campaign: GroupBookingCampaign): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val participantId = "${campaign.id}_$uid"
        val path = "group_booking_participants/$participantId"
        return try {
            val campRef = db.collection("group_booking_campaigns").document(campaign.id)
            val partRef = db.collection("group_booking_participants").document(participantId)
            val discountedBookingRef = db.collection("bookings").document(participantId)
            db.runTransaction { tx ->
                val partSnap = tx.get(partRef)
                if (!partSnap.exists()) return@runTransaction null
                val bookingSnap = tx.get(discountedBookingRef)
                if (bookingSnap.exists()) {
                    throw IllegalStateException("You cannot leave this group drive after booking with its discount.")
                }
                val campSnap = tx.get(campRef)
                val currentCount = campSnap.getLong("participantCount") ?: 0L
                val status = campSnap.getString("status") ?: CampaignStatus.OPEN.name
                if (!campSnap.exists() || status != CampaignStatus.OPEN.name) {
                    throw IllegalStateException("You cannot leave a campaign that is already locked or closed.")
                }
                if (currentCount <= 0L) {
                    throw IllegalStateException("Campaign count cannot go below zero.")
                }
                tx.delete(partRef)
                tx.update(
                    campRef,
                    mapOf(
                        "participantCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createCampaign(
        societyId: String,
        categoryId: String,
        packageId: String,
        title: String,
        description: String,
        minParticipants: Int,
        targetParticipants: Int,
        discountPercent: Double,
        deadlineLabel: String,
    ): Result<String> {
        val path = "group_booking_campaigns"
        return try {
            val adminUid = requireUserId()
            val err = Validators.validateCampaign(
                title, description,
                minParticipants.toString(),
                targetParticipants.toString(),
                discountPercent.toString(),
            )
            require(err == null) { err ?: "Invalid campaign details." }
            val ref = db.collection(path).document()
            ref.set(
                mapOf(
                    "societyId" to societyId,
                    "categoryId" to categoryId,
                    "packageId" to packageId,
                    "title" to title.trim(),
                    "description" to description.trim(),
                    "minParticipants" to minParticipants,
                    "targetParticipants" to targetParticipants,
                    "discountPercent" to discountPercent,
                    "participantCount" to 0,
                    "deadlineLabel" to deadlineLabel.trim().ifBlank { "This week" },
                    "status" to CampaignStatus.OPEN.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            catalogRepository.writeAuditLog(adminUid, UserRole.ADMIN.name, "CAMPAIGN_CREATED", "GroupBookingCampaign", ref.id, "", "OPEN", "Launched campaign ${title.trim()}")
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCampaignStatus(campaign: GroupBookingCampaign, newStatus: CampaignStatus): Result<Unit> {
        val path = "group_booking_campaigns/${campaign.id}"
        return try {
            val adminUid = requireUserId()
            db.collection("group_booking_campaigns").document(campaign.id).update(
                mapOf(
                    "status" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            catalogRepository.writeAuditLog(
                adminUid,
                UserRole.ADMIN.name,
                "CAMPAIGN_STATUS",
                "GroupBookingCampaign",
                campaign.id,
                campaign.status,
                newStatus.name,
                "Updated campaign ${campaign.title} to ${newStatus.label}",
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
