package com.yoshin.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumbersTest {
    @Test fun `local Bangladeshi number becomes E164`() =
        assertEquals("+8801700000001", PhoneNumbers.normalize("01700000001"))

    @Test fun `spaces and dashes are ignored`() =
        assertEquals("+8801700000001", PhoneNumbers.normalize("017-0000 0001"))

    @Test fun `country code without plus gets a plus`() =
        assertEquals("+8801700000001", PhoneNumbers.normalize("8801700000001"))

    @Test fun `international numbers are kept`() =
        assertEquals("+819012345678", PhoneNumbers.normalize("+81 90 1234 5678"))

    @Test fun `garbage is rejected`() {
        assertNull(PhoneNumbers.normalize(""))
        assertNull(PhoneNumbers.normalize("12345"))
        assertNull(PhoneNumbers.normalize("+0123456789"))
    }

    @Test fun `pin must be 4 to 6 digits`() {
        assertTrue(PhoneNumbers.isValidPin("1234"))
        assertTrue(PhoneNumbers.isValidPin("123456"))
        assertFalse(PhoneNumbers.isValidPin("123"))
        assertFalse(PhoneNumbers.isValidPin("1234567"))
        assertFalse(PhoneNumbers.isValidPin("12a4"))
    }

    @Test fun `emergency rule matches the server's emergency flag`() {
        assertTrue(EmergencyRule.isEmergency(SymptomLevel.SEVERE, false))
        assertTrue(EmergencyRule.isEmergency(SymptomLevel.NONE, true))
        assertTrue(EmergencyRule.isEmergency(null, true))
        assertFalse(EmergencyRule.isEmergency(SymptomLevel.MILD, false))
        assertFalse(EmergencyRule.isEmergency(SymptomLevel.MILD, null))
    }
}
