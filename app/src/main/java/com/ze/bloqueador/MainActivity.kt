package com.ze.bloqueador

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.widget.*
import com.ze.bloqueador.core.PhoneNumbers
import com.ze.bloqueador.core.Reason

class MainActivity : Activity(), SharedPreferences.OnSharedPreferenceChangeListener {

    companion object {
        const val TAB_HOME = 0
        const val TAB_HISTORY = 1
        const val TAB_RULES = 2
        private const val REQ_ROLE = 1
        private const val REQ_CONTACTS = 2
    }

    private lateinit var store: Store
    private lateinit var c: Palette
    private lateinit var ui: Ui
    private lateinit var content: LinearLayout
    private lateinit var tabBar: LinearLayout
    private var countdownView: TextView? = null
    private val handler = Handler(Looper.getMainLooper())

    var tab = TAB_HOME
        private set
    private var historyFilter = 0 // 0 todas, 1 bloqueadas, 2 permitidas

    // ----------------------------------------------------------------- ciclo de vida
    override fun onCreate(savedInstanceState: Bundle?) {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        super.onCreate(savedInstanceState)
        store = Store(this)
        c = Palette(this)
        ui = Ui(this, c)
        tab = savedInstanceState?.getInt("tab") ?: TAB_HOME

        window.statusBarColor = c.bg
        window.navigationBarColor = c.bg
        if (!c.dark) window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val root = ui.vbox().apply { setBackgroundColor(c.bg) }
        root.setOnApplyWindowInsetsListener { v, insets ->
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars())
                v.setPadding(0, bars.top, 0, bars.bottom)
            } else {
                @Suppress("DEPRECATION")
                v.setPadding(0, insets.systemWindowInsetTop, 0, insets.systemWindowInsetBottom)
            }
            insets
        }

        // Cabeçalho
        val header = ui.vbox().apply { setPadding(ui.dp(20), ui.dp(18), ui.dp(20), ui.dp(8)) }
        header.addView(ui.text("Xô Golpe", 26f, c.bad, bold = true))
        header.addView(ui.text("Só toca quem você conhece", 14f, c.muted))
        root.addView(header)

        // Abas
        tabBar = ui.hbox().apply {
            background = ui.rounded(c.chip, 50)
            setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4))
        }
        root.addView(tabBar, LinearLayout.LayoutParams(-1, -2).apply { setMargins(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(8)) })

        content = ui.vbox().apply { setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(32)) }
        val scroll = ScrollView(this).apply { addView(content); isFillViewport = true }
        root.addView(scroll, ui.lp(h = 0, weight = 1f))
        setContentView(root)
    }

    override fun onSaveInstanceState(out: Bundle) { super.onSaveInstanceState(out); out.putInt("tab", tab) }

    override fun onResume() {
        super.onResume()
        store.prefs.registerOnSharedPreferenceChangeListener(this)
        render()
        tick()
    }

    override fun onPause() {
        super.onPause()
        store.prefs.unregisterOnSharedPreferenceChangeListener(this)
        handler.removeCallbacksAndMessages(null)
    }

    /** Atualiza ao vivo quando uma chamada é bloqueada com o app aberto. */
    override fun onSharedPreferenceChanged(p: SharedPreferences?, key: String?) {
        if (key == "log" && tab != TAB_RULES) handler.post { render() }
    }

    override fun onRequestPermissionsResult(rc: Int, perms: Array<out String>, res: IntArray) {
        super.onRequestPermissionsResult(rc, perms, res); render()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(rc: Int, result: Int, data: android.content.Intent?) {
        super.onActivityResult(rc, result, data); render()
    }

    private fun tick() {
        handler.postDelayed({
            val left = store.allowUnknownUntil - System.currentTimeMillis()
            if (countdownView != null) {
                if (left <= 0) render() else countdownView?.text = TimeText.countdown(left)
            }
            tick()
        }, 1000)
    }

    // ----------------------------------------------------------------- estado
    fun isFilterActive(): Boolean = try {
        getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
    } catch (e: Exception) { false }

    fun hasContacts() = checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    private fun requestRole() {
        try {
            val rm = getSystemService(RoleManager::class.java)
            if (!rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
                toast("Este celular não oferece filtro de chamadas"); return
            }
            startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING), REQ_ROLE)
        } catch (e: Exception) { toast("Não foi possível abrir a ativação") }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    // ----------------------------------------------------------------- render
    fun selectTab(t: Int) {
        if (t == tab) return
        tab = t
        content.alpha = 0f
        render()
        content.animate().alpha(1f).setDuration(180).start()
    }

    fun render() {
        renderTabs()
        content.removeAllViews()
        countdownView = null
        when (tab) {
            TAB_HOME -> renderHome()
            TAB_HISTORY -> renderHistory()
            else -> {
                renderRules()
                content.addView(ui.text("Xô Golpe · Feito por Rodrigo Gomes", 12f, c.muted).apply {
                    gravity = Gravity.CENTER
                    setPadding(0, ui.dp(24), 0, 0)
                }, LinearLayout.LayoutParams(-1, -2))
            }
        }
    }

    private fun renderTabs() {
        tabBar.removeAllViews()
        listOf("Início", "Histórico", "Regras").forEachIndexed { i, name ->
            val sel = i == tab
            val v = ui.text(name, 14f, if (sel) c.text else c.muted, bold = sel).apply {
                gravity = Gravity.CENTER
                setPadding(0, ui.dp(10), 0, ui.dp(10))
                if (sel) background = ui.rounded(c.tabSelected, 50)
                tag = "tab_$i"
                setOnClickListener { selectTab(i) }
            }
            tabBar.addView(v, ui.lp(w = 0, weight = 1f))
        }
    }

    // ------------------------------------------------------------ Início
    private fun renderHome() {
        val active = isFilterActive()
        val contacts = hasContacts()
        val ok = active && contacts
        val now = System.currentTimeMillis()
        val log = store.log()

        // Cartão de status
        val status = ui.card(20)
        val top = ui.hbox()
        val badge = ui.text(if (ok) "✓" else "!", 26f, c.onPrimary, bold = true).apply {
            gravity = Gravity.CENTER
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(if (ok) c.good else c.warn)
            }
        }
        top.addView(badge, android.widget.LinearLayout.LayoutParams(ui.dp(52), ui.dp(52)))
        val titles = ui.vbox().apply { setPadding(ui.dp(14), 0, 0, 0) }
        titles.addView(ui.text(if (ok) "Você está protegido" else "Falta pouco", 19f, bold = true).apply { tag = "status_title" })
        titles.addView(ui.text(
            if (ok) "Desconhecidos não tocam mais o seu celular"
            else "Complete os passos abaixo para ativar", 14f, c.muted))
        top.addView(titles, ui.lp(w = 0, weight = 1f))
        status.addView(top)

        if (!ok) {
            status.addView(ui.space(14))
            status.addView(step(1, "Ativar filtro de chamadas", active, "btn_role") { requestRole() })
            status.addView(ui.space(10))
            status.addView(step(2, "Permitir ver seus contatos", contacts, "btn_contacts") {
                requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), REQ_CONTACTS)
            })
        }
        content.addView(status)

        // Números
        val blocked = log.filter { !it.allowed }
        val today = TimeText.startOfDay(now)
        val row = ui.hbox()
        listOf(
            "Hoje" to blocked.count { it.time >= today },
            "7 dias" to blocked.count { it.time >= now - 7 * 86_400_000L },
            "Total" to blocked.size,
        ).forEachIndexed { i, (label, n) ->
            val card = ui.card(14).apply { gravity = Gravity.CENTER_HORIZONTAL }
            card.addView(ui.text("$n", 24f, bold = true).apply { gravity = Gravity.CENTER; tag = "stat_$i" })
            card.addView(ui.text(label, 13f, c.muted).apply { gravity = Gravity.CENTER })
            row.addView(card, ui.lp(w = 0, weight = 1f, end = if (i < 2) 10 else 0))
        }
        content.addView(row, ui.lp(top = 12))
        content.addView(ui.text("chamadas bloqueadas", 12f, c.muted).apply {
            gravity = Gravity.CENTER; setPadding(0, ui.dp(6), 0, 0)
        })

        // Liberação temporária
        val until = store.allowUnknownUntil
        val releasing = until > now
        val visit = ui.card(18)
        if (releasing) visit.background = ui.rounded(c.goodSoft, 20)
        visit.addView(ui.text(if (releasing) "Desconhecidos liberados" else "Esperando uma ligação?", 17f, bold = true))
        if (releasing) {
            val cd = ui.text(TimeText.countdown(until - now), 30f, c.good, bold = true).apply { tag = "countdown" }
            countdownView = cd
            visit.addView(cd, ui.lp(top = 6))
            visit.addView(ui.text("Depois disso volta a bloquear sozinho.", 14f, c.muted))
            visit.addView(ui.button("Encerrar agora", filled = false, tag = "btn_stop_release") {
                store.allowUnknownUntil = 0; render()
            }, ui.lp(top = 14))
        } else {
            visit.addView(ui.text("Entrega, médico, entrevista... libere desconhecidos por um tempo.", 14f, c.muted), ui.lp(top = 4))
            val chips = ui.hbox()
            listOf("30 min" to 30, "1 hora" to 60, "3 horas" to 180).forEachIndexed { i, (label, min) ->
                chips.addView(ui.chip(label, tag = "release_$min") {
                    store.allowUnknownUntil = System.currentTimeMillis() + min * 60_000L
                    render()
                }, ui.lp(w = 0, weight = 1f, end = if (i < 2) 8 else 0))
            }
            visit.addView(chips, ui.lp(top = 14))
        }
        content.addView(visit, ui.lp(top = 12))

        // Últimas bloqueadas
        val recent = blocked.take(3)
        val rc = ui.card(6)
        val head = ui.hbox().apply { setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(4)) }
        head.addView(ui.text("Últimas bloqueadas", 17f, bold = true), ui.lp(w = 0, weight = 1f))
        head.addView(ui.text("Ver tudo", 14f, c.primary, bold = true).apply {
            tag = "see_all"; setOnClickListener { selectTab(TAB_HISTORY) }
        })
        rc.addView(head)
        if (recent.isEmpty()) rc.addView(ui.text("Nada bloqueado ainda.", 14f, c.muted).apply {
            setPadding(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(12))
        })
        recent.forEach { rc.addView(logRow(it)) }
        content.addView(rc, ui.lp(top = 12))
    }

    private fun step(n: Int, label: String, done: Boolean, tag: String, onClick: () -> Unit): View {
        val row = ui.hbox().apply {
            background = ui.rounded(if (done) c.goodSoft else c.chip, 14)
            setPadding(ui.dp(14), ui.dp(10), ui.dp(10), ui.dp(10))
        }
        row.addView(ui.text("$n", 15f, if (done) c.good else c.muted, bold = true), ui.lp(w = ui.dp(22)))
        row.addView(ui.text(label, 15f), ui.lp(w = 0, weight = 1f))
        if (done) row.addView(ui.text("Feito ✓", 14f, c.good, bold = true).apply { setPadding(0, ui.dp(8), ui.dp(6), ui.dp(8)) })
        else row.addView(ui.button(if (n == 1) "Ativar" else "Permitir", tag = tag, onClick = onClick).apply {
            setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(8))
        })
        return row
    }

    // ------------------------------------------------------------ Histórico
    private fun renderHistory() {
        val bar = ui.hbox()
        listOf("Todas", "Bloqueadas", "Permitidas").forEachIndexed { i, label ->
            bar.addView(ui.chip(label, i == historyFilter, "filter_$i") { historyFilter = i; render() },
                ui.lp(w = -2, end = 8))
        }
        bar.addView(View(this), ui.lp(w = 0, h = 1, weight = 1f)) // espaçador: só ocupa largura
        bar.addView(ui.text("Limpar", 14f, c.bad, bold = true).apply {
            tag = "clear_log"; setPadding(ui.dp(8), ui.dp(8), ui.dp(4), ui.dp(8))
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity).setTitle("Limpar histórico?")
                    .setPositiveButton("Limpar") { _, _ -> store.clearLog(); render() }
                    .setNegativeButton("Cancelar", null).show()
            }
        })
        content.addView(bar)

        val items = store.log().filter {
            when (historyFilter) { 1 -> !it.allowed; 2 -> it.allowed; else -> true }
        }
        val card = ui.card(6)
        if (items.isEmpty()) {
            card.addView(ui.text("Nenhuma chamada aqui ainda.\nQuando o filtro agir, aparece nesta lista.", 14f, c.muted).apply {
                gravity = Gravity.CENTER; setPadding(ui.dp(16), ui.dp(28), ui.dp(16), ui.dp(28)); tag = "empty"
            })
        }
        items.forEachIndexed { i, e ->
            if (i > 0) card.addView(View(this).apply { setBackgroundColor(c.line) },
                ui.lp(h = 1).apply { marginStart = ui.dp(34) })
            card.addView(logRow(e))
        }
        content.addView(card, ui.lp(top = 12))
        content.addView(ui.text("Toque num número para mais opções.", 13f, c.muted).apply {
            gravity = Gravity.CENTER; setPadding(0, ui.dp(10), 0, 0)
        })
    }

    private fun logRow(e: LogEntry): View {
        val row = ui.hbox().apply { setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12)); tag = "log_row" }
        ui.clickable(row, c.card, 14)
        row.addView(ui.dot(if (e.allowed) c.good else c.bad), ui.lp(w = ui.dp(10), h = ui.dp(10), end = 12))
        val mid = ui.vbox()
        mid.addView(ui.text(if (e.number.isBlank()) "Número oculto" else PhoneNumbers.pretty(e.number), 16f, bold = true))
        val why = e.reason.label + if (e.detail.isNotBlank()) " ${e.detail}" else ""
        mid.addView(ui.text((if (e.allowed) "Tocou · " else "Bloqueada · ") + why, 13f, c.muted))
        row.addView(mid, ui.lp(w = 0, weight = 1f))
        row.addView(ui.text(TimeText.relative(e.time), 13f, c.muted))
        row.setOnClickListener { logActions(e) }
        return row
    }

    private fun logActions(e: LogEntry) {
        if (e.number.isBlank()) { toast("Número oculto: não dá para liberar"); return }
        val pretty = PhoneNumbers.pretty(e.number)
        val pre = PhoneNumbers.digits(e.number).take(4)
        val opts = arrayOf("Sempre permitir este número", "Bloquear tudo que começa com $pre", "Copiar número")
        AlertDialog.Builder(this).setTitle(pretty).setItems(opts) { _, which ->
            when (which) {
                0 -> toast(if (store.addWhitelist(e.number)) "$pretty vai sempre tocar" else "Já estava liberado")
                1 -> toast(if (store.addPrefix(pre)) "Prefixo $pre bloqueado" else "Já estava bloqueado")
                2 -> {
                    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("número", e.number))
                    toast("Copiado")
                }
            }
            render()
        }.show()
    }

    // ------------------------------------------------------------ Regras
    private fun renderRules() {
        val sw = ui.card(6)
        sw.addView(switchRow("Bloquear número oculto", "Ligações sem número aparecendo",
            store.blockHidden, "sw_hidden") { store.blockHidden = it })
        sw.addView(switchRow("Bloquear número falsificado", "Quando a operadora avisa que o número é falso",
            store.blockSpoofed, "sw_spoof") { store.blockSpoofed = it })
        sw.addView(switchRow("Deixar passar quem insiste", "Se o mesmo número ligar 2 vezes em 3 minutos, a 2ª toca",
            store.allowRepeat, "sw_repeat") { store.allowRepeat = it })
        sw.addView(switchRow("Só silenciar", "Em vez de recusar, a ligação chega mas sem tocar",
            store.silenceOnly, "sw_silence") { store.silenceOnly = it })
        content.addView(sw)

        content.addView(listCard("Sempre tocam", "Além dos seus contatos. Ex.: 11 98765-4321",
            store.whitelist.map { it to PhoneNumbers.pretty(it) }, InputType.TYPE_CLASS_PHONE, "wl",
            add = { store.addWhitelist(it) }, remove = { store.removeWhitelist(it) }), ui.lp(top = 12))

        content.addView(listCard("Sempre bloqueados", "Números que começam com... Ex.: 0303 (telemarketing), 4003",
            store.blockedPrefixes.map { it to it }, InputType.TYPE_CLASS_PHONE, "px",
            add = { store.addPrefix(it) }, remove = { store.removePrefix(it) }), ui.lp(top = 12))

        val about = ui.card(18)
        about.addView(ui.text("Código aberto", 15f, bold = true))
        about.addView(ui.text("Licença MIT. Nada sai do seu celular: sem internet, sem anúncios, sem coleta de dados.", 13f, c.muted), ui.lp(top = 4))
        content.addView(about, ui.lp(top = 12))
    }

    private fun switchRow(title: String, desc: String, value: Boolean, tag: String, onChange: (Boolean) -> Unit): View {
        val row = ui.hbox().apply { setPadding(ui.dp(14), ui.dp(12), ui.dp(10), ui.dp(12)) }
        val texts = ui.vbox()
        texts.addView(ui.text(title, 16f, bold = true))
        texts.addView(ui.text(desc, 13f, c.muted))
        row.addView(texts, ui.lp(w = 0, weight = 1f, end = 10))
        val s = Switch(this).apply { isChecked = value; this.tag = tag; setOnCheckedChangeListener { _, v -> onChange(v) } }
        ui.switchTint(s)
        row.addView(s)
        row.setOnClickListener { s.toggle() }
        return row
    }

    private fun listCard(
        title: String, hint: String, items: List<Pair<String, String>>, input: Int, tagPrefix: String,
        add: (String) -> Boolean, remove: (String) -> Unit,
    ): View {
        val card = ui.card(16)
        card.addView(ui.text(title, 17f, bold = true))
        card.addView(ui.text(hint, 13f, c.muted), ui.lp(top = 2))

        val flow = FlowLayout(this, ui.dp(8))
        if (items.isEmpty()) flow.addView(ui.text("Vazio", 14f, c.muted))
        items.forEach { (raw, label) ->
            flow.addView(ui.chip("$label  ✕", tag = "${tagPrefix}_chip") { remove(raw); render() })
        }
        card.addView(flow, ui.lp(top = 12))

        val row = ui.hbox()
        val edit = EditText(this).apply {
            this.inputType = input; this.hint = "Digite aqui"; textSize = 15f
            setTextColor(c.text); setHintTextColor(c.muted); background = ui.rounded(c.chip, 12)
            setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10)); imeOptions = EditorInfo.IME_ACTION_DONE
            tag = "${tagPrefix}_input"
        }
        val doAdd = {
            val v = edit.text.toString().trim()
            if (v.isEmpty()) toast("Digite um número")
            else if (!add(v)) toast("Já está na lista")
            else render()
        }
        edit.setOnEditorActionListener { _, _, _ -> doAdd(); true }
        row.addView(edit, ui.lp(w = 0, weight = 1f, end = 8))
        row.addView(ui.button("Adicionar", tag = "${tagPrefix}_add") { doAdd() })
        card.addView(row, ui.lp(top = 12))
        return card
    }
}
