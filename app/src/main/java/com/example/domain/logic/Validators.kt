package com.example.domain.logic

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt
import kotlin.random.Random

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

object Validators {

    fun validateSociety(
        name: String,
        area: String,
        pincode: String,
        totalFlatsText: String,
    ): String? {
        val flats = totalFlatsText.toIntOrNull()
        return when {
            name.trim().length < 2 || name.trim().length > 120 -> "Society name must be 2–120 characters."
            area.trim().length < 2 || area.trim().length > 100 -> "Area/locality must be 2–100 characters."
            !pincode.trim().matches(Regex("^\\d{6}$")) -> "Enter a valid 6-digit Indian pincode."
            flats == null || flats < 1 || flats > 5000 -> "Total flats must be between 1 and 5,000."
            else -> null
        }
    }

    fun validateMembership(wing: String, flatNumber: String): String? = when {
        wing.trim().isEmpty() || wing.trim().length > 20 -> "Enter your wing or building name."
        flatNumber.trim().isEmpty() || flatNumber.trim().length > 20 -> "Enter your flat number."
        else -> null
    }

    fun isValidPhone(phone: String): Boolean =
        phone.trim().matches(Regex("^\\+?[0-9][0-9\\- ]{8,13}[0-9]$"))

    fun normalizeUpiRef(raw: String): String =
        raw.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "").take(64)

    fun validateBookingInput(
        societyId: String,
        flatNumber: String,
        preferredSlot: String,
        issueSummary: String,
    ): String? = when {
        societyId.isBlank() -> "Select your residential society first."
        flatNumber.trim().isEmpty() || flatNumber.trim().length > 30 -> "Enter a valid flat number."
        preferredSlot.trim().length < 3 -> "Choose a preferred date and time slot."
        issueSummary.trim().length < 5 || issueSummary.trim().length > 1000 ->
            "Describe the issue in at least 5 characters."
        else -> null
    }

    fun validateInspectionReport(
        diagnosis: String,
        recommendedAction: String,
    ): String? = when {
        diagnosis.trim().length < 5 || diagnosis.trim().length > 1000 ->
            "Diagnosis must be at least 5 characters."
        recommendedAction.trim().length < 5 || recommendedAction.trim().length > 1000 ->
            "Recommended action must be at least 5 characters."
        else -> null
    }

    fun validateQuote(
        lineItems: List<String>,
        subtotal: Double,
        discountPercent: Double,
    ): String? = when {
        lineItems.isEmpty() -> "Add at least one labor or parts line item."
        lineItems.size > 20 -> "Maximum 20 line items allowed per quote."
        !subtotal.isFinite() || subtotal <= 0.0 || subtotal > 1_000_000.0 -> "Quote subtotal must be greater than ₹0."
        !discountPercent.isFinite() || discountPercent < 0.0 || discountPercent > 60.0 -> "Discount must be between 0% and 60%."
        else -> null
    }

    fun validateComplaint(category: String, description: String): String? = when {
        category.trim().length < 2 -> "Select a complaint category."
        description.trim().length < 5 || description.trim().length > 1000 ->
            "Describe the issue in 5–1,000 characters."
        else -> null
    }

    fun validateReview(rating: Int, comment: String): String? = when {
        rating !in 1..5 -> "Rating must be between 1 and 5 stars."
        comment.trim().length < 3 || comment.trim().length > 600 ->
            "Write a brief review (3–600 characters)."
        else -> null
    }

    fun validateServiceCategory(name: String, description: String, feeText: String): String? {
        val fee = feeText.toDoubleOrNull()
        return when {
            name.trim().length < 2 -> "Category name is required."
            description.trim().length < 4 -> "Description must be at least 4 characters."
            fee == null || !fee.isFinite() || fee < 0.0 || fee > 100_000.0 -> "Enter a valid inspection fee (₹)."
            else -> null
        }
    }

    fun validateCampaign(
        title: String,
        description: String,
        minText: String,
        targetText: String,
        discountText: String,
    ): String? {
        val min = minText.toIntOrNull()
        val target = targetText.toIntOrNull()
        val discount = discountText.toDoubleOrNull()
        return when {
            title.trim().length < 3 -> "Campaign title must be at least 3 characters."
            description.trim().length < 5 -> "Description must be at least 5 characters."
            min == null || min < 2 || min > 500 -> "Minimum flats must be between 2 and 500."
            target == null || target < min || target > 1000 -> "Target flats must be between minimum and 1,000."
            discount == null || !discount.isFinite() || discount < 1.0 || discount > 60.0 -> "Discount must be 1–60%."
            else -> null
        }
    }

    fun validateServicePackage(
        title: String,
        description: String,
        basePriceText: String,
        minutesText: String,
    ): String? {
        val price = basePriceText.toDoubleOrNull()
        val minutes = minutesText.toIntOrNull()
        return when {
            title.trim().length !in 2..100 -> "Package title must be 2–100 characters."
            description.trim().length !in 4..500 -> "Description must be 4–500 characters."
            price == null || !price.isFinite() || price < 0.0 || price > 500_000.0 -> "Enter a valid base price (₹0–₹5,00,000)."
            minutes == null || minutes !in 15..1440 -> "Duration must be between 15 and 1,440 minutes."
            else -> null
        }
    }

    fun validateTechnicianEdit(
        displayName: String,
        specializations: List<String>,
        experienceText: String,
        commissionText: String,
        phone: String = "",
    ): String? {
        val exp = experienceText.toIntOrNull()
        val comm = commissionText.toDoubleOrNull()
        return when {
            displayName.trim().length !in 2..80 -> "Technician name must be 2–80 characters."
            phone.trim().isNotEmpty() && !isValidPhone(phone) -> "Enter a valid 10–15 digit phone number."
            specializations.isEmpty() || specializations.size > 5 -> "Select 1 to 5 specializations."
            exp == null || exp !in 0..60 -> "Experience must be between 0 and 60 years."
            comm == null || !comm.isFinite() || comm < 0.0 || comm > 50.0 -> "Commission must be between 0% and 50%."
            else -> null
        }
    }

    fun validateProfileEdit(displayName: String, phone: String): String? = when {
        displayName.trim().length !in 2..80 -> "Name must be 2–80 characters."
        phone.trim().isNotEmpty() && !isValidPhone(phone) -> "Enter a valid 10–15 digit phone number."
        phone.trim().length > 20 -> "Phone number must be 20 characters or fewer."
        else -> null
    }

    fun generateBookingCode(): String {
        val year = Calendar.getInstance().get(Calendar.YEAR)
        val num = Random.nextInt(100000, 1000000)
        return "FB-$year-$num"
    }
}

object GroupDiscountCalculator {
    data class QuoteTotals(
        val subtotal: Double,
        val discountAmount: Double,
        val finalTotal: Double,
    )

    fun compute(subtotal: Double, discountPercent: Double): QuoteTotals {
        val safeSubtotal = if (subtotal.isFinite() && subtotal > 0.0) subtotal else 0.0
        val clampedDiscount = if (discountPercent.isFinite()) discountPercent.coerceIn(0.0, 60.0) else 0.0
        val discountAmt = ((safeSubtotal * clampedDiscount / 100.0) * 100.0).roundToInt() / 100.0
        val finalAmt = ((safeSubtotal - discountAmt).coerceAtLeast(0.0) * 100.0).roundToInt() / 100.0
        return QuoteTotals(safeSubtotal, discountAmt, finalAmt)
    }

    fun progressFraction(participantCount: Int, targetParticipants: Int): Float {
        if (targetParticipants <= 0) return 0f
        return (participantCount.toFloat() / targetParticipants.toFloat()).coerceIn(0f, 1f)
    }

    fun effectiveDiscountPercent(
        participantCount: Int,
        minParticipants: Int,
        campaignDiscountPercent: Double,
    ): Double = if (participantCount >= minParticipants && campaignDiscountPercent.isFinite()) campaignDiscountPercent else 0.0

    fun formatInr(amount: Double): String {
        if (!amount.isFinite()) return "₹0"
        val rounded = amount.roundToInt()
        return "₹$rounded"
    }
}

object SlotFormatter {
    val TIME_WINDOWS: List<String> = listOf(
        "8 AM – 10 AM",
        "10 AM – 12 PM",
        "12 PM – 2 PM",
        "2 PM – 5 PM",
        "5 PM – 8 PM",
    )

    private fun utcMidnightForLocalDay(nowMillis: Long, dayOffset: Int): Long {
        val local = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, dayOffset)
        }
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
        }
        return utc.timeInMillis
    }

    fun todayUtcStartMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        utcMidnightForLocalDay(nowMillis, 0)

    fun tomorrowUtcMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        utcMidnightForLocalDay(nowMillis, 1)

    fun formatDate(utcDateMillis: Long): String {
        val sdf = SimpleDateFormat("EEE, dd MMM", Locale.ENGLISH).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(utcDateMillis))
    }

    fun formatSlot(utcDateMillis: Long, window: String): String =
        "${formatDate(utcDateMillis)} • ${window.trim()}"
}

const val OFFLINE_QUEUED_MESSAGE = "Saved on device — will sync when online. Avoid submitting again."
const val OFFLINE_MUTATION_TIMEOUT_MS = 10_000L

sealed interface MutationOutcome {
    data class Success(val message: String) : MutationOutcome
    data class QueuedOffline(val message: String) : MutationOutcome
    data class Failure(val error: Throwable) : MutationOutcome
}

suspend fun <T> runWithOfflineTimeout(
    timeoutMs: Long = OFFLINE_MUTATION_TIMEOUT_MS,
    successMessage: String,
    queuedMessage: String = OFFLINE_QUEUED_MESSAGE,
    block: suspend () -> Result<T>,
): MutationOutcome {
    val result = kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
        block()
    } ?: return MutationOutcome.QueuedOffline(queuedMessage)
    return result.fold(
        onSuccess = { MutationOutcome.Success(successMessage) },
        onFailure = { MutationOutcome.Failure(it) },
    )
}
