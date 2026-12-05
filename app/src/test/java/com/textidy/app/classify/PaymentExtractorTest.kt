package com.textidy.app.classify

import com.textidy.app.classify.Payment.Direction.CREDIT
import com.textidy.app.classify.Payment.Direction.DEBIT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class PaymentExtractorTest {

    private fun assertPayment(direction: Payment.Direction, amount: String, account: String?, body: String) {
        val payment = PaymentExtractor.extract(body)
        assertEquals(Payment(direction, BigDecimal(amount), account), payment)
    }

    @Test fun cardSpend() = assertPayment(
        DEBIT, "2348.00", "4417",
        "Rs.2348.00 spent from Meal Card wallet, card no.xx4417 on 5-12-2026 16:00:12. Avl bal Rs.652.00",
    )

    @Test fun accountDebitIgnoresBalance() = assertPayment(
        DEBIT, "1500.00", "1234",
        "INR 1,500.00 debited from A/c XX1234 on 05-Dec-26. Avl Bal: INR 1,25,000.00. Not you? Call 18001234567",
    )

    @Test fun upiSent() = assertPayment(
        DEBIT, "250.00", "5678",
        "Sent Rs.250.00 From Example Bank A/C *5678 To CORNER STORE On 05/12/26 Ref 123456789012",
    )

    @Test fun cardUsedAt() = assertPayment(
        DEBIT, "1200", "4321",
        "Your Example Bank Debit Card ending 4321 used for Rs 1,200 at GROCERY MART on 05-12-26.",
    )

    @Test fun accountCredit() = assertPayment(
        CREDIT, "25000.00", "9012",
        "Dear Customer, your A/c XX9012 has been credited with INR 25,000.00 on 05-Dec-26 by NEFT. Avl Bal INR 40,000.00",
    )

    @Test fun upiReceived() = assertPayment(
        CREDIT, "500", "3456",
        "Rs 500 received in your a/c **3456 from friend@upi (UPI Ref 998877665544).",
    )

    @Test fun debitBeforeCreditIsDebit() = assertPayment(
        DEBIT, "99.00", "7788",
        "UPI txn: Rs 99.00 debited from A/c no. XX7788 and credited to shop@upi on 05-12-26.",
    )

    @Test fun refundToCard() = assertPayment(
        CREDIT, "299", "1111",
        "Refund of Rs 299 for your cancelled order has been credited to your card xx1111.",
    )

    @Test fun noAccountNumber() = assertPayment(
        DEBIT, "75", null,
        "Rs 75 paid to CITY PARKING from your wallet. Thank you.",
    )

    @Test fun futureDebitIsNotAPayment() =
        assertNull(PaymentExtractor.extract("Rs 5,000 will be debited from your A/c XX1234 on 10-Dec-26 for your SIP."))

    @Test fun billIsNotAPayment() =
        assertNull(PaymentExtractor.extract("Your card XX1234 bill of Rs 4,200 is due on 20-Dec-26. Min due Rs 210."))

    @Test fun collectRequestIsNotAPayment() =
        assertNull(PaymentExtractor.extract("shop@upi has requested Rs 349 from your UPI account. Pay in your app."))

    @Test fun failedIsNotAPayment() =
        assertNull(PaymentExtractor.extract("Txn of Rs 800 on card XX1234 failed due to insufficient balance."))

    @Test fun pendingRefundIsNotAPayment() =
        assertNull(PaymentExtractor.extract("Refund of Rs 299 initiated to your card xx1111. It will reflect in 5-7 days."))

    @Test fun receiptWithoutAccountIsNotAPayment() =
        assertNull(PaymentExtractor.extract("Payment of Rs 411.82 received for your mobile number. Thank you."))

    @Test fun noAmountIsNotAPayment() =
        assertNull(PaymentExtractor.extract("Your account statement has been sent to your registered email."))

    @Test fun formatsIndianGrouping() {
        assertEquals("₹1,25,000", Payment(CREDIT, BigDecimal("125000.00"), null).formattedAmount)
        assertEquals("₹411.82", Payment(DEBIT, BigDecimal("411.82"), null).formattedAmount)
        assertEquals("₹40.50", Payment(DEBIT, BigDecimal("40.5"), null).formattedAmount)
    }
}
