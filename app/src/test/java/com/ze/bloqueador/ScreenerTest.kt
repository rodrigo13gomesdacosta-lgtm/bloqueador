package com.ze.bloqueador

import android.Manifest
import android.telecom.Connection
import com.ze.bloqueador.core.Reason
import com.ze.bloqueador.core.RuleEngine
import com.ze.bloqueador.core.Verification
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 30, 33])
class ScreenerTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private lateinit var store: Store
    private var now = 1_800_000_000_000L
    private var contacts = setOf<String>()

    private fun screener() = Screener(app, store, RuleEngine { now }, { n -> contacts.any { com.ze.bloqueador.core.PhoneNumbers.same(it, n) } }, { now })

    @Before fun setUp() { store = Store(app) }

    @Test fun desconhecido_rejeitadoSemTocarESemNotificacao() {
        val r = screener().screen(true, "+5511987650001", Verification.NOT_VERIFIED)
        assertTrue(r.flag("getDisallowCall"))
        assertTrue(r.flag("getRejectCall"))
        assertTrue(r.flag("getSkipNotification"))
        assertFalse(r.flag("getSilenceCall"))
        val log = store.log().single()
        assertFalse(log.allowed); assertEquals(Reason.UNKNOWN, log.reason)
    }

    @Test fun contato_tocaNormal() {
        contacts = setOf("11 98765-0001")
        val r = screener().screen(true, "+5511987650001", Verification.NOT_VERIFIED)
        assertFalse(r.flag("getDisallowCall")); assertFalse(r.flag("getSilenceCall"))
        assertEquals(Reason.CONTACT, store.log().single().reason)
    }

    @Test fun modoSoSilenciar() {
        store.silenceOnly = true
        val r = screener().screen(true, "+5511987650001", Verification.NOT_VERIFIED)
        assertTrue(r.flag("getSilenceCall")); assertFalse(r.flag("getDisallowCall"))
    }

    @Test fun ligacaoQueVoceFaz_naoEMexida() {
        val r = screener().screen(false, "+5511987650001", Verification.NOT_VERIFIED)
        assertFalse(r.flag("getDisallowCall"))
        assertTrue(store.log().isEmpty())
    }

    @Test fun insistencia_ponta_a_ponta() {
        val s = screener()
        assertTrue(s.screen(true, "+5511987650001", Verification.NOT_VERIFIED).flag("getDisallowCall"))
        now += 90_000 // 1min30 depois
        assertFalse(s.screen(true, "11 98765-0001", Verification.NOT_VERIFIED).flag("getDisallowCall"))
        assertEquals(Reason.REPEAT, store.log().first().reason)
        now += 10 * 60_000 // bem depois
        assertTrue(s.screen(true, "+5511987650001", Verification.NOT_VERIFIED).flag("getDisallowCall"))
    }

    @Test fun liberacaoTemporaria_ponta_a_ponta() {
        store.allowUnknownUntil = now + 3_600_000
        assertFalse(screener().screen(true, "+5511987650001", Verification.NOT_VERIFIED).flag("getDisallowCall"))
        assertTrue("0303 continua bloqueado", screener().screen(true, "03031234567", Verification.NOT_VERIFIED).flag("getDisallowCall"))
        now += 3_600_001
        assertTrue(screener().screen(true, "+5511987650002", Verification.NOT_VERIFIED).flag("getDisallowCall"))
    }

    @Test fun falsificadoEOculto() {
        assertTrue(screener().screen(true, "+5511987650001", Verification.FAILED).flag("getDisallowCall"))
        assertEquals(Reason.SPOOFED, store.log().first().reason)
        assertTrue(screener().screen(true, null, Verification.NOT_VERIFIED).flag("getDisallowCall"))
        assertEquals(Reason.HIDDEN, store.log().first().reason)
    }

    @Test fun erroNaRegra_deixaPassar() {
        val s = Screener(app, store, RuleEngine { now }, { throw IllegalStateException("boom") }, { now })
        assertFalse(s.screen(true, "+5511987650001", Verification.NOT_VERIFIED).flag("getDisallowCall"))
    }

    @Test fun mapeamentoDaVerificacao() {
        assertEquals(Verification.PASSED, Screener.mapVerification(Connection.VERIFICATION_STATUS_PASSED))
        assertEquals(Verification.FAILED, Screener.mapVerification(Connection.VERIFICATION_STATUS_FAILED))
        assertEquals(Verification.NOT_VERIFIED, Screener.mapVerification(Connection.VERIFICATION_STATUS_NOT_VERIFIED))
    }

    @Test fun contatosSemPermissao_retornaFalsoSemQuebrar() {
        assertFalse(Contacts.isContact(app, "11987654321"))
        shadowOf(app).grantPermissions(Manifest.permission.READ_CONTACTS)
        assertFalse(Contacts.isContact(app, "11987654321")) // sem provedor de contatos no teste: não quebra
    }

    @Test fun servicoInstancia() {
        val svc = org.robolectric.Robolectric.setupService(CallBlockerService::class.java)
        assertNotNull(svc)
    }
}
