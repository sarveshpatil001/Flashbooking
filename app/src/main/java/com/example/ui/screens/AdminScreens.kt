package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.logic.GroupDiscountCalculator
import com.example.domain.logic.UiState
import com.example.domain.logic.Validators
import com.example.domain.model.AuditLog
import com.example.domain.model.Booking
import com.example.domain.model.BookingStatus
import com.example.domain.model.Complaint
import com.example.domain.model.ComplaintStatus
import com.example.domain.model.PaymentRecord
import com.example.domain.model.PaymentStatus
import com.example.domain.model.RepairQuote
import com.example.domain.model.ServiceCategory
import com.example.domain.model.ServicePackage
import com.example.domain.model.Society
import com.example.domain.model.TechnicianProfile
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.MetricCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill

@Composable
fun AdminOperationsScreen(
    allBookingsState: UiState<List<Booking>>,
    societiesState: UiState<List<Society>>,
    categoriesState: UiState<List<ServiceCategory>>,
    packagesState: UiState<List<ServicePackage>>,
    techniciansState: UiState<List<TechnicianProfile>>,
    usersState: UiState<List<UserProfile>>,
    quotesState: UiState<List<RepairQuote>>,
    paymentsState: UiState<List<PaymentRecord>>,
    complaintsState: UiState<List<Complaint>>,
    auditLogsState: UiState<List<AuditLog>>,
    busy: Boolean,
    onSeedCatalog: () -> Unit,
    onAssignTech: (Booking, String, String) -> Unit,
    onToggleTechVerified: (String, Boolean) -> Unit,
    onPromoteUser: (UserProfile, UserRole) -> Unit,
    onCreateSociety: (String, String, String, Int) -> Unit,
    onCreateCategory: (String, String, String, Double, Int) -> Unit,
    onCreateCampaign: (String, String, String, String, String, Int, Int, Double, String) -> Unit,
    onResolveComplaint: (Complaint, ComplaintStatus, String) -> Unit,
    onUpdatePaymentStatus: (PaymentRecord, PaymentStatus) -> Unit,
    onOpenDetail: (Booking) -> Unit,
) {
    val bookings = (allBookingsState as? UiState.Success)?.data.orEmpty()
    val societies = (societiesState as? UiState.Success)?.data.orEmpty()
    val categories = (categoriesState as? UiState.Success)?.data.orEmpty()
    val packages = (packagesState as? UiState.Success)?.data.orEmpty()
    val techs = (techniciansState as? UiState.Success)?.data.orEmpty()
    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val quotes = (quotesState as? UiState.Success)?.data.orEmpty()
    val payments = (paymentsState as? UiState.Success)?.data.orEmpty()
    val complaints = (complaintsState as? UiState.Success)?.data.orEmpty()
    val logs = (auditLogsState as? UiState.Success)?.data.orEmpty()

    var section by remember { mutableStateOf("OVERVIEW") }
    var dispatchFilter by remember { mutableStateOf("ALL") }
    var dispatchQuery by remember { mutableStateOf("") }
    var auditRoleFilter by remember { mutableStateOf("ALL") }
    var assignTarget by remember { mutableStateOf<Booking?>(null) }
    var resolveTarget by remember { mutableStateOf<Complaint?>(null) }
    var showAddSociety by remember { mutableStateOf(false) }
    var showAddCategory by remember { mutableStateOf(false) }
    var showAddCampaign by remember { mutableStateOf(false) }

    val sections = listOf("OVERVIEW" to "Overview", "DISPATCH" to "Dispatch", "SOCIETIES" to "Societies", "PEOPLE" to "Users/Tech", "QUALITY" to "Quality", "AUDIT" to "Audit")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { SectionHeader("Admin Operations", "Nanded society network & quality control") }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(sections) { (key, label) ->
                    FilterChip(
                        selected = section == key,
                        onClick = { section = key },
                        label = { Text(label) },
                        modifier = Modifier.testTag("admin_tab_$key"),
                    )
                }
            }
        }

        when (section) {
            "OVERVIEW" -> {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricCard("Bookings", bookings.size.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        MetricCard("Pending Quotes", quotes.count { it.status == "PENDING" }.toString(), MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                        MetricCard("Open Complaints", complaints.count { it.status != "RESOLVED" }.toString(), MaterialTheme.colorScheme.error, Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricCard("Societies", societies.size.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        MetricCard("Verified Techs", techs.count { it.verified }.toString(), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                        MetricCard("Revenue Ver.", GroupDiscountCalculator.formatInr(payments.filter { it.status == "VERIFIED" }.sumOf { it.amount }), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                    }
                }
                if (societies.isEmpty() || categories.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.AdminPanelSettings,
                            title = "Initialize Nanded Launch Catalog",
                            message = "Populate starter societies, AC/Plumbing/Electrical categories, packages, and group booking drives directly in Firestore.",
                            actionLabel = "Initialize Catalog",
                            onAction = onSeedCatalog,
                            testTag = "admin_seed_catalog",
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { showAddSociety = true }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Add, contentDescription = null)
                            Text(" Society")
                        }
                        Button(onClick = { showAddCampaign = true }, enabled = societies.isNotEmpty() && packages.isNotEmpty(), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Add, contentDescription = null)
                            Text(" Campaign")
                        }
                    }
                }
            }
            "DISPATCH" -> {
                item {
                    OutlinedTextField(
                        value = dispatchQuery,
                        onValueChange = { dispatchQuery = it },
                        label = { Text("Search booking code, flat, or issue") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_dispatch_search"),
                    )
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("ALL" to "All", "UNASSIGNED" to "Needs Dispatch", "ACTIVE" to "In Progress", "DISPUTED" to "Disputed/Refund")) { (k, label) ->
                            FilterChip(selected = dispatchFilter == k, onClick = { dispatchFilter = k }, label = { Text(label) })
                        }
                    }
                }
                val filteredBookings = bookings.filter { bk ->
                    val matchesTab = when (dispatchFilter) {
                        "UNASSIGNED" -> bk.parsedStatus in setOf(BookingStatus.REQUESTED, BookingStatus.REASSIGNMENT_REQUIRED)
                        "ACTIVE" -> bk.parsedStatus in setOf(BookingStatus.ASSIGNED, BookingStatus.INSPECTION, BookingStatus.QUOTE_SUBMITTED, BookingStatus.CUSTOMER_APPROVED, BookingStatus.SCHEDULED, BookingStatus.IN_PROGRESS)
                        "DISPUTED" -> bk.parsedStatus in setOf(BookingStatus.DISPUTED, BookingStatus.REFUND_PENDING, BookingStatus.REFUNDED)
                        else -> true
                    }
                    val q = dispatchQuery.trim().lowercase()
                    val matchesQuery = q.isEmpty() || bk.bookingCode.lowercase().contains(q) || bk.flatNumber.lowercase().contains(q) || bk.issueSummary.lowercase().contains(q)
                    matchesTab && matchesQuery
                }
                if (filteredBookings.isEmpty()) {
                    item { EmptyStateCard(Icons.Outlined.AdminPanelSettings, "No matching bookings", "Customer requests matching your filter appear here for dispatch.") }
                } else {
                    items(filteredBookings, key = { it.id }) { bk ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenDetail(bk) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(bk.bookingCode, style = MaterialTheme.typography.labelSmall)
                                    StatusPill(bk.parsedStatus)
                                }
                                Text(bk.issueSummary, style = MaterialTheme.typography.titleSmall)
                                Text("Flat ${bk.flatNumber} • ${bk.preferredSlot}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (bk.parsedStatus in setOf(BookingStatus.REQUESTED, BookingStatus.REASSIGNMENT_REQUIRED)) {
                                    Button(onClick = { assignTarget = bk }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                                        Text("Assign Technician")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            "SOCIETIES" -> {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = { showAddSociety = true }, modifier = Modifier.weight(1f)) { Text("Add Society") }
                        OutlinedButton(onClick = { showAddCategory = true }, modifier = Modifier.weight(1f).testTag("admin_add_category")) { Text("Add Category") }
                    }
                }
                item { SectionHeader("Service Categories", "${categories.size} active categories") }
                items(categories, key = { it.id }) { cat ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(cat.name, style = MaterialTheme.typography.titleSmall)
                                Text(cat.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            Text(GroupDiscountCalculator.formatInr(cat.baseInspectionFee), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                item { SectionHeader("Nanded Societies", "${societies.size} societies onboarded") }
                items(societies, key = { it.id }) { soc ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(soc.name, style = MaterialTheme.typography.titleMedium)
                            Text("${soc.area}, ${soc.city} - ${soc.pincode} • ${soc.totalFlats} flats", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            "PEOPLE" -> {
                item { SectionHeader("Technicians", "Verify field partners before dispatch") }
                items(techs, key = { it.id }) { tech ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(tech.displayName, style = MaterialTheme.typography.titleSmall)
                                    if (tech.verified) Icon(Icons.Outlined.Verified, contentDescription = "Verified", tint = MaterialTheme.colorScheme.tertiary)
                                }
                                Text("${tech.specializations.joinToString()} • ${tech.experienceYears} yrs • ${tech.commissionPercent.toInt()}% comm.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = tech.verified, onCheckedChange = { onToggleTechVerified(tech.userId, it) })
                        }
                    }
                }
                item { SectionHeader("Registered Users", "Role-based access controls") }
                items(users, key = { it.id }) { u ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(u.displayName, style = MaterialTheme.typography.titleSmall)
                            Text("${u.email} • ${u.parsedRole.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(UserRole.CUSTOMER, UserRole.TECHNICIAN, UserRole.ADMIN).forEach { r ->
                                    FilterChip(selected = u.parsedRole == r, onClick = { if (u.parsedRole != r) onPromoteUser(u, r) }, label = { Text(r.label) })
                                }
                            }
                        }
                    }
                }
            }
            "QUALITY" -> {
                item { SectionHeader("Payments Ledger") }
                items(payments, key = { it.id }) { pay ->
                    val linkedBooking = bookings.firstOrNull { it.id == pay.bookingId }
                    val linkedPkg = linkedBooking?.let { bk -> packages.firstOrNull { it.id == bk.packageId } }
                    val expectedAmount = linkedBooking?.quotedAmount
                        ?: if (linkedBooking != null && linkedPkg != null) {
                            GroupDiscountCalculator.compute(linkedPkg.basePrice, linkedBooking.discountPercent).finalTotal
                        } else null
                    val amountMismatch = expectedAmount != null && expectedAmount > 0.0 && kotlin.math.abs(pay.amount - expectedAmount) > 1.0
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, if (amountMismatch) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${GroupDiscountCalculator.formatInr(pay.amount)} • ${pay.parsedMode.label} (${pay.parsedStatus.label})", style = MaterialTheme.typography.titleSmall)
                            if (linkedBooking != null) {
                                Text(
                                    text = "${linkedBooking.bookingCode}${if (expectedAmount != null) " • Expected: ${GroupDiscountCalculator.formatInr(expectedAmount)}" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (amountMismatch) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (amountMismatch) {
                                Text("Amount differs from booking expected total — verify before approving.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            }
                            if (pay.referenceCode.isNotBlank()) Text("Ref: ${pay.referenceCode}", style = MaterialTheme.typography.labelSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (pay.parsedStatus == PaymentStatus.PENDING) {
                                    Button(onClick = { onUpdatePaymentStatus(pay, PaymentStatus.VERIFIED) }, enabled = !busy) { Text("Verify") }
                                }
                                if (pay.parsedStatus == PaymentStatus.VERIFIED) {
                                    OutlinedButton(onClick = { onUpdatePaymentStatus(pay, PaymentStatus.REFUND_PENDING) }, enabled = !busy) { Text("Refund Pending") }
                                }
                                if (pay.parsedStatus == PaymentStatus.REFUND_PENDING) {
                                    Button(onClick = { onUpdatePaymentStatus(pay, PaymentStatus.REFUNDED) }, enabled = !busy) { Text("Mark Refunded") }
                                }
                            }
                        }
                    }
                }
                item { SectionHeader("Complaints") }
                items(complaints, key = { it.id }) { comp ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${comp.category} • ${comp.parsedStatus.label}", style = MaterialTheme.typography.titleSmall)
                            Text(comp.description, style = MaterialTheme.typography.bodySmall)
                            if (comp.parsedStatus != ComplaintStatus.RESOLVED) {
                                OutlinedButton(onClick = { resolveTarget = comp }) { Text("Update Resolution") }
                            }
                        }
                    }
                }
            }
            "AUDIT" -> {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("ALL" to "All", "ADMIN" to "Admin", "TECHNICIAN" to "Tech", "CUSTOMER" to "Customer")) { (k, label) ->
                            FilterChip(selected = auditRoleFilter == k, onClick = { auditRoleFilter = k }, label = { Text(label) })
                        }
                    }
                }
                val filteredLogs = if (auditRoleFilter == "ALL") logs else logs.filter { it.actorRole == auditRoleFilter }
                items(filteredLogs.take(50), key = { it.id }) { log ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${log.action} • ${log.actorRole}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(log.summary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }

    assignTarget?.let { bk ->
        val candidates = techs.filter { it.verified }.ifEmpty { techs }
        var selectedUid by remember { mutableStateOf(candidates.firstOrNull()?.userId ?: "") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { assignTarget = null },
            title = { Text("Assign ${bk.bookingCode}") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (candidates.isEmpty()) {
                        Text("No technicians available yet. Promote a user to Technician in Users/Tech first.")
                    } else {
                        candidates.forEach { t ->
                            FilterChip(selected = selectedUid == t.userId, onClick = { selectedUid = t.userId }, label = { Text("${t.displayName} (${t.specializations.joinToString()})") })
                        }
                        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Dispatch notes (optional)") }, modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {
                Button(enabled = selectedUid.isNotBlank(), onClick = { onAssignTech(bk, selectedUid, notes); assignTarget = null }) { Text("Assign") }
            },
            dismissButton = { TextButton(onClick = { assignTarget = null }) { Text("Cancel") } },
        )
    }

    resolveTarget?.let { comp ->
        var status by remember { mutableStateOf(ComplaintStatus.RESOLVED) }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { resolveTarget = null },
            title = { Text("Resolve Complaint") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(ComplaintStatus.UNDER_REVIEW, ComplaintStatus.RESOLVED).forEach { s ->
                            FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s.label) })
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Resolution notes") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = { onResolveComplaint(comp, status, notes); resolveTarget = null }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { resolveTarget = null }) { Text("Cancel") } },
        )
    }

    if (showAddSociety) {
        var name by remember { mutableStateOf("") }
        var area by remember { mutableStateOf("") }
        var pincode by remember { mutableStateOf("431601") }
        var flats by remember { mutableStateOf("60") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showAddSociety = false },
            title = { Text("Add Nanded Society") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it; err = null }, label = { Text("Society Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = area, onValueChange = { area = it; err = null }, label = { Text("Area / Locality") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = pincode, onValueChange = { pincode = it.filter(Char::isDigit).take(6); err = null }, label = { Text("Pincode (6 digits)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = flats, onValueChange = { flats = it.filter(Char::isDigit).take(4); err = null }, label = { Text("Total Flats") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (err != null) ErrorBanner(err!!)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val v = Validators.validateSociety(name, area, pincode, flats)
                    if (v != null) err = v
                    else { onCreateSociety(name, area, pincode, flats.toInt()); showAddSociety = false }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddSociety = false }) { Text("Cancel") } },
        )
    }

    if (showAddCategory) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var fee by remember { mutableStateOf("249") }
        var iconKey by remember { mutableStateOf("ac") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showAddCategory = false },
            title = { Text("Add Service Category") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it; err = null }, label = { Text("Category Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it; err = null }, label = { Text("Short Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = fee, onValueChange = { fee = com.example.domain.logic.QuoteDraftHelper.sanitizeAmountInput(it); err = null }, label = { Text("Base Inspection Fee (₹)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("ac", "plumbing", "electrical")) { key ->
                            FilterChip(selected = iconKey == key, onClick = { iconKey = key }, label = { Text(key.uppercase()) })
                        }
                    }
                    if (err != null) ErrorBanner(err!!)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val v = Validators.validateServiceCategory(name, desc, fee)
                    if (v != null) err = v
                    else { onCreateCategory(name, desc, iconKey, fee.toDouble(), categories.size + 1); showAddCategory = false }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddCategory = false }) { Text("Cancel") } },
        )
    }

    if (showAddCampaign && societies.isNotEmpty() && packages.isNotEmpty()) {
        var selectedSoc by remember { mutableStateOf(societies.first()) }
        var selectedPkg by remember { mutableStateOf(packages.first()) }
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var minP by remember { mutableStateOf("5") }
        var targetP by remember { mutableStateOf("10") }
        var discount by remember { mutableStateOf("15") }
        var deadline by remember { mutableStateOf("This Sunday") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showAddCampaign = false },
            title = { Text("Launch Group Campaign") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Society", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(societies, key = { it.id }) { s ->
                            FilterChip(selected = selectedSoc.id == s.id, onClick = { selectedSoc = s }, label = { Text(s.name) })
                        }
                    }
                    Text("Package", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(packages, key = { it.id }) { p ->
                            FilterChip(selected = selectedPkg.id == p.id, onClick = { selectedPkg = p }, label = { Text(p.title) })
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it; err = null }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it; err = null }, label = { Text("Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = minP, onValueChange = { minP = it.filter(Char::isDigit).take(3); err = null }, label = { Text("Min") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = targetP, onValueChange = { targetP = it.filter(Char::isDigit).take(4); err = null }, label = { Text("Goal") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = discount, onValueChange = { discount = com.example.domain.logic.QuoteDraftHelper.sanitizeAmountInput(it); err = null }, label = { Text("% Off") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = deadline, onValueChange = { deadline = it }, label = { Text("Deadline label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (err != null) ErrorBanner(err!!)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val v = Validators.validateCampaign(title, desc, minP, targetP, discount)
                    if (v != null) err = v
                    else { onCreateCampaign(selectedSoc.id, selectedPkg.categoryId, selectedPkg.id, title, desc, minP.toInt(), targetP.toInt(), discount.toDouble(), deadline); showAddCampaign = false }
                }) { Text("Launch") }
            },
            dismissButton = { TextButton(onClick = { showAddCampaign = false }) { Text("Cancel") } },
        )
    }
}
