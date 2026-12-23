package inc.`fun`.joyride
import org.junit.Assert.*
import org.junit.Test

class BroRulesTest {
    @Test fun wakeRequiresBothWords() {
        assertTrue(BroRules.wake(" Hey Bro "))
        listOf("bro","hey","hey [unk]","hey brother","hey bro stop","").forEach { assertFalse(BroRules.wake(it)) }
    }
    @Test fun boundedRetries() {
        assertEquals(listOf(1000L,3000L,9000L,null),(1..4).map(BroRules::retryDelay))
    }
    @Test fun validReminder() {
        assertEquals(5 to "study",BroRules.reminder("remind me in five minutes to study"))
        assertEquals(1 to "check rice",BroRules.reminder("remind me in one minute check rice"))
    }
    @Test fun invalidReminder() {
        for (v in listOf("0","1441","many","-2")) assertNull(BroRules.reminder("remind me in $v minutes to eat"))
    }
    @Test fun commandsAreExact() {
        assertEquals("up",BroRules.localCommand("volume up"))
        assertEquals("down",BroRules.localCommand("volume down"))
        assertEquals("task",BroRules.localCommand("don't turn it up"))
        assertEquals("stop",BroRules.localCommand("stop listening"))
    }
}
