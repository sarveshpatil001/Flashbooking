package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import com.example.domain.logic.QuoteDraftHelper
import com.example.domain.logic.Validators
import com.example.domain.model.Booking
import com.example.domain.model.Complaint
import com.example.domain.model.ComplaintStatus
import com.example.domain.model.ServiceCategory
import com.example.domain.model.ServicePackage
import com.example.domain.model.Society
import com.example.domain.model.TechnicianProfile
import com.example.ui.components.ErrorBanner

@Composable
internal fun AssignTechDialog(
    booking: Booking,
    technicians: List<TechnicianProfile>,
    onDismiss: () -> Unit,
    onAssign: (Booking, String, String) -> Unit,
) {
    val candidates = technicians.filter { it.verified }
    var selectedUid by remember(booking.id) { mutableStateOf(candidates.firstOrNull()?.userId ?: "") }
    var notes by remember(booking.id) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Assign ${booking.bookingCode}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (candidates.isEmpty()) {
                    Text("No verified technicians available yet. Verify a technician in Users/Tech first.")
                } else {
                    candidates.forEach { t ->
                        FilterChip(
                            selected = selectedUid == t.userId,
                            onClick = { selectedUid = t.userId },
                            label = { Text("${t.displayName} (${t.specializations.joinToString()})") },
                        )
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Dispatch notes (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedUid.isNotBlank(),
                onClick = { onAssign(booking, selectedUid, notes) },
            ) { Text("Assign") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
internal fun ResolveComplaintDialog(
    complaint: Complaint,
    onDismiss: () -> Unit,
    onResolve: (Complaint, ComplaintStatus, String) -> Unit,
) {
    var status by remember(complaint.id) { mutableStateOf(ComplaintStatus.RESOLVED) }
    var notes by remember(complaint.id) { mutableStateOf(complaint.resolutionNotes) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Resolve Complaint") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(ComplaintStatus.UNDER_REVIEW, ComplaintStatus.RESOLVED).forEach { s ->
                        FilterChip(
                            selected = status == s,
                            onClick = { status = s },
                            label = { Text(s.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Resolution notes") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onResolve(complaint, status, notes) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
internal fun AddSocietyDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, area: String, pincode: String, totalFlats: Int) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var area by remember { mutableStateOf("") }
    var pincode by remember { mutableStateOf("431601") }
    var flats by remember { mutableStateOf("60") }
    var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Nanded Society") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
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
                else onCreate(name, area, pincode, flats.toInt())
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
internal fun AddCategoryDialog(
    nextSortOrder: Int,
    onDismiss: () -> Unit,
    onCreate: (name: String, desc: String, iconKey: String, fee: Double, sortOrder: Int) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var fee by remember { mutableStateOf("249") }
    var iconKey by remember { mutableStateOf("ac") }
    var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Service Category") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it; err = null }, label = { Text("Category Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it; err = null }, label = { Text("Short Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = fee, onValueChange = { fee = QuoteDraftHelper.sanitizeAmountInput(it); err = null }, label = { Text("Base Inspection Fee (₹)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
                else onCreate(name, desc, iconKey, fee.toDouble(), nextSortOrder)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
internal fun AddPackageDialog(
    categories: List<ServiceCategory>,
    onDismiss: () -> Unit,
    onCreate: (categoryId: String, title: String, description: String, basePrice: Double, requiresQuoteApproval: Boolean, estimatedMinutes: Int) -> Unit,
) {
    var selectedCategory by remember { mutableStateOf(categories.firstOrNull()) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var basePrice by remember { mutableStateOf("499") }
    var minutes by remember { mutableStateOf("60") }
    var requiresQuote by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Service Package") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (categories.isEmpty()) {
                    Text("Add a service category first before creating packages.")
                } else {
                    Text("Category", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(categories, key = { it.id }) { cat ->
                            FilterChip(
                                selected = selectedCategory?.id == cat.id,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.name) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it; err = null },
                        label = { Text("Package Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("pkg_title_input"),
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it; err = null },
                        label = { Text("Description") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("pkg_desc_input"),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = basePrice,
                            onValueChange = { basePrice = QuoteDraftHelper.sanitizeAmountInput(it); err = null },
                            label = { Text("Base Price (₹)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("pkg_price_input"),
                        )
                        OutlinedTextField(
                            value = minutes,
                            onValueChange = { minutes = it.filter(Char::isDigit).take(4); err = null },
                            label = { Text("Minutes") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("pkg_minutes_input"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Requires quote approval", style = MaterialTheme.typography.labelLarge)
                            Text(
                                if (requiresQuote) "Inspection & customer quote required" else "Fixed price • direct scheduling",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = requiresQuote, onCheckedChange = { requiresQuote = it })
                    }
                    if (err != null) ErrorBanner(err!!)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedCategory != null,
                onClick = {
                    val v = Validators.validateServicePackage(title, description, basePrice, minutes)
                    if (v != null) err = v
                    else onCreate(selectedCategory!!.id, title, description, basePrice.toDouble(), requiresQuote, minutes.toInt())
                },
                modifier = Modifier.testTag("pkg_save_button"),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
internal fun AddCampaignDialog(
    societies: List<Society>,
    packages: List<ServicePackage>,
    onDismiss: () -> Unit,
    onCreate: (societyId: String, categoryId: String, packageId: String, title: String, desc: String, minP: Int, targetP: Int, discount: Double, deadline: String) -> Unit,
) {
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
        onDismissRequest = onDismiss,
        title = { Text("Launch Group Campaign") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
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
                    OutlinedTextField(value = discount, onValueChange = { discount = QuoteDraftHelper.sanitizeAmountInput(it); err = null }, label = { Text("% Off") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = deadline, onValueChange = { deadline = it }, label = { Text("Deadline label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (err != null) ErrorBanner(err!!)
            }
        },
        confirmButton = {
            Button(onClick = {
                val v = Validators.validateCampaign(title, desc, minP, targetP, discount)
                if (v != null) err = v
                else onCreate(selectedSoc.id, selectedPkg.categoryId, selectedPkg.id, title, desc, minP.toInt(), targetP.toInt(), discount.toDouble(), deadline)
            }) { Text("Launch") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
internal fun EditTechnicianDialog(
    tech: TechnicianProfile,
    onDismiss: () -> Unit,
    onSave: (techUid: String, displayName: String, specializations: List<String>, experienceYears: Int, verified: Boolean, commissionPercent: Double, phone: String) -> Unit,
) {
    val allSpecs = listOf("AC", "PLUMBING", "ELECTRICAL")
    var displayName by remember(tech.userId) { mutableStateOf(tech.displayName) }
    var phone by remember(tech.userId) { mutableStateOf(tech.phone) }
    var specs by remember(tech.userId) { mutableStateOf(tech.specializations.ifEmpty { listOf("AC") }.toSet()) }
    var experience by remember(tech.userId) { mutableStateOf(tech.experienceYears.toString()) }
    var commission by remember(tech.userId) {
        val raw = tech.commissionPercent
        mutableStateOf(if (raw % 1.0 == 0.0) raw.toInt().toString() else raw.toString())
    }
    var verified by remember(tech.userId) { mutableStateOf(tech.verified) }
    var err by remember(tech.userId) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Technician") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it; err = null },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_tech_name_input"),
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(20); err = null },
                    label = { Text("Phone (shared with customer on assign)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_tech_phone_input"),
                )
                Text("Specializations", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(allSpecs) { spec ->
                        FilterChip(
                            selected = spec in specs,
                            onClick = {
                                specs = if (spec in specs) specs - spec else specs + spec
                                err = null
                            },
                            label = { Text(spec) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = experience,
                        onValueChange = { experience = it.filter(Char::isDigit).take(2); err = null },
                        label = { Text("Experience (yrs)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("edit_tech_exp_input"),
                    )
                    OutlinedTextField(
                        value = commission,
                        onValueChange = { commission = QuoteDraftHelper.sanitizeAmountInput(it); err = null },
                        label = { Text("Commission (%)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("edit_tech_comm_input"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Verified partner", style = MaterialTheme.typography.labelLarge)
                    Switch(checked = verified, onCheckedChange = { verified = it })
                }
                if (err != null) ErrorBanner(err!!)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val orderedSpecs = allSpecs.filter { it in specs }
                    val v = Validators.validateTechnicianEdit(displayName, orderedSpecs, experience, commission, phone)
                    if (v != null) err = v
                    else onSave(tech.userId, displayName, orderedSpecs, experience.toInt(), verified, commission.toDouble(), phone)
                },
                modifier = Modifier.testTag("edit_tech_save_button"),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
