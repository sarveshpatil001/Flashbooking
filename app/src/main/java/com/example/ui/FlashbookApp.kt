package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewmodel.initializer
import com.example.data.BookingRepository
import com.example.data.CampaignRepository
import com.example.data.CatalogRepository
import com.example.data.FirebaseDatabaseProvider
import com.example.data.signOutUser
import com.example.domain.logic.UiState
import com.example.domain.model.Booking
import com.example.domain.model.GroupBookingCampaign
import com.example.domain.model.ServiceCategory
import com.example.domain.model.ServicePackage
import com.example.domain.model.UserRole
import com.example.ui.screens.AdminOperationsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BookingDetailScreen
import com.example.ui.screens.CreateBookingDialog
import com.example.ui.screens.CustomerBookingsScreen
import com.example.ui.screens.CustomerHomeScreen
import com.example.ui.screens.GroupCampaignsScreen
import com.example.ui.screens.JoinSocietyDialog
import com.example.ui.screens.NotificationsProfileScreen
import com.example.ui.screens.TechnicianWorkbenchScreen
import com.example.ui.viewmodel.FlashbookViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private enum class AppTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Outlined.Home),
    GROUPS("Groups", Icons.Outlined.Groups),
    BOOKINGS("Bookings", Icons.Outlined.CalendarMonth),
    TECH("Jobs", Icons.Outlined.Handyman),
    ADMIN("Admin", Icons.Outlined.AdminPanelSettings),
    PROFILE("Profile", Icons.Outlined.Person),
}

@Composable
fun FlashbookApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val user = currentUser!!
        val uid = user.uid
        key(uid) {
            AuthenticatedFlashbookShell(
                uid = uid,
                email = user.email.orEmpty(),
                displayName = user.displayName.orEmpty(),
                emailVerified = user.isEmailVerified,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedFlashbookShell(
    uid: String,
    email: String,
    displayName: String,
    emailVerified: Boolean,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: FlashbookViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val db = FirebaseDatabaseProvider.getFirestore(context)
                val catalogRepo = CatalogRepository(db)
                val bookingRepo = BookingRepository(db, catalogRepo)
                val campaignRepo = CampaignRepository(db, catalogRepo)
                FlashbookViewModel(
                    currentUserId = uid,
                    currentUserEmail = email,
                    currentUserDisplayName = displayName,
                    emailVerified = emailVerified,
                    catalogRepo = catalogRepo,
                    bookingRepo = bookingRepo,
                    campaignRepo = campaignRepo,
                )
            }
        },
    )

    val userProfile by vm.userProfile.collectAsStateWithLifecycle()
    val effectiveRole by vm.effectiveRole.collectAsStateWithLifecycle()
    val societies by vm.societies.collectAsStateWithLifecycle()
    val memberships by vm.memberships.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val packages by vm.packages.collectAsStateWithLifecycle()
    val technicians by vm.technicians.collectAsStateWithLifecycle()
    val campaigns by vm.campaigns.collectAsStateWithLifecycle()
    val myParticipations by vm.myParticipations.collectAsStateWithLifecycle()
    val notifications by vm.notifications.collectAsStateWithLifecycle()
    val customerBookings by vm.customerBookings.collectAsStateWithLifecycle()
    val customerReports by vm.customerReports.collectAsStateWithLifecycle()
    val customerQuotes by vm.customerQuotes.collectAsStateWithLifecycle()
    val customerPayments by vm.customerPayments.collectAsStateWithLifecycle()
    val techBookings by vm.technicianBookings.collectAsStateWithLifecycle()
    val techReports by vm.technicianReports.collectAsStateWithLifecycle()
    val techQuotes by vm.technicianQuotes.collectAsStateWithLifecycle()
    val techPayments by vm.technicianPayments.collectAsStateWithLifecycle()
    val allUsers by vm.allUsers.collectAsStateWithLifecycle()
    val allBookings by vm.allBookings.collectAsStateWithLifecycle()
    val allQuotes by vm.allQuotes.collectAsStateWithLifecycle()
    val allReports by vm.allReports.collectAsStateWithLifecycle()
    val allPayments by vm.allPayments.collectAsStateWithLifecycle()
    val allComplaints by vm.allComplaints.collectAsStateWithLifecycle()
    val auditLogs by vm.auditLogs.collectAsStateWithLifecycle()
    val allMemberships by vm.allMemberships.collectAsStateWithLifecycle()
    val feedback by vm.feedbackMessage.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearFeedback()
        }
    }

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var selectedBooking by remember { mutableStateOf<Booking?>(null) }
    var showCreateBooking by remember { mutableStateOf(false) }
    var bookingInitCategory by remember { mutableStateOf<ServiceCategory?>(null) }
    var bookingInitPackage by remember { mutableStateOf<ServicePackage?>(null) }
    var bookingInitCampaign by remember { mutableStateOf<GroupBookingCampaign?>(null) }
    var showJoinSociety by remember { mutableStateOf(false) }

    val myCommission = remember(technicians, uid) {
        (technicians as? UiState.Success)?.data.orEmpty()
            .firstOrNull { it.userId == uid }?.commissionPercent ?: 15.0
    }

    val visibleTabs = remember(effectiveRole, vm.isBootstrapAdmin, userProfile) {
        val serverRole = (userProfile as? UiState.Success)?.data?.parsedRole ?: UserRole.CUSTOMER
        buildList {
            add(AppTab.HOME)
            add(AppTab.GROUPS)
            add(AppTab.BOOKINGS)
            if (vm.isBootstrapAdmin || serverRole == UserRole.TECHNICIAN || serverRole == UserRole.ADMIN) {
                add(AppTab.TECH)
            }
            if (vm.isBootstrapAdmin || serverRole == UserRole.ADMIN) {
                add(AppTab.ADMIN)
            }
            add(AppTab.PROFILE)
        }
    }

    if (selectedBooking != null) {
        val liveBooking = ((customerBookings as? UiState.Success)?.data.orEmpty() +
            (techBookings as? UiState.Success)?.data.orEmpty() +
            (allBookings as? UiState.Success)?.data.orEmpty())
            .firstOrNull { it.id == selectedBooking!!.id } ?: selectedBooking!!
        val socName = (societies as? UiState.Success)?.data.orEmpty().firstOrNull { it.id == liveBooking.societyId }?.name ?: "Nanded Society"
        val catName = (categories as? UiState.Success)?.data.orEmpty().firstOrNull { it.id == liveBooking.categoryId }?.name ?: "Home Service"
        val pkgObj = (packages as? UiState.Success)?.data.orEmpty().firstOrNull { it.id == liveBooking.packageId }
        val pkgName = pkgObj?.title ?: "Service Package"
        val report = ((customerReports as? UiState.Success)?.data.orEmpty() +
            (techReports as? UiState.Success)?.data.orEmpty() +
            (allReports as? UiState.Success)?.data.orEmpty())
            .filter { it.bookingId == liveBooking.id }
            .maxByOrNull { it.createdAt?.seconds ?: 0L }
        val quote = ((customerQuotes as? UiState.Success)?.data.orEmpty() +
            (techQuotes as? UiState.Success)?.data.orEmpty() +
            (allQuotes as? UiState.Success)?.data.orEmpty())
            .filter { it.bookingId == liveBooking.id }
            .maxByOrNull { it.createdAt?.seconds ?: 0L }
        val payment = ((customerPayments as? UiState.Success)?.data.orEmpty() +
            (techPayments as? UiState.Success)?.data.orEmpty() +
            (allPayments as? UiState.Success)?.data.orEmpty())
            .firstOrNull { it.bookingId == liveBooking.id }

        BookingDetailScreen(
            booking = liveBooking,
            role = effectiveRole,
            societyName = socName,
            categoryName = catName,
            packageName = pkgName,
            packageBasePrice = pkgObj?.basePrice ?: 0.0,
            report = report,
            quote = quote,
            payment = payment,
            busy = busy,
            onBack = { selectedBooking = null },
            onApproveQuote = { approve -> quote?.let { vm.respondToQuote(liveBooking, it, approve) } },
            onTransition = { target, notes -> vm.transitionBooking(liveBooking, target, notes) },
            onLogPayment = { mode, ref, amount -> vm.logPayment(liveBooking, amount, mode, ref) },
            onSubmitReview = { rating, comment -> vm.submitReview(liveBooking, rating, comment) },
            onSubmitComplaint = { cat, desc -> vm.submitComplaint(liveBooking, cat, desc) },
            onConfirmCashReceived = { payment?.let { vm.confirmCashReceived(it) } },
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Flashbook", style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = MaterialTheme.shapes.small,
                            ) {
                                Text(
                                    text = "Nanded",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    },
                    actions = {
                        if (currentTab == AppTab.HOME && (categories as? UiState.Success)?.data?.isNotEmpty() == true) {
                            TextButton(
                                onClick = {
                                    bookingInitCategory = null
                                    bookingInitPackage = null
                                    bookingInitCampaign = null
                                    showCreateBooking = true
                                },
                                modifier = Modifier.testTag("top_bar_book_button"),
                            ) { Text("Book") }
                        }
                    },
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        visibleTabs.forEach { tab ->
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = {
                                    currentTab = tab
                                    if (tab == AppTab.ADMIN) vm.switchViewMode(UserRole.ADMIN)
                                    else if (tab == AppTab.TECH) vm.switchViewMode(UserRole.TECHNICIAN)
                                    else vm.switchViewMode(UserRole.CUSTOMER)
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        visibleTabs.forEach { tab ->
                            NavigationRailItem(
                                selected = currentTab == tab,
                                onClick = {
                                    currentTab = tab
                                    if (tab == AppTab.ADMIN) vm.switchViewMode(UserRole.ADMIN)
                                    else if (tab == AppTab.TECH) vm.switchViewMode(UserRole.TECHNICIAN)
                                    else vm.switchViewMode(UserRole.CUSTOMER)
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxSize(), verticalArrangement = Arrangement.Top) {
                    when (currentTab) {
                        AppTab.HOME -> CustomerHomeScreen(
                            societiesState = societies,
                            membershipsState = memberships,
                            categoriesState = categories,
                            packagesState = packages,
                            bookingsState = customerBookings,
                            campaignsState = campaigns,
                            isBootstrapAdmin = vm.isBootstrapAdmin,
                            onSeedCatalog = vm::seedNandedCatalog,
                            onOpenBookingFlow = { cat, pkg, camp: GroupBookingCampaign? ->
                                bookingInitCategory = cat
                                bookingInitPackage = pkg
                                bookingInitCampaign = camp
                                showCreateBooking = true
                            },
                            onOpenCampaigns = { currentTab = AppTab.GROUPS },
                            onOpenJoinSociety = { showJoinSociety = true },
                            onOpenBookingDetail = { selectedBooking = it },
                        )
                        AppTab.GROUPS -> GroupCampaignsScreen(
                            campaignsState = campaigns,
                            participationsState = myParticipations,
                            societiesState = societies,
                            membershipsState = memberships,
                            busy = busy,
                            onJoinCampaign = vm::joinCampaign,
                            onLeaveCampaign = vm::leaveCampaign,
                            onBookFromCampaign = { camp ->
                                bookingInitCampaign = camp
                                bookingInitCategory = null
                                bookingInitPackage = null
                                showCreateBooking = true
                            },
                            onOpenJoinSociety = { showJoinSociety = true },
                        )
                        AppTab.BOOKINGS -> CustomerBookingsScreen(
                            bookingsState = customerBookings,
                            categoriesState = categories,
                            societiesState = societies,
                            onOpenDetail = { selectedBooking = it },
                            onBookNow = {
                                bookingInitCategory = null
                                bookingInitPackage = null
                                bookingInitCampaign = null
                                showCreateBooking = true
                            },
                        )
                        AppTab.TECH -> TechnicianWorkbenchScreen(
                            jobsState = techBookings,
                            paymentsState = techPayments,
                            societiesState = societies,
                            commissionPercent = myCommission,
                            busy = busy,
                            onOpenDetail = { selectedBooking = it },
                            onTransition = { bk, status, notes -> vm.transitionBooking(bk, status, notes) },
                            onSubmitInspection = { bk, diag, sev, findings, rec -> vm.submitInspection(bk, diag, sev, findings, rec) },
                            onSubmitQuote = { bk, items, sub, notes -> vm.submitQuote(bk, items, sub, notes) },
                        )
                        AppTab.ADMIN -> AdminOperationsScreen(
                            allBookingsState = allBookings,
                            societiesState = societies,
                            categoriesState = categories,
                            packagesState = packages,
                            techniciansState = technicians,
                            usersState = allUsers,
                            quotesState = allQuotes,
                            paymentsState = allPayments,
                            complaintsState = allComplaints,
                            auditLogsState = auditLogs,
                            busy = busy,
                            onSeedCatalog = vm::seedNandedCatalog,
                            onAssignTech = { bk, techId, notes -> vm.assignTechnician(bk, techId, notes) },
                            onToggleTechVerified = vm::toggleTechnicianVerified,
                            onPromoteUser = { user, role -> vm.updateUserRole(user, role) },
                            onCreateSociety = { name, area, pin, flats -> vm.createSociety(name, area, pin, flats) },
                            onCreateCategory = { name, desc, icon, fee, order -> vm.createCategory(name, desc, icon, fee, order) },
                            onCreateCampaign = { s, c, p, t, d, min, goal, disc, dl -> vm.createCampaign(s, c, p, t, d, min, goal, disc, dl) },
                            onResolveComplaint = { comp, st, notes -> vm.resolveComplaint(comp, st, notes) },
                            onUpdatePaymentStatus = { pay, status ->
                                val techComm = (technicians as? UiState.Success)?.data.orEmpty()
                                    .firstOrNull { it.userId == pay.technicianId }?.commissionPercent ?: 15.0
                                vm.updatePaymentStatus(pay, status, techComm)
                            },
                            onOpenDetail = { selectedBooking = it },
                            membershipsState = allMemberships,
                            campaignsState = campaigns,
                            onVerifyMembership = { memId, st -> vm.updateMembershipStatus(memId, st) },
                            onCreatePackage = { catId, title, desc, price, reqQuote, mins ->
                                vm.createPackage(catId, title, desc, price, reqQuote, mins)
                            },
                            onUpdateCampaignStatus = { camp, st -> vm.updateCampaignStatus(camp, st) },
                            onEditTechnician = { uid, name, specs, exp, ver, comm, phone ->
                                vm.upsertTechnicianProfile(uid, name, specs, exp, ver, comm, phone)
                            },
                        )
                        AppTab.PROFILE -> NotificationsProfileScreen(
                            profileState = userProfile,
                            notificationsState = notifications,
                            membershipsState = memberships,
                            societiesState = societies,
                            onOpenJoinSociety = { showJoinSociety = true },
                            onMarkRead = vm::markNotificationRead,
                            onSignOut = {
                                signOutUser(credentialManager, scope)
                            },
                            onUpdateProfile = { name, phone ->
                                val activeSoc = (userProfile as? UiState.Success)?.data?.activeSocietyId
                                vm.updateProfile(name, phone, activeSoc)
                            },
                        )
                    }
                }
            }
        }
    }

    if (showCreateBooking) {
        val catList = (categories as? UiState.Success)?.data.orEmpty()
        val pkgList = (packages as? UiState.Success)?.data.orEmpty()
        val socList = (societies as? UiState.Success)?.data.orEmpty()
        val memList = (memberships as? UiState.Success)?.data.orEmpty()
        val phone = (userProfile as? UiState.Success)?.data?.phone.orEmpty()
        CreateBookingDialog(
            categories = catList,
            packages = pkgList,
            societies = socList,
            memberships = memList,
            userPhone = phone,
            initialCategory = bookingInitCategory,
            initialPackage = bookingInitPackage,
            initialCampaign = bookingInitCampaign,
            busy = busy,
            onDismiss = {
                showCreateBooking = false
                bookingInitCampaign = null
            },
            onOpenProfile = {
                showCreateBooking = false
                bookingInitCampaign = null
                currentTab = AppTab.PROFILE
            },
            onSubmit = { socId, flat, catId, pkgId, slot, issue, reqQuote, discountPercent, campaignId ->
                vm.createBooking(socId, flat, catId, pkgId, slot, issue, reqQuote, discountPercent, campaignId, customerPhone = phone) {
                    showCreateBooking = false
                    bookingInitCampaign = null
                    currentTab = AppTab.BOOKINGS
                }
            },
        )
    }

    if (showJoinSociety) {
        val socList = (societies as? UiState.Success)?.data.orEmpty()
        JoinSocietyDialog(
            societies = socList,
            busy = busy,
            onDismiss = { showJoinSociety = false },
            onJoin = { socId, wing, flat ->
                vm.joinSociety(socId, wing, flat) {
                    showJoinSociety = false
                }
            },
        )
    }
}
