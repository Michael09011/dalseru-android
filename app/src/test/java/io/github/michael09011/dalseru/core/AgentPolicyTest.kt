package io.github.michael09011.dalseru.core
import org.junit.Assert.*
import org.junit.Test
class AgentPolicyTest {
    private val baseline = PolicyInput(enabled = true, minuteOfDay = 420, batteryPercent = 80)
    @Test fun allowsAtBoundary() { assertTrue(AgentPolicy.evaluate(baseline).allowed) }
    @Test fun quietHoursWrapMidnight() {
        val p = baseline.copy(quietStart = 1320, quietEnd = 420)
        assertEquals("quiet_hours", AgentPolicy.evaluate(p.copy(minuteOfDay = 0)).reason)
        assertEquals("quiet_hours", AgentPolicy.evaluate(p.copy(minuteOfDay = 1410)).reason)
        assertTrue(AgentPolicy.evaluate(p).allowed)
    }
    @Test fun failsClosed() {
        listOf(baseline.copy(enabled=false), baseline.copy(batteryPercent=null), baseline.copy(thermalBlocked=true), baseline.copy(seenRecently=true), baseline.copy(actionsToday=4), baseline.copy(modelReady=false), baseline.copy(requireCharging=true), baseline.copy(minuteOfDay=-1)).forEach { assertFalse(AgentPolicy.evaluate(it).allowed) }
    }
}
