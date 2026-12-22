package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.logic.BookingStateMachine
import com.example.domain.logic.GroupDiscountCalculator
import com.example.domain.logic.Validators
import com.example.domain.model.Booking
import com.example.domain.model.BookingStatus
import com.example.domain.model.InspectionReport
import com.example.domain.model.PaymentMode
import com.example.domain.model.PaymentRecord
import com.example.domain.model.PaymentStatus
import com.example.domain.model.QuoteStatus
import com.example.domain.model.RepairQuote
import com.example.domain.model.UserRole
import com.example.ui.components.BookingLifecycleTimeline
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PaymentStatusPill
import com.example.ui.components.StatusPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingDetailScreen(
    booking: Booking,
    role: UserRole,
    societyName: String,
    categoryName: String,
    packageName: String,
    report: InspectionReport?,
    quote: RepairQuote?,
    payment: PaymentRecord?,
    busy: Boolean,
    onBack: () -> Unit,
    onApproveQuote: (Boolean) -> Unit,
    onTransition: (BookingStatus, String?) -> Unit,
    onLogPayment: (PaymentMode, String, Double) -> Unit,
    onSubmitReview: (Int, String) -> Unit,
    onSubmitComplaint: (String, String) -> Unit,
    packageBasePrice: Double = 0.0,
    onConfirmCashReceived: () -> Unit = {},
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var showComplaintForm by remember { mutableStateOf(false) }
    var complaintCategory by remember { mutableStateOf("Work Quality") }
    var complaintDesc by remember { mutableStateOf("") }
    var complaintError by remember { mutableStateOf<String?>(null) }

    var showPaymentForm by remember { mutableStateOf(false) }
    var payMode by remember { mutableStateOf(PaymentMode.CASH) }
    var payRef by remember { mutableStateOf("") }
    var payError by remember { mutableStateOf<String?>(null) }

    var rating by remember { mutableIntStateOf(5) }
    var reviewText by remember { mutableStateOf("") }
    var reviewError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(booking.bookingCode, style = MaterialTheme.typography.titleMedium)
                        Text(categoryName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("booking_detail_back")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = MaterialTheme.shapes.large,
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusPill(booking.parsedStatus)
                        PaymentStatusPill(booking.parsedPaymentStatus)
                    }
                    Text(packageName, style = MaterialTheme.typography.titleLarge)
                    Text("$societyName • Flat ${booking.flatNumber}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Slot: ${booking.preferredSlot}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (role != UserRole.CUSTOMER && booking.customerPhone.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${booking.customerPhone.trim()}"))
                                try {
                                    context.startActivity(dialIntent)
                                } catch (_: ActivityNotFoundException) {
                                }
                            },
                            modifier = Modifier.testTag("call_customer_button"),
                        ) {
                            Icon(Icons.Outlined.Call, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Call Customer (${booking.customerPhone.trim()})")
                        }
                    }
                    if (booking.technicianName.isNotBlank() || booking.technicianPhone.isNotBlank()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = if (booking.technicianName.isNotBlank()) "Assigned Technician: ${booking.technicianName}" else "Assigned Technician",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        if (booking.technicianPhone.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${booking.technicianPhone.trim()}"))
                                    try {
                                        context.startActivity(dialIntent)
                                    } catch (_: ActivityNotFoundException) {
                                    }
                                },
                                modifier = Modifier.testTag("call_technician_button"),
                            ) {
                                Icon(Icons.Outlined.Call, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Call Technician (${booking.technicianPhone.trim()})")
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Reported Issue", style = MaterialTheme.typography.labelLarge)
                    Text(booking.issueSummary, style = MaterialTheme.typography.bodyMedium)
                    if (booking.discountPercent > 0) {
                        Text(
                            "Society Group Discount Applied: ${booking.discountPercent.toInt()}% off",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    if (booking.completionNotes.isNotBlank()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text("Completion Notes", style = MaterialTheme.typography.labelLarge)
                        Text(booking.completionNotes, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            // Inspection report
            if (report != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Inspection Report", style = MaterialTheme.typography.titleMedium)
                            Text("Severity: ${report.parsedSeverity.label}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        }
                        Text(report.diagnosis, style = MaterialTheme.typography.bodyMedium)
                        if (report.findings.isNotEmpty()) {
                            Text("Key Findings:", style = MaterialTheme.typography.labelLarge)
                            report.findings.forEach { finding ->
                                Text("• $finding", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Text("Recommended: ${report.recommendedAction}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Repair quote approval
            if (quote != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        width = if (quote.parsedStatus == QuoteStatus.PENDING) 1.5.dp else 1.dp,
                        color = if (quote.parsedStatus == QuoteStatus.PENDING) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Repair Quote", style = MaterialTheme.typography.titleMedium)
                            Text(quote.parsedStatus.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        }
                        quote.lineItems.forEach { item ->
                            Text("• $item", style = MaterialTheme.typography.bodyMedium)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Subtotal", style = MaterialTheme.typography.bodySmall)
                            Text(GroupDiscountCalculator.formatInr(quote.subtotal), style = MaterialTheme.typography.labelSmall)
                        }
                        if (quote.discountAmount > 0) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Group Savings", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                                Text("-${GroupDiscountCalculator.formatInr(quote.discountAmount)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total Payable", style = MaterialTheme.typography.titleSmall)
                            Text(GroupDiscountCalculator.formatInr(quote.finalTotal), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        if (quote.notes.isNotBlank()) {
                            Text(quote.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (role == UserRole.CUSTOMER && quote.parsedStatus == QuoteStatus.PENDING && booking.parsedStatus == BookingStatus.QUOTE_SUBMITTED) {
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { onApproveQuote(false) },
                                    enabled = !busy,
                                    modifier = Modifier.weight(1f).testTag("reject_quote_button"),
                                ) { Text("Reject") }
                                Button(
                                    onClick = { onApproveQuote(true) },
                                    enabled = !busy,
                                    modifier = Modifier.weight(1f).testTag("approve_quote_button"),
                                ) { Text("Approve Quote") }
                            }
                        }
                    }
                }
            }

            // Lifecycle timeline
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = MaterialTheme.shapes.large,
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Service Lifecycle", style = MaterialTheme.typography.titleMedium)
                    BookingLifecycleTimeline(booking.parsedStatus, booking.requiresQuoteApproval)
                }
            }

            // Read-only payment ledger summary for Technician / Admin
            if (role != UserRole.CUSTOMER && payment != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Payment Entry", style = MaterialTheme.typography.titleMedium)
                            PaymentStatusPill(payment.parsedStatus)
                        }
                        Text(
                            "${GroupDiscountCalculator.formatInr(payment.amount)} • ${payment.parsedMode.label}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "Platform Commission: ${GroupDiscountCalculator.formatInr(payment.commissionAmount)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (payment.referenceCode.isNotBlank()) {
                            Text("Ref: ${payment.referenceCode}", style = MaterialTheme.typography.labelSmall)
                        }
                        if (payment.techCashConfirmed) {
                            Text(
                                "Cash receipt confirmed by technician",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.testTag("cash_confirmed_label"),
                            )
                        } else if (role == UserRole.TECHNICIAN && payment.parsedMode == PaymentMode.CASH && payment.parsedStatus == PaymentStatus.PENDING) {
                            Button(
                                onClick = onConfirmCashReceived,
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth().testTag("tech_confirm_cash_button"),
                            ) { Text("Confirm Cash Received") }
                        }
                    }
                }
            }

            // Technician action: Can't Attend (REASSIGNMENT_REQUIRED)
            if (role == UserRole.TECHNICIAN && BookingStateMachine.canRolePerform(
                    UserRole.TECHNICIAN, booking.parsedStatus, BookingStatus.REASSIGNMENT_REQUIRED, booking.requiresQuoteApproval
                )
            ) {
                OutlinedButton(
                    onClick = { onTransition(BookingStatus.REASSIGNMENT_REQUIRED, null) },
                    enabled = !busy,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().testTag("detail_tech_cant_attend"),
                ) { Text("Can't Attend (Request Reassign)") }
            }

            // Admin resolution controls so no booking gets stuck in DISPUTED, REFUND_PENDING, or REASSIGNMENT_REQUIRED
            if (role == UserRole.ADMIN && booking.parsedStatus in setOf(
                    BookingStatus.DISPUTED, BookingStatus.REFUND_PENDING, BookingStatus.REASSIGNMENT_REQUIRED
                )
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Admin Resolution Actions", style = MaterialTheme.typography.titleMedium)
                        when (booking.parsedStatus) {
                            BookingStatus.DISPUTED -> {
                                Button(
                                    onClick = { onTransition(BookingStatus.COMPLETED, null) },
                                    enabled = !busy,
                                    modifier = Modifier.fillMaxWidth().testTag("admin_resolve_completed"),
                                ) { Text("Mark Completed") }
                                OutlinedButton(
                                    onClick = { onTransition(BookingStatus.REASSIGNMENT_REQUIRED, null) },
                                    enabled = !busy,
                                    modifier = Modifier.fillMaxWidth().testTag("admin_resolve_reassign"),
                                ) { Text("Needs Reassignment") }
                                OutlinedButton(
                                    onClick = { onTransition(BookingStatus.REFUND_PENDING, null) },
                                    enabled = !busy,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier.fillMaxWidth().testTag("admin_resolve_refund_pending"),
                                ) { Text("Move to Refund Pending") }
                            }
                            BookingStatus.REFUND_PENDING -> {
                                Button(
                                    onClick = { onTransition(BookingStatus.REFUNDED, null) },
                                    enabled = !busy,
                                    modifier = Modifier.fillMaxWidth().testTag("admin_mark_refunded"),
                                ) { Text("Mark Refunded") }
                            }
                            BookingStatus.REASSIGNMENT_REQUIRED -> {
                                Text(
                                    "Use Dispatch tab to assign a verified technician, or cancel this booking below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedButton(
                                    onClick = { onTransition(BookingStatus.CANCELLED, null) },
                                    enabled = !busy,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier.fillMaxWidth().testTag("admin_cancel_reassign"),
                                ) { Text("Cancel Booking") }
                            }
                            else -> Unit
                        }
                    }
                }
            }

            // Customer Actions: Payment log, Review, Complaint, Cancel/Dispute
            if (role == UserRole.CUSTOMER) {
                val expectedPackagePayable = GroupDiscountCalculator.compute(packageBasePrice, booking.discountPercent).finalTotal
                val payableAmount = quote?.finalTotal ?: booking.quotedAmount ?: expectedPackagePayable
                val canEditPayment = payment == null || (payment.parsedStatus == PaymentStatus.PENDING && !payment.techCashConfirmed)
                if (booking.parsedStatus in setOf(BookingStatus.COMPLETED, BookingStatus.REVIEWED) && payableAmount > 0.0) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Pay After Service (${GroupDiscountCalculator.formatInr(payableAmount)})", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (payment != null) "Recorded: ${payment.parsedMode.label} ${if (payment.referenceCode.isNotBlank()) "(${payment.referenceCode})" else ""} • ${payment.parsedStatus.label}"
                                else "Log your cash or UPI reference after work completion. Admins verify payment.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (canEditPayment) {
                                OutlinedButton(
                                    onClick = { showPaymentForm = !showPaymentForm; payError = null },
                                    modifier = Modifier.testTag("toggle_payment_log"),
                                ) { Text(if (showPaymentForm) "Hide Payment Form" else "Log Cash / UPI Reference") }
                                AnimatedVisibility(visible = showPaymentForm) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(PaymentMode.entries) { mode ->
                                                FilterChip(
                                                    selected = payMode == mode,
                                                    onClick = { payMode = mode; payError = null },
                                                    label = { Text(mode.label) },
                                                )
                                            }
                                        }
                                        OutlinedTextField(
                                            value = payRef,
                                            onValueChange = { payRef = it; payError = null },
                                            label = { Text(if (payMode == PaymentMode.UPI_REF) "UPI UTR / Reference ID" else "Receipt note (optional)") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        if (payError != null) ErrorBanner(payError!!)
                                        Button(
                                            onClick = {
                                                if (payMode == PaymentMode.UPI_REF && payRef.trim().length < 4) {
                                                    payError = "Enter a valid UPI UTR / reference ID (at least 4 characters)."
                                                } else {
                                                    onLogPayment(payMode, payRef, payableAmount)
                                                    showPaymentForm = false
                                                }
                                            },
                                            enabled = !busy,
                                            modifier = Modifier.fillMaxWidth().testTag("submit_payment_ref"),
                                        ) { Text("Save Payment Entry") }
                                    }
                                }
                            }
                        }
                    }
                }

                if (booking.parsedStatus == BookingStatus.COMPLETED && booking.assignedTechnicianId.isNotBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Rate This Service", style = MaterialTheme.typography.titleMedium)
                            Row {
                                (1..5).forEach { star ->
                                    IconButton(onClick = { rating = star }) {
                                        Icon(
                                            imageVector = if (star <= rating) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                            contentDescription = "Rate $star stars",
                                            tint = if (star <= rating) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = reviewText,
                                onValueChange = { reviewText = it; reviewError = null },
                                label = { Text("Share feedback about the technician") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                            )
                            if (reviewError != null) ErrorBanner(reviewError!!)
                            Button(
                                onClick = {
                                    val err = Validators.validateReview(rating, reviewText)
                                    if (err != null) reviewError = err
                                    else onSubmitReview(rating, reviewText)
                                },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth().testTag("submit_review_button"),
                            ) { Text("Submit Review") }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    if (BookingStateMachine.canRolePerform(UserRole.CUSTOMER, booking.parsedStatus, BookingStatus.CANCELLED, booking.requiresQuoteApproval)) {
                        OutlinedButton(
                            onClick = { onTransition(BookingStatus.CANCELLED, null) },
                            enabled = !busy,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.weight(1f).testTag("cancel_booking_button"),
                        ) { Text("Cancel Booking") }
                    }
                    OutlinedButton(
                        onClick = { showComplaintForm = !showComplaintForm },
                        modifier = Modifier.weight(1f).testTag("raise_complaint_button"),
                    ) { Text("Raise Complaint") }
                }

                AnimatedVisibility(visible = showComplaintForm) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("File Quality Complaint", style = MaterialTheme.typography.titleMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(listOf("Work Quality", "Pricing", "Delay")) { cat ->
                                    FilterChip(
                                        selected = complaintCategory == cat,
                                        onClick = { complaintCategory = cat },
                                        label = { Text(cat) },
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = complaintDesc,
                                onValueChange = { complaintDesc = it; complaintError = null },
                                label = { Text("Describe the issue") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 3,
                            )
                            if (complaintError != null) ErrorBanner(complaintError!!)
                            Button(
                                onClick = {
                                    val err = Validators.validateComplaint(complaintCategory, complaintDesc)
                                    if (err != null) complaintError = err
                                    else {
                                        onSubmitComplaint(complaintCategory, complaintDesc)
                                        showComplaintForm = false
                                        complaintDesc = ""
                                    }
                                },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth().testTag("submit_complaint_button"),
                            ) { Text("Submit Complaint") }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}
