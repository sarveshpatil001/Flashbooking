package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.domain.logic.UiState
import com.example.domain.model.Booking
import com.example.domain.model.BookingStatus
import com.example.domain.model.CampaignStatus
import com.example.domain.model.GroupBookingCampaign
import com.example.domain.model.GroupBookingParticipant
import com.example.domain.model.MembershipStatus
import com.example.domain.model.PaymentRecord
import com.example.domain.model.PaymentStatus
import com.example.domain.model.QuoteStatus
import com.example.domain.model.RepairQuote
import com.example.domain.model.ServiceCategory
import com.example.domain.model.Society
import com.example.domain.model.SocietyMembership
import com.example.domain.model.TechnicianProfile
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.ui.screens.AdminOperationsScreen
import com.example.ui.screens.BookingDetailScreen
import com.example.ui.screens.GroupCampaignsScreen
import com.example.ui.screens.NotificationsProfileScreen
import com.example.ui.screens.TechnicianWorkbenchScreen
import com.example.ui.theme.FlashbookTheme
import androidx.compose.ui.test.performTextClearance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FlashbookUiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `customer sees pending quote and can tap Approve Quote`() {
        var approved = false
        val booking = Booking(
            id = "bk_1",
            bookingCode = "FB-2026-4412",
            customerId = "cust_1",
            societyId = "soc_godavari",
            flatNumber = "A-402",
            categoryId = "cat_ac",
            packageId = "pkg_ac_inspect",
            status = BookingStatus.QUOTE_SUBMITTED.name,
            preferredSlot = "Tomorrow 10 AM",
            issueSummary = "Split AC not cooling well",
            quotedAmount = 1800.0,
            discountPercent = 10.0,
            requiresQuoteApproval = true,
        )
        val quote = RepairQuote(
            id = "q_1",
            bookingId = "bk_1",
            technicianId = "tech_1",
            customerId = "cust_1",
            lineItems = listOf("Coil cleaning - Rs 500", "R32 top-up - Rs 1500"),
            subtotal = 2000.0,
            discountAmount = 200.0,
            finalTotal = 1800.0,
            status = QuoteStatus.PENDING.name,
        )

        composeTestRule.setContent {
            FlashbookTheme {
                BookingDetailScreen(
                    booking = booking,
                    role = UserRole.CUSTOMER,
                    societyName = "Godavari Heights",
                    categoryName = "AC Repair & Servicing",
                    packageName = "AC Cooling Inspection",
                    report = null,
                    quote = quote,
                    payment = null,
                    busy = false,
                    onBack = {},
                    onApproveQuote = { if (it) approved = true },
                    onTransition = { _, _ -> },
                    onLogPayment = { _, _, _ -> },
                    onSubmitReview = { _, _ -> },
                    onSubmitComplaint = { _, _ -> },
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("FB-2026-4412").assertIsDisplayed()
        composeTestRule.onNodeWithTag("approve_quote_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("approve_quote_button").performClick()
        assertTrue("Expected Approve Quote callback to fire", approved)
    }

    @Test
    fun `technician workbench enforces Start Inspection and displays net payout`() {
        val booking = Booking(
            id = "bk_t1",
            bookingCode = "FB-2026-7710",
            customerId = "cust_1",
            societyId = "soc_godavari",
            flatNumber = "B-204",
            categoryId = "cat_ac",
            packageId = "pkg_ac_inspect",
            assignedTechnicianId = "tech_1",
            status = BookingStatus.ASSIGNED.name,
            preferredSlot = "Today 4 PM",
            issueSummary = "Outdoor fan rattling",
            requiresQuoteApproval = true,
        )
        val verifiedPayment = PaymentRecord(
            id = "pay_1",
            bookingId = "bk_prev",
            customerId = "cust_1",
            technicianId = "tech_1",
            amount = 1000.0,
            commissionAmount = 150.0,
            status = PaymentStatus.VERIFIED.name,
        )
        val society = Society(id = "soc_godavari", name = "Godavari Heights", area = "Vazirabad", pincode = "431601")

        composeTestRule.setContent {
            FlashbookTheme {
                TechnicianWorkbenchScreen(
                    jobsState = UiState.Success(listOf(booking)),
                    paymentsState = UiState.Success(listOf(verifiedPayment)),
                    societiesState = UiState.Success(listOf(society)),
                    commissionPercent = 15.0,
                    busy = false,
                    onOpenDetail = {},
                    onTransition = { _, _, _ -> },
                    onSubmitInspection = { _, _, _, _, _ -> },
                    onSubmitQuote = { _, _, _, _ -> },
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("₹850").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tech_workbench_list")
            .performScrollToNode(hasTestTag("tech_start_inspection_FB-2026-7710"))
        composeTestRule.onNodeWithTag("tech_start_inspection_FB-2026-7710").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tech_mark_done_FB-2026-7710").assertDoesNotExist()
        composeTestRule.onNodeWithTag("tech_start_repair_FB-2026-7710").assertDoesNotExist()
    }

    @Test
    fun `group campaigns screen filters by area and allows booking unlocked drive`() {
        var bookedCampaignId: String? = null
        val societies = listOf(
            Society(id = "soc_1", name = "Godavari Heights", area = "Vazirabad", pincode = "431601"),
            Society(id = "soc_2", name = "Sahyadri Residency", area = "Taroda Bk", pincode = "431605"),
        )
        val campaigns = listOf(
            GroupBookingCampaign(
                id = "camp_1",
                societyId = "soc_1",
                categoryId = "cat_ac",
                packageId = "pkg_ac_foam",
                title = "Summer AC Drive",
                description = "Bulk AC foam wash",
                minParticipants = 5,
                targetParticipants = 10,
                discountPercent = 20.0,
                participantCount = 6,
                deadlineLabel = "Ends Sunday",
                status = "OPEN",
            ),
            GroupBookingCampaign(
                id = "camp_2",
                societyId = "soc_2",
                categoryId = "cat_elec",
                packageId = "pkg_elec_check",
                title = "MCB Safety Audit",
                description = "Society electrical audit",
                minParticipants = 5,
                targetParticipants = 10,
                discountPercent = 15.0,
                participantCount = 2,
                deadlineLabel = "Ends Friday",
                status = "OPEN",
            ),
        )
        val participations = listOf(
            GroupBookingParticipant(id = "camp_1_cust_1", campaignId = "camp_1", userId = "cust_1", societyId = "soc_1", flatNumber = "A-402"),
        )

        composeTestRule.setContent {
            FlashbookTheme {
                GroupCampaignsScreen(
                    campaignsState = UiState.Success(campaigns),
                    participationsState = UiState.Success(participations),
                    societiesState = UiState.Success(societies),
                    membershipsState = UiState.Success(emptyList()),
                    busy = false,
                    onJoinCampaign = { _, _ -> },
                    onLeaveCampaign = {},
                    onBookFromCampaign = { bookedCampaignId = it.id },
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("20% Unlocked").assertIsDisplayed()
        composeTestRule.onNodeWithTag("book_campaign_camp_1").performScrollTo().performClick()
        assertTrue("Expected camp_1 booking callback", bookedCampaignId == "camp_1")

        composeTestRule.onNodeWithTag("campaign_search_input").performTextInput("Taroda")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("MCB Safety Audit").assertIsDisplayed()
        composeTestRule.onNodeWithText("Summer AC Drive").assertDoesNotExist()
    }

    @Test
    fun `admin operations displays KPIs and switches to Dispatch filter`() {
        val booking = Booking(
            id = "bk_a1",
            bookingCode = "FB-2026-9001",
            customerId = "cust_1",
            societyId = "soc_1",
            flatNumber = "C-101",
            categoryId = "cat_plumb",
            packageId = "pkg_plumb",
            status = BookingStatus.REQUESTED.name,
            preferredSlot = "Tomorrow 9 AM",
            issueSummary = "Kitchen sink pipe leakage",
        )
        val society = Society(id = "soc_1", name = "Godavari Heights", area = "Vazirabad", pincode = "431601")

        composeTestRule.setContent {
            FlashbookTheme {
                AdminOperationsScreen(
                    allBookingsState = UiState.Success(listOf(booking)),
                    societiesState = UiState.Success(listOf(society)),
                    categoriesState = UiState.Success(emptyList()),
                    packagesState = UiState.Success(emptyList()),
                    techniciansState = UiState.Success(emptyList()),
                    usersState = UiState.Success(emptyList()),
                    quotesState = UiState.Success(emptyList()),
                    paymentsState = UiState.Success(emptyList()),
                    complaintsState = UiState.Success(emptyList()),
                    auditLogsState = UiState.Success(emptyList()),
                    busy = false,
                    onSeedCatalog = {},
                    onAssignTech = { _, _, _ -> },
                    onToggleTechVerified = { _, _ -> },
                    onPromoteUser = { _, _ -> },
                    onCreateSociety = { _, _, _, _ -> },
                    onCreateCategory = { _, _, _, _, _ -> },
                    onCreateCampaign = { _, _, _, _, _, _, _, _, _ -> },
                    onResolveComplaint = { _, _, _ -> },
                    onUpdatePaymentStatus = { _, _ -> },
                    onOpenDetail = {},
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Admin Operations").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_tab_DISPATCH").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_dispatch_search").assertIsDisplayed()
        composeTestRule.onNodeWithText("FB-2026-9001").assertIsDisplayed()
    }

    @Test
    fun `admin can verify membership lock campaign and edit technician commission`() {
        var verifiedMembership: Pair<String, MembershipStatus>? = null
        var updatedCampaign: Pair<String, CampaignStatus>? = null
        var savedCommission: Double? = null
        var createdPackageTitle: String? = null

        val society = Society(id = "soc_1", name = "Godavari Heights", area = "Vazirabad", pincode = "431601")
        val cat = ServiceCategory(id = "cat_ac", name = "AC Repair", description = "Cooling service", iconKey = "ac", baseInspectionFee = 249.0)
        val mem = SocietyMembership(id = "u1_soc_1", userId = "u1", societyId = "soc_1", wing = "A", flatNumber = "402", status = MembershipStatus.PENDING.name)
        val camp = GroupBookingCampaign(
            id = "camp_1",
            societyId = "soc_1",
            categoryId = "cat_ac",
            packageId = "pkg_1",
            title = "Summer AC Drive",
            description = "Bulk wash",
            minParticipants = 5,
            targetParticipants = 10,
            discountPercent = 20.0,
            participantCount = 4,
            deadlineLabel = "Sunday",
            status = CampaignStatus.OPEN.name,
        )
        val tech = TechnicianProfile(
            id = "tech_1",
            userId = "tech_1",
            displayName = "Rohan Tech",
            specializations = listOf("AC"),
            experienceYears = 4,
            verified = true,
            commissionPercent = 15.0,
        )

        composeTestRule.setContent {
            FlashbookTheme {
                AdminOperationsScreen(
                    allBookingsState = UiState.Success(emptyList()),
                    societiesState = UiState.Success(listOf(society)),
                    categoriesState = UiState.Success(listOf(cat)),
                    packagesState = UiState.Success(emptyList()),
                    techniciansState = UiState.Success(listOf(tech)),
                    usersState = UiState.Success(listOf(UserProfile(id = "u1", userId = "u1", displayName = "Amit Resident", email = "amit@example.com"))),
                    quotesState = UiState.Success(emptyList()),
                    paymentsState = UiState.Success(emptyList()),
                    complaintsState = UiState.Success(emptyList()),
                    auditLogsState = UiState.Success(emptyList()),
                    busy = false,
                    onSeedCatalog = {},
                    onAssignTech = { _, _, _ -> },
                    onToggleTechVerified = { _, _ -> },
                    onPromoteUser = { _, _ -> },
                    onCreateSociety = { _, _, _, _ -> },
                    onCreateCategory = { _, _, _, _, _ -> },
                    onCreateCampaign = { _, _, _, _, _, _, _, _, _ -> },
                    onResolveComplaint = { _, _, _ -> },
                    onUpdatePaymentStatus = { _, _ -> },
                    onOpenDetail = {},
                    membershipsState = UiState.Success(listOf(mem)),
                    campaignsState = UiState.Success(listOf(camp)),
                    onVerifyMembership = { id, st -> verifiedMembership = id to st },
                    onCreatePackage = { _, title, _, _, _, _ -> createdPackageTitle = title },
                    onUpdateCampaignStatus = { c, st -> updatedCampaign = c.id to st },
                    onEditTechnician = { _, _, _, _, _, comm, _ -> savedCommission = comm },
                )
            }
        }

        // Verify pending resident membership
        composeTestRule.onNodeWithTag("admin_tab_SOCIETIES").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_operations_list")
            .performScrollToNode(hasTestTag("admin_verify_membership_u1_soc_1"))
        composeTestRule.onNodeWithTag("admin_verify_membership_u1_soc_1").performClick()
        assertEquals("u1_soc_1" to MembershipStatus.VERIFIED, verifiedMembership)

        // Create service package
        composeTestRule.onNodeWithTag("admin_operations_list")
            .performScrollToNode(hasTestTag("admin_add_package"))
        composeTestRule.onNodeWithTag("admin_add_package").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("pkg_title_input").performTextInput("AC Gas Top-Up")
        composeTestRule.onNodeWithTag("pkg_desc_input").performTextInput("Complete R32 refrigerant check")
        composeTestRule.onNodeWithTag("pkg_save_button").performClick()
        assertEquals("AC Gas Top-Up", createdPackageTitle)

        // Lock open campaign
        composeTestRule.onNodeWithTag("admin_tab_CAMPAIGNS").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_operations_list")
            .performScrollToNode(hasTestTag("admin_lock_campaign_camp_1"))
        composeTestRule.onNodeWithTag("admin_lock_campaign_camp_1").performClick()
        assertEquals("camp_1" to CampaignStatus.LOCKED, updatedCampaign)

        // Edit technician commission
        composeTestRule.onNodeWithTag("admin_tab_PEOPLE").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_operations_list")
            .performScrollToNode(hasTestTag("admin_edit_tech_tech_1"))
        composeTestRule.onNodeWithTag("admin_edit_tech_tech_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("edit_tech_comm_input").performTextClearance()
        composeTestRule.onNodeWithTag("edit_tech_comm_input").performTextInput("18")
        composeTestRule.onNodeWithTag("edit_tech_save_button").performClick()
        assertEquals(18.0, savedCommission ?: 0.0, 0.01)
    }

    @Test
    fun `customer can edit profile name and phone`() {
        var updated: Pair<String, String>? = null
        val profile = UserProfile(
            id = "u_1",
            userId = "u_1",
            displayName = "Sneha Joshi",
            email = "sneha@example.com",
            phone = "9876543210",
            role = UserRole.CUSTOMER.name,
        )

        composeTestRule.setContent {
            FlashbookTheme {
                NotificationsProfileScreen(
                    profileState = UiState.Success(profile),
                    notificationsState = UiState.Success(emptyList()),
                    membershipsState = UiState.Success(emptyList()),
                    societiesState = UiState.Success(emptyList()),
                    onOpenJoinSociety = {},
                    onMarkRead = {},
                    onSignOut = {},
                    onUpdateProfile = { name, phone -> updated = name to phone },
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_edit_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_name_input").performTextClearance()
        composeTestRule.onNodeWithTag("profile_name_input").performTextInput("Sneha Kulkarni")
        composeTestRule.onNodeWithTag("profile_phone_input").performTextClearance()
        composeTestRule.onNodeWithTag("profile_phone_input").performTextInput("9123456789")
        composeTestRule.onNodeWithTag("profile_save_button").performClick()
        assertEquals("Sneha Kulkarni" to "9123456789", updated)
    }
}
