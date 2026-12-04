package com.textidy.app.classify

import com.textidy.app.data.model.Category
import com.textidy.app.data.model.MessageKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageClassifierTest {

    @Test fun senderTypes() {
        assertTrue(SenderInfo.isBusiness("AX-HDFCBK"))
        assertTrue(SenderInfo.isBusiness("57575"))
        assertFalse(SenderInfo.isBusiness("+91 98765 43210"))
        assertFalse(SenderInfo.canReply("VM-AMAZON"))
        assertTrue(SenderInfo.canReply("+919876543210"))
    }

    @Test fun senderKeysMergeHeadersAndNumbers() {
        assertEquals("b:HDFCBK", SenderInfo.senderKey("AX-HDFCBK"))
        assertEquals("b:HDFCBK", SenderInfo.senderKey("vm-hdfcbk-S"))
        assertEquals(SenderInfo.senderKey("+91 98765-43210"), SenderInfo.senderKey("9876543210"))
    }

    @Test fun traiSuffix() {
        assertEquals('P', SenderInfo.traiSuffix("JD-SHOPPY-P"))
        assertEquals('T', SenderInfo.traiSuffix("AX-HDFCBK-T"))
        assertEquals(null, SenderInfo.traiSuffix("AX-HDFCBK"))
    }

    @Test fun otpMessage() =
        assertEquals(MessageKind.OTP, MessageClassifier.classify("AX-HDFCBK", "482913 is your OTP. Do not share."))

    @Test fun bankDebitIsTransaction() =
        assertEquals(
            MessageKind.TRANSACTION,
            MessageClassifier.classify("AX-HDFCBK", "Rs 1,500 debited from A/c XX4321 via UPI. Avl bal Rs 2,000."),
        )

    @Test fun saleIsPromotion() =
        assertEquals(
            MessageKind.PROMOTION,
            MessageClassifier.classify("VM-SHOPPY", "Mega SALE! Flat 60% off + extra cashback. Shop now: https://shp.in/x T&C apply"),
        )

    @Test fun promotionalSuffixWins() =
        assertEquals(MessageKind.PROMOTION, MessageClassifier.classify("JD-SHOPPY-P", "Your order is waiting"))

    @Test fun friendIsPersonal() =
        assertEquals(MessageKind.PERSONAL, MessageClassifier.classify("+919876543210", "Reached home, call you later"))

    @Test fun conversationWithReplyIsPersonal() {
        val recent = listOf(
            RecentMessage("Use code 1234 to verify", outgoing = false),
            RecentMessage("ok thanks", outgoing = true),
        )
        assertEquals(Category.PERSONAL, MessageClassifier.categorize("+919876543210", recent, isContact = false))
    }

    @Test fun mostlyPromotionalBusinessGoesToPromotions() {
        val recent = listOf(
            RecentMessage("Big sale this weekend, upto 70% off. Shop now", false),
            RecentMessage("Exclusive offer just for you, grab it", false),
            RecentMessage("Your order has been shipped", false),
        )
        assertEquals(Category.PROMOTIONS, MessageClassifier.categorize("VM-SHOPPY", recent, isContact = false))
    }

    @Test fun contactsAreAlwaysPersonal() {
        val recent = listOf(RecentMessage("Win a free prize! click here", false))
        assertEquals(Category.PERSONAL, MessageClassifier.categorize("+919876543210", recent, isContact = true))
    }
}
