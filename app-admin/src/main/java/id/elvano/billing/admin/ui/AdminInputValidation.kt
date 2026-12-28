package id.elvano.billing.admin.ui

object AdminInputValidation {
    fun validPin(pin: String): Boolean = pin.length in 4..6 && pin.all { it in '0'..'9' }
    fun validPinConfirmation(pin: String, confirmation: String): Boolean = validPin(pin) && pin == confirmation
    fun openBillingLimit(minutes: Int): Int? = minutes.takeIf { it in 60..720 }
    fun adjustRemaining(currentRemainingMs: Long, minutes: Int, increase: Boolean): Long? {
        if (minutes <= 0) return null
        val delta = minutes.toLong() * 60_000L
        if (!increase && delta >= currentRemainingMs) return null
        return if (increase) currentRemainingMs + delta else currentRemainingMs - delta
    }
}
