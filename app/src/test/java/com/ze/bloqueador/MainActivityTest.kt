package com.ze.bloqueador

import android.Manifest
import android.app.role.RoleManager
import android.os.Looper
import android.view.View
import android.widget.EditText
import android.widget.Switch
import android.widget.TextView
import com.ze.bloqueador.core.Reason
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 33])
class MainActivityTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private lateinit var store: Store

    @Before fun setUp() { store = Store(app) }

    private fun launch(): ActivityController<MainActivity> = Robolectric.buildActivity(MainActivity::class.java).setup()
    private fun MainActivity.v(tag: String): View = window.decorView.findViewWithTag(tag) ?: error("sem view '$tag'")
    private fun MainActivity.all(tag: String): List<View> {
        val out = mutableListOf<View>()
        fun walk(x: View) {
            if (x.tag == tag) out += x
            if (x is android.view.ViewGroup) for (i in 0 until x.childCount) walk(x.getChildAt(i))
        }
        walk(window.decorView); return out
    }
    private fun MainActivity.text(tag: String) = (v(tag) as TextView).text.toString()
    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun protect() {
        shadowOf(app.getSystemService(RoleManager::class.java)).addHeldRole(RoleManager.ROLE_CALL_SCREENING)
        shadowOf(app).grantPermissions(Manifest.permission.READ_CONTACTS)
    }

    @Test fun semConfigurar_mostraPassos() {
        val a = launch().get()
        assertEquals("Falta pouco", a.text("status_title"))
        a.v("btn_contacts").performClick()
        assertArrayEquals(arrayOf(Manifest.permission.READ_CONTACTS), shadowOf(a).lastRequestedPermission.requestedPermissions)
        a.v("btn_role").performClick() // não pode quebrar, mesmo se o aparelho não tiver o recurso
    }

    @Test fun configurado_mostraProtegido() {
        protect()
        val a = launch().get()
        assertEquals("Você está protegido", a.text("status_title"))
        assertNull(a.window.decorView.findViewWithTag<View>("btn_role"))
    }

    @Test fun ativarDepoisDeAbrir_atualizaAoVoltar() {
        val c = launch(); val a = c.get()
        assertEquals("Falta pouco", a.text("status_title"))
        protect()
        c.pause().resume()
        assertEquals("Você está protegido", a.text("status_title"))
    }

    @Test fun contadores() {
        val now = System.currentTimeMillis()
        seedLog(store, now)
        val a = launch().get()
        // 5 bloqueadas no total, 1 delas há 3 dias, 1 de ontem
        assertEquals("5", a.text("stat_2"))
        assertEquals("5", a.text("stat_1"))
        assertTrue(a.text("stat_0").toInt() in 2..3) // depende da hora em que o teste roda
    }

    @Test fun liberacaoTemporaria_ligaContaEEncerra() {
        val a = launch().get()
        a.v("release_60").performClick()
        val left = store.allowUnknownUntil - System.currentTimeMillis()
        assertTrue(left in 3_590_000..3_600_000)
        assertTrue(a.text("countdown").startsWith("59:") || a.text("countdown").startsWith("1h"))
        a.v("btn_stop_release").performClick()
        assertEquals(0L, store.allowUnknownUntil)
        assertNotNull(a.v("release_30"))
    }

    @Test fun abas() {
        seedLog(store, System.currentTimeMillis())
        val a = launch().get()
        assertEquals(MainActivity.TAB_HOME, a.tab)
        assertEquals(3, a.all("log_row").size) // últimas 3 bloqueadas no início
        a.v("see_all").performClick()
        assertEquals(MainActivity.TAB_HISTORY, a.tab)
        assertEquals(6, a.all("log_row").size)
        a.v("filter_1").performClick(); assertEquals(5, a.all("log_row").size)
        a.v("filter_2").performClick(); assertEquals(1, a.all("log_row").size)
        a.v("tab_2").performClick()
        assertEquals(MainActivity.TAB_RULES, a.tab)
        a.v("tab_0").performClick()
        assertEquals(MainActivity.TAB_HOME, a.tab)
    }

    @Test @Config(qualifiers = "w390dp-h844dp") fun historico_layoutVisivel() {
        seedLog(store, System.currentTimeMillis())
        val a = launch().get()
        a.v("tab_1").performClick()
        idle()
        val bar = a.v("filter_0")
        assertTrue("filtros no topo (y=${'$'}{bar.top})", bar.top < 100)
        a.all("log_row").forEach { assertTrue("linha com altura", it.height > 50) }
    }

    @Test fun historico_atualizaAoVivo() {
        val a = launch().get()
        a.v("tab_1").performClick()
        assertNotNull(a.v("empty"))
        Screener(app, store, isContact = { false }).screen(true, "+5511987650009", com.ze.bloqueador.core.Verification.NOT_VERIFIED)
        idle()
        assertEquals(1, a.all("log_row").size)
    }

    @Test fun historico_sempreTocarELimpar() {
        seedLog(store, System.currentTimeMillis())
        val a = launch().get()
        a.v("tab_1").performClick()
        a.all("log_row").first().performClick()
        val d = ShadowAlertDialog.getLatestAlertDialog()
        assertEquals("(11) 98765-0001", shadowOf(d).title.toString())
        shadowOf(d).clickOnItem(0)
        assertEquals(listOf("+5511987650001"), store.whitelist)

        a.all("log_row")[1].performClick()
        shadowOf(ShadowAlertDialog.getLatestAlertDialog()).clickOnItem(1) // bloquear prefixo 0303 (já existe)
        assertEquals("Já estava bloqueado", ShadowToast.getTextOfLatestToast())

        a.v("clear_log").performClick()
        ShadowAlertDialog.getLatestAlertDialog().getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick()
        idle()
        assertTrue(store.log().isEmpty())
        assertNotNull(a.v("empty"))
    }

    @Test fun historico_ocultoNaoOferecePermitir() {
        store.addLog(LogEntry(System.currentTimeMillis(), "", false, Reason.HIDDEN, ""))
        val a = launch().get()
        a.v("tab_1").performClick()
        a.all("log_row").first().performClick()
        assertEquals("Número oculto: não dá para liberar", ShadowToast.getTextOfLatestToast())
    }

    @Test fun regras_interruptores() {
        val a = launch().get()
        a.v("tab_2").performClick()
        (a.v("sw_silence") as Switch).performClick()
        assertTrue(store.silenceOnly)
        (a.v("sw_hidden") as Switch).performClick()
        assertFalse(store.blockHidden)
        (a.v("sw_spoof") as Switch).performClick()
        assertFalse(store.blockSpoofed)
        (a.v("sw_repeat") as Switch).performClick()
        assertFalse(store.allowRepeat)
    }

    @Test fun regras_adicionarERemover() {
        val a = launch().get()
        a.v("tab_2").performClick()
        (a.v("wl_input") as EditText).setText("11 98765-4321")
        a.v("wl_add").performClick()
        assertEquals(listOf("11 98765-4321"), store.whitelist)
        assertEquals(1, a.all("wl_chip").size)

        (a.v("wl_input") as EditText).setText("+55 11 98765-4321")
        a.v("wl_add").performClick()
        assertEquals("Já está na lista", ShadowToast.getTextOfLatestToast())

        a.v("wl_add").performClick() // campo ainda tem texto duplicado
        (a.v("wl_input") as EditText).setText("")
        a.v("wl_add").performClick()
        assertEquals("Digite um número", ShadowToast.getTextOfLatestToast())

        (a.v("px_input") as EditText).setText("4003")
        a.v("px_add").performClick()
        assertEquals(listOf("0303", "4003"), store.blockedPrefixes)
        assertEquals(2, a.all("px_chip").size)

        a.all("px_chip").first().performClick()
        assertEquals(listOf("4003"), store.blockedPrefixes)
        a.all("wl_chip").first().performClick()
        assertTrue(store.whitelist.isEmpty())
    }

    @Test fun guardaAbaAoGirarATela() {
        val c = launch()
        c.get().v("tab_2").performClick()
        val recreated = c.recreate().get()
        assertEquals(MainActivity.TAB_RULES, recreated.tab)
    }

    @Test @Config(qualifiers = "night") fun modoEscuro_funciona() {
        seedLog(store, System.currentTimeMillis())
        val a = launch().get()
        for (t in 0..2) a.v("tab_$t").performClick()
    }
}
