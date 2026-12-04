package com.textidy.app.classify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ReminderExtractorTest {

    private val today = LocalDate.of(2026, 12, 4)

    @Test fun creditCardStatement() {
        val r = ReminderExtractor.extract(
            "Card statement: Total due Rs.12,345.00, Min due Rs.620.00. Pay by 20-Dec-26.",
            today,
        )
        assertNotNull(r)
        assertEquals(ReminderType.BILL, r!!.type)
        assertEquals(LocalDate.of(2026, 12, 20), r.dueDate)
        assertEquals("12,345.00", r.amount)
    }

    @Test fun utilityBillNumericDate() {
        val r = ReminderExtractor.extract("Electricity bill of Rs 1,250 for consumer 1234 is due on 15/12/2026.", today)
        assertEquals(LocalDate.of(2026, 12, 15), r?.dueDate)
        assertEquals("1,250", r?.amount)
    }

    @Test fun ignoreIfPaidStillCreatesReminder() {
        val r = ReminderExtractor.extract("Your bill of Rs 499 is due on 18 Dec 2026. Please ignore if already paid.", today)
        assertEquals(LocalDate.of(2026, 12, 18), r?.dueDate)
    }

    @Test fun paymentReceivedIsNotReminder() =
        assertNull(ReminderExtractor.extract("Payment of Rs 1250 due on 15/12/2026 received. Thank you.", today))

    @Test fun trainJourney() {
        val r = ReminderExtractor.extract("PNR 4521367890, Train 12627, DOJ 18-12-2026, Coach S4 Berth 32", today)
        assertEquals(ReminderType.TRAVEL, r?.type)
        assertEquals(LocalDate.of(2026, 12, 18), r?.dueDate)
        assertEquals("Journey · PNR 4521367890", r?.title)
    }

    @Test fun appointmentWithoutYear() {
        val r = ReminderExtractor.extract("Your appointment with Dr. Rao is scheduled for 10 Dec at 11:30 AM", today)
        assertEquals(ReminderType.EVENT, r?.type)
        assertEquals(LocalDate.of(2026, 12, 10), r?.dueDate)
    }

    @Test fun januaryDateInDecemberMeansNextYear() {
        val r = ReminderExtractor.extract("Your bill is due on 5 Jan", LocalDate.of(2026, 12, 28))
        assertEquals(LocalDate.of(2027, 1, 5), r?.dueDate)
    }

    @Test fun pastDueDateIsIgnored() =
        assertNull(ReminderExtractor.extract("Your bill is due on 01-11-2026", today))
}
