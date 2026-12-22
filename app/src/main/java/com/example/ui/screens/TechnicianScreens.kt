package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.example.domain.logic.QuoteDraftHelper
import com.example.domain.logic.QuoteLineDraft
import com.example.domain.logic.UiState
import com.example.domain.logic.Validators
import com.example.domain.model.Booking
import com.example.domain.model.BookingStatus
import com.example.domain.model.PaymentRecord
import com.example.domain.model.PaymentStatus
import com.example.domain.model.SeverityLevel
import com.example.domain.model.Society
import com.example.domain.model.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingBlock
import com.example.ui.components.MetricCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill

@Composable
fun TechnicianWorkbenchScreen(
    jobsState: UiState<List<Booking>>,
    paymentsState: UiState<List<PaymentRecord>>,
    societiesState: UiState<List<Society>>,
    commissionPercent: Double,
    busy: Boolean,
    onOpenDetail: (Booking) -> Unit,
    onTransition: (Booking, BookingStatus, String?) -> Unit,
    onSubmitInspection: (Booking, String, SeverityLevel, List<String>, String) -> Unit,
    onSubmitQuote: (Booking, List<String>, Double, String) -> Unit,
) {
    val context = LocalContext.current
    val jobs = (jobsState as? UiState.Success)?.data.orEmpty()
    val payments = (paymentsState as? UiState.Success)?.data.orEmpty()
    val societies = (societiesState as? UiState.Success)?.data.orEmpty()

    var statusFilter by remember { mutableStateOf("ALL") }
    var inspectTarget by remember { mutableStateOf<Booking?>(null) }
    var quoteTarget by remember { mutableStateOf<Booking?>(null) }
    var completeTarget by remember { mutableStateOf<Booking?>(null) }

    val verifiedPayments = payments.filter { it.parsedStatus == PaymentStatus.VERIFIED }
    val grossVerified = verifiedPayments.sumOf { it.amount }
    val commissionTotal = verifiedPayments.sumOf { it.commissionAmount }
    val netTakeHome = (grossVerified - commissionTotal).coerceAtLeast(0.0)

    val filteredJobs = remember(jobs, statusFilter) {
        when (statusFilter) {
            "ACTIVE" -> jobs.filter { it.parsedStatus.isActive }
            "DONE" -> jobs.filter { !it.parsedStatus.isActive }
            else -> jobs
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("tech_workbench_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader("Technician Workbench", "Only jobs assigned to your account appear here")
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricCard("Assigned", jobs.count { it.parsedStatus == BookingStatus.ASSIGNED }.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                MetricCard("In Field", jobs.count { it.parsedStatus in setOf(BookingStatus.INSPECTION, BookingStatus.IN_PROGRESS, BookingStatus.SCHEDULED) }.toString(), MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                MetricCard("Done", jobs.count { it.parsedStatus in setOf(BookingStatus.COMPLETED, BookingStatus.REVIEWED) }.toString(), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
            }
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = MaterialTheme.shapes.large,
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Earnings & Commission Ledger", style = MaterialTheme.typography.titleSmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Verified Gross Billed", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(GroupDiscountCalculator.formatInr(grossVerified), style = MaterialTheme.typography.labelSmall)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Platform Commission (${commissionPercent.toInt()}%)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("-${GroupDiscountCalculator.formatInr(commissionTotal)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Net Verified Payout", style = MaterialTheme.typography.labelLarge)
                        Text(GroupDiscountCalculator.formatInr(netTakeHome), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = statusFilter == "ALL", onClick = { statusFilter = "ALL" }, label = { Text("All (${jobs.size})") })
                FilterChip(selected = statusFilter == "ACTIVE", onClick = { statusFilter = "ACTIVE" }, label = { Text("Active") })
                FilterChip(selected = statusFilter == "DONE", onClick = { statusFilter = "DONE" }, label = { Text("Closed") })
            }
        }
        when (jobsState) {
            is UiState.Loading -> item { LoadingBlock("Loading assigned jobs…") }
            is UiState.Error -> item { ErrorBanner(jobsState.message) }
            is UiState.Success -> {
                if (filteredJobs.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.Handyman,
                            title = "No matching assigned jobs",
                            message = "Once an administrator assigns a Nanded society booking to you, it will appear here with full inspection and quote actions.",
                        )
                    }
                } else {
                    items(filteredJobs, key = { it.id }) { bk ->
                        val socName = societies.firstOrNull { it.id == bk.societyId }?.name ?: "Society"
                        val allowedNext = BookingStateMachine.allowedNextStates(UserRole.TECHNICIAN, bk.parsedStatus, bk.requiresQuoteApproval)
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenDetail(bk) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = MaterialTheme.shapes.large,
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(bk.bookingCode, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    StatusPill(bk.parsedStatus)
                                }
                                Text("$socName • Flat ${bk.flatNumber}", style = MaterialTheme.typography.titleMedium)
                                Text(bk.issueSummary, style = MaterialTheme.typography.bodySmall)
                                Text("Slot: ${bk.preferredSlot}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (bk.customerPhone.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = {
                                            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${bk.customerPhone.trim()}"))
                                            try {
                                                context.startActivity(dialIntent)
                                            } catch (_: ActivityNotFoundException) {
                                            }
                                        },
                                        modifier = Modifier.testTag("tech_call_customer_${bk.bookingCode}"),
                                    ) {
                                        Icon(Icons.Outlined.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Call Customer")
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    if (BookingStatus.INSPECTION in allowedNext) {
                                        Button(
                                            onClick = { onTransition(bk, BookingStatus.INSPECTION, null) },
                                            enabled = !busy,
                                            modifier = Modifier.weight(1f).testTag("tech_start_inspection_${bk.bookingCode}"),
                                        ) { Text("Start Inspection") }
                                    }
                                    if (bk.parsedStatus == BookingStatus.INSPECTION) {
                                        OutlinedButton(
                                            onClick = { inspectTarget = bk },
                                            enabled = !busy,
                                            modifier = Modifier.weight(1f).testTag("tech_add_report_${bk.bookingCode}"),
                                        ) { Text("Add Report") }
                                    }
                                    if (BookingStatus.QUOTE_SUBMITTED in allowedNext) {
                                        Button(
                                            onClick = { quoteTarget = bk },
                                            enabled = !busy,
                                            modifier = Modifier.weight(1f).testTag("tech_submit_quote_${bk.bookingCode}"),
                                        ) { Text("Build Quote") }
                                    }
                                    if (BookingStatus.SCHEDULED in allowedNext) {
                                        Button(
                                            onClick = { onTransition(bk, BookingStatus.SCHEDULED, null) },
                                            enabled = !busy,
                                            modifier = Modifier.weight(1f).testTag("tech_schedule_${bk.bookingCode}"),
                                        ) { Text("Schedule") }
                                    }
                                    if (BookingStatus.IN_PROGRESS in allowedNext) {
                                        Button(
                                            onClick = { onTransition(bk, BookingStatus.IN_PROGRESS, null) },
                                            enabled = !busy,
                                            modifier = Modifier.weight(1f).testTag("tech_start_repair_${bk.bookingCode}"),
                                        ) { Text("Start Repair") }
                                    }
                                    if (BookingStatus.COMPLETED in allowedNext) {
                                        Button(
                                            onClick = { completeTarget = bk },
                                            enabled = !busy,
                                            modifier = Modifier.weight(1f).testTag("tech_mark_done_${bk.bookingCode}"),
                                        ) { Text("Mark Done") }
                                    }
                                }
                                if (BookingStatus.REASSIGNMENT_REQUIRED in allowedNext) {
                                    OutlinedButton(
                                        onClick = { onTransition(bk, BookingStatus.REASSIGNMENT_REQUIRED, null) },
                                        enabled = !busy,
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier.fillMaxWidth().testTag("tech_cant_attend_${bk.bookingCode}"),
                                    ) { Text("Can't Attend (Request Reassign)") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    inspectTarget?.let { bk ->
        InspectionReportDialog(
            booking = bk,
            onDismiss = { inspectTarget = null },
            onSubmit = { diag, sev, findings, action ->
                onSubmitInspection(bk, diag, sev, findings, action)
                inspectTarget = null
            },
        )
    }

    quoteTarget?.let { bk ->
        SubmitItemizedQuoteDialog(
            booking = bk,
            commissionPercent = commissionPercent,
            onDismiss = { quoteTarget = null },
            onSubmit = { items, subtotal, notes ->
                onSubmitQuote(bk, items, subtotal, notes)
                quoteTarget = null
            },
        )
    }

    completeTarget?.let { bk ->
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { completeTarget = null },
            title = { Text("Complete ${bk.bookingCode}") },
            text = {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Completion summary / parts replaced") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = { onTransition(bk, BookingStatus.COMPLETED, notes); completeTarget = null }) {
                    Text("Confirm Completed")
                }
            },
            dismissButton = { TextButton(onClick = { completeTarget = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun InspectionReportDialog(
    booking: Booking,
    onDismiss: () -> Unit,
    onSubmit: (String, SeverityLevel, List<String>, String) -> Unit,
) {
    var diagnosis by remember { mutableStateOf("") }
    var severity by remember { mutableStateOf(SeverityLevel.MEDIUM) }
    var findingsRaw by remember { mutableStateOf("") }
    var recommended by remember { mutableStateOf("") }
    var selectedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> selectedPhotoUri = uri }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Inspection • ${booking.bookingCode}") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = diagnosis, onValueChange = { diagnosis = it; error = null }, label = { Text("Diagnosis") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Text("Severity", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(SeverityLevel.entries) { s ->
                        FilterChip(selected = severity == s, onClick = { severity = s }, label = { Text(s.label) })
                    }
                }
                OutlinedTextField(value = findingsRaw, onValueChange = { findingsRaw = it }, label = { Text("Findings (one per line)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = recommended, onValueChange = { recommended = it; error = null }, label = { Text("Recommended action") }, minLines = 2, modifier = Modifier.fillMaxWidth())

                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth().testTag("pick_inspection_photo"),
                ) {
                    Icon(
                        imageVector = if (selectedPhotoUri != null) Icons.Outlined.CheckCircle else Icons.Outlined.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (selectedPhotoUri != null) "Photo Attached (Local)" else "Attach Reference Photo")
                }
                Text(
                    text = "Local preview only — cloud photo upload requires Firebase Storage.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (error != null) ErrorBanner(error!!)
            }
        },
        confirmButton = {
            Button(onClick = {
                val err = Validators.validateInspectionReport(diagnosis, recommended)
                if (err != null) error = err
                else {
                    val findings = findingsRaw.lines().map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
                    if (selectedPhotoUri != null) findings.add("Reference photo reviewed locally by technician")
                    onSubmit(diagnosis, severity, findings, recommended)
                }
            }) { Text("Save Report") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun SubmitItemizedQuoteDialog(
    booking: Booking,
    commissionPercent: Double,
    onDismiss: () -> Unit,
    onSubmit: (List<String>, Double, String) -> Unit,
) {
    var nextId by remember { mutableIntStateOf(2) }
    val drafts = remember {
        mutableStateListOf(
            QuoteLineDraft(id = 1, label = "", amountText = ""),
        )
    }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val subtotal = QuoteDraftHelper.totalSubtotal(drafts)
    val totals = GroupDiscountCalculator.compute(subtotal, booking.discountPercent)
    val netPayout = QuoteDraftHelper.technicianNetEarnings(totals.finalTotal, commissionPercent)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Itemized Quote • ${booking.bookingCode}") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                drafts.forEachIndexed { idx, row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedTextField(
                            value = row.label,
                            onValueChange = { drafts[idx] = row.copy(label = it); error = null },
                            label = { Text("Item / Labor") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f),
                        )
                        OutlinedTextField(
                            value = row.amountText,
                            onValueChange = { drafts[idx] = row.copy(amountText = QuoteDraftHelper.sanitizeAmountInput(it)); error = null },
                            label = { Text("₹") },
                            singleLine = true,
                            modifier = Modifier.weight(0.8f),
                        )
                        if (drafts.size > 1) {
                            IconButton(onClick = { drafts.removeAt(idx) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove line item")
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        if (drafts.size < 20) {
                            drafts.add(QuoteLineDraft(id = nextId++, label = "", amountText = ""))
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("add_quote_line_item"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Line Item")
                }

                if (subtotal > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Subtotal", style = MaterialTheme.typography.bodySmall)
                        Text(GroupDiscountCalculator.formatInr(totals.subtotal), style = MaterialTheme.typography.labelSmall)
                    }
                    if (totals.discountAmount > 0) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Group Discount (${booking.discountPercent.toInt()}%)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                            Text("-${GroupDiscountCalculator.formatInr(totals.discountAmount)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Customer Total", style = MaterialTheme.typography.labelLarge)
                        Text(GroupDiscountCalculator.formatInr(totals.finalTotal), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(
                        "Est. your payout after ${commissionPercent.toInt()}% commission: ${GroupDiscountCalculator.formatInr(netPayout)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Warranty / notes (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) ErrorBanner(error!!)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (QuoteDraftHelper.hasIncompleteRows(drafts)) {
                        error = "Complete or remove rows missing a label or positive ₹ amount."
                    } else {
                        val items = QuoteDraftHelper.toFirestoreLineItems(drafts)
                        val err = Validators.validateQuote(items, subtotal, booking.discountPercent)
                        if (err != null) error = err
                        else onSubmit(items, subtotal, notes)
                    }
                },
                modifier = Modifier.testTag("confirm_submit_quote"),
            ) { Text("Send Quote") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
