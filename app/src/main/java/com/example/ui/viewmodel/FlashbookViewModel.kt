package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BOOTSTRAP_ADMIN_EMAIL
import com.example.data.BookingRepository
import com.example.data.CampaignRepository
import com.example.data.CatalogRepository
import com.example.data.friendlyErrorMessage
import com.example.domain.logic.MutationOutcome
import com.example.domain.logic.OFFLINE_QUEUED_MESSAGE
import com.example.domain.logic.UiState
import com.example.domain.logic.runWithOfflineTimeout
import com.example.domain.model.AuditLog
import com.example.domain.model.Booking
import com.example.domain.model.BookingStatus
import com.example.domain.model.CampaignStatus
import com.example.domain.model.Complaint
import com.example.domain.model.ComplaintStatus
import com.example.domain.model.GroupBookingCampaign
import com.example.domain.model.GroupBookingParticipant
import com.example.domain.model.InspectionReport
import com.example.domain.model.MembershipStatus
import com.example.domain.model.NotificationItem
import com.example.domain.model.PaymentMode
import com.example.domain.model.PaymentRecord
import com.example.domain.model.PaymentStatus
import com.example.domain.model.RepairQuote
import com.example.domain.model.ServiceCategory
import com.example.domain.model.ServicePackage
import com.example.domain.model.SeverityLevel
import com.example.domain.model.Society
import com.example.domain.model.SocietyMembership
import com.example.domain.model.TechnicianProfile
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class FlashbookViewModel(
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserDisplayName: String,
    val emailVerified: Boolean,
    private val catalogRepo: CatalogRepository,
    private val bookingRepo: BookingRepository,
    private val campaignRepo: CampaignRepository,
) : ViewModel() {

    val isBootstrapAdmin: Boolean =
        emailVerified && currentUserEmail.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isErrorFeedback = MutableStateFlow(false)
    val isErrorFeedback: StateFlow<Boolean> = _isErrorFeedback.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _activeRoleOverride = MutableStateFlow<UserRole?>(null)
    val activeRoleOverride: StateFlow<UserRole?> = _activeRoleOverride.asStateFlow()

    init {
        viewModelScope.launch {
            catalogRepo.ensureUserProfile(
                uid = currentUserId,
                displayName = currentUserDisplayName,
                email = currentUserEmail,
                isBootstrapAdmin = isBootstrapAdmin,
            ).onFailure { err ->
                postError(friendlyErrorMessage(err, "Could not load account profile."))
            }
        }
    }

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error(friendlyErrorMessage(firestoreError ?: error, "Failed to load $label.")))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading,
            )

    val userProfile: StateFlow<UiState<UserProfile?>> =
        catalogRepo.observeUserProfile(currentUserId).toUiState("profile")

    val effectiveRole: StateFlow<UserRole> =
        userProfile.flatMapLatest { state ->
            val profileRole = (state as? UiState.Success)?.data?.parsedRole ?: UserRole.CUSTOMER
            val resolved = when {
                isBootstrapAdmin -> UserRole.ADMIN
                else -> profileRole
            }
            _activeRoleOverride.map { override ->
                // Non-admins can NEVER elevate role above server-assigned role
                if (resolved == UserRole.ADMIN && override != null) override
                else if (resolved == UserRole.TECHNICIAN && override == UserRole.CUSTOMER) override
                else resolved
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), if (isBootstrapAdmin) UserRole.ADMIN else UserRole.CUSTOMER)

    val societies: StateFlow<UiState<List<Society>>> =
        catalogRepo.observeSocieties(currentUserId).toUiState("societies")

    val memberships: StateFlow<UiState<List<SocietyMembership>>> =
        catalogRepo.observeMyMemberships(currentUserId).toUiState("memberships")

    val categories: StateFlow<UiState<List<ServiceCategory>>> =
        catalogRepo.observeCategories(currentUserId).toUiState("categories")

    val packages: StateFlow<UiState<List<ServicePackage>>> =
        catalogRepo.observePackages(currentUserId).toUiState("packages")

    val technicians: StateFlow<UiState<List<TechnicianProfile>>> =
        effectiveRole.flatMapLatest { role ->
            when {
                isBootstrapAdmin || role == UserRole.ADMIN -> catalogRepo.observeTechnicians(currentUserId)
                role == UserRole.TECHNICIAN -> catalogRepo.observeMyTechnicianProfile(currentUserId).map { listOfNotNull(it) }
                else -> flowOf(emptyList())
            }
        }.toUiState("technicians")

    val campaigns: StateFlow<UiState<List<GroupBookingCampaign>>> =
        campaignRepo.observeCampaigns(currentUserId).toUiState("campaigns")

    val myParticipations: StateFlow<UiState<List<GroupBookingParticipant>>> =
        campaignRepo.observeMyParticipations(currentUserId).toUiState("campaign participations")

    val notifications: StateFlow<UiState<List<NotificationItem>>> =
        catalogRepo.observeNotifications(currentUserId).toUiState("notifications")

    val customerBookings: StateFlow<UiState<List<Booking>>> =
        bookingRepo.observeCustomerBookings(currentUserId).toUiState("bookings")

    val customerReports: StateFlow<UiState<List<InspectionReport>>> =
        bookingRepo.observeInspectionReportsForCustomer(currentUserId).toUiState("inspection reports")

    val customerQuotes: StateFlow<UiState<List<RepairQuote>>> =
        bookingRepo.observeQuotesForCustomer(currentUserId).toUiState("repair quotes")

    val customerPayments: StateFlow<UiState<List<PaymentRecord>>> =
        bookingRepo.observePaymentsForCustomer(currentUserId).toUiState("payments")

    val customerComplaints: StateFlow<UiState<List<Complaint>>> =
        bookingRepo.observeCustomerComplaints(currentUserId).toUiState("complaints")

    val technicianBookings: StateFlow<UiState<List<Booking>>> =
        effectiveRole.flatMapLatest { role ->
            if (role == UserRole.TECHNICIAN || role == UserRole.ADMIN) {
                bookingRepo.observeTechnicianBookings(currentUserId)
            } else flowOf(emptyList())
        }.toUiState("assigned jobs")

    val technicianReports: StateFlow<UiState<List<InspectionReport>>> =
        effectiveRole.flatMapLatest { role ->
            if (role == UserRole.TECHNICIAN || role == UserRole.ADMIN) {
                bookingRepo.observeInspectionReportsForTech(currentUserId)
            } else flowOf(emptyList())
        }.toUiState("inspection reports")

    val technicianQuotes: StateFlow<UiState<List<RepairQuote>>> =
        effectiveRole.flatMapLatest { role ->
            if (role == UserRole.TECHNICIAN || role == UserRole.ADMIN) {
                bookingRepo.observeQuotesForTech(currentUserId)
            } else flowOf(emptyList())
        }.toUiState("quotes")

    val technicianPayments: StateFlow<UiState<List<PaymentRecord>>> =
        effectiveRole.flatMapLatest { role ->
            if (role == UserRole.TECHNICIAN || role == UserRole.ADMIN) {
                bookingRepo.observePaymentsForTech(currentUserId)
            } else flowOf(emptyList())
        }.toUiState("technician payments")

    // Admin-scoped streams (instantiated strictly when effectiveRole == ADMIN or bootstrap admin)
    val allUsers: StateFlow<UiState<List<UserProfile>>> =
        effectiveRole.flatMapLatest { role ->
            if (isBootstrapAdmin || role == UserRole.ADMIN) catalogRepo.observeAllUsers(currentUserId)
            else flowOf(emptyList())
        }.toUiState("users")

    val allBookings: StateFlow<UiState<List<Booking>>> =
        effectiveRole.flatMapLatest { role ->
            if (isBootstrapAdmin || role == UserRole.ADMIN) bookingRepo.observeAllBookings(currentUserId)
            else flowOf(emptyList())
        }.toUiState("all bookings")

    val allQuotes: StateFlow<UiState<List<RepairQuote>>> =
        effectiveRole.flatMapLatest { role ->
            if (isBootstrapAdmin || role == UserRole.ADMIN) bookingRepo.observeAllQuotes(currentUserId)
            else flowOf(emptyList())
        }.toUiState("all quotes")

    val allReports: StateFlow<UiState<List<InspectionReport>>> =
        effectiveRole.flatMapLatest { role ->
            if (isBootstrapAdmin || role == UserRole.ADMIN) bookingRepo.observeAllInspectionReports(currentUserId)
            else flowOf(emptyList())
        }.toUiState("all reports")

    val allPayments: StateFlow<UiState<List<PaymentRecord>>> =
        effectiveRole.flatMapLatest { role ->
            if (isBootstrapAdmin || role == UserRole.ADMIN) bookingRepo.observeAllPayments(currentUserId)
            else flowOf(emptyList())
        }.toUiState("all payments")

    val allComplaints: StateFlow<UiState<List<Complaint>>> =
        effectiveRole.flatMapLatest { role ->
            if (isBootstrapAdmin || role == UserRole.ADMIN) bookingRepo.observeAllComplaints(currentUserId)
            else flowOf(emptyList())
        }.toUiState("all complaints")

    val auditLogs: StateFlow<UiState<List<AuditLog>>> =
        effectiveRole.flatMapLatest { role ->
            if (isBootstrapAdmin || role == UserRole.ADMIN) catalogRepo.observeAuditLogs(currentUserId)
            else flowOf(emptyList())
        }.toUiState("audit logs")

    val allMemberships: StateFlow<UiState<List<SocietyMembership>>> =
        effectiveRole.flatMapLatest { role ->
            if (isBootstrapAdmin || role == UserRole.ADMIN) catalogRepo.observeAllMemberships(currentUserId)
            else flowOf(emptyList())
        }.toUiState("society memberships")

    fun switchViewMode(role: UserRole) {
        _activeRoleOverride.value = role
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    private fun postSuccess(message: String) {
        _isErrorFeedback.value = false
        _feedbackMessage.value = message
    }

    private fun postError(message: String) {
        _isErrorFeedback.value = true
        _feedbackMessage.value = message
    }

    private val queuedMutationTimestamps = mutableMapOf<String, Long>()

    private fun launchMutation(successMessage: String, block: suspend () -> Result<*>, onSuccess: () -> Unit = {}) {
        if (_busy.value) return
        val now = System.currentTimeMillis()
        val lastQueuedAt = queuedMutationTimestamps[successMessage]
        if (lastQueuedAt != null && now - lastQueuedAt < 60_000L) {
            postSuccess(OFFLINE_QUEUED_MESSAGE)
            return
        }
        viewModelScope.launch {
            _busy.value = true
            try {
                when (val outcome = runWithOfflineTimeout(successMessage = successMessage, block = block)) {
                    is MutationOutcome.Success -> {
                        queuedMutationTimestamps.remove(successMessage)
                        postSuccess(outcome.message)
                        onSuccess()
                    }
                    is MutationOutcome.QueuedOffline -> {
                        queuedMutationTimestamps[successMessage] = System.currentTimeMillis()
                        postSuccess(outcome.message)
                        // Keep dialog open with user's typed text until server acknowledges sync.
                    }
                    is MutationOutcome.Failure -> {
                        postError(friendlyErrorMessage(outcome.error))
                    }
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun seedNandedCatalog() = launchMutation(
        successMessage = "Nanded societies, services, and campaigns initialized.",
        block = { catalogRepo.seedNandedCatalog() },
    )

    fun updateProfile(displayName: String, phone: String, societyId: String?) = launchMutation(
        successMessage = "Profile updated.",
        block = { catalogRepo.updateProfile(displayName, phone, societyId) },
    )

    fun joinSociety(societyId: String, wing: String, flatNumber: String, onDone: () -> Unit = {}) = launchMutation(
        successMessage = "Society membership submitted.",
        block = { catalogRepo.joinSociety(societyId, wing, flatNumber) },
        onSuccess = onDone,
    )

    fun createBooking(
        societyId: String,
        flatNumber: String,
        categoryId: String,
        packageId: String,
        preferredSlot: String,
        issueSummary: String,
        requiresQuoteApproval: Boolean,
        discountPercent: Double = 0.0,
        campaignId: String? = null,
        customerPhone: String = "",
        onDone: () -> Unit = {},
    ) = launchMutation(
        successMessage = "Booking request submitted.",
        block = {
            val phone = customerPhone.ifBlank { (userProfile.value as? UiState.Success)?.data?.phone.orEmpty() }
            bookingRepo.createBooking(
                societyId, flatNumber, phone, categoryId, packageId,
                preferredSlot, issueSummary, requiresQuoteApproval, discountPercent, campaignId,
            )
        },
        onSuccess = onDone,
    )

    fun transitionBooking(booking: Booking, target: BookingStatus, completionNotes: String? = null, onDone: () -> Unit = {}) = launchMutation(
        successMessage = "Updated to ${target.label}.",
        block = { bookingRepo.transitionBookingStatus(booking, target, effectiveRole.value, completionNotes) },
        onSuccess = onDone,
    )

    fun respondToQuote(booking: Booking, quote: RepairQuote, approve: Boolean, onDone: () -> Unit = {}) = launchMutation(
        successMessage = if (approve) "Quote approved. Ready to schedule." else "Quote rejected.",
        block = { bookingRepo.respondToQuote(booking, quote, approve) },
        onSuccess = onDone,
    )

    fun submitInspection(
        booking: Booking,
        diagnosis: String,
        severity: SeverityLevel,
        findings: List<String>,
        recommendedAction: String,
        onDone: () -> Unit = {},
    ) = launchMutation(
        successMessage = "Inspection report saved.",
        block = { bookingRepo.submitInspectionReport(booking, diagnosis, severity, findings, recommendedAction) },
        onSuccess = onDone,
    )

    fun submitQuote(
        booking: Booking,
        lineItems: List<String>,
        subtotal: Double,
        notes: String,
        onDone: () -> Unit = {},
    ) = launchMutation(
        successMessage = "Repair quote sent for customer approval.",
        block = { bookingRepo.submitRepairQuote(booking, lineItems, subtotal, notes) },
        onSuccess = onDone,
    )

    fun logPayment(booking: Booking, amount: Double, mode: PaymentMode, referenceCode: String, onDone: () -> Unit = {}) = launchMutation(
        successMessage = "Payment reference logged for verification.",
        block = { bookingRepo.logPaymentReference(booking, amount, mode, referenceCode) },
        onSuccess = onDone,
    )

    fun updatePaymentStatus(payment: PaymentRecord, newStatus: PaymentStatus, commissionPercent: Double = 15.0) = launchMutation(
        successMessage = "Payment marked ${newStatus.label}.",
        block = { bookingRepo.updatePaymentStatusAsAdmin(payment, newStatus, commissionPercent) },
    )

    fun confirmCashReceived(payment: PaymentRecord) = launchMutation(
        successMessage = "Cash receipt confirmed. Waiting for admin verification.",
        block = { bookingRepo.confirmCashReceived(payment) },
    )

    fun submitReview(booking: Booking, rating: Int, comment: String, onDone: () -> Unit = {}) = launchMutation(
        successMessage = "Thank you for reviewing the service.",
        block = { bookingRepo.submitReview(booking, rating, comment) },
        onSuccess = onDone,
    )

    fun submitComplaint(booking: Booking, category: String, description: String, onDone: () -> Unit = {}) = launchMutation(
        successMessage = "Complaint submitted to Flashbook quality team.",
        block = { bookingRepo.submitComplaint(booking, category, description) },
        onSuccess = onDone,
    )

    fun resolveComplaint(complaint: Complaint, status: ComplaintStatus, notes: String, onDone: () -> Unit = {}) = launchMutation(
        successMessage = "Complaint updated to ${status.label}.",
        block = { bookingRepo.resolveComplaint(complaint, status, notes) },
        onSuccess = onDone,
    )

    fun joinCampaign(campaign: GroupBookingCampaign, flatNumber: String, onDone: () -> Unit = {}) = launchMutation(
        successMessage = "Joined ${campaign.title}!",
        block = { campaignRepo.joinCampaign(campaign, flatNumber) },
        onSuccess = onDone,
    )

    fun leaveCampaign(campaign: GroupBookingCampaign) = launchMutation(
        successMessage = "Left group campaign.",
        block = { campaignRepo.leaveCampaign(campaign) },
    )

    fun createSociety(name: String, area: String, pincode: String, totalFlats: Int, onDone: () -> Unit = {}) = launchMutation(
        successMessage = "Society added to Nanded directory.",
        block = { catalogRepo.createSociety(name, area, pincode, totalFlats) },
        onSuccess = onDone,
    )

    fun createCategory(name: String, description: String, iconKey: String, fee: Double, sortOrder: Int, onDone: () -> Unit = {}) = launchMutation(
        successMessage = "Service category added.",
        block = { catalogRepo.createCategory(name, description, iconKey, fee, sortOrder) },
        onSuccess = onDone,
    )

    fun createPackage(
        categoryId: String,
        title: String,
        description: String,
        basePrice: Double,
        requiresQuoteApproval: Boolean,
        estimatedMinutes: Int,
        onDone: () -> Unit = {},
    ) = launchMutation(
        successMessage = "Service package added.",
        block = { catalogRepo.createPackage(categoryId, title, description, basePrice, requiresQuoteApproval, estimatedMinutes) },
        onSuccess = onDone,
    )

    fun updateMembershipStatus(membershipId: String, status: MembershipStatus) = launchMutation(
        successMessage = "Membership marked ${status.label}.",
        block = { catalogRepo.updateMembershipStatus(membershipId, status) },
    )

    fun updateCampaignStatus(campaign: GroupBookingCampaign, status: CampaignStatus) = launchMutation(
        successMessage = "Campaign marked ${status.label}.",
        block = { campaignRepo.updateCampaignStatus(campaign, status) },
    )

    fun createCampaign(
        societyId: String,
        categoryId: String,
        packageId: String,
        title: String,
        description: String,
        minP: Int,
        targetP: Int,
        discount: Double,
        deadline: String,
        onDone: () -> Unit = {},
    ) = launchMutation(
        successMessage = "Group campaign launched.",
        block = { campaignRepo.createCampaign(societyId, categoryId, packageId, title, description, minP, targetP, discount, deadline) },
        onSuccess = onDone,
    )

    fun assignTechnician(booking: Booking, techUid: String, notes: String, onDone: () -> Unit = {}) = launchMutation(
        successMessage = "Technician assigned to ${booking.bookingCode}.",
        block = { bookingRepo.assignTechnician(booking, techUid, notes) },
        onSuccess = onDone,
    )

    fun toggleTechnicianVerified(techUid: String, verified: Boolean) = launchMutation(
        successMessage = if (verified) "Technician verified." else "Technician unverified.",
        block = { catalogRepo.toggleTechnicianVerified(techUid, verified) },
    )

    fun upsertTechnicianProfile(
        techUid: String,
        displayName: String,
        specializations: List<String>,
        experienceYears: Int,
        verified: Boolean,
        commissionPercent: Double,
        phone: String = "",
        onDone: () -> Unit = {},
    ) = launchMutation(
        successMessage = "Technician profile saved.",
        block = { catalogRepo.upsertTechnicianProfile(techUid, displayName, specializations, experienceYears, verified, commissionPercent, phone) },
        onSuccess = onDone,
    )

    fun updateUserRole(user: UserProfile, role: UserRole) = launchMutation(
        successMessage = "User role updated to ${role.label}.",
        block = {
            val res = catalogRepo.updateUserRoleAsAdmin(user.userId, role)
            if (res.isSuccess && role == UserRole.TECHNICIAN) {
                catalogRepo.ensureTechnicianProfileExists(
                    techUid = user.userId,
                    displayName = user.displayName,
                )
            } else res
        },
    )

    fun markNotificationRead(id: String) {
        viewModelScope.launch { catalogRepo.markNotificationRead(id) }
    }
}
