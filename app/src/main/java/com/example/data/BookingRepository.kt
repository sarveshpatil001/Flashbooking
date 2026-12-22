package com.example.data

import com.example.domain.logic.BookingStateMachine
import com.example.domain.logic.GroupDiscountCalculator
import com.example.domain.logic.Validators
import com.example.domain.model.Booking
import com.example.domain.model.BookingStatus
import com.example.domain.model.Complaint
import com.example.domain.model.ComplaintStatus
import com.example.domain.model.InspectionReport
import com.example.domain.model.PaymentMode
import com.example.domain.model.PaymentRecord
import com.example.domain.model.PaymentStatus
import com.example.domain.model.QuoteStatus
import com.example.domain.model.RepairQuote
import com.example.domain.model.Review
import com.example.domain.model.SeverityLevel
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
import kotlin.math.roundToInt

class BookingRepository(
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

    fun observeCustomerBookings(uid: String): Flow<List<Booking>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("bookings")
                .whereEqualTo("customerId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleListenError("bookings", uid)
        )
    }

    fun observeTechnicianBookings(uid: String): Flow<List<Booking>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("bookings")
                .whereEqualTo("assignedTechnicianId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .handleListenError("bookings", uid)
        )
    }

    fun observeAllBookings(uid: String): Flow<List<Booking>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("bookings")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleListenError("bookings", uid)
        )
    }

    suspend fun createBooking(
        societyId: String,
        flatNumber: String,
        customerPhone: String,
        categoryId: String,
        packageId: String,
        preferredSlot: String,
        issueSummary: String,
        requiresQuoteApproval: Boolean,
        discountPercent: Double = 0.0,
        campaignId: String? = null,
    ): Result<String> {
        val path = "bookings"
        return try {
            val uid = requireUserId()
            val error = Validators.validateBookingInput(societyId, flatNumber, preferredSlot, issueSummary)
            require(error == null) { error ?: "Invalid booking input." }
            val cleanPhone = customerPhone.trim()
            require(Validators.isValidPhone(cleanPhone)) { "Add a valid phone number in your Profile before booking." }
            val clampedDiscount = discountPercent.coerceIn(0.0, 60.0)
            val isDiscountedCampaign = !campaignId.isNullOrBlank() && clampedDiscount > 0.0
            val ref = if (isDiscountedCampaign) {
                db.collection(path).document("${campaignId}_$uid")
            } else {
                db.collection(path).document()
            }
            if (isDiscountedCampaign && ref.get().await().exists()) {
                return Result.failure(IllegalStateException("You have already booked this group campaign discount."))
            }
            val code = Validators.generateBookingCode()
            val payload = mutableMapOf<String, Any>(
                "bookingCode" to code,
                "customerId" to uid,
                "societyId" to societyId,
                "flatNumber" to flatNumber.trim(),
                "customerPhone" to cleanPhone,
                "categoryId" to categoryId,
                "packageId" to packageId,
                "status" to BookingStatus.REQUESTED.name,
                "preferredSlot" to preferredSlot.trim(),
                "issueSummary" to issueSummary.trim(),
                "discountPercent" to clampedDiscount,
                "requiresQuoteApproval" to requiresQuoteApproval,
                "paymentStatus" to PaymentStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!campaignId.isNullOrBlank()) payload["campaignId"] = campaignId
            ref.set(payload).await()
            catalogRepository.writeAuditLog(
                actorUid = uid,
                actorRole = UserRole.CUSTOMER.name,
                action = "BOOKING_CREATED",
                entityType = "Booking",
                entityId = ref.id,
                previousState = "",
                newState = BookingStatus.REQUESTED.name,
                summary = "Booked $code at flat ${flatNumber.trim()}",
            )
            catalogRepository.sendNotification(
                recipientId = uid,
                title = "Booking Confirmed ($code)",
                message = "Your request is received. A verified Nanded technician will be assigned shortly.",
                type = "BOOKING",
                bookingId = ref.id,
            )
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun assignTechnician(booking: Booking, technicianId: String, notes: String): Result<Unit> {
        val path = "bookings/${booking.id}"
        return try {
            val adminUid = requireUserId()
            require(technicianId.isNotBlank()) { "Select a verified technician." }
            val techSnap = db.collection("technician_profiles").document(technicianId).get().await()
            val techName = techSnap.getString("displayName").orEmpty().trim().take(80)
            val techPhone = techSnap.getString("phone").orEmpty().trim().take(20)
            val batch = db.batch()
            batch.update(
                db.collection("bookings").document(booking.id),
                mapOf(
                    "assignedTechnicianId" to technicianId,
                    "technicianName" to techName,
                    "technicianPhone" to techPhone,
                    "status" to BookingStatus.ASSIGNED.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            val assignRef = db.collection("booking_assignments").document()
            val assignPayload = mutableMapOf<String, Any>(
                "bookingId" to booking.id,
                "technicianId" to technicianId,
                "assignedByUid" to adminUid,
                "active" to true,
                "assignedAt" to FieldValue.serverTimestamp(),
            )
            if (notes.trim().isNotEmpty()) assignPayload["notes"] = notes.trim().take(500)
            batch.set(assignRef, assignPayload)
            batch.commit().await()

            catalogRepository.writeAuditLog(
                adminUid, UserRole.ADMIN.name, "TECHNICIAN_ASSIGNED", "Booking",
                booking.id, booking.status, BookingStatus.ASSIGNED.name,
                "Assigned ${booking.bookingCode} to technician $technicianId",
            )
            catalogRepository.sendNotification(booking.customerId, "Technician Assigned", "A verified technician has been assigned to ${booking.bookingCode}.", "BOOKING", booking.id)
            catalogRepository.sendNotification(technicianId, "New Job Assigned", "Booking ${booking.bookingCode} at flat ${booking.flatNumber} needs your attention.", "ASSIGNMENT", booking.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun transitionBookingStatus(
        booking: Booking,
        target: BookingStatus,
        role: UserRole,
        completionNotes: String? = null,
    ): Result<Unit> {
        val path = "bookings/${booking.id}"
        return try {
            val uid = requireUserId()
            val allowed = BookingStateMachine.canRolePerform(role, booking.parsedStatus, target, booking.requiresQuoteApproval)
            require(allowed) { "Transition from ${booking.parsedStatus.label} to ${target.label} is not permitted for ${role.label}." }

            val updates = mutableMapOf<String, Any>(
                "status" to target.name,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (target == BookingStatus.COMPLETED && !completionNotes.isNullOrBlank()) {
                updates["completionNotes"] = completionNotes.trim().take(1000)
            }
            db.collection("bookings").document(booking.id).update(updates).await()
            catalogRepository.writeAuditLog(
                uid, role.name, "STATUS_CHANGED", "Booking", booking.id,
                booking.status, target.name,
                "${booking.bookingCode} moved from ${booking.status} to ${target.name}",
            )
            if (role == UserRole.CUSTOMER && target == BookingStatus.CANCELLED) {
                if (booking.assignedTechnicianId.isNotBlank()) {
                    catalogRepository.sendNotification(
                        recipientId = booking.assignedTechnicianId,
                        title = "${booking.bookingCode}: Cancelled",
                        message = "Customer cancelled booking ${booking.bookingCode}.",
                        type = "STATUS",
                        bookingId = booking.id,
                    )
                }
            } else if (role != UserRole.CUSTOMER) {
                catalogRepository.sendNotification(
                    recipientId = booking.customerId,
                    title = "${booking.bookingCode}: ${target.label}",
                    message = "Your booking status updated to ${target.label}.",
                    type = "STATUS",
                    bookingId = booking.id,
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeInspectionReportsForCustomer(uid: String): Flow<List<InspectionReport>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("inspection_reports")
                .whereEqualTo("customerId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(InspectionReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleListenError("inspection_reports", uid)
        )
    }

    fun observeInspectionReportsForTech(uid: String): Flow<List<InspectionReport>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("inspection_reports")
                .whereEqualTo("technicianId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(InspectionReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleListenError("inspection_reports", uid)
        )
    }

    fun observeAllInspectionReports(uid: String): Flow<List<InspectionReport>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("inspection_reports").snapshots()
                .map { snap ->
                    snap.toObjects(InspectionReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleListenError("inspection_reports", uid)
        )
    }

    suspend fun submitInspectionReport(
        booking: Booking,
        diagnosis: String,
        severity: SeverityLevel,
        findings: List<String>,
        recommendedAction: String,
    ): Result<Unit> {
        val path = "inspection_reports"
        return try {
            val uid = requireUserId()
            val err = Validators.validateInspectionReport(diagnosis, recommendedAction)
            require(err == null) { err ?: "Invalid inspection report." }
            val ref = db.collection(path).document(booking.id)
            val existing = ref.get().await()
            val cleanedFindings = findings.filter { it.isNotBlank() }.take(15)
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "diagnosis" to diagnosis.trim(),
                        "severity" to severity.name,
                        "findings" to cleanedFindings,
                        "recommendedAction" to recommendedAction.trim(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "bookingId" to booking.id,
                        "technicianId" to uid,
                        "customerId" to booking.customerId,
                        "diagnosis" to diagnosis.trim(),
                        "severity" to severity.name,
                        "findings" to cleanedFindings,
                        "recommendedAction" to recommendedAction.trim(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            catalogRepository.writeAuditLog(uid, UserRole.TECHNICIAN.name, "INSPECTION_SUBMITTED", "InspectionReport", ref.id, "", severity.name, "Submitted inspection for ${booking.bookingCode}")
            catalogRepository.sendNotification(booking.customerId, "Inspection Complete", "Report added for ${booking.bookingCode}. Review findings before repair.", "INSPECTION", booking.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeQuotesForCustomer(uid: String): Flow<List<RepairQuote>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("repair_quotes")
                .whereEqualTo("customerId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RepairQuote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleListenError("repair_quotes", uid)
        )
    }

    fun observeQuotesForTech(uid: String): Flow<List<RepairQuote>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("repair_quotes")
                .whereEqualTo("technicianId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RepairQuote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleListenError("repair_quotes", uid)
        )
    }

    fun observeAllQuotes(uid: String): Flow<List<RepairQuote>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("repair_quotes").snapshots()
                .map { snap ->
                    snap.toObjects(RepairQuote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleListenError("repair_quotes", uid)
        )
    }

    suspend fun submitRepairQuote(
        booking: Booking,
        lineItems: List<String>,
        subtotal: Double,
        notes: String,
    ): Result<Unit> {
        val path = "repair_quotes"
        return try {
            val uid = requireUserId()
            require(booking.parsedStatus == BookingStatus.INSPECTION) {
                "Quotes can only be submitted while the booking is in Inspection."
            }
            val cleaned = lineItems.map { it.trim() }.filter { it.isNotEmpty() }
            val err = Validators.validateQuote(cleaned, subtotal, booking.discountPercent)
            require(err == null) { err ?: "Invalid quote." }
            val totals = GroupDiscountCalculator.compute(subtotal, booking.discountPercent)
            val quoteRef = db.collection(path).document(booking.id)
            val batch = db.batch()
            val payload = mutableMapOf<String, Any>(
                "bookingId" to booking.id,
                "technicianId" to uid,
                "customerId" to booking.customerId,
                "lineItems" to cleaned.take(20),
                "subtotal" to totals.subtotal,
                "discountAmount" to totals.discountAmount,
                "finalTotal" to totals.finalTotal,
                "status" to QuoteStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (notes.trim().isNotEmpty()) payload["notes"] = notes.trim().take(1000)
            batch.set(quoteRef, payload)
            batch.update(
                db.collection("bookings").document(booking.id),
                mapOf(
                    "status" to BookingStatus.QUOTE_SUBMITTED.name,
                    "quotedAmount" to totals.finalTotal,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            catalogRepository.writeAuditLog(uid, UserRole.TECHNICIAN.name, "QUOTE_SUBMITTED", "RepairQuote", quoteRef.id, booking.status, BookingStatus.QUOTE_SUBMITTED.name, "Submitted quote ₹${totals.finalTotal.toInt()} for ${booking.bookingCode}")
            catalogRepository.sendNotification(booking.customerId, "Repair Quote Ready", "Approve quote of ${GroupDiscountCalculator.formatInr(totals.finalTotal)} for ${booking.bookingCode}.", "QUOTE", booking.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToQuote(booking: Booking, quote: RepairQuote, approve: Boolean): Result<Unit> {
        val path = "repair_quotes/${quote.id}"
        return try {
            val uid = requireUserId()
            require(quote.parsedStatus == QuoteStatus.PENDING) {
                "This quote has already been ${quote.parsedStatus.label.lowercase()}."
            }
            val newQuoteStatus = if (approve) QuoteStatus.APPROVED else QuoteStatus.REJECTED
            val newBookingStatus = if (approve) BookingStatus.CUSTOMER_APPROVED else BookingStatus.REJECTED
            val batch = db.batch()
            batch.update(
                db.collection("repair_quotes").document(quote.id),
                mapOf("status" to newQuoteStatus.name, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                db.collection("bookings").document(booking.id),
                mapOf("status" to newBookingStatus.name, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            catalogRepository.writeAuditLog(uid, UserRole.CUSTOMER.name, if (approve) "QUOTE_APPROVED" else "QUOTE_REJECTED", "RepairQuote", quote.id, quote.status, newQuoteStatus.name, "Customer ${newQuoteStatus.name.lowercase()} quote for ${booking.bookingCode}")
            if (booking.assignedTechnicianId.isNotBlank()) {
                catalogRepository.sendNotification(booking.assignedTechnicianId, "Quote ${newQuoteStatus.label}", "Customer ${newQuoteStatus.name.lowercase()} your quote on ${booking.bookingCode}.", "QUOTE", booking.id)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observePaymentsForCustomer(uid: String): Flow<List<PaymentRecord>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("payments").whereEqualTo("customerId", uid).snapshots()
                .map { it.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenError("payments", uid)
        )
    }

    fun observePaymentsForTech(uid: String): Flow<List<PaymentRecord>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("payments").whereEqualTo("technicianId", uid).snapshots()
                .map { it.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenError("payments", uid)
        )
    }

    fun observeAllPayments(uid: String): Flow<List<PaymentRecord>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("payments").snapshots()
                .map { it.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleListenError("payments", uid)
        )
    }

    suspend fun logPaymentReference(
        booking: Booking,
        amount: Double,
        mode: PaymentMode,
        referenceCode: String,
    ): Result<Unit> {
        val path = "payments/${booking.id}"
        return try {
            val uid = requireUserId()
            require(booking.parsedStatus in setOf(BookingStatus.COMPLETED, BookingStatus.REVIEWED)) {
                "Payments can only be logged after the service is completed."
            }
            require(amount.isFinite() && amount > 0.0) { "Payment amount must be greater than ₹0." }
            val cleanRef = if (mode == PaymentMode.UPI_REF) {
                Validators.normalizeUpiRef(referenceCode).also {
                    require(it.length in 4..64) { "Enter a valid UPI UTR / reference ID (4–64 letters/digits)." }
                }
            } else {
                referenceCode.trim().take(80)
            }
            val ref = db.collection("payments").document(booking.id)
            val snap = ref.get().await()
            val batch = db.batch()
            if (snap.exists()) {
                val currentStatus = snap.getString("status") ?: PaymentStatus.PENDING.name
                require(currentStatus == PaymentStatus.PENDING.name) {
                    "Verified or refunded payments cannot be edited."
                }
                require(snap.getBoolean("techCashConfirmed") != true) {
                    "Cash payment has already been confirmed by the technician."
                }
                val existingRef = snap.getString("referenceCode").orEmpty()
                val updates = mutableMapOf<String, Any>(
                    "mode" to mode.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (cleanRef.isNotEmpty()) updates["referenceCode"] = cleanRef
                batch.update(ref, updates)
                if (mode == PaymentMode.UPI_REF && cleanRef != existingRef) {
                    batch.set(
                        db.collection("upi_references").document(cleanRef),
                        mapOf(
                            "bookingId" to booking.id,
                            "claimedBy" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            } else {
                val payload = mutableMapOf<String, Any>(
                    "bookingId" to booking.id,
                    "customerId" to uid,
                    "amount" to amount,
                    "commissionAmount" to 0.0,
                    "mode" to mode.name,
                    "status" to PaymentStatus.PENDING.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (booking.assignedTechnicianId.isNotBlank()) payload["technicianId"] = booking.assignedTechnicianId
                if (cleanRef.isNotEmpty()) payload["referenceCode"] = cleanRef
                batch.set(ref, payload)
                if (mode == PaymentMode.UPI_REF) {
                    batch.set(
                        db.collection("upi_references").document(cleanRef),
                        mapOf(
                            "bookingId" to booking.id,
                            "claimedBy" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun confirmCashReceived(payment: PaymentRecord): Result<Unit> {
        val path = "payments/${payment.bookingId}"
        return try {
            requireUserId()
            require(payment.parsedMode == PaymentMode.CASH && payment.parsedStatus == PaymentStatus.PENDING) {
                "Only pending cash payments can be confirmed by the technician."
            }
            db.collection("payments").document(payment.bookingId).update(
                mapOf(
                    "techCashConfirmed" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePaymentStatusAsAdmin(
        payment: PaymentRecord,
        newStatus: PaymentStatus,
        commissionPercent: Double = 15.0,
    ): Result<Unit> {
        val path = "payments/${payment.bookingId}"
        return try {
            val adminUid = requireUserId()
            val batch = db.batch()
            val paymentUpdates = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (newStatus == PaymentStatus.VERIFIED && payment.technicianId.isNotBlank()) {
                val safePct = if (commissionPercent.isFinite()) commissionPercent.coerceIn(0.0, 50.0) else 15.0
                val computed = ((payment.amount * safePct / 100.0) * 100.0).roundToInt() / 100.0
                paymentUpdates["commissionAmount"] = computed.coerceIn(0.0, payment.amount)
            }
            batch.update(db.collection("payments").document(payment.bookingId), paymentUpdates)
            batch.update(
                db.collection("bookings").document(payment.bookingId),
                mapOf("paymentStatus" to newStatus.name, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            catalogRepository.writeAuditLog(adminUid, UserRole.ADMIN.name, "PAYMENT_STATUS", "Payment", payment.bookingId, payment.status, newStatus.name, "Payment marked ${newStatus.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReview(booking: Booking, rating: Int, comment: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val reviewId = "${booking.id}_$uid"
        val path = "reviews/$reviewId"
        return try {
            val err = Validators.validateReview(rating, comment)
            require(err == null) { err ?: "Invalid review." }
            require(booking.assignedTechnicianId.isNotBlank()) { "No technician assigned to review." }
            val batch = db.batch()
            batch.set(
                db.collection("reviews").document(reviewId),
                mapOf(
                    "bookingId" to booking.id,
                    "customerId" to uid,
                    "technicianId" to booking.assignedTechnicianId,
                    "rating" to rating,
                    "comment" to comment.trim(),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            if (booking.parsedStatus == BookingStatus.COMPLETED) {
                batch.update(
                    db.collection("bookings").document(booking.id),
                    mapOf("status" to BookingStatus.REVIEWED.name, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            catalogRepository.writeAuditLog(uid, UserRole.CUSTOMER.name, "REVIEW_SUBMITTED", "Review", reviewId, "", "$rating/5", "Rated ${booking.bookingCode} $rating stars")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeCustomerComplaints(uid: String): Flow<List<Complaint>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("complaints").whereEqualTo("customerId", uid).snapshots()
                .map { snap ->
                    snap.toObjects(Complaint::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleListenError("complaints", uid)
        )
    }

    fun observeAllComplaints(uid: String): Flow<List<Complaint>> = flow {
        if (uid.isBlank()) return@flow
        emitAll(
            db.collection("complaints").snapshots()
                .map { snap ->
                    snap.toObjects(Complaint::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleListenError("complaints", uid)
        )
    }

    suspend fun submitComplaint(booking: Booking, category: String, description: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Please sign in with Google to continue."))
        val complaintId = "${booking.id}_$uid"
        val path = "complaints/$complaintId"
        return try {
            val err = Validators.validateComplaint(category, description)
            require(err == null) { err ?: "Invalid complaint." }
            val ref = db.collection("complaints").document(complaintId)
            val existing = ref.get().await()
            if (existing.exists()) {
                return Result.failure(IllegalStateException("A complaint is already open for this booking."))
            }
            val payload = mutableMapOf<String, Any>(
                "bookingId" to booking.id,
                "customerId" to uid,
                "category" to category.trim(),
                "description" to description.trim(),
                "status" to ComplaintStatus.OPEN.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (booking.assignedTechnicianId.isNotBlank()) payload["technicianId"] = booking.assignedTechnicianId
            ref.set(payload).await()
            catalogRepository.writeAuditLog(uid, UserRole.CUSTOMER.name, "COMPLAINT_FILED", "Complaint", complaintId, "", ComplaintStatus.OPEN.name, "Complaint filed for ${booking.bookingCode}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveComplaint(complaint: Complaint, newStatus: ComplaintStatus, resolutionNotes: String): Result<Unit> {
        val path = "complaints/${complaint.id}"
        return try {
            val adminUid = requireUserId()
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (resolutionNotes.trim().isNotEmpty()) updates["resolutionNotes"] = resolutionNotes.trim().take(1000)
            db.collection("complaints").document(complaint.id).update(updates).await()
            catalogRepository.writeAuditLog(adminUid, UserRole.ADMIN.name, "COMPLAINT_UPDATED", "Complaint", complaint.id, complaint.status, newStatus.name, "Complaint moved to ${newStatus.name}")
            catalogRepository.sendNotification(complaint.customerId, "Complaint ${newStatus.label}", resolutionNotes.ifBlank { "Your complaint status was updated to ${newStatus.label}." }, "COMPLAINT", complaint.bookingId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
