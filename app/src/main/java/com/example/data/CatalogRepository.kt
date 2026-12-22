package com.example.data

import com.example.domain.logic.Validators
import com.example.domain.model.AuditLog
import com.example.domain.model.MembershipStatus
import com.example.domain.model.NotificationItem
import com.example.domain.model.ServiceCategory
import com.example.domain.model.ServicePackage
import com.example.domain.model.Society
import com.example.domain.model.SocietyMembership
import com.example.domain.model.TechnicianProfile
import com.example.domain.model.UserProfile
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

class CatalogRepository(private val db: FirebaseFirestore) {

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

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid).snapshots()
                .map { snap ->
                    snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleListenError(path, uid)
        )
    }

    suspend fun ensureUserProfile(
        uid: String,
        displayName: String,
        email: String,
        isBootstrapAdmin: Boolean,
    ): Result<UserProfile> {
        val docPath = "users/$uid"
        return try {
            val activeUid = requireUserId()
            require(activeUid == uid) { "Account mismatch while initializing profile." }
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                return Result.success(existing ?: UserProfile(id = uid, userId = uid, displayName = displayName, email = email))
            }
            val safeName = displayName.trim().ifBlank { email.substringBefore("@") }.take(80).padEnd(2, '_')
            val role = if (isBootstrapAdmin) UserRole.ADMIN.name else UserRole.CUSTOMER.name
            val payload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "email" to email.trim().take(160),
                "role" to role,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(UserProfile(id = uid, userId = uid, displayName = safeName, email = email, role = role))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(displayName: String, phone: String, activeSocietyId: String?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid"
        return try {
            require(displayName.trim().length in 2..80) { "Name must be 2–80 characters." }
            val updates = mutableMapOf<String, Any>(
                "displayName" to displayName.trim(),
                "phone" to phone.trim().take(20),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!activeSocietyId.isNullOrBlank()) updates["activeSocietyId"] = activeSocietyId.trim()
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAllUsers(uid: String): Flow<List<UserProfile>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("users").snapshots()
                .map { snap -> snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenError("users", uid)
        )
    }

    suspend fun updateUserRoleAsAdmin(targetUid: String, role: UserRole): Result<Unit> {
        val path = "users/$targetUid"
        return try {
            val actorUid = requireUserId()
            val batch = db.batch()
            batch.update(
                db.collection("users").document(targetUid),
                mapOf("role" to role.name, "updatedAt" to FieldValue.serverTimestamp())
            )
            val adminRef = db.collection("admins").document(targetUid)
            if (role == UserRole.ADMIN) {
                batch.set(
                    adminRef,
                    mapOf(
                        "grantedByUid" to actorUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            } else {
                batch.delete(adminRef)
            }
            if (role != UserRole.TECHNICIAN) {
                val techRef = db.collection("technician_profiles").document(targetUid)
                val techSnap = techRef.get().await()
                if (techSnap.exists()) {
                    batch.update(
                        techRef,
                        mapOf(
                            "verified" to false,
                            "available" to false,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }
            batch.commit().await()
            writeAuditLog(actorUid, UserRole.ADMIN.name, "ROLE_CHANGED", "UserProfile", targetUid, "", role.name, "Updated user role to ${role.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeSocieties(uid: String): Flow<List<Society>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("societies").snapshots()
                .map { snap ->
                    snap.toObjects(Society::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .handleListenError("societies", uid)
        )
    }

    suspend fun createSociety(name: String, area: String, pincode: String, totalFlats: Int): Result<String> {
        val path = "societies"
        return try {
            val actorUid = requireUserId()
            val ref = db.collection(path).document()
            val payload = mapOf(
                "name" to name.trim(),
                "area" to area.trim(),
                "city" to "Nanded",
                "state" to "Maharashtra",
                "pincode" to pincode.trim(),
                "totalFlats" to totalFlats,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            writeAuditLog(actorUid, UserRole.ADMIN.name, "SOCIETY_CREATED", "Society", ref.id, "", "ACTIVE", "Added society ${name.trim()}")
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeMyMemberships(uid: String): Flow<List<SocietyMembership>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("society_memberships")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap -> snap.toObjects(SocietyMembership::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenError("society_memberships", uid)
        )
    }

    fun observeAllMemberships(uid: String): Flow<List<SocietyMembership>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("society_memberships").snapshots()
                .map { snap ->
                    snap.toObjects(SocietyMembership::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<SocietyMembership> { it.parsedStatus != MembershipStatus.PENDING }.thenByDescending { it.updatedAt?.seconds ?: 0L })
                }
                .handleListenError("society_memberships", uid)
        )
    }

    suspend fun updateMembershipStatus(membershipId: String, status: MembershipStatus): Result<Unit> {
        val path = "society_memberships/$membershipId"
        return try {
            val actorUid = requireUserId()
            db.collection("society_memberships").document(membershipId).update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            writeAuditLog(actorUid, UserRole.ADMIN.name, "MEMBERSHIP_STATUS", "SocietyMembership", membershipId, "", status.name, "Updated society membership to ${status.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinSociety(societyId: String, wing: String, flatNumber: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val membershipId = "${uid}_$societyId"
        val path = "society_memberships/$membershipId"
        return try {
            val cleanWing = wing.trim()
            val cleanFlat = flatNumber.trim()
            val memRef = db.collection("society_memberships").document(membershipId)
            val existing = memRef.get().await()
            val batch = db.batch()
            val resultingStatus: String
            if (existing.exists()) {
                val oldWing = existing.getString("wing").orEmpty()
                val oldFlat = existing.getString("flatNumber").orEmpty()
                val oldStatus = existing.getString("status") ?: MembershipStatus.PENDING.name
                val changed = oldWing != cleanWing || oldFlat != cleanFlat
                resultingStatus = if (changed) MembershipStatus.PENDING.name else oldStatus
                batch.update(
                    memRef,
                    mapOf(
                        "wing" to cleanWing,
                        "flatNumber" to cleanFlat,
                        "status" to resultingStatus,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            } else {
                resultingStatus = MembershipStatus.PENDING.name
                val payload = mapOf(
                    "userId" to uid,
                    "societyId" to societyId,
                    "wing" to cleanWing,
                    "flatNumber" to cleanFlat,
                    "status" to resultingStatus,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                batch.set(memRef, payload)
            }
            batch.update(
                db.collection("users").document(uid),
                mapOf("activeSocietyId" to societyId, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            writeAuditLog(uid, UserRole.CUSTOMER.name, "SOCIETY_JOINED", "SocietyMembership", membershipId, "", resultingStatus, "Saved society flat $cleanWing-$cleanFlat")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeCategories(uid: String): Flow<List<ServiceCategory>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("service_categories").snapshots()
                .map { snap ->
                    snap.toObjects(ServiceCategory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.sortOrder }
                }
                .handleListenError("service_categories", uid)
        )
    }

    suspend fun createCategory(name: String, description: String, iconKey: String, baseInspectionFee: Double, sortOrder: Int): Result<String> {
        val path = "service_categories"
        return try {
            val actorUid = requireUserId()
            val ref = db.collection(path).document()
            ref.set(
                mapOf(
                    "name" to name.trim(),
                    "description" to description.trim(),
                    "iconKey" to iconKey.trim().lowercase(),
                    "baseInspectionFee" to baseInspectionFee,
                    "active" to true,
                    "sortOrder" to sortOrder,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            writeAuditLog(actorUid, UserRole.ADMIN.name, "CATEGORY_CREATED", "ServiceCategory", ref.id, "", "ACTIVE", "Added category ${name.trim()}")
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observePackages(uid: String): Flow<List<ServicePackage>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("service_packages").snapshots()
                .map { snap -> snap.toObjects(ServicePackage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenError("service_packages", uid)
        )
    }

    suspend fun createPackage(
        categoryId: String,
        title: String,
        description: String,
        basePrice: Double,
        requiresQuoteApproval: Boolean,
        estimatedMinutes: Int,
    ): Result<String> {
        val path = "service_packages"
        return try {
            val actorUid = requireUserId()
            val err = com.example.domain.logic.Validators.validateServicePackage(
                title = title,
                description = description,
                basePriceText = basePrice.toString(),
                minutesText = estimatedMinutes.toString(),
            )
            require(err == null) { err ?: "Invalid package details." }
            val ref = db.collection(path).document()
            ref.set(
                mapOf(
                    "categoryId" to categoryId.trim(),
                    "title" to title.trim(),
                    "description" to description.trim(),
                    "basePrice" to basePrice,
                    "requiresQuoteApproval" to requiresQuoteApproval,
                    "estimatedMinutes" to estimatedMinutes,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            writeAuditLog(actorUid, UserRole.ADMIN.name, "PACKAGE_CREATED", "ServicePackage", ref.id, "", "ACTIVE", "Added package ${title.trim()}")
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeMyTechnicianProfile(uid: String): Flow<TechnicianProfile?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "technician_profiles/$uid"
        emitAll(
            db.collection("technician_profiles").document(uid).snapshots()
                .map { snap ->
                    snap.toObject(TechnicianProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .handleListenError(path, uid)
        )
    }

    fun observeTechnicians(uid: String): Flow<List<TechnicianProfile>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("technician_profiles").snapshots()
                .map { snap ->
                    snap.toObjects(TechnicianProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.verified }
                }
                .handleListenError("technician_profiles", uid)
        )
    }

    suspend fun upsertTechnicianProfile(
        techUid: String,
        displayName: String,
        specializations: List<String>,
        experienceYears: Int,
        verified: Boolean,
        commissionPercent: Double,
        phone: String = "",
    ): Result<Unit> {
        val path = "technician_profiles/$techUid"
        return try {
            val actorUid = requireUserId()
            val cleanPhone = phone.trim().take(20)
            if (cleanPhone.isNotEmpty()) {
                require(Validators.isValidPhone(cleanPhone)) { "Enter a valid 10–15 digit phone number." }
            }
            val ref = db.collection("technician_profiles").document(techUid)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "displayName" to displayName.trim(),
                        "phone" to cleanPhone,
                        "specializations" to specializations.take(5),
                        "experienceYears" to experienceYears.coerceIn(0, 60),
                        "verified" to verified,
                        "commissionPercent" to commissionPercent.coerceIn(0.0, 50.0),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to techUid,
                        "displayName" to displayName.trim(),
                        "phone" to cleanPhone,
                        "specializations" to specializations.ifEmpty { listOf("AC") }.take(5),
                        "experienceYears" to experienceYears.coerceIn(0, 60),
                        "verified" to verified,
                        "available" to true,
                        "ratingAvg" to 0.0,
                        "completedJobs" to 0,
                        "commissionPercent" to commissionPercent.coerceIn(0.0, 50.0),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            writeAuditLog(actorUid, UserRole.ADMIN.name, "TECH_PROFILE_UPDATED", "TechnicianProfile", techUid, "", if (verified) "VERIFIED" else "UNVERIFIED", "Updated technician ${displayName.trim()}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureTechnicianProfileExists(techUid: String, displayName: String): Result<Unit> {
        val path = "technician_profiles/$techUid"
        return try {
            val actorUid = requireUserId()
            val ref = db.collection("technician_profiles").document(techUid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "Technician" }.take(80).padEnd(2, '_')
                val userPhone = db.collection("users").document(techUid).get().await()
                    .getString("phone").orEmpty().trim()
                val payload = mutableMapOf<String, Any>(
                    "userId" to techUid,
                    "displayName" to safeName,
                    "specializations" to listOf("AC", "PLUMBING", "ELECTRICAL"),
                    "experienceYears" to 1,
                    "verified" to false,
                    "available" to true,
                    "ratingAvg" to 0.0,
                    "completedJobs" to 0,
                    "commissionPercent" to 15.0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (Validators.isValidPhone(userPhone)) payload["phone"] = userPhone
                ref.set(payload).await()
                writeAuditLog(actorUid, UserRole.ADMIN.name, "TECH_PROFILE_CREATED", "TechnicianProfile", techUid, "", "UNVERIFIED", "Created technician profile for $safeName")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }


    suspend fun toggleTechnicianVerified(techUid: String, verified: Boolean): Result<Unit> {
        val path = "technician_profiles/$techUid"
        return try {
            val actorUid = requireUserId()
            db.collection("technician_profiles").document(techUid).update(
                mapOf("verified" to verified, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            writeAuditLog(actorUid, UserRole.ADMIN.name, "TECH_VERIFICATION", "TechnicianProfile", techUid, "", if (verified) "VERIFIED" else "UNVERIFIED", "Changed technician verification to $verified")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeNotifications(uid: String): Flow<List<NotificationItem>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("notifications")
                .whereEqualTo("recipientId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleListenError("notifications", uid)
        )
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val path = "notifications/$notificationId"
        return try {
            requireUserId()
            db.collection("notifications").document(notificationId).update("read", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendNotification(recipientId: String, title: String, message: String, type: String, bookingId: String? = null) {
        val path = "notifications"
        try {
            val payload = mutableMapOf<String, Any>(
                "recipientId" to recipientId,
                "title" to title.take(120),
                "message" to message.take(500),
                "type" to type.take(40),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            if (!bookingId.isNullOrBlank()) payload["bookingId"] = bookingId
            db.collection(path).document().set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
        }
    }

    fun observeAuditLogs(uid: String): Flow<List<AuditLog>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("audit_logs").snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleListenError("audit_logs", uid)
        )
    }

    suspend fun writeAuditLog(
        actorUid: String,
        actorRole: String,
        action: String,
        entityType: String,
        entityId: String,
        previousState: String,
        newState: String,
        summary: String,
    ) {
        val path = "audit_logs"
        try {
            val payload = mutableMapOf<String, Any>(
                "actorUid" to actorUid,
                "actorRole" to actorRole.take(30),
                "action" to action.take(80),
                "entityType" to entityType.take(60),
                "entityId" to entityId.take(128),
                "summary" to summary.take(500),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            if (previousState.isNotBlank()) payload["previousState"] = previousState.take(80)
            if (newState.isNotBlank()) payload["newState"] = newState.take(80)
            db.collection(path).document().set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
        }
    }

    /**
     * Explicit Admin-only catalog initializer for Nanded launch market.
     * Creates realistic residential societies, 3 core service categories, packages, and group drives.
     */
    suspend fun seedNandedCatalog(): Result<Unit> {
        return try {
            val actorUid = requireUserId()
            val batch = db.batch()
            val now = FieldValue.serverTimestamp()

            val societies = listOf(
                "soc_godavari" to mapOf("name" to "Godavari Heights", "area" to "Vazirabad", "city" to "Nanded", "state" to "Maharashtra", "pincode" to "431601", "totalFlats" to 120, "active" to true, "createdAt" to now, "updatedAt" to now),
                "soc_sahyadri" to mapOf("name" to "Sahyadri Residency", "area" to "Taroda Bk", "city" to "Nanded", "state" to "Maharashtra", "pincode" to "431605", "totalFlats" to 96, "active" to true, "createdAt" to now, "updatedAt" to now),
                "soc_vishnu" to mapOf("name" to "Vishnu Nagar Enclave", "area" to "Vishnu Nagar", "city" to "Nanded", "state" to "Maharashtra", "pincode" to "431602", "totalFlats" to 144, "active" to true, "createdAt" to now, "updatedAt" to now),
                "soc_anand" to mapOf("name" to "Anand Nagar Towers", "area" to "Anand Nagar", "city" to "Nanded", "state" to "Maharashtra", "pincode" to "431605", "totalFlats" to 80, "active" to true, "createdAt" to now, "updatedAt" to now),
            )
            societies.forEach { (id, data) -> batch.set(db.collection("societies").document(id), data) }

            val categories = listOf(
                "cat_ac" to mapOf("name" to "AC Repair & Servicing", "description" to "Split & window AC jet wash, gas refill, PCB & cooling diagnostics.", "iconKey" to "ac", "baseInspectionFee" to 249.0, "active" to true, "sortOrder" to 1, "createdAt" to now, "updatedAt" to now),
                "cat_plumbing" to mapOf("name" to "Plumbing", "description" to "Leak detection, mixer taps, bathroom fittings, motor & drainage repair.", "iconKey" to "plumbing", "baseInspectionFee" to 199.0, "active" to true, "sortOrder" to 2, "createdAt" to now, "updatedAt" to now),
                "cat_electrical" to mapOf("name" to "Electrical Repair", "description" to "MCB tripping, inverter wiring, switchboards, fans & safety checks.", "iconKey" to "electrical", "baseInspectionFee" to 199.0, "active" to true, "sortOrder" to 3, "createdAt" to now, "updatedAt" to now),
            )
            categories.forEach { (id, data) -> batch.set(db.collection("service_categories").document(id), data) }

            val packages = listOf(
                "pkg_ac_inspect" to mapOf("categoryId" to "cat_ac", "title" to "AC Cooling Inspection", "description" to "Full pressure & coil diagnosis followed by an itemized quote before repair.", "basePrice" to 249.0, "requiresQuoteApproval" to true, "estimatedMinutes" to 60, "active" to true, "createdAt" to now, "updatedAt" to now),
                "pkg_ac_foam" to mapOf("categoryId" to "cat_ac", "title" to "Foam Jet Deep Service", "description" to "Fixed-price indoor & outdoor unit foam wash. Ready to schedule directly.", "basePrice" to 599.0, "requiresQuoteApproval" to false, "estimatedMinutes" to 45, "active" to true, "createdAt" to now, "updatedAt" to now),
                "pkg_plumb_inspect" to mapOf("categoryId" to "cat_plumbing", "title" to "Leakage & Line Inspection", "description" to "Diagnostic visit for concealed leaks, low pressure, or valve failures.", "basePrice" to 199.0, "requiresQuoteApproval" to true, "estimatedMinutes" to 45, "active" to true, "createdAt" to now, "updatedAt" to now),
                "pkg_plumb_tap" to mapOf("categoryId" to "cat_plumbing", "title" to "Tap & Flush Tune-Up", "description" to "Fixed-price servicing for up to two taps, angle valves, or flush tanks.", "basePrice" to 349.0, "requiresQuoteApproval" to false, "estimatedMinutes" to 45, "active" to true, "createdAt" to now, "updatedAt" to now),
                "pkg_elec_inspect" to mapOf("categoryId" to "cat_electrical", "title" to "Fault & MCB Diagnostics", "description" to "Thermal load check and wiring fault inspection with upfront quote.", "basePrice" to 199.0, "requiresQuoteApproval" to true, "estimatedMinutes" to 45, "active" to true, "createdAt" to now, "updatedAt" to now),
                "pkg_elec_fan" to mapOf("categoryId" to "cat_electrical", "title" to "Fan & Switchboard Service", "description" to "Fixed-price ceiling fan servicing or regulator/socket replacement labor.", "basePrice" to 299.0, "requiresQuoteApproval" to false, "estimatedMinutes" to 40, "active" to true, "createdAt" to now, "updatedAt" to now),
            )
            packages.forEach { (id, data) -> batch.set(db.collection("service_packages").document(id), data) }

            val campaigns = listOf(
                "camp_summer_ac" to mapOf("societyId" to "soc_godavari", "categoryId" to "cat_ac", "packageId" to "pkg_ac_foam", "title" to "Pre-Summer AC Jet Wash Drive", "description" to "Join neighbors at Godavari Heights to unlock a flat 20% discount on Foam Jet AC Servicing.", "minParticipants" to 5, "targetParticipants" to 10, "discountPercent" to 20.0, "participantCount" to 0, "deadlineLabel" to "This Sunday", "status" to "OPEN", "createdAt" to now, "updatedAt" to now),
                "camp_monsoon_elec" to mapOf("societyId" to "soc_sahyadri", "categoryId" to "cat_electrical", "packageId" to "pkg_elec_inspect", "title" to "Society Safety & Earthing Audit", "description" to "Bulk society booking for MCB, earthing, and switchboard safety inspections at Sahyadri Residency.", "minParticipants" to 4, "targetParticipants" to 8, "discountPercent" to 15.0, "participantCount" to 0, "deadlineLabel" to "Next Wednesday", "status" to "OPEN", "createdAt" to now, "updatedAt" to now),
            )
            campaigns.forEach { (id, data) -> batch.set(db.collection("group_booking_campaigns").document(id), data) }

            batch.commit().await()
            writeAuditLog(actorUid, UserRole.ADMIN.name, "CATALOG_INITIALIZED", "System", "nanded_v1", "", "READY", "Initialized Nanded societies, categories, packages, and campaigns")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "catalog_seed")
            Result.failure(e)
        }
    }
}
