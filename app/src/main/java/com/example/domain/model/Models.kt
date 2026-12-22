package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phone: String = "",
    val role: String = UserRole.CUSTOMER.name,
    val activeSocietyId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedRole: UserRole get() = UserRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class Society(
    @DocumentId val id: String = "",
    val name: String = "",
    val area: String = "",
    val city: String = "Nanded",
    val state: String = "Maharashtra",
    val pincode: String = "431601",
    val totalFlats: Int = 0,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SocietyMembership(
    @DocumentId val id: String = "",
    val userId: String = "",
    val societyId: String = "",
    val wing: String = "",
    val flatNumber: String = "",
    val status: String = MembershipStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedStatus: MembershipStatus get() = MembershipStatus.fromRaw(status)
    val formattedFlat: String get() = "${wing.trim()}-${flatNumber.trim()}"
}

@Keep
@IgnoreExtraProperties
data class TechnicianProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val phone: String = "",
    val specializations: List<String> = emptyList(),
    val experienceYears: Int = 0,
    val verified: Boolean = false,
    val available: Boolean = true,
    val ratingAvg: Double = 0.0,
    val completedJobs: Int = 0,
    val commissionPercent: Double = 15.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ServiceCategory(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val iconKey: String = "ac",
    val baseInspectionFee: Double = 0.0,
    val active: Boolean = true,
    val sortOrder: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ServicePackage(
    @DocumentId val id: String = "",
    val categoryId: String = "",
    val title: String = "",
    val description: String = "",
    val basePrice: Double = 0.0,
    val requiresQuoteApproval: Boolean = true,
    val estimatedMinutes: Int = 60,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Booking(
    @DocumentId val id: String = "",
    val bookingCode: String = "",
    val customerId: String = "",
    val societyId: String = "",
    val flatNumber: String = "",
    val customerPhone: String = "",
    val categoryId: String = "",
    val packageId: String = "",
    val assignedTechnicianId: String = "",
    val technicianName: String = "",
    val technicianPhone: String = "",
    val campaignId: String = "",
    val status: String = BookingStatus.REQUESTED.name,
    val preferredSlot: String = "",
    val issueSummary: String = "",
    val quotedAmount: Double? = null,
    val discountPercent: Double = 0.0,
    val requiresQuoteApproval: Boolean = true,
    val paymentStatus: String = PaymentStatus.PENDING.name,
    val completionNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedStatus: BookingStatus get() = BookingStatus.fromRaw(status)
    val parsedPaymentStatus: PaymentStatus get() = PaymentStatus.fromRaw(paymentStatus)
}

@Keep
@IgnoreExtraProperties
data class BookingAssignment(
    @DocumentId val id: String = "",
    val bookingId: String = "",
    val technicianId: String = "",
    val assignedByUid: String = "",
    val active: Boolean = true,
    val notes: String = "",
    @ServerTimestamp val assignedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class InspectionReport(
    @DocumentId val id: String = "",
    val bookingId: String = "",
    val technicianId: String = "",
    val customerId: String = "",
    val diagnosis: String = "",
    val severity: String = SeverityLevel.MEDIUM.name,
    val findings: List<String> = emptyList(),
    val recommendedAction: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedSeverity: SeverityLevel get() = SeverityLevel.fromRaw(severity)
}

@Keep
@IgnoreExtraProperties
data class RepairQuote(
    @DocumentId val id: String = "",
    val bookingId: String = "",
    val technicianId: String = "",
    val customerId: String = "",
    val lineItems: List<String> = emptyList(),
    val subtotal: Double = 0.0,
    val discountAmount: Double = 0.0,
    val finalTotal: Double = 0.0,
    val status: String = QuoteStatus.PENDING.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedStatus: QuoteStatus get() = QuoteStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class GroupBookingCampaign(
    @DocumentId val id: String = "",
    val societyId: String = "",
    val categoryId: String = "",
    val packageId: String = "",
    val title: String = "",
    val description: String = "",
    val minParticipants: Int = 5,
    val targetParticipants: Int = 10,
    val discountPercent: Double = 15.0,
    val participantCount: Int = 0,
    val deadlineLabel: String = "",
    val status: String = CampaignStatus.OPEN.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedStatus: CampaignStatus get() = CampaignStatus.fromRaw(status)
    val unlocked: Boolean get() = participantCount >= minParticipants
}

@Keep
@IgnoreExtraProperties
data class GroupBookingParticipant(
    @DocumentId val id: String = "",
    val campaignId: String = "",
    val userId: String = "",
    val societyId: String = "",
    val flatNumber: String = "",
    val bookingId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val bookingId: String = "",
    val customerId: String = "",
    val technicianId: String = "",
    val amount: Double = 0.0,
    val commissionAmount: Double = 0.0,
    val mode: String = PaymentMode.CASH.name,
    val referenceCode: String = "",
    val status: String = PaymentStatus.PENDING.name,
    val techCashConfirmed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedMode: PaymentMode get() = PaymentMode.fromRaw(mode)
    val parsedStatus: PaymentStatus get() = PaymentStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class Review(
    @DocumentId val id: String = "",
    val bookingId: String = "",
    val customerId: String = "",
    val technicianId: String = "",
    val rating: Int = 5,
    val comment: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Complaint(
    @DocumentId val id: String = "",
    val bookingId: String = "",
    val customerId: String = "",
    val technicianId: String = "",
    val category: String = "",
    val description: String = "",
    val status: String = ComplaintStatus.OPEN.name,
    val resolutionNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedStatus: ComplaintStatus get() = ComplaintStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val title: String = "",
    val message: String = "",
    val type: String = "BOOKING",
    val bookingId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorRole: String = UserRole.CUSTOMER.name,
    val action: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val previousState: String = "",
    val newState: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)
