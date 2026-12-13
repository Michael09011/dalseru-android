package io.github.michael09011.dalseru.core
import io.github.michael09011.dalseru.AgentOutput
import org.junit.Assert.*
import org.junit.Test
class AgentOutputTest {
    @Test fun onlyAOneLineNotificationIsAccepted() {
        assertEquals("오늘 일정 확인",AgentOutput.message("NOTIFY: 오늘 일정 확인"))
        listOf("SKIP","quote NOTIFY: 알림","NOTIFY: 알림\n추가","NOTIFY: https://test","NOTIFY:").forEach { assertNull(AgentOutput.message(it)) }
    }
}
