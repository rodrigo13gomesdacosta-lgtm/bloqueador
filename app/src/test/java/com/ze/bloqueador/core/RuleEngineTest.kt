package com.ze.bloqueador.core

import org.junit.Assert.*
import org.junit.Test

class RuleEngineTest {
    private val now = 1_800_000_000_000L
    private val engine = RuleEngine { now }
    private val noContacts: (String) -> Boolean = { false }
    private val desconhecido = "+55 21 99999-0000"

    private fun decide(
        n: String?, s: Settings = Settings(), v: Verification = Verification.NOT_VERIFIED,
        contact: (String) -> Boolean = noContacts, last: Long? = null,
    ) = engine.decide(n, v, s, contact, last)

    @Test fun desconhecido_eBloqueado() {
        assertEquals(Decision(false, Reason.UNKNOWN), decide(desconhecido))
    }

    @Test fun contato_sempreToca() {
        assertEquals(Reason.CONTACT, decide(desconhecido, contact = { true }).reason)
        assertTrue(decide(desconhecido, contact = { true }).allow)
    }

    @Test fun listaDePermitidos_aceitaFormatosDiferentes() {
        val s = Settings(whitelist = listOf("21 99999-0000"))
        val d = decide("+5521999990000", s)
        assertTrue(d.allow); assertEquals(Reason.WHITELIST, d.reason)
    }

    @Test fun oculto_bloqueadoOuPermitido() {
        assertEquals(Reason.HIDDEN, decide(null).reason)
        assertFalse(decide("").allow)
        assertFalse(decide("Privado").allow)
        val d = decide(null, Settings(blockHidden = false))
        assertTrue(d.allow); assertEquals(Reason.HIDDEN_ALLOWED, d.reason)
    }

    @Test fun telemarketing0303_bloqueadoMesmoComLiberacaoTemporaria() {
        val s = Settings(allowUnknownUntil = now + 60_000)
        val d = decide("0303 123 4567", s)
        assertFalse(d.allow); assertEquals(Reason.PREFIX, d.reason); assertEquals("0303", d.detail)
    }

    @Test fun prefixosPersonalizados() {
        val s = Settings(blockedPrefixes = listOf("0303", "4003", "  "))
        assertEquals(Reason.PREFIX, decide("4003-1234", s).reason)
        assertEquals(Reason.UNKNOWN, decide(desconhecido, s).reason)
    }

    @Test fun contatoGanhaDePrefixo() {
        assertTrue(decide("0303 123 4567", contact = { true }).allow)
    }

    @Test fun falsificado_bloqueado() {
        val d = decide(desconhecido, Settings(allowUnknownUntil = now + 60_000), Verification.FAILED)
        assertEquals(Reason.SPOOFED, d.reason); assertFalse(d.allow)
        // opção desligada: cai na liberação temporária
        assertTrue(decide(desconhecido, Settings(blockSpoofed = false, allowUnknownUntil = now + 1), Verification.FAILED).allow)
    }

    @Test fun liberacaoTemporaria_eExpira() {
        assertEquals(Reason.TEMP_RELEASE, decide(desconhecido, Settings(allowUnknownUntil = now + 1)).reason)
        assertEquals(Reason.UNKNOWN, decide(desconhecido, Settings(allowUnknownUntil = now)).reason)
        assertEquals(Reason.UNKNOWN, decide(desconhecido, Settings(allowUnknownUntil = now - 1)).reason)
    }

    @Test fun insistencia_segundaLigacaoEm3MinToca() {
        assertEquals(Reason.REPEAT, decide(desconhecido, last = now - 60_000).reason)
        assertEquals(Reason.REPEAT, decide(desconhecido, last = now - RuleEngine.REPEAT_WINDOW_MS + 1).reason)
        assertEquals(Reason.UNKNOWN, decide(desconhecido, last = now - RuleEngine.REPEAT_WINDOW_MS).reason)
        assertEquals(Reason.UNKNOWN, decide(desconhecido, last = now + 5_000).reason) // relógio voltou
        assertEquals(Reason.UNKNOWN, decide(desconhecido, Settings(allowRepeat = false), last = now - 1000).reason)
    }

    @Test fun insistenciaNaoLiberaTelemarketing() {
        assertFalse(decide("0303 123 4567", last = now - 1000).allow)
    }
}
