package com.textidy.app.classify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OtpExtractorTest {

    @Test fun codeAtStart() =
        assertEquals("123456", OtpExtractor.extract("123456 is your OTP for login. Do not share it with anyone."))

    @Test fun ignoresAmountAndMaskedCard() =
        assertEquals(
            "845210",
            OtpExtractor.extract("Your OTP for txn of Rs 2,500.00 on card XX1234 is 845210. Valid for 10 mins."),
        )

    @Test fun letterPrefix() =
        assertEquals("482913", OtpExtractor.extract("G-482913 is your verification code."))

    @Test fun splitCode() =
        assertEquals("123456", OtpExtractor.extract("Your app code: 123-456. Don't share this code with others"))

    @Test fun codeWithColon() =
        assertEquals("4521", OtpExtractor.extract("OTP:4521. Valid till 10:45"))

    @Test fun picksCodeClosestToKeyword() =
        assertEquals("739201", OtpExtractor.extract("Use OTP 739201 to log in to your account ending 4402"))

    @Test fun noKeywordNoOtp() =
        assertNull(OtpExtractor.extract("Rs. 1500 debited from A/c XX4321 on 12-11-2026. Avl bal Rs 2000."))

    @Test fun postalCodeIsNotOtp() =
        assertNull(OtpExtractor.extract("Delivery to PIN code 560001 is available"))

    @Test fun couponCodeIsNotOtp() =
        assertNull(OtpExtractor.extract("Use coupon code 2024 to get 20% off"))

    @Test fun personalChatNotOtp() =
        assertNull(OtpExtractor.extract("See you at 7, call me on 98765 43210"))
}
