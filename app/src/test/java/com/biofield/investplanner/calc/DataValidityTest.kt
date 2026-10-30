package com.biofield.investplanner.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DataValidityTest {
    @Test fun `not expired on or before the date, expired after`() {
        assertFalse(DataValidity.isExpired("2026-12-31", LocalDate.of(2026, 10, 30)))
        assertFalse(DataValidity.isExpired("2026-12-31", LocalDate.of(2026, 12, 31)))
        assertTrue(DataValidity.isExpired("2026-12-31", LocalDate.of(2027, 1, 1)))
        val s = DataValidity.check("2026-12-31", LocalDate.of(2027, 1, 15))
        assertEquals(15L, s.daysPast)
        assertEquals(LocalDate.of(2026, 12, 31), s.validUntil)
    }

    @Test fun `missing or malformed date never expires and never crashes`() {
        assertFalse(DataValidity.isExpired(null))
        assertFalse(DataValidity.isExpired(""))
        assertFalse(DataValidity.isExpired("soon"))
        assertNull(DataValidity.check("31/12/2026").validUntil)
    }

    @Test fun `days left counts down`() {
        assertEquals(31L, DataValidity.check("2026-12-31", LocalDate.of(2026, 11, 30)).daysLeft)
    }
}
