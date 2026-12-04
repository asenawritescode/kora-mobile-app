package com.kora.mobile.feature.records.form

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class DateValuesTest {
    @Test fun datesAndTimesRoundTripThroughTheStoredForm() {
        assertEquals(LocalDate.of(2026, 12, 4), DateValues.date("2026-12-04"))
        assertNull(DateValues.date("not a date"))
        val zone = ZoneId.of("Africa/Nairobi")
        val local = DateValues.dateTime("2026-12-04T10:00:00Z", zone)
        assertEquals(LocalDateTime.of(2026, 12, 4, 13, 0), local)
        assertEquals("2026-12-04T10:00:00Z", DateValues.stored(checkNotNull(local), zone))
        assertEquals(LocalDateTime.of(2026, 12, 4, 9, 30), DateValues.dateTime("2026-12-04 09:30:00", zone))
        assertNull(DateValues.dateTime("", zone))
    }
}
