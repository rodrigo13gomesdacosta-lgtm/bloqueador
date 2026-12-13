package com.ze.bloqueador

import com.ze.bloqueador.core.Reason
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class StoreTest {
    private lateinit var store: Store
    @Before fun setUp() { store = Store(RuntimeEnvironment.getApplication()) }

    @Test fun padroes() {
        val s = store.settings()
        assertTrue(s.blockHidden); assertTrue(s.blockSpoofed); assertTrue(s.allowRepeat); assertFalse(s.silenceOnly)
        assertEquals(listOf("0303"), s.blockedPrefixes)
        assertTrue(s.whitelist.isEmpty())
    }

    @Test fun listaDePermitidos_semDuplicar() {
        assertTrue(store.addWhitelist("11 98765-4321"))
        assertFalse(store.addWhitelist("+5511987654321"))
        assertFalse(store.addWhitelist("   "))
        assertEquals(listOf("11 98765-4321"), store.whitelist)
        store.removeWhitelist("11 98765-4321")
        assertTrue(store.whitelist.isEmpty())
    }

    @Test fun prefixos_soDigitos() {
        assertTrue(store.addPrefix("40-03"))
        assertFalse(store.addPrefix("4003"))
        assertFalse(store.addPrefix("abc"))
        assertEquals(listOf("0303", "4003"), store.blockedPrefixes)
        store.removePrefix("0303")
        assertEquals(listOf("4003"), store.blockedPrefixes)
    }

    @Test fun historico_maisRecentePrimeiro_eLimitado() {
        repeat(Store.MAX_LOG + 20) { store.addLog(LogEntry(it.toLong(), "1198765$it", false, Reason.UNKNOWN, "")) }
        val log = store.log()
        assertEquals(Store.MAX_LOG, log.size)
        assertEquals((Store.MAX_LOG + 19).toLong(), log.first().time)
        store.clearLog()
        assertTrue(store.log().isEmpty())
    }

    @Test fun historicoCorrompido_naoQuebra() {
        store.prefs.edit().putString("log", "{lixo").commit()
        assertTrue(store.log().isEmpty())
        store.addLog(LogEntry(1, "1", true, Reason.CONTACT, ""))
        assertEquals(1, store.log().size)
    }

    @Test fun tentativas() {
        assertNull(store.lastAttempt("11 98765-4321"))
        store.recordAttempt("+5511987654321", 1234L)
        assertEquals(1234L, store.lastAttempt("98765-4321"))
    }
}
