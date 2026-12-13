package io.github.michael09011.dalseru.core
data class PolicyInput(val enabled: Boolean, val minuteOfDay: Int, val quietStart: Int = 0, val quietEnd: Int = 420, val batteryPercent: Int? = null, val lowBatteryLimit: Int = 20, val charging: Boolean = false, val requireCharging: Boolean = false, val thermalBlocked: Boolean = false, val seenRecently: Boolean = false, val actionsToday: Int = 0, val dailyLimit: Int = 4, val modelReady: Boolean = true)
data class PolicyDecision(val allowed: Boolean, val reason: String)
object AgentPolicy {
    fun evaluate(p: PolicyInput): PolicyDecision {
        val reason = when {
            !p.enabled -> "disabled"
            p.minuteOfDay !in 0..1439 || p.quietStart !in 0..1439 || p.quietEnd !in 0..1439 || p.actionsToday < 0 -> "invalid_policy_state"
            isQuiet(p.minuteOfDay, p.quietStart, p.quietEnd) -> "quiet_hours"
            p.seenRecently -> "duplicate"
            p.actionsToday >= p.dailyLimit || p.dailyLimit <= 0 -> "daily_limit"
            p.thermalBlocked -> "thermal"
            p.requireCharging && !p.charging -> "not_charging"
            !p.charging && (p.batteryPercent == null || p.batteryPercent !in p.lowBatteryLimit.coerceIn(10,20)..100) -> "battery"
            !p.modelReady -> "model_unavailable"
            else -> return PolicyDecision(true, "eligible")
        }
        return PolicyDecision(false, reason)
    }
    private fun isQuiet(m: Int, start: Int, end: Int) = when {
        start == end -> false
        start < end -> m in start until end
        else -> m >= start || m < end
    }
}
