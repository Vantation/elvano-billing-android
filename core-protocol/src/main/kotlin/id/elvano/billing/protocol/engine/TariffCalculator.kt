package id.elvano.billing.protocol.engine

import id.elvano.billing.protocol.model.BillingConfig
import kotlin.math.ceil

object TariffCalculator {
    fun calculateCharge(durationMs: Long, config: BillingConfig = BillingConfig()): Long {
        require(durationMs >= 0L)
        if (durationMs == 0L || config.hourlyRateRupiah == 0L) return 0L
        val raw = config.hourlyRateRupiah.toDouble() * durationMs.toDouble() / 3_600_000.0
        val rupiah = ceil(raw).toLong()
        val step = config.roundingStepRupiah
        return ((rupiah + step - 1L) / step) * step
    }
}
