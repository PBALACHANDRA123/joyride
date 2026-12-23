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
        assertEquals("cancel",BroRules.localCommand("stop listening"))
    }

    @Test fun lockIsAnExactCommand() {
        assertEquals("lock",BroRules.localCommand("Lock my phone"))
        assertEquals("unlock",BroRules.localCommand("unlock my phone"))
        assertEquals("unlock",BroRules.localCommand("unlock screen"))
        assertEquals("task",BroRules.localCommand("do not lock my phone"))
        assertEquals("task",BroRules.localCommand("remember unlock phone"))
    }
    @Test fun callAudioIsBoundedAndSigned() {
        val pcm=byteArrayOf(0,128.toByte(),0,128.toByte(),0,128.toByte(),1,0,2,0,3,0)
        assertArrayEquals(shortArrayOf(-32768,2),CallAudio.convert(pcm,48000,1))
        assertArrayEquals(shortArrayOf(-32768),CallAudio.convert(pcm.copyOf(4),16000,2))
        assertTrue(CallAudio.convert(pcm,0,1).isEmpty())
        assertEquals(160,CallAudio.convert(ByteArray(882),44100,1).size)
    }
}
