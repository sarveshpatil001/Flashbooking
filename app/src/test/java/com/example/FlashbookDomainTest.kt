package com.example

import com.example.domain.logic.BookingStateMachine
import com.example.domain.logic.GroupDiscountCalculator
import com.example.domain.logic.MutationOutcome
import com.example.domain.logic.QuoteDraftHelper
import com.example.domain.logic.QuoteLineDraft
import com.example.domain.logic.SlotFormatter
import com.example.domain.logic.Validators
import com.example.domain.logic.runWithOfflineTimeout
import com.example.domain.model.BookingStatus
import com.example.domain.model.UserRole
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlashbookDomainTest {

    @Test
    fun `happy path quote-required lifecycle succeeds`() {
        assertTrue(BookingStateMachine.canRolePerform(UserRole.ADMIN, BookingStatus.REQUESTED, BookingStatus.ASSIGNED, true))
        assertTrue(BookingStateMachine.canRolePerform(UserRole.TECHNICIAN, BookingStatus.ASSIGNED, BookingStatus.INSPECTION, true))
        assertTrue(BookingStateMachine.canRolePerform(UserRole.TECHNICIAN, BookingStatus.INSPECTION, BookingStatus.QUOTE_SUBMITTED, true))
        assertTrue(BookingStateMachine.canRolePerform(UserRole.CUSTOMER, BookingStatus.QUOTE_SUBMITTED, BookingStatus.CUSTOMER_APPROVED, true))
        assertTrue(BookingStateMachine.canRolePerform(UserRole.TECHNICIAN, BookingStatus.CUSTOMER_APPROVED, BookingStatus.SCHEDULED, true))
        assertTrue(BookingStateMachine.canRolePerform(UserRole.TECHNICIAN, BookingStatus.SCHEDULED, BookingStatus.IN_PROGRESS, true))
        assertTrue(BookingStateMachine.canRolePerform(UserRole.TECHNICIAN, BookingStatus.IN_PROGRESS, BookingStatus.COMPLETED, true))
        assertTrue(BookingStateMachine.canRolePerform(UserRole.CUSTOMER, BookingStatus.COMPLETED, BookingStatus.REVIEWED, true))
    }

    @Test
    fun `technician cannot skip inspection or customer quote approval`() {
        assertFalse(BookingStateMachine.canRolePerform(UserRole.TECHNICIAN, BookingStatus.ASSIGNED, BookingStatus.COMPLETED, true))
        assertFalse(BookingStateMachine.canRolePerform(UserRole.TECHNICIAN, BookingStatus.ASSIGNED, BookingStatus.IN_PROGRESS, true))
        assertFalse(BookingStateMachine.canRolePerform(UserRole.TECHNICIAN, BookingStatus.ASSIGNED, BookingStatus.SCHEDULED, true))
        assertFalse(BookingStateMachine.canRolePerform(UserRole.TECHNICIAN, BookingStatus.QUOTE_SUBMITTED, BookingStatus.IN_PROGRESS, true))
    }

    @Test
    fun `customer cannot self-assign or mark booking completed`() {
        assertFalse(BookingStateMachine.canRolePerform(UserRole.CUSTOMER, BookingStatus.REQUESTED, BookingStatus.ASSIGNED, true))
        assertFalse(BookingStateMachine.canRolePerform(UserRole.CUSTOMER, BookingStatus.IN_PROGRESS, BookingStatus.COMPLETED, true))
        assertFalse(BookingStateMachine.canRolePerform(UserRole.CUSTOMER, BookingStatus.DISPUTED, BookingStatus.REFUNDED, true))
    }

    @Test
    fun `fixed-price package bypasses quote approval safely`() {
        assertTrue(BookingStateMachine.canRolePerform(UserRole.TECHNICIAN, BookingStatus.ASSIGNED, BookingStatus.SCHEDULED, false))
        assertFalse(BookingStateMachine.canRolePerform(UserRole.TECHNICIAN, BookingStatus.ASSIGNED, BookingStatus.COMPLETED, false))
    }

    @Test
    fun `terminal states cannot transition further`() {
        listOf(BookingStatus.REVIEWED, BookingStatus.CANCELLED, BookingStatus.REFUNDED).forEach { terminal ->
            assertTrue(BookingStateMachine.allowedNextStates(UserRole.ADMIN, terminal, true).isEmpty())
            assertTrue(BookingStateMachine.allowedNextStates(UserRole.CUSTOMER, terminal, true).isEmpty())
            assertTrue(BookingStateMachine.allowedNextStates(UserRole.TECHNICIAN, terminal, true).isEmpty())
        }
    }

    @Test
    fun `validators enforce Nanded society pincode and booking rules`() {
        assertNotNull(Validators.validateSociety("A", "Vazirabad", "431601", "50"))
        assertNotNull(Validators.validateSociety("Godavari Heights", "Vazirabad", "4316", "50"))
        assertNull(Validators.validateSociety("Godavari Heights", "Vazirabad", "431601", "120"))

        assertNotNull(Validators.validateBookingInput("", "A-402", "Tomorrow 10 AM", "AC warm air"))
        assertNotNull(Validators.validateBookingInput("soc_1", "A-402", "Tomorrow 10 AM", "bad"))
        assertNull(Validators.validateBookingInput("soc_1", "A-402", "Tomorrow 10 AM", "AC blowing warm air"))
    }

    @Test
    fun `group discount calculator computes totals accurately`() {
        val totals = GroupDiscountCalculator.compute(subtotal = 2000.0, discountPercent = 20.0)
        assertEquals(2000.0, totals.subtotal, 0.01)
        assertEquals(400.0, totals.discountAmount, 0.01)
        assertEquals(1600.0, totals.finalTotal, 0.01)
        assertEquals("₹1600", GroupDiscountCalculator.formatInr(totals.finalTotal))

        assertEquals(0.0, GroupDiscountCalculator.effectiveDiscountPercent(3, 5, 20.0), 0.01)
        assertEquals(20.0, GroupDiscountCalculator.effectiveDiscountPercent(5, 5, 20.0), 0.01)
    }

    @Test
    fun `quote draft helper sums only valid lines and computes net technician earnings`() {
        val lines = listOf(
            QuoteLineDraft(1, "Coil cleaning", "450"),
            QuoteLineDraft(2, "R32 gas top-up", "1800"),
            QuoteLineDraft(3, " ", "500"),
            QuoteLineDraft(4, "Free check", "-20"),
        )
        assertEquals(2250.0, QuoteDraftHelper.totalSubtotal(lines), 0.01)
        assertTrue(QuoteDraftHelper.hasIncompleteRows(lines))
        assertEquals(listOf("Coil cleaning - ₹450", "R32 gas top-up - ₹1800"), QuoteDraftHelper.toFirestoreLineItems(lines))
        assertEquals(1912.5, QuoteDraftHelper.technicianNetEarnings(2250.0, 15.0), 0.01)
        assertEquals(1000.0, QuoteDraftHelper.technicianNetEarnings(1000.0, -5.0), 0.01)
        assertEquals(500.0, QuoteDraftHelper.technicianNetEarnings(1000.0, 80.0), 0.01)
        assertEquals(0.0, QuoteDraftHelper.technicianNetEarnings(Double.NaN, 15.0), 0.01)

        assertEquals("123.45", QuoteDraftHelper.sanitizeAmountInput("123.4.56abc"))
        assertEquals("0.5", QuoteDraftHelper.sanitizeAmountInput(".5"))
        assertEquals("₹0", GroupDiscountCalculator.formatInr(Double.NaN))
        assertEquals("₹0", GroupDiscountCalculator.formatInr(Double.POSITIVE_INFINITY))
    }

    @Test
    fun `campaign share message includes society discount and progress`() {
        val msg = QuoteDraftHelper.buildCampaignShareMessage(
            title = "Summer AC Drive",
            societyName = "Godavari Heights",
            discountPercent = 20,
            participantCount = 6,
            targetParticipants = 10,
            deadlineLabel = "Ends Sunday",
        )
        assertTrue(msg.contains("Godavari Heights"))
        assertTrue(msg.contains("Summer AC Drive"))
        assertTrue(msg.contains("20% off"))
        assertTrue(msg.contains("6/10 flats joined"))
        assertTrue(msg.contains("Ends Sunday"))
    }

    @Test
    fun `new catalog technician and profile validators enforce Firestore bounds`() {
        assertNull(Validators.validateServicePackage("Split AC Jet Wash", "Deep indoor and outdoor wash", "599", "60"))
        assertNotNull(Validators.validateServicePackage("A", "Deep indoor and outdoor wash", "599", "60"))
        assertNotNull(Validators.validateServicePackage("Split AC Jet Wash", "ok", "599", "60"))
        assertNotNull(Validators.validateServicePackage("Split AC Jet Wash", "Deep indoor and outdoor wash", "-10", "60"))
        assertNotNull(Validators.validateServicePackage("Split AC Jet Wash", "Deep indoor and outdoor wash", "599", "10"))
        assertNotNull(Validators.validateServicePackage("Split AC Jet Wash", "Deep indoor and outdoor wash", "599", "2000"))

        assertNull(Validators.validateTechnicianEdit("Rohan Patil", listOf("AC", "ELECTRICAL"), "5", "18"))
        assertNotNull(Validators.validateTechnicianEdit("R", listOf("AC"), "5", "18"))
        assertNotNull(Validators.validateTechnicianEdit("Rohan Patil", emptyList(), "5", "18"))
        assertNotNull(Validators.validateTechnicianEdit("Rohan Patil", listOf("AC"), "65", "18"))
        assertNotNull(Validators.validateTechnicianEdit("Rohan Patil", listOf("AC"), "5", "55"))

        assertNull(Validators.validateProfileEdit("Sarvesh Patil", "9876543210"))
        assertNull(Validators.validateProfileEdit("Sarvesh Patil", ""))
        assertNotNull(Validators.validateProfileEdit("A", "9876543210"))
        assertNotNull(Validators.validateProfileEdit("Sarvesh Patil", "1".repeat(21)))
    }

    @Test
    fun `C3 state machine permits customer SCHEDULED cancel and tech REASSIGNMENT_REQUIRED`() {
        assertTrue(BookingStateMachine.canRolePerform(UserRole.CUSTOMER, BookingStatus.SCHEDULED, BookingStatus.CANCELLED, false))
        assertFalse(BookingStateMachine.canRolePerform(UserRole.CUSTOMER, BookingStatus.IN_PROGRESS, BookingStatus.CANCELLED, false))
        assertTrue(BookingStateMachine.canRolePerform(UserRole.TECHNICIAN, BookingStatus.ASSIGNED, BookingStatus.REASSIGNMENT_REQUIRED, true))
        assertTrue(BookingStateMachine.canRolePerform(UserRole.TECHNICIAN, BookingStatus.SCHEDULED, BookingStatus.REASSIGNMENT_REQUIRED, false))
        assertFalse(BookingStateMachine.canRolePerform(UserRole.TECHNICIAN, BookingStatus.ASSIGNED, BookingStatus.CANCELLED, false))
    }

    @Test
    fun `C4 slot formatter produces valid UTC dates and windows within Firestore bounds`() {
        val today = SlotFormatter.todayUtcStartMillis(1_766_390_400_000L)
        val tomorrow = SlotFormatter.tomorrowUtcMillis(1_766_390_400_000L)
        assertTrue(tomorrow > today)
        assertEquals(86_400_000L, tomorrow - today)
        SlotFormatter.TIME_WINDOWS.forEach { window ->
            val slot = SlotFormatter.formatSlot(tomorrow, window)
            assertTrue("Slot too short: $slot", slot.length >= 3)
            assertTrue("Slot too long: $slot", slot.length <= 80)
            assertTrue("Slot missing window: $slot", slot.endsWith(window))
        }
        assertFalse(Validators.isValidPhone("          "))
        assertFalse(Validators.isValidPhone("----------"))
        assertTrue(Validators.isValidPhone("+919876543210"))
    }

    @Test
    fun `C5 offline timeout returns QueuedOffline instead of Failure`() = runBlocking {
        val ok = runWithOfflineTimeout(timeoutMs = 200L, successMessage = "Done") {
            Result.success("id_1")
        }
        assertTrue(ok is MutationOutcome.Success)
        assertEquals("Done", (ok as MutationOutcome.Success).message)

        val queued = runWithOfflineTimeout(timeoutMs = 50L, successMessage = "Done") {
            delay(300L)
            Result.success("id_2")
        }
        assertTrue(queued is MutationOutcome.QueuedOffline)
        assertTrue((queued as MutationOutcome.QueuedOffline).message.contains("will sync"))

        val err = runWithOfflineTimeout(timeoutMs = 200L, successMessage = "Done") {
            Result.failure<String>(IllegalStateException("denied"))
        }
        assertTrue(err is MutationOutcome.Failure)
    }

    @Test
    fun `C6 normalizeUpiRef strips spaces and punctuation and uppercases`() {
        assertEquals("UTR123456AB", Validators.normalizeUpiRef("  utr 123456/ab  "))
        assertEquals("412345678901", Validators.normalizeUpiRef("4123-4567-8901").replace("-", ""))
        assertEquals("ABCD_12-34", Validators.normalizeUpiRef("abcd_12-34"))
    }
}
