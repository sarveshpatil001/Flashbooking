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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.example.domain.model.AuditLog
import com.example.domain.model.Booking
import com.example.domain.model.BookingStatus
import com.example.domain.model.CampaignStatus
import com.example.domain.model.Complaint
import com.example.domain.model.ComplaintStatus
import com.example.domain.model.GroupBookingCampaign
import com.example.domain.model.MembershipStatus
import com.example.domain.model.PaymentRecord
import com.example.domain.model.PaymentStatus
import com.example.domain.model.RepairQuote
import com.example.domain.model.ServiceCategory
import com.example.domain.model.ServicePackage
import com.example.domain.model.Society
import com.example.domain.model.SocietyMembership
import com.example.domain.model.TechnicianProfile
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import kotlin.math.abs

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
    membershipsState: UiState<List<SocietyMembership>> = UiState.Success(emptyList()),
    campaignsState: UiState<List<GroupBookingCampaign>> = UiState.Success(emptyList()),
    onVerifyMembership: (String, MembershipStatus) -> Unit = { _, _ -> },
    onCreatePackage: (String, String, String, Double, Boolean, Int) -> Unit = { _, _, _, _, _, _ -> },
    onUpdateCampaignStatus: (GroupBookingCampaign, CampaignStatus) -> Unit = { _, _ -> },
    onEditTechnician: (String, String, List<String>, Int, Boolean, Double, String) -> Unit = { _, _, _, _, _, _, _ -> },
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
    val memberships = (membershipsState as? UiState.Success)?.data.orEmpty()
    val campaigns = (campaignsState as? UiState.Success)?.data.orEmpty()

    var section by remember { mutableStateOf("OVERVIEW") }
    var dispatchFilter by remember { mutableStateOf("ALL") }
    var dispatchQuery by remember { mutableStateOf("") }
    var auditRoleFilter by remember { mutableStateOf("ALL") }
    var auditLimit by remember { mutableStateOf(50) }
    var assignTarget by remember { mutableStateOf<Booking?>(null) }
    var resolveTarget by remember { mutableStateOf<Complaint?>(null) }
    var editTechTarget by remember { mutableStateOf<TechnicianProfile?>(null) }
    var showAddSociety by remember { mutableStateOf(false) }
    var showAddCategory by remember { mutableStateOf(false) }
    var showAddPackage by remember { mutableStateOf(false) }
    var showAddCampaign by remember { mutableStateOf(false) }

    val sections = listOf(
        "OVERVIEW" to "Overview",
        "DISPATCH" to "Dispatch",
        "SOCIETIES" to "Catalog & Flats",
        "CAMPAIGNS" to "Campaigns",
        "PEOPLE" to "Users/Tech",
        "QUALITY" to "Quality",
        "AUDIT" to "Audit",
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("admin_operations_list"),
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
                        MetricCard("Pending Flats", memberships.count { it.parsedStatus == MembershipStatus.PENDING }.toString(), MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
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
                        Button(
                            onClick = { showAddCampaign = true },
                            enabled = societies.isNotEmpty() && packages.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                        ) {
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
                                if (bk.parsedStatus == BookingStatus.DISPUTED) {
                                    OutlinedButton(onClick = { onOpenDetail(bk) }, modifier = Modifier.fillMaxWidth().testTag("admin_open_dispute_${bk.bookingCode}")) {
                                        Text("Resolve Dispute")
                                    }
                                }
                                if (bk.parsedStatus == BookingStatus.REFUND_PENDING) {
                                    Button(onClick = { onOpenDetail(bk) }, modifier = Modifier.fillMaxWidth().testTag("admin_open_refund_${bk.bookingCode}")) {
                                        Text("Process Refund")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "SOCIETIES" -> {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { Button(onClick = { showAddSociety = true }, modifier = Modifier.testTag("admin_add_society")) { Text("Add Society") } }
                        item { OutlinedButton(onClick = { showAddCategory = true }, modifier = Modifier.testTag("admin_add_category")) { Text("Add Category") } }
                        item { OutlinedButton(onClick = { showAddPackage = true }, enabled = categories.isNotEmpty(), modifier = Modifier.testTag("admin_add_package")) { Text("Add Package") } }
                    }
                }
                item { SectionHeader("Resident Memberships", "${memberships.count { it.parsedStatus == MembershipStatus.PENDING }} pending verification") }
                if (memberships.isEmpty()) {
                    item { EmptyStateCard(Icons.Outlined.AdminPanelSettings, "No resident requests", "Residents who link their flat will appear here for verification.") }
                } else {
                    items(memberships, key = { it.id }) { mem ->
                        val resident = users.firstOrNull { it.userId == mem.userId }
                        val soc = societies.firstOrNull { it.id == mem.societyId }
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                            Row(
                                Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(resident?.displayName ?: mem.userId.take(10), style = MaterialTheme.typography.titleSmall)
                                    Text("${soc?.name ?: "Society"} • Wing ${mem.wing}, Flat ${mem.flatNumber}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(mem.parsedStatus.label, style = MaterialTheme.typography.labelSmall, color = if (mem.parsedStatus == MembershipStatus.VERIFIED) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary)
                                }
                                if (mem.parsedStatus == MembershipStatus.PENDING) {
                                    Button(
                                        onClick = { onVerifyMembership(mem.id, MembershipStatus.VERIFIED) },
                                        enabled = !busy,
                                        modifier = Modifier.testTag("admin_verify_membership_${mem.id}"),
                                    ) { Text("Verify") }
                                } else {
                                    OutlinedButton(
                                        onClick = { onVerifyMembership(mem.id, MembershipStatus.PENDING) },
                                        enabled = !busy,
                                        modifier = Modifier.testTag("admin_pending_membership_${mem.id}"),
                                    ) { Text("Set Pending") }
                                }
                            }
                        }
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
                item { SectionHeader("Service Packages", "${packages.size} packages configured") }
                items(packages, key = { it.id }) { pkg ->
                    val catName = categories.firstOrNull { it.id == pkg.categoryId }?.name ?: pkg.categoryId
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(pkg.title, style = MaterialTheme.typography.titleSmall)
                                Text("$catName • ${pkg.estimatedMinutes} min • ${if (pkg.requiresQuoteApproval) "Quote approval" else "Fixed price"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(GroupDiscountCalculator.formatInr(pkg.basePrice), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                item { SectionHeader("Nanded Societies", "${societies.size} societies onboarded") }
                items(societies, key = { it.id }) { soc ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(soc.name, style = MaterialTheme.typography.titleMedium)
                            Text("${soc.area}, ${soc.city} - ${soc.pincode} • ${soc.totalFlats} flats", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            "CAMPAIGNS" -> {
                item {
                    Button(
                        onClick = { showAddCampaign = true },
                        enabled = societies.isNotEmpty() && packages.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().testTag("admin_launch_campaign"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Text(" Launch Group Campaign")
                    }
                }
                if (campaigns.isEmpty()) {
                    item { EmptyStateCard(Icons.Outlined.AdminPanelSettings, "No group campaigns", "Launch a society drive to offer negotiated bulk discounts.") }
                } else {
                    items(campaigns, key = { it.id }) { camp ->
                        val socName = societies.firstOrNull { it.id == camp.societyId }?.name ?: "Society"
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(camp.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    Text(camp.parsedStatus.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                }
                                Text("$socName • ${camp.participantCount}/${camp.targetParticipants} flats (min ${camp.minParticipants}) • ${camp.discountPercent.toInt()}% off • ${camp.deadlineLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (camp.parsedStatus == CampaignStatus.OPEN) {
                                        OutlinedButton(
                                            onClick = { onUpdateCampaignStatus(camp, CampaignStatus.LOCKED) },
                                            enabled = !busy,
                                            modifier = Modifier.testTag("admin_lock_campaign_${camp.id}"),
                                        ) { Text("Lock Drive") }
                                    }
                                    if (camp.parsedStatus != CampaignStatus.COMPLETED) {
                                        Button(
                                            onClick = { onUpdateCampaignStatus(camp, CampaignStatus.COMPLETED) },
                                            enabled = !busy,
                                            modifier = Modifier.testTag("admin_complete_campaign_${camp.id}"),
                                        ) { Text("Complete") }
                                    }
                                    if (camp.parsedStatus != CampaignStatus.OPEN) {
                                        OutlinedButton(
                                            onClick = { onUpdateCampaignStatus(camp, CampaignStatus.OPEN) },
                                            enabled = !busy,
                                            modifier = Modifier.testTag("admin_reopen_campaign_${camp.id}"),
                                        ) { Text("Reopen") }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "PEOPLE" -> {
                item { SectionHeader("Technicians", "Verify and configure commission & skills") }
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
                            IconButton(
                                onClick = { editTechTarget = tech },
                                modifier = Modifier.testTag("admin_edit_tech_${tech.userId}"),
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit technician ${tech.displayName}")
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
                    val amountMismatch = expectedAmount != null && expectedAmount > 0.0 && abs(pay.amount - expectedAmount) > 1.0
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
                                if (pay.parsedStatus == PaymentStatus.PENDING) Button(onClick = { onUpdatePaymentStatus(pay, PaymentStatus.VERIFIED) }, enabled = !busy) { Text("Verify") }
                                if (pay.parsedStatus == PaymentStatus.VERIFIED) OutlinedButton(onClick = { onUpdatePaymentStatus(pay, PaymentStatus.REFUND_PENDING) }, enabled = !busy) { Text("Refund Pending") }
                                if (pay.parsedStatus == PaymentStatus.REFUND_PENDING) Button(onClick = { onUpdatePaymentStatus(pay, PaymentStatus.REFUNDED) }, enabled = !busy) { Text("Mark Refunded") }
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
                            if (comp.parsedStatus != ComplaintStatus.RESOLVED) OutlinedButton(onClick = { resolveTarget = comp }) { Text("Update Resolution") }
                        }
                    }
                }
            }

            "AUDIT" -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            "Audit trail: PARTIAL (client-written logs cannot replace a server-enforced trail).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("ALL" to "All", "ADMIN" to "Admin", "TECHNICIAN" to "Tech", "CUSTOMER" to "Customer")) { (k, label) ->
                            FilterChip(selected = auditRoleFilter == k, onClick = { auditRoleFilter = k; auditLimit = 50 }, label = { Text(label) })
                        }
                    }
                }
                val filteredLogs = if (auditRoleFilter == "ALL") logs else logs.filter { it.actorRole == auditRoleFilter }
                items(filteredLogs.take(auditLimit), key = { it.id }) { log ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${log.action} • ${log.actorRole} • ${log.actorUid}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(log.summary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (filteredLogs.size > auditLimit) {
                    item {
                        OutlinedButton(
                            onClick = { auditLimit += 50 },
                            modifier = Modifier.fillMaxWidth().testTag("audit_load_more_button"),
                        ) {
                            Text("Show More (${filteredLogs.size - auditLimit} remaining)")
                        }
                    }
                }
            }
        }
    }

    assignTarget?.let { bk ->
        AssignTechDialog(
            booking = bk,
            technicians = techs,
            onDismiss = { assignTarget = null },
            onAssign = { target, techUid, notes -> onAssignTech(target, techUid, notes); assignTarget = null },
        )
    }

    resolveTarget?.let { comp ->
        ResolveComplaintDialog(
            complaint = comp,
            onDismiss = { resolveTarget = null },
            onResolve = { target, status, notes -> onResolveComplaint(target, status, notes); resolveTarget = null },
        )
    }

    editTechTarget?.let { tech ->
        EditTechnicianDialog(
            tech = tech,
            onDismiss = { editTechTarget = null },
            onSave = { uid, name, specs, exp, ver, comm, phone ->
                onEditTechnician(uid, name, specs, exp, ver, comm, phone)
                editTechTarget = null
            },
        )
    }

    if (showAddSociety) {
        AddSocietyDialog(
            onDismiss = { showAddSociety = false },
            onCreate = { name, area, pin, flats -> onCreateSociety(name, area, pin, flats); showAddSociety = false },
        )
    }

    if (showAddCategory) {
        AddCategoryDialog(
            nextSortOrder = categories.size + 1,
            onDismiss = { showAddCategory = false },
            onCreate = { name, desc, key, fee, order -> onCreateCategory(name, desc, key, fee, order); showAddCategory = false },
        )
    }

    if (showAddPackage) {
        AddPackageDialog(
            categories = categories,
            onDismiss = { showAddPackage = false },
            onCreate = { catId, title, desc, price, reqQuote, mins ->
                onCreatePackage(catId, title, desc, price, reqQuote, mins)
                showAddPackage = false
            },
        )
    }

    if (showAddCampaign && societies.isNotEmpty() && packages.isNotEmpty()) {
        AddCampaignDialog(
            societies = societies,
            packages = packages,
            onDismiss = { showAddCampaign = false },
            onCreate = { socId, catId, pkgId, title, desc, minP, targetP, disc, dl ->
                onCreateCampaign(socId, catId, pkgId, title, desc, minP, targetP, disc, dl)
                showAddCampaign = false
            },
        )
    }
}
