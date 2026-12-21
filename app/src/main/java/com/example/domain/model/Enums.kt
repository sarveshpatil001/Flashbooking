package com.example.domain.model

enum class UserRole(val label: String) {
    CUSTOMER("Customer"),
    TECHNICIAN("Technician"),
    ADMIN("Administrator");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: CUSTOMER
    }
}

enum class BookingStatus(val label: String, val isTerminal: Boolean = false) {
    REQUESTED("Requested"),
    ASSIGNED("Assigned"),
    INSPECTION("Inspection"),
    QUOTE_SUBMITTED("Quote Submitted"),
    CUSTOMER_APPROVED("Quote Approved"),
    SCHEDULED("Scheduled"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
    REVIEWED("Reviewed", isTerminal = true),
    CANCELLED("Cancelled", isTerminal = true),
    REJECTED("Quote Rejected"),
    REASSIGNMENT_REQUIRED("Reassign Needed"),
    DISPUTED("Disputed"),
    REFUND_PENDING("Refund Pending"),
    REFUNDED("Refunded", isTerminal = true);

    val isActive: Boolean
        get() = !isTerminal && this != COMPLETED

    companion object {
        fun fromRaw(raw: String?): BookingStatus =
            entries.firstOrNull { it.name == raw } ?: REQUESTED
    }
}

enum class PaymentStatus(val label: String) {
    PENDING("Pending"),
    VERIFIED("Verified"),
    REFUND_PENDING("Refund Pending"),
    REFUNDED("Refunded");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PaymentMode(val label: String) {
    CASH("Cash on Completion"),
    UPI_REF("UPI Reference");

    companion object {
        fun fromRaw(raw: String?): PaymentMode =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class SeverityLevel(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    CRITICAL("Critical");

    companion object {
        fun fromRaw(raw: String?): SeverityLevel =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class QuoteStatus(val label: String) {
    PENDING("Pending Approval"),
    APPROVED("Approved"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String?): QuoteStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class CampaignStatus(val label: String) {
    OPEN("Open"),
    LOCKED("Locked"),
    COMPLETED("Completed");

    companion object {
        fun fromRaw(raw: String?): CampaignStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class ComplaintStatus(val label: String) {
    OPEN("Open"),
    UNDER_REVIEW("Under Review"),
    RESOLVED("Resolved");

    companion object {
        fun fromRaw(raw: String?): ComplaintStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class MembershipStatus(val label: String) {
    PENDING("Pending"),
    VERIFIED("Verified");

    companion object {
        fun fromRaw(raw: String?): MembershipStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}
