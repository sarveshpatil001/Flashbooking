package com.example.domain.logic

import com.example.domain.model.BookingStatus
import com.example.domain.model.UserRole

/**
 * Pure domain state machine mirroring the exact transition guards in firestore.rules.
 */
object BookingStateMachine {

    fun isValidTransition(
        from: BookingStatus,
        to: BookingStatus,
        requiresQuoteApproval: Boolean,
    ): Boolean {
        return when (from) {
            BookingStatus.REQUESTED -> to in setOf(
                BookingStatus.ASSIGNED,
                BookingStatus.CANCELLED,
            )
            BookingStatus.ASSIGNED -> to in buildSet {
                add(BookingStatus.INSPECTION)
                add(BookingStatus.REASSIGNMENT_REQUIRED)
                add(BookingStatus.CANCELLED)
                if (!requiresQuoteApproval) add(BookingStatus.SCHEDULED)
            }
            BookingStatus.REASSIGNMENT_REQUIRED -> to in setOf(
                BookingStatus.ASSIGNED,
                BookingStatus.CANCELLED,
            )
            BookingStatus.INSPECTION -> to in buildSet {
                add(BookingStatus.QUOTE_SUBMITTED)
                add(BookingStatus.CANCELLED)
                if (!requiresQuoteApproval) add(BookingStatus.SCHEDULED)
            }
            BookingStatus.QUOTE_SUBMITTED -> to in setOf(
                BookingStatus.CUSTOMER_APPROVED,
                BookingStatus.REJECTED,
                BookingStatus.CANCELLED,
            )
            BookingStatus.REJECTED -> to in setOf(
                BookingStatus.CANCELLED,
                BookingStatus.REASSIGNMENT_REQUIRED,
            )
            BookingStatus.CUSTOMER_APPROVED -> to in setOf(
                BookingStatus.SCHEDULED,
                BookingStatus.CANCELLED,
            )
            BookingStatus.SCHEDULED -> to in setOf(
                BookingStatus.IN_PROGRESS,
                BookingStatus.REASSIGNMENT_REQUIRED,
                BookingStatus.CANCELLED,
            )
            BookingStatus.IN_PROGRESS -> to in setOf(
                BookingStatus.COMPLETED,
                BookingStatus.DISPUTED,
            )
            BookingStatus.COMPLETED -> to in setOf(
                BookingStatus.REVIEWED,
                BookingStatus.DISPUTED,
            )
            BookingStatus.DISPUTED -> to in setOf(
                BookingStatus.REFUND_PENDING,
                BookingStatus.COMPLETED,
                BookingStatus.REASSIGNMENT_REQUIRED,
            )
            BookingStatus.REFUND_PENDING -> to == BookingStatus.REFUNDED
            BookingStatus.REVIEWED,
            BookingStatus.CANCELLED,
            BookingStatus.REFUNDED,
            -> false
        }
    }

    fun canRolePerform(
        role: UserRole,
        from: BookingStatus,
        to: BookingStatus,
        requiresQuoteApproval: Boolean,
    ): Boolean {
        if (!isValidTransition(from, to, requiresQuoteApproval)) return false
        return when (role) {
            UserRole.ADMIN -> true
            UserRole.CUSTOMER -> when (to) {
                BookingStatus.CANCELLED -> from in setOf(
                    BookingStatus.REQUESTED,
                    BookingStatus.ASSIGNED,
                    BookingStatus.INSPECTION,
                    BookingStatus.QUOTE_SUBMITTED,
                    BookingStatus.REJECTED,
                    BookingStatus.CUSTOMER_APPROVED,
                    BookingStatus.SCHEDULED,
                )
                BookingStatus.CUSTOMER_APPROVED,
                BookingStatus.REJECTED,
                -> from == BookingStatus.QUOTE_SUBMITTED
                BookingStatus.REVIEWED -> from == BookingStatus.COMPLETED
                BookingStatus.DISPUTED -> from in setOf(
                    BookingStatus.IN_PROGRESS,
                    BookingStatus.COMPLETED,
                )
                else -> false
            }
            UserRole.TECHNICIAN -> to in setOf(
                BookingStatus.INSPECTION,
                BookingStatus.QUOTE_SUBMITTED,
                BookingStatus.SCHEDULED,
                BookingStatus.IN_PROGRESS,
                BookingStatus.COMPLETED,
                BookingStatus.REASSIGNMENT_REQUIRED,
            )
        }
    }

    fun allowedNextStates(
        role: UserRole,
        from: BookingStatus,
        requiresQuoteApproval: Boolean,
    ): List<BookingStatus> =
        BookingStatus.entries.filter { to ->
            canRolePerform(role, from, to, requiresQuoteApproval)
        }
}
