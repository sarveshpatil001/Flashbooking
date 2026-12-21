package com.example.domain.logic

import kotlin.math.roundToInt

data class QuoteLineDraft(
    val id: Int,
    val label: String,
    val amountText: String,
) {
    val parsedAmount: Double
        get() = amountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

    fun toDisplayLine(): String {
        val clean = label.trim()
        val rounded = parsedAmount.roundToInt()
        return "$clean - ₹$rounded"
    }
}

object QuoteDraftHelper {
    fun validItems(items: List<QuoteLineDraft>): List<QuoteLineDraft> =
        items.filter { it.label.trim().isNotEmpty() && it.parsedAmount > 0.0 && it.parsedAmount.isFinite() }

    fun totalSubtotal(items: List<QuoteLineDraft>): Double =
        validItems(items).sumOf { it.parsedAmount }

    fun hasIncompleteRows(items: List<QuoteLineDraft>): Boolean =
        items.any {
            val hasLabel = it.label.trim().isNotEmpty()
            val hasAmount = it.amountText.trim().isNotEmpty()
            (hasLabel && it.parsedAmount <= 0.0) || (!hasLabel && hasAmount)
        }

    fun sanitizeAmountInput(raw: String): String {
        val sb = StringBuilder()
        var seenDot = false
        var decimals = 0
        for (ch in raw) {
            when {
                ch.isDigit() -> {
                    if (!seenDot || decimals < 2) {
                        sb.append(ch)
                        if (seenDot) decimals++
                    }
                }
                ch == '.' && !seenDot -> {
                    seenDot = true
                    sb.append(if (sb.isEmpty()) "0." else ".")
                }
            }
        }
        return sb.toString()
    }

    fun toFirestoreLineItems(items: List<QuoteLineDraft>): List<String> =
        validItems(items).map { it.toDisplayLine() }

    fun technicianNetEarnings(grossAmount: Double, commissionPercent: Double): Double {
        if (!grossAmount.isFinite() || grossAmount <= 0.0) return 0.0
        val safeCommission = if (commissionPercent.isFinite()) commissionPercent.coerceIn(0.0, 50.0) else 0.0
        return ((grossAmount * (100.0 - safeCommission) / 100.0) * 100.0).roundToInt() / 100.0
    }

    fun buildCampaignShareMessage(
        title: String,
        societyName: String,
        discountPercent: Int,
        participantCount: Int,
        targetParticipants: Int,
        deadlineLabel: String,
    ): String = buildString {
        appendLine("Flashbook Group Service Drive — $societyName")
        appendLine(title)
        appendLine("• Discount: $discountPercent% off once target group joins")
        appendLine("• Progress: $participantCount/$targetParticipants flats joined")
        appendLine("• Deadline: $deadlineLabel")
        append("Open Flashbook and join with your flat number to unlock the group rate!")
    }
}
