package id.elvano.billing.core.ui

import id.elvano.billing.core.ui.format.formatCountdown
import id.elvano.billing.core.ui.format.formatDurationMinutes
import id.elvano.billing.core.ui.format.formatRupiah
import kotlin.test.Test
import kotlin.test.assertEquals

class BillingFormattersTest {
    @Test fun countdownFormatsAndClamps() {
        assertEquals("00:00:00", formatCountdown(0L))
        assertEquals("00:00:59", formatCountdown(59_999L))
        assertEquals("01:05:03", formatCountdown(3_903_000L))
        assertEquals("00:00:00", formatCountdown(-1L))
    }
    @Test fun rupiahUsesIndonesianGrouping() {
        assertEquals("Rp 0", formatRupiah(0L))
        assertEquals("Rp 5.000", formatRupiah(5_000L))
        assertEquals("Rp 125.000", formatRupiah(125_000L))
    }
    @Test fun durationUsesHoursAndMinutes() {
        assertEquals("45 Menit", formatDurationMinutes(45))
        assertEquals("1 Jam", formatDurationMinutes(60))
        assertEquals("1 Jam 30 Menit", formatDurationMinutes(90))
        assertEquals("2 Jam", formatDurationMinutes(120))
    }
}
