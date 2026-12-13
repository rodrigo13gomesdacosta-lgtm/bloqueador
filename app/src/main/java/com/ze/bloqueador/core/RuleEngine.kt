package com.ze.bloqueador.core

/** Resultado da verificação de origem feita pela operadora (STIR/SHAKEN / "Origem Verificada"). */
enum class Verification { PASSED, FAILED, NOT_VERIFIED }

enum class Reason(val label: String) {
    CONTACT("Contato salvo"),
    WHITELIST("Lista de permitidos"),
    HIDDEN("Número oculto"),
    HIDDEN_ALLOWED("Número oculto (permitido)"),
    PREFIX("Prefixo bloqueado"),
    SPOOFED("Número falsificado"),
    TEMP_RELEASE("Liberação temporária"),
    REPEAT("Insistiu: 2 ligações em 3 min"),
    UNKNOWN("Número desconhecido"),
}

data class Decision(val allow: Boolean, val reason: Reason, val detail: String = "")

data class Settings(
    val silenceOnly: Boolean = false,
    val blockHidden: Boolean = true,
    val blockSpoofed: Boolean = true,
    val allowRepeat: Boolean = true,
    val allowUnknownUntil: Long = 0L,
    val whitelist: List<String> = emptyList(),
    val blockedPrefixes: List<String> = listOf("0303"),
)

/**
 * O cérebro do app. Kotlin puro (sem Android), por isso é fácil de testar e de modificar.
 *
 * Ordem das regras:
 *  1. Número oculto        -> bloqueia (configurável)
 *  2. Contato / permitido  -> deixa tocar
 *  3. Prefixo proibido     -> bloqueia sempre
 *  4. Falsificado          -> bloqueia (configurável)
 *  5. Liberação temporária -> deixa tocar
 *  6. Ligou 2x em 3 min    -> deixa tocar (configurável)
 *  7. Resto                -> bloqueia
 */
class RuleEngine(private val now: () -> Long = System::currentTimeMillis) {

    companion object {
        const val REPEAT_WINDOW_MS = 3 * 60 * 1000L
    }

    /**
     * @param lastAttemptAt quando este mesmo número tentou ligar da última vez (ou null).
     */
    fun decide(
        number: String?,
        verification: Verification,
        settings: Settings,
        isContact: (String) -> Boolean,
        lastAttemptAt: Long?,
    ): Decision {
        if (number.isNullOrBlank() || PhoneNumbers.digits(number).isEmpty()) {
            return if (settings.blockHidden) Decision(false, Reason.HIDDEN)
            else Decision(true, Reason.HIDDEN_ALLOWED)
        }

        if (isContact(number)) return Decision(true, Reason.CONTACT)
        if (settings.whitelist.any { PhoneNumbers.same(it, number) }) return Decision(true, Reason.WHITELIST)

        settings.blockedPrefixes.firstOrNull { PhoneNumbers.startsWithPrefix(number, it) }?.let {
            return Decision(false, Reason.PREFIX, it.filter { c -> c.isDigit() })
        }

        if (settings.blockSpoofed && verification == Verification.FAILED) return Decision(false, Reason.SPOOFED)

        val t = now()
        if (t < settings.allowUnknownUntil) return Decision(true, Reason.TEMP_RELEASE)

        if (settings.allowRepeat && lastAttemptAt != null && t - lastAttemptAt in 0 until REPEAT_WINDOW_MS)
            return Decision(true, Reason.REPEAT)

        return Decision(false, Reason.UNKNOWN)
    }
}
