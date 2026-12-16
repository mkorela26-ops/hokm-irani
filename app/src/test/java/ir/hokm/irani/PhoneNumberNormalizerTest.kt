package ir.hokm.irani

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PhoneNumberNormalizerTest {
    @Test fun normalizesIranianLocalMobile() {
        assertEquals("+989123456789", PhoneNumberNormalizer.normalize("09123456789"))
    }

    @Test fun normalizesIranianMobileWithoutLeadingZero() {
        assertEquals("+989123456789", PhoneNumberNormalizer.normalize("9123456789"))
    }

    @Test fun acceptsInternationalAndInternationalAccessPrefix() {
        assertEquals("+989123456789", PhoneNumberNormalizer.normalize("+989123456789"))
        assertEquals("+989123456789", PhoneNumberNormalizer.normalize("00989123456789"))
    }

    @Test fun convertsPersianAndArabicDigits() {
        assertEquals("+989123456789", PhoneNumberNormalizer.normalize("۰۹۱۲۳۴۵۶۷۸۹"))
        assertEquals("+989123456789", PhoneNumberNormalizer.normalize("٠٩١٢٣٤٥٦٧٨٩"))
    }

    @Test fun rejectsMalformedPhoneNumbers() {
        assertThrows(IllegalArgumentException::class.java) {
            PhoneNumberNormalizer.normalize("09123")
        }
    }
}
