package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.logic.GroupDiscountCalculator
import com.example.domain.logic.SlotFormatter
import com.example.domain.logic.UiState
import com.example.domain.logic.Validators
import com.example.domain.model.Booking
import com.example.domain.model.GroupBookingCampaign
import com.example.domain.model.GroupBookingParticipant
import com.example.domain.model.MembershipStatus
import com.example.domain.model.NotificationItem
import com.example.domain.model.ServiceCategory
import com.example.domain.model.ServicePackage
import com.example.domain.model.Society
import com.example.domain.model.SocietyMembership
import com.example.domain.model.UserProfile
import com.example.ui.components.CategoryArtworkImage
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingBlock
import com.example.ui.components.MetricCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.SlateNavy

@Composable
fun CustomerHomeScreen(
    societiesState: UiState<List<Society>>,
    membershipsState: UiState<List<SocietyMembership>>,
    categoriesState: UiState<List<ServiceCategory>>,
    packagesState: UiState<List<ServicePackage>>,
    bookingsState: UiState<List<Booking>>,
    campaignsState: UiState<List<GroupBookingCampaign>>,
    isBootstrapAdmin: Boolean,
    onSeedCatalog: () -> Unit,
    onOpenBookingFlow: (ServiceCategory, ServicePackage?, GroupBookingCampaign?) -> Unit,
    onOpenCampaigns: () -> Unit,
    onOpenJoinSociety: () -> Unit,
    onOpenBookingDetail: (Booking) -> Unit,
) {
    val societies = (societiesState as? UiState.Success)?.data.orEmpty()
    val memberships = (membershipsState as? UiState.Success)?.data.orEmpty()
    val categories = (categoriesState as? UiState.Success)?.data.orEmpty()
    val packages = (packagesState as? UiState.Success)?.data.orEmpty()
    val bookings = (bookingsState as? UiState.Success)?.data.orEmpty()
    val campaigns = (campaignsState as? UiState.Success)?.data.orEmpty()

    val primaryMembership = memberships.firstOrNull()
    val activeSociety = societies.firstOrNull { it.id == primaryMembership?.societyId }
    val activeBookings = bookings.filter { it.parsedStatus.isActive }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(MaterialTheme.shapes.extraLarge),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_society),
                    contentDescription = "Nanded society home services banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(SlateNavy.copy(alpha = 0.88f), SlateNavy.copy(alpha = 0.35f)),
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondary,
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = if (activeSociety != null) {
                                val badge = if (primaryMembership?.parsedStatus == MembershipStatus.VERIFIED) "Verified" else "Waiting for verification"
                                "${activeSociety.name} • Flat ${primaryMembership?.formattedFlat} • $badge"
                            } else "Nanded, Maharashtra",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Column {
                        Text(
                            text = if (activeSociety != null) "Your Society Portal" else "Join Your Society",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                        )
                        Text(
                            text = when {
                                activeSociety == null -> "Link your flat to unlock negotiated group discounts."
                                primaryMembership?.parsedStatus == MembershipStatus.VERIFIED -> "Verified AC, plumbing & electrical pros at group rates."
                                else -> "Waiting for verification by society admin before booking."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f),
                        )
                        Spacer(Modifier.height(8.dp))
                        if (activeSociety == null && societies.isNotEmpty()) {
                            Button(
                                onClick = onOpenJoinSociety,
                                modifier = Modifier.testTag("home_join_society_button"),
                            ) {
                                Text("Select Society & Flat")
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricCard("Active Jobs", activeBookings.size.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                MetricCard("Group Drives", campaigns.count { it.status == "OPEN" }.toString(), MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                MetricCard("Completed", bookings.count { it.parsedStatus.name in setOf("COMPLETED", "REVIEWED") }.toString(), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
            }
        }

        when (categoriesState) {
            is UiState.Loading -> item { LoadingBlock("Loading home services…") }
            is UiState.Error -> item { ErrorBanner(categoriesState.message) }
            is UiState.Success -> {
                if (categories.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.Build,
                            title = "Service catalog not initialized yet",
                            message = if (isBootstrapAdmin) {
                                "Tap below to load Nanded residential societies, AC/Plumbing/Electrical categories, packages, and starter group drives into Firestore."
                            } else {
                                "An administrator needs to initialize the Nanded society and service catalog first."
                            },
                            actionLabel = if (isBootstrapAdmin) "Initialize Nanded Catalog" else null,
                            onAction = if (isBootstrapAdmin) onSeedCatalog else null,
                            testTag = "seed_catalog_button",
                        )
                    }
                } else {
                    item {
                        SectionHeader("Home Services", "Inspection-first pricing • Nanded launch")
                    }
                    items(categories, key = { it.id }) { cat ->
                        val catPackages = packages.filter { it.categoryId == cat.id && it.active }
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenBookingFlow(cat, catPackages.firstOrNull(), null) }
                                .testTag("category_card_${cat.iconKey}"),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = MaterialTheme.shapes.large,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                CategoryArtworkImage(
                                    iconKey = cat.iconKey,
                                    contentDescription = cat.name,
                                    modifier = Modifier
                                        .size(88.dp)
                                        .clip(MaterialTheme.shapes.medium),
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(cat.name, style = MaterialTheme.typography.titleMedium)
                                    Text(cat.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            "Visit from ${GroupDiscountCalculator.formatInr(cat.baseInspectionFee)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.tertiary,
                                        )
                                        Text(
                                            "Book →",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (campaigns.isNotEmpty()) {
            item {
                SectionHeader("Active Group Drives", "Bundle with neighbors to unlock savings", "See all", onOpenCampaigns)
            }
            item {
                val top = campaigns.first()
                Card(
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenCampaigns),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(top.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text(
                            "${top.participantCount}/${top.targetParticipants} flats joined • ${top.discountPercent.toInt()}% off",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        LinearProgressIndicator(
                            progress = { GroupDiscountCalculator.progressFraction(top.participantCount, top.targetParticipants) },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
        }

        if (activeBookings.isNotEmpty()) {
            item { SectionHeader("Active Bookings") }
            items(activeBookings.take(3), key = { it.id }) { bk ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenBookingDetail(bk) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bk.bookingCode, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(bk.issueSummary, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                            Text("Flat ${bk.flatNumber} • ${bk.preferredSlot}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(8.dp))
                        StatusPill(bk.parsedStatus)
                    }
                }
            }
        }
    }
}

@Composable
fun GroupCampaignsScreen(
    campaignsState: UiState<List<GroupBookingCampaign>>,
    participationsState: UiState<List<GroupBookingParticipant>>,
    societiesState: UiState<List<Society>>,
    membershipsState: UiState<List<SocietyMembership>>,
    busy: Boolean,
    onJoinCampaign: (GroupBookingCampaign, String) -> Unit,
    onLeaveCampaign: (GroupBookingCampaign) -> Unit,
    onBookFromCampaign: (GroupBookingCampaign) -> Unit = {},
    onOpenJoinSociety: () -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val campaigns = (campaignsState as? UiState.Success)?.data.orEmpty()
    val participations = (participationsState as? UiState.Success)?.data.orEmpty()
    val societies = (societiesState as? UiState.Success)?.data.orEmpty()
    val memberships = (membershipsState as? UiState.Success)?.data.orEmpty()
    val defaultFlat = memberships.firstOrNull()?.flatNumber.orEmpty()
    var joiningCampaign by remember { mutableStateOf<GroupBookingCampaign?>(null) }
    var flatInput by remember(defaultFlat) { mutableStateOf(defaultFlat) }
    var areaQuery by remember { mutableStateOf("") }

    val filteredCampaigns = remember(campaigns, societies, areaQuery) {
        val q = areaQuery.trim().lowercase()
        if (q.isEmpty()) campaigns
        else campaigns.filter { camp ->
            val soc = societies.firstOrNull { it.id == camp.societyId }
            camp.title.lowercase().contains(q) ||
                soc?.name?.lowercase()?.contains(q) == true ||
                soc?.area?.lowercase()?.contains(q) == true
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader("Society Group Drives", "Negotiated bulk rates for Nanded societies")
        }
        item {
            OutlinedTextField(
                value = areaQuery,
                onValueChange = { areaQuery = it },
                label = { Text("Search society, area (e.g. Vazirabad), or drive") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("campaign_search_input"),
            )
        }
        when (campaignsState) {
            is UiState.Loading -> item { LoadingBlock() }
            is UiState.Error -> item { ErrorBanner(campaignsState.message) }
            is UiState.Success -> {
                if (filteredCampaigns.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.Groups,
                            title = if (campaigns.isEmpty()) "No open group campaigns" else "No matching drives",
                            message = if (campaigns.isEmpty()) "Admins launch society-wide bulk servicing drives here so neighbors save together."
                            else "Try clearing your society or area search.",
                        )
                    }
                } else {
                    items(filteredCampaigns, key = { it.id }) { camp ->
                        val societyName = societies.firstOrNull { it.id == camp.societyId }?.name ?: "Nanded Society"
                        val joined = participations.any { it.campaignId == camp.id }
                        val unlocked = camp.participantCount >= camp.minParticipants
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, if (unlocked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant),
                            shape = MaterialTheme.shapes.large,
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(societyName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Surface(
                                        color = if (unlocked) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(999.dp),
                                    ) {
                                        Text(
                                            text = if (unlocked) "${camp.discountPercent.toInt()}% Unlocked" else "${camp.discountPercent.toInt()}% Target",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (unlocked) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                                Text(camp.title, style = MaterialTheme.typography.titleMedium)
                                Text(camp.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                LinearProgressIndicator(
                                    progress = { GroupDiscountCalculator.progressFraction(camp.participantCount, camp.targetParticipants) },
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                                    color = if (unlocked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                                )
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${camp.participantCount} joined (min ${camp.minParticipants} / goal ${camp.targetParticipants})", style = MaterialTheme.typography.labelSmall)
                                    Text(camp.deadlineLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    if (joined) {
                                        OutlinedButton(
                                            onClick = { onLeaveCampaign(camp) },
                                            enabled = !busy,
                                            modifier = Modifier.weight(1f).testTag("leave_campaign_${camp.id}"),
                                        ) { Text("Leave") }
                                        Button(
                                            onClick = { onBookFromCampaign(camp) },
                                            enabled = !busy,
                                            modifier = Modifier.weight(1f).testTag("book_campaign_${camp.id}"),
                                        ) { Text(if (unlocked) "Book (-${camp.discountPercent.toInt()}%)" else "Book Now") }
                                    } else {
                                        val campMem = memberships.firstOrNull { it.societyId == camp.societyId }
                                        val isVerifiedForCamp = campMem?.parsedStatus == MembershipStatus.VERIFIED
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (campMem != null && !isVerifiedForCamp) {
                                                Text(
                                                    "Waiting for verification",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.secondary,
                                                )
                                            }
                                            Button(
                                                onClick = {
                                                    val campFlat = campMem?.formattedFlat ?: defaultFlat
                                                    flatInput = campFlat
                                                    joiningCampaign = camp
                                                },
                                                enabled = !busy && camp.status == "OPEN" && (campMem == null || isVerifiedForCamp),
                                                modifier = Modifier.fillMaxWidth().testTag("join_campaign_${camp.id}"),
                                            ) { Text(if (campMem != null && !isVerifiedForCamp) "Waiting for verification" else "Join Drive") }
                                        }
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        val shareText = com.example.domain.logic.QuoteDraftHelper.buildCampaignShareMessage(
                                            title = camp.title,
                                            societyName = societyName,
                                            discountPercent = camp.discountPercent.toInt(),
                                            participantCount = camp.participantCount,
                                            targetParticipants = camp.targetParticipants,
                                            deadlineLabel = camp.deadlineLabel,
                                        )
                                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(android.content.Intent.EXTRA_TEXT, shareText)
                                        }
                                        try {
                                            context.startActivity(android.content.Intent.createChooser(intent, "Invite Society Neighbors"))
                                        } catch (_: android.content.ActivityNotFoundException) {
                                            android.widget.Toast.makeText(context, "No sharing app found on this device.", android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.testTag("share_campaign_${camp.id}"),
                                ) {
                                    Text("Share Drive With Neighbors")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    joiningCampaign?.let { camp ->
        val societyName = societies.firstOrNull { it.id == camp.societyId }?.name ?: "this society"
        val campMem = memberships.firstOrNull { it.societyId == camp.societyId }
        val isVerifiedMember = campMem?.parsedStatus == MembershipStatus.VERIFIED
        AlertDialog(
            onDismissRequest = { joiningCampaign = null },
            title = { Text("Join ${camp.title}") },
            text = {
                when {
                    isVerifiedMember -> {
                        OutlinedTextField(
                            value = campMem.formattedFlat,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Verified Wing & Flat No.") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    campMem != null -> {
                        Text(
                            "Waiting for verification: an admin must verify Wing ${campMem.wing}, Flat ${campMem.flatNumber} in $societyName before you can join this drive.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    else -> {
                        Text(
                            "Join $societyName first so your flat is verified for this society group drive.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            },
            confirmButton = {
                when {
                    isVerifiedMember -> {
                        Button(
                            onClick = {
                                onJoinCampaign(camp, campMem.formattedFlat)
                                joiningCampaign = null
                            },
                        ) { Text("Confirm") }
                    }
                    campMem != null -> {
                        Button(enabled = false, onClick = {}) { Text("Waiting for verification") }
                    }
                    else -> {
                        Button(
                            onClick = {
                                joiningCampaign = null
                                onOpenJoinSociety()
                            },
                        ) { Text("Join Society") }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { joiningCampaign = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun CustomerBookingsScreen(
    bookingsState: UiState<List<Booking>>,
    categoriesState: UiState<List<ServiceCategory>>,
    societiesState: UiState<List<Society>>,
    onOpenDetail: (Booking) -> Unit,
    onBookNow: () -> Unit,
) {
    var filterTab by remember { mutableStateOf("ACTIVE") }
    val bookings = (bookingsState as? UiState.Success)?.data.orEmpty()
    val categories = (categoriesState as? UiState.Success)?.data.orEmpty()
    val societies = (societiesState as? UiState.Success)?.data.orEmpty()

    val filtered = remember(bookings, filterTab) {
        if (filterTab == "ACTIVE") bookings.filter { it.parsedStatus.isActive }
        else bookings.filter { !it.parsedStatus.isActive }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader("My Bookings", "Track inspections, quotes, and service history")
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = filterTab == "ACTIVE",
                    onClick = { filterTab = "ACTIVE" },
                    label = { Text("Active (${bookings.count { it.parsedStatus.isActive }})") },
                    modifier = Modifier.testTag("filter_active_bookings"),
                )
                FilterChip(
                    selected = filterTab == "HISTORY",
                    onClick = { filterTab = "HISTORY" },
                    label = { Text("History (${bookings.count { !it.parsedStatus.isActive }})") },
                    modifier = Modifier.testTag("filter_history_bookings"),
                )
            }
        }
        when (bookingsState) {
            is UiState.Loading -> item { LoadingBlock() }
            is UiState.Error -> item { ErrorBanner(bookingsState.message) }
            is UiState.Success -> {
                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.CheckCircle,
                            title = if (filterTab == "ACTIVE") "No active bookings" else "No completed history yet",
                            message = "Book AC servicing, plumbing, or electrical repair directly with verified society technicians.",
                            actionLabel = if (filterTab == "ACTIVE") "Book a Service" else null,
                            onAction = if (filterTab == "ACTIVE") onBookNow else null,
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { bk ->
                        val catName = categories.firstOrNull { it.id == bk.categoryId }?.name ?: "Home Service"
                        val socName = societies.firstOrNull { it.id == bk.societyId }?.name ?: "Nanded Society"
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenDetail(bk) }.testTag("booking_card_${bk.bookingCode}"),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = MaterialTheme.shapes.large,
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(bk.bookingCode, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    StatusPill(bk.parsedStatus)
                                }
                                Text(catName, style = MaterialTheme.typography.titleMedium)
                                Text(bk.issueSummary, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("$socName • ${bk.flatNumber}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (bk.quotedAmount != null) {
                                        Text(GroupDiscountCalculator.formatInr(bk.quotedAmount), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationsProfileScreen(
    profileState: UiState<UserProfile?>,
    notificationsState: UiState<List<NotificationItem>>,
    membershipsState: UiState<List<SocietyMembership>>,
    societiesState: UiState<List<Society>>,
    onOpenJoinSociety: () -> Unit,
    onMarkRead: (String) -> Unit,
    onSignOut: () -> Unit,
    onUpdateProfile: (String, String) -> Unit = { _, _ -> },
) {
    val profile = (profileState as? UiState.Success)?.data
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val memberships = (membershipsState as? UiState.Success)?.data.orEmpty()
    val societies = (societiesState as? UiState.Success)?.data.orEmpty()
    var showEditProfile by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = MaterialTheme.shapes.large,
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(profile?.displayName ?: "Flashbook Resident", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        Icon(Icons.Outlined.Verified, contentDescription = "Authenticated", tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                    }
                    Text(profile?.email.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!profile?.phone.isNullOrBlank()) {
                        Text("Phone: ${profile.phone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Role: ${profile?.parsedRole?.label ?: "Customer"}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    OutlinedButton(
                        onClick = { showEditProfile = true },
                        modifier = Modifier.fillMaxWidth().testTag("profile_edit_button"),
                    ) {
                        Text("Edit Profile")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onOpenJoinSociety, modifier = Modifier.weight(1f).testTag("profile_join_society")) {
                            Icon(Icons.Outlined.Apartment, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("My Society")
                        }
                        OutlinedButton(onClick = onSignOut, modifier = Modifier.weight(1f).testTag("sign_out_button")) {
                            Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }
        }

        if (memberships.isNotEmpty()) {
            item { SectionHeader("Society Memberships") }
            items(memberships, key = { it.id }) { m ->
                val soc = societies.firstOrNull { it.id == m.societyId }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text(soc?.name ?: "Society", style = MaterialTheme.typography.titleSmall)
                            Text("Wing ${m.wing} • Flat ${m.flatNumber} (${soc?.area.orEmpty()})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = if (m.parsedStatus == MembershipStatus.VERIFIED) "Verified" else "Waiting for verification",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (m.parsedStatus == MembershipStatus.VERIFIED) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
        }

        item { SectionHeader("Notifications", "Live status & quote updates") }
        if (notifications.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Notifications,
                    title = "You're all caught up",
                    message = "Updates about technician assignments, inspection reports, and repair quotes appear here.",
                )
            }
        } else {
            items(notifications, key = { it.id }) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { if (!item.read) onMarkRead(item.id) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (item.read) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall)
                        Text(item.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (showEditProfile) {
        var nameInput by remember(profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }
        var phoneInput by remember(profile?.phone) { mutableStateOf(profile?.phone.orEmpty()) }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showEditProfile = false },
            title = { Text("Edit Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it; err = null },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_name_input"),
                    )
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it.take(20); err = null },
                        label = { Text("Phone Number (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("profile_phone_input"),
                    )
                    if (err != null) ErrorBanner(err!!)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val v = Validators.validateProfileEdit(nameInput, phoneInput)
                        if (v != null) err = v
                        else {
                            onUpdateProfile(nameInput.trim(), phoneInput.trim())
                            showEditProfile = false
                        }
                    },
                    modifier = Modifier.testTag("profile_save_button"),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfile = false }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateBookingDialog(
    categories: List<ServiceCategory>,
    packages: List<ServicePackage>,
    societies: List<Society>,
    memberships: List<SocietyMembership>,
    userPhone: String = "",
    initialCategory: ServiceCategory?,
    initialPackage: ServicePackage?,
    initialCampaign: GroupBookingCampaign? = null,
    busy: Boolean,
    onDismiss: () -> Unit,
    onOpenProfile: () -> Unit = {},
    onSubmit: (societyId: String, flat: String, categoryId: String, packageId: String, slot: String, issue: String, requiresQuote: Boolean, discountPercent: Double, campaignId: String?) -> Unit,
) {
    val defaultMembership = memberships.firstOrNull { it.parsedStatus == MembershipStatus.VERIFIED } ?: memberships.firstOrNull()
    var selectedCategory by remember {
        mutableStateOf(
            if (initialCampaign != null) categories.firstOrNull { it.id == initialCampaign.categoryId } ?: initialCategory ?: categories.firstOrNull()
            else initialCategory ?: categories.firstOrNull()
        )
    }
    val matchingPackages = packages.filter { it.categoryId == selectedCategory?.id && it.active }
    var selectedPackage by remember(selectedCategory) {
        mutableStateOf(
            when {
                initialCampaign != null && matchingPackages.any { it.id == initialCampaign.packageId } ->
                    matchingPackages.first { it.id == initialCampaign.packageId }
                initialPackage?.categoryId == selectedCategory?.id -> initialPackage
                else -> matchingPackages.firstOrNull()
            }
        )
    }
    var selectedSociety by remember {
        mutableStateOf(
            if (initialCampaign != null) societies.firstOrNull { it.id == initialCampaign.societyId } ?: societies.firstOrNull()
            else societies.firstOrNull { it.id == defaultMembership?.societyId } ?: societies.firstOrNull()
        )
    }
    val activeMembership = memberships.firstOrNull { it.societyId == selectedSociety?.id }
    val isVerifiedMember = activeMembership?.parsedStatus == MembershipStatus.VERIFIED
    val flatNumber = activeMembership?.formattedFlat.orEmpty()
    val hasValidPhone = Validators.isValidPhone(userPhone)
    val todayUtcMillis = remember { SlotFormatter.todayUtcStartMillis() }
    var selectedDateMillis by remember { mutableStateOf(SlotFormatter.tomorrowUtcMillis()) }
    var selectedWindow by remember { mutableStateOf(SlotFormatter.TIME_WINDOWS[1]) }
    var showDatePicker by remember { mutableStateOf(false) }
    val preferredSlot = remember(selectedDateMillis, selectedWindow) {
        SlotFormatter.formatSlot(selectedDateMillis, selectedWindow)
    }
    var issueSummary by remember { mutableStateOf(if (initialCampaign != null) "Group drive: ${initialCampaign.title}" else "") }
    var error by remember { mutableStateOf<String?>(null) }
    val campaignStillMatches = initialCampaign != null &&
        selectedSociety?.id == initialCampaign.societyId &&
        selectedCategory?.id == initialCampaign.categoryId &&
        selectedPackage?.id == initialCampaign.packageId
    val appliedDiscount = if (campaignStillMatches) {
        GroupDiscountCalculator.effectiveDiscountPercent(initialCampaign.participantCount, initialCampaign.minParticipants, initialCampaign.discountPercent)
    } else 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (campaignStillMatches) "Book Group Campaign" else "Book Home Service") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (appliedDiscount > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text(
                            "Group discount unlocked: ${appliedDiscount.toInt()}% off!",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                } else if (initialCampaign != null && !campaignStillMatches) {
                    Text(
                        "Selection changed from campaign — standard pricing will apply.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text("Category", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = selectedCategory?.id == cat.id,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.name.substringBefore(" "), maxLines = 1) },
                        )
                    }
                }
                if (matchingPackages.isNotEmpty()) {
                    Text("Package", style = MaterialTheme.typography.labelLarge)
                    matchingPackages.forEach { pkg ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable { selectedPackage = pkg },
                            color = if (selectedPackage?.id == pkg.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(pkg.title, style = MaterialTheme.typography.titleSmall)
                                    Text(GroupDiscountCalculator.formatInr(pkg.basePrice), style = MaterialTheme.typography.labelSmall)
                                }
                                Text(
                                    if (pkg.requiresQuoteApproval) "Inspection + quote approval required" else "Fixed package • Direct scheduling",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                Text("Society", style = MaterialTheme.typography.labelLarge)
                societies.forEach { soc ->
                    FilterChip(
                        selected = selectedSociety?.id == soc.id,
                        onClick = { selectedSociety = soc },
                        label = { Text("${soc.name} (${soc.area})") },
                    )
                }
                when {
                    isVerifiedMember -> {
                        OutlinedTextField(
                            value = flatNumber,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Verified Flat / Wing No.") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("booking_flat_input"),
                        )
                    }
                    activeMembership != null -> {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth().testTag("booking_waiting_verification"),
                        ) {
                            Text(
                                "Waiting for verification — an admin must verify Wing ${activeMembership.wing}, Flat ${activeMembership.flatNumber} before you can book.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                    else -> {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth().testTag("booking_membership_required"),
                        ) {
                            Text(
                                "Join this society first and wait for admin verification before booking.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                }
                if (hasValidPhone) {
                    OutlinedTextField(
                        value = userPhone.trim(),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Contact Phone") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("booking_phone_readonly"),
                    )
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth().testTag("booking_phone_required"),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                "Add a valid phone number in Profile before booking so the technician can reach you.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            OutlinedButton(
                                onClick = onOpenProfile,
                                modifier = Modifier.testTag("booking_open_profile_button"),
                            ) {
                                Text("Open Profile")
                            }
                        }
                    }
                }
                Text("Preferred Date & Time Window", style = MaterialTheme.typography.labelLarge)
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth().testTag("booking_date_picker_button"),
                ) {
                    Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(SlotFormatter.formatDate(selectedDateMillis))
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(SlotFormatter.TIME_WINDOWS) { window ->
                        FilterChip(
                            selected = selectedWindow == window,
                            onClick = { selectedWindow = window; error = null },
                            label = { Text(window, maxLines = 1) },
                            modifier = Modifier.testTag("booking_window_${window.replace(" ", "_")}"),
                        )
                    }
                }
                Text(
                    text = "Selected slot: $preferredSlot",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("booking_selected_slot"),
                )
                OutlinedTextField(
                    value = issueSummary,
                    onValueChange = { issueSummary = it; error = null },
                    label = { Text("Describe the issue") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("booking_issue_input"),
                )
                if (error != null) ErrorBanner(error!!)
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && selectedCategory != null && selectedPackage != null && selectedSociety != null && isVerifiedMember && hasValidPhone,
                onClick = {
                    val err = Validators.validateBookingInput(
                        selectedSociety?.id.orEmpty(), flatNumber, preferredSlot, issueSummary,
                    )
                    if (err != null) error = err
                    else if (!hasValidPhone) error = "Add a valid phone number in Profile before booking."
                    else onSubmit(
                        selectedSociety!!.id,
                        flatNumber,
                        selectedCategory!!.id,
                        selectedPackage!!.id,
                        preferredSlot,
                        issueSummary,
                        selectedPackage!!.requiresQuoteApproval,
                        appliedDiscount,
                        if (campaignStillMatches) initialCampaign.id else null,
                    )
                },
                modifier = Modifier.testTag("confirm_booking_button"),
            ) {
                Text(
                    when {
                        activeMembership != null && !isVerifiedMember -> "Waiting for verification"
                        !hasValidPhone -> "Phone required"
                        else -> "Confirm Booking"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDateMillis,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis >= todayUtcMillis
            },
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { picked ->
                            if (picked >= todayUtcMillis) selectedDateMillis = picked
                        }
                        showDatePicker = false
                    },
                    modifier = Modifier.testTag("booking_date_confirm"),
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
fun JoinSocietyDialog(
    societies: List<Society>,
    busy: Boolean,
    onDismiss: () -> Unit,
    onJoin: (societyId: String, wing: String, flat: String) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(societies, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) societies
        else societies.filter {
            it.name.lowercase().contains(q) || it.area.lowercase().contains(q) || it.pincode.contains(q)
        }
    }
    var selected by remember { mutableStateOf(societies.firstOrNull()) }
    var wing by remember { mutableStateOf("") }
    var flat by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val effectiveSelected = filtered.firstOrNull { it.id == selected?.id }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Join Your Nanded Society") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Search name, area, or pincode") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("society_search_input"),
                )
                filtered.forEach { soc ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable { selected = soc },
                        color = if (effectiveSelected?.id == soc.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(soc.name, style = MaterialTheme.typography.titleSmall)
                            Text("${soc.area}, ${soc.city} - ${soc.pincode}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    Text("No Nanded societies match your search.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedTextField(value = wing, onValueChange = { wing = it; error = null }, label = { Text("Wing / Block (e.g. A)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = flat, onValueChange = { flat = it; error = null }, label = { Text("Flat Number (e.g. 402)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (error != null) ErrorBanner(error!!)
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && effectiveSelected != null,
                onClick = {
                    val err = Validators.validateMembership(wing, flat)
                    if (err != null) error = err
                    else onJoin(effectiveSelected!!.id, wing, flat)
                },
                modifier = Modifier.testTag("confirm_join_society_button"),
            ) { Text("Save Flat") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
